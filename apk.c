// Reading files out of an APK, which is a zip archive.
//
// The zip's central directory (at the end of the file) lists every file with
// the offset of its local header; the data follows that header, either
// stored as is (method 0) or compressed with deflate (method 8, via zlib).
//
// Two archives: the app's APK, and Android's own resources (framework-res:
// the system themes, styles and drawables), from the Android SDK's
// platforms/android-NN/android.jar.
#include <dirent.h>
#include <fcntl.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>
#include <zlib.h>

#include "vm.h"

typedef struct {
    const uint8_t* data;
    size_t size;
    const uint8_t* directory;       // the central directory
    uint32_t entryCount;
} Zip;

static Zip app, systemRes;

static uint32_t rd32(const uint8_t* p) { uint32_t v; memcpy(&v, p, 4); return v; }
static uint16_t rd16(const uint8_t* p) { uint16_t v; memcpy(&v, p, 2); return v; }

static int zipOpen(Zip* z, const char* path)
{
    int fd = open(path, O_RDONLY);
    if (fd < 0) return 0;
    struct stat st;
    fstat(fd, &st);
    size_t size = (size_t)st.st_size;
    const uint8_t* data = mmap(NULL, size, PROT_READ, MAP_PRIVATE, fd, 0);
    close(fd);
    if (data == MAP_FAILED || size < 22) return 0;
    // the end-of-directory record: within the last 64 KiB (it may end with a comment)
    for (size_t i = size - 22;; i--) {
        if (rd32(data + i) == 0x06054b50) {
            uint32_t off = rd32(data + i + 16);
            if (off >= size) return 0;
            z->data = data;
            z->size = size;
            z->entryCount = rd16(data + i + 10);
            z->directory = data + off;
            return 1;
        }
        if (i == 0 || size - i > 65536 + 22) return 0;
    }
}

int apkOpen(const char* path) { return zipOpen(&app, path); }

static uint8_t* zipRead(const Zip* zip, const char* name, size_t* size)
{
    const uint8_t* apk = zip->data;
    size_t apkSize = zip->size;
    const uint8_t* directory = zip->directory;
    uint32_t entryCount = zip->entryCount;
    const char* where = zip == &app ? "the APK" : "the system resources";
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
                    vmFail("%s in %s is damaged", name, where);
                }
                inflateEnd(&z);
            } else {
                free(out);
                vmFail("%s in %s uses compression method %u", name, where, method);
            }
            *size = full;
            return out;
        }
        e += 46 + n + extra + comment;
    }
    return NULL;
}

uint8_t* apkRead(const char* name, size_t* size) { return zipRead(&app, name, size); }

// Where Android's resources are: DEXVM_FRAMEWORK_RES (a framework-res.apk or an
// android.jar), else the newest android.jar of the Android SDK
// ($ANDROID_HOME, $ANDROID_SDK_ROOT or ~/Android/Sdk)
static int findSystemResources(char* out, size_t size)
{
    const char* explicit = getenv("DEXVM_FRAMEWORK_RES");
    if (explicit) { snprintf(out, size, "%s", explicit); return 1; }
    const char* home = getenv("HOME");
    char sdks[3][2048];
    snprintf(sdks[0], sizeof sdks[0], "%s", getenv("ANDROID_HOME") ? getenv("ANDROID_HOME") : "");
    snprintf(sdks[1], sizeof sdks[1], "%s", getenv("ANDROID_SDK_ROOT") ? getenv("ANDROID_SDK_ROOT") : "");
    snprintf(sdks[2], sizeof sdks[2], "%s/Android/Sdk", home ? home : "");
    for (int i = 0; i < 3; i++) {
        if (!sdks[i][0]) continue;
        char dir[2100];
        snprintf(dir, sizeof dir, "%.2000s/platforms", sdks[i]);
        DIR* d = opendir(dir);
        if (!d) continue;
        int best = -1;
        struct dirent* e;
        while ((e = readdir(d)) != NULL) {
            int level;
            if (sscanf(e->d_name, "android-%d", &level) != 1 || level <= best) continue;
            char jar[2400];
            snprintf(jar, sizeof jar, "%s/%s/android.jar", dir, e->d_name);
            if (access(jar, R_OK) == 0) { best = level; snprintf(out, size, "%s", jar); }
        }
        closedir(d);
        if (best >= 0) return 1;
    }
    return 0;
}

// A file of Android's own resources (framework-res), or NULL
uint8_t* systemRead(const char* name, size_t* size)
{
    static int tried;
    if (!tried) {
        tried = 1;
        char path[4096];
        if (findSystemResources(path, sizeof path)) zipOpen(&systemRes, path);
    }
    return zipRead(&systemRes, name, size);
}

// Calls visit with the name of every file in the APK
void apkList(void (*visit)(const char* name, void* ctx), void* ctx)
{
    const uint8_t* apk = app.data;
    size_t apkSize = app.size;
    const uint8_t* directory = app.directory;
    uint32_t entryCount = app.entryCount;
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
