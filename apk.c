// Reading files out of an APK, which is a zip archive.
//
// The zip's central directory (at the end of the file) lists every file with
// the offset of its local header; the data follows that header, either
// stored as is (method 0) or compressed with deflate (method 8, via zlib).
#include <fcntl.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>
#include <zlib.h>

#include "vm.h"

static const uint8_t* apk;
static size_t apkSize;
static const uint8_t* directory;    // the central directory
static uint32_t entryCount;

static uint32_t rd32(const uint8_t* p) { uint32_t v; memcpy(&v, p, 4); return v; }
static uint16_t rd16(const uint8_t* p) { uint16_t v; memcpy(&v, p, 2); return v; }

int apkOpen(const char* path)
{
    int fd = open(path, O_RDONLY);
    if (fd < 0) return 0;
    struct stat st;
    fstat(fd, &st);
    apkSize = (size_t)st.st_size;
    apk = mmap(NULL, apkSize, PROT_READ, MAP_PRIVATE, fd, 0);
    close(fd);
    if (apk == MAP_FAILED || apkSize < 22) return 0;
    // the end-of-directory record: within the last 64 KiB (it may end with a comment)
    for (size_t i = apkSize - 22;; i--) {
        if (rd32(apk + i) == 0x06054b50) {
            entryCount = rd16(apk + i + 10);
            uint32_t off = rd32(apk + i + 16);
            if (off >= apkSize) return 0;
            directory = apk + off;
            return 1;
        }
        if (i == 0 || apkSize - i > 65536 + 22) return 0;
    }
}

uint8_t* apkRead(const char* name, size_t* size)
{
    if (!directory) return NULL;
    const uint8_t* e = directory;
    size_t nameLen = strlen(name);
    for (uint32_t i = 0; i < entryCount; i++) {
        if ((size_t)(e - apk) + 46 > apkSize || rd32(e) != 0x02014b50) return NULL;
        uint16_t method = rd16(e + 10), n = rd16(e + 28), extra = rd16(e + 30), comment = rd16(e + 32);
        uint32_t packed = rd32(e + 20), full = rd32(e + 24), local = rd32(e + 42);
        if (n == nameLen && memcmp(e + 46, name, n) == 0) {
            if ((size_t)local + 30 > apkSize) return NULL;
            const uint8_t* data = apk + local + 30 + rd16(apk + local + 26) + rd16(apk + local + 28);
            if ((size_t)(data - apk) + packed > apkSize) return NULL;
            uint8_t* out = malloc(full ? full : 1);
            if (method == 0) memcpy(out, data, full);
            else if (method == 8) {
                z_stream z = {0};
                z.next_in = (Bytef*)data;
                z.avail_in = packed;
                z.next_out = out;
                z.avail_out = full;
                if (inflateInit2(&z, -MAX_WBITS) != Z_OK || inflate(&z, Z_FINISH) != Z_STREAM_END || z.total_out != full) {
                    inflateEnd(&z);
                    free(out);
                    vmFail("%s in the APK is damaged", name);
                }
                inflateEnd(&z);
            } else {
                free(out);
                vmFail("%s in the APK uses compression method %u", name, method);
            }
            *size = full;
            return out;
        }
        e += 46 + n + extra + comment;
    }
    return NULL;
}

// Calls visit with the name of every file in the APK
void apkList(void (*visit)(const char* name, void* ctx), void* ctx)
{
    if (!directory) return;
    const uint8_t* e = directory;
    for (uint32_t i = 0; i < entryCount; i++) {
        if ((size_t)(e - apk) + 46 > apkSize || rd32(e) != 0x02014b50) return;
        uint16_t n = rd16(e + 28), extra = rd16(e + 30), comment = rd16(e + 32);
        if ((size_t)(e - apk) + 46 + n > apkSize) return;
        char name[1024];
        if (n < sizeof name) {
            memcpy(name, e + 46, n);
            name[n] = 0;
            visit(name, ctx);
        }
        e += 46 + n + extra + comment;
    }
}
