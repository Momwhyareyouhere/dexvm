// Reading a dex file: the header's tables of strings, types, prototypes,
// fields, methods and classes. The whole file is mapped into memory; the
// tables are read in place.
#include <fcntl.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

#include "vm.h"

static uint32_t rd32(const uint8_t* p) { uint32_t v; memcpy(&v, p, 4); return v; }

uint32_t dexUleb(const uint8_t** p)
{
    uint32_t result = 0;
    int shift = 0;
    uint8_t b;
    do {
        b = *(*p)++;
        result |= (uint32_t)(b & 0x7f) << shift;
        shift += 7;
    } while (b & 0x80);
    return result;
}

int32_t dexSleb(const uint8_t** p)
{
    int32_t result = 0;
    int shift = 0;
    uint8_t b;
    do {
        b = *(*p)++;
        result |= (int32_t)((uint32_t)(b & 0x7f) << shift);
        shift += 7;
    } while (b & 0x80);
    if (shift < 32 && (b & 0x40)) result |= (int32_t)(~0u << shift);   // sign-extend
    return result;
}

DexFile* dexOpen(const char* path)
{
    int fd = open(path, O_RDONLY);
    if (fd < 0) vmFail("cannot open %s", path);
    struct stat st;
    fstat(fd, &st);
    if (st.st_size < 0x70) vmFail("%s is too small to be a dex file", path);
    const uint8_t* base = mmap(NULL, (size_t)st.st_size, PROT_READ, MAP_PRIVATE, fd, 0);
    close(fd);
    if (base == MAP_FAILED) vmFail("cannot map %s", path);
    return dexOpenMemory(base, (size_t)st.st_size, path);
}

// A dex file already in memory (for example unpacked from an APK); kept, not copied
DexFile* dexOpenMemory(const uint8_t* base, size_t size, const char* name)
{
    if (size < 0x70 || memcmp(base, "dex\n", 4) != 0) vmFail("%s is not a dex file", name);
    if (rd32(base + 0x20) != size) vmFail("%s: the size in its header does not match", name);
    DexFile* dex = calloc(1, sizeof *dex);
    dex->base = base;
    dex->size = size;
    dex->stringCount = rd32(base + 0x38); dex->stringOff = rd32(base + 0x3c);
    dex->typeCount = rd32(base + 0x40);   dex->typeOff = rd32(base + 0x44);
    dex->protoCount = rd32(base + 0x48);  dex->protoOff = rd32(base + 0x4c);
    dex->fieldCount = rd32(base + 0x50);  dex->fieldOff = rd32(base + 0x54);
    dex->methodCount = rd32(base + 0x58); dex->methodOff = rd32(base + 0x5c);
    dex->classCount = rd32(base + 0x60);  dex->classOff = rd32(base + 0x64);
    dex->resolvedTypes = calloc(dex->typeCount + 1, sizeof(Class*));
    dex->resolvedMethods = calloc(dex->methodCount + 1, sizeof(Method*));
    dex->resolvedFields = calloc(dex->fieldCount + 1, sizeof(Field*));
    dex->strings = calloc(dex->stringCount + 1, sizeof(Object*));
    return dex;
}

// String data: a ULEB128 length (in UTF-16 units), then MUTF-8 bytes ending in 0
const char* dexString(DexFile* dex, uint32_t index)
{
    if (index >= dex->stringCount) vmFail("string index %u out of range", index);
    const uint8_t* p = dex->base + rd32(dex->base + dex->stringOff + 4 * index);
    dexUleb(&p);
    return (const char*)p;
}

const char* dexTypeName(DexFile* dex, uint32_t typeIndex)
{
    if (typeIndex >= dex->typeCount) vmFail("type index %u out of range", typeIndex);
    return dexString(dex, rd32(dex->base + dex->typeOff + 4 * typeIndex));
}
