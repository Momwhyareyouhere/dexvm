// Classes, objects, strings, arrays and exceptions.
//
// Classes come from two places: dex files (the app's own code) and native
// classes written in C (java.lang, later the Android framework). A dex class
// may extend a native one (MyActivity extends android.app.Activity).
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "vm.h"

Object* pendingException;
Class* classObject;
Class* classString;

static DexFile* dexFiles;
static Class* classes;            // every class, for lookup by name

#define ACC_STATIC 0x0008
#define ACC_INTERFACE 0x0200
#define ACC_ABSTRACT 0x0400

static uint32_t rd32(const uint8_t* p) { uint32_t v; memcpy(&v, p, 4); return v; }
static uint16_t rd16(const uint8_t* p) { uint16_t v; memcpy(&v, p, 2); return v; }

_Noreturn void vmFail(const char* fmt, ...)
{
    va_list ap;
    va_start(ap, fmt);
    fflush(stdout);
    fprintf(stderr, "dexvm: ");
    vfprintf(stderr, fmt, ap);
    fprintf(stderr, "\n");
    va_end(ap);
    exit(2);
}

void addDex(DexFile* dex)
{
    DexFile** p = &dexFiles;
    while (*p) p = &(*p)->next;
    *p = dex;
}

static Class* lookupLoaded(const char* name)
{
    for (Class* c = classes; c; c = c->next)
        if (strcmp(c->name, name) == 0) return c;
    return NULL;
}

static void remember(Class* c)
{
    c->next = classes;
    classes = c;
}

// ------------------------------------------------------------ signatures

// Bytes a descriptor's value takes in an array, and its letter
static int elemSizeOf(char t)
{
    switch (t) {
    case 'Z': case 'B': return 1;
    case 'C': case 'S': return 2;
    case 'I': case 'F': return 4;
    default: return 8;               // J, D, references
    }
}

// From "(I[FLjava/lang/String;)V": the shorty "VILL" and the argument
// register count (a long or double takes two registers).
void describeSignature(const char* sig, int isStatic, char** shorty, int* argWords)
{
    char buf[256];
    int n = 1, words = isStatic ? 0 : 1;
    const char* p = sig + 1;
    while (*p != ')') {
        char t = *p;
        if (t == '[') { while (*p == '[') p++; t = 'L'; }
        if (*p == 'L') { p = strchr(p, ';'); t = 'L'; }
        if (n < 254) buf[n++] = t;
        words += (t == 'J' || t == 'D') ? 2 : 1;
        p++;
    }
    char r = p[1];
    buf[0] = (r == '[' ? 'L' : r);
    buf[n] = 0;
    *shorty = strdup(buf);
    *argWords = words;
}

// A method_id's prototype as a signature string, e.g. "(IF)V"
static char* protoSignature(DexFile* dex, uint32_t protoIndex)
{
    const uint8_t* proto = dex->base + dex->protoOff + 12 * protoIndex;
    const char* ret = dexTypeName(dex, rd32(proto + 4));
    uint32_t paramsOff = rd32(proto + 8);
    size_t cap = 64, len = 1;
    char* sig = malloc(cap);
    sig[0] = '(';
    uint32_t count = paramsOff ? rd32(dex->base + paramsOff) : 0;
    for (uint32_t i = 0; i < count; i++) {
        const char* t = dexTypeName(dex, rd16(dex->base + paramsOff + 4 + 2 * i));
        size_t tl = strlen(t);
        while (len + tl + strlen(ret) + 3 > cap) sig = realloc(sig, cap *= 2);
        memcpy(sig + len, t, tl);
        len += tl;
    }
    while (len + strlen(ret) + 3 > cap) sig = realloc(sig, cap *= 2);
    sig[len++] = ')';
    strcpy(sig + len, ret);
    return sig;
}

// ------------------------------------------------------------ native methods of dex classes

typedef struct Binding { const char* cls; const NativeMethodDef* methods; struct Binding* next; } Binding;
static Binding* bindings;

void registerNatives(const char* className, const NativeMethodDef* methods)
{
    Binding* b = calloc(1, sizeof *b);
    b->cls = className;
    b->methods = methods;
    b->next = bindings;
    bindings = b;
}

static NativeFn nativeFor(const char* cls, const char* name, const char* sig)
{
    for (Binding* b = bindings; b; b = b->next)
        if (strcmp(b->cls, cls) == 0)
            for (const NativeMethodDef* d = b->methods; d->name; d++)
                if (strcmp(d->name, name) == 0 && strcmp(d->sig, sig) == 0) return d->fn;
    return NULL;
}

// ------------------------------------------------------------ loading classes

static Class* primitiveClass(char t)
{
    char name[2] = {t, 0};
    Class* c = lookupLoaded(name);
    if (c) return c;
    c = calloc(1, sizeof *c);
    c->name = strdup(name);
    c->state = CLASS_READY;
    remember(c);
    return c;
}

static Class* arrayClass(const char* name)
{
    const char* comp = name + 1;
    Class* component = (comp[0] == 'L' || comp[0] == '[') ? findClass(comp) : primitiveClass(comp[0]);
    if (!component) return NULL;
    Class* c = calloc(1, sizeof *c);
    c->name = strdup(name);
    c->super = classObject;
    c->component = component;
    c->elemType = (comp[0] == '[') ? 'L' : comp[0];
    c->elemSize = elemSizeOf(c->elemType);
    c->state = CLASS_READY;
    remember(c);
    return c;
}

// Code item: registers, ins, outs, tries, debug info, size, then the code
static void readCode(Method* m, DexFile* dex, uint32_t codeOff)
{
    if (!codeOff) return;                 // abstract or native
    const uint8_t* code = dex->base + codeOff;
    m->registers = rd16(code);
    m->ins = rd16(code + 2);
    m->outs = rd16(code + 4);
    m->tries = rd16(code + 6);
    m->insnsSize = rd32(code + 12);
    m->insns = (const uint16_t*)(code + 16);
}

static Class* loadDexClass(DexFile* dex, uint32_t defIndex)
{
    const uint8_t* def = dex->base + dex->classOff + 32 * defIndex;
    Class* c = calloc(1, sizeof *c);
    c->name = dexTypeName(dex, rd32(def));
    c->access = rd32(def + 4);
    c->isInterface = (c->access & ACC_INTERFACE) != 0;
    c->dex = dex;
    c->defIndex = defIndex;
    remember(c);                          // before the superclass: a cycle then fails cleanly

    uint32_t superIdx = rd32(def + 8);
    if (superIdx != 0xffffffff) c->super = requireClass(dexTypeName(dex, superIdx));
    uint32_t ifOff = rd32(def + 12);
    if (ifOff) {
        c->interfaceCount = (int)rd32(dex->base + ifOff);
        c->interfaces = calloc((size_t)c->interfaceCount, sizeof(Class*));
        for (int i = 0; i < c->interfaceCount; i++) {
            const char* in = dexTypeName(dex, rd16(dex->base + ifOff + 4 + 2 * i));
            c->interfaces[i] = findClass(in);   // an unknown interface is left out (NULL)
        }
    }
    c->instanceSlots = c->super ? c->super->instanceSlots : 0;

    uint32_t dataOff = rd32(def + 24);
    if (!dataOff) return c;
    const uint8_t* p = dex->base + dataOff;
    uint32_t sf = dexUleb(&p), inf = dexUleb(&p), dm = dexUleb(&p), vm = dexUleb(&p);
    c->fieldCount = (int)(sf + inf);
    c->fields = calloc(sf + inf + 1, sizeof(Field));
    uint32_t idx = 0;
    for (uint32_t i = 0; i < sf + inf; i++) {
        if (i == sf) idx = 0;             // the index differences restart for instance fields
        idx += dexUleb(&p);
        dexUleb(&p);                      // access flags
        const uint8_t* fid = dex->base + dex->fieldOff + 8 * idx;
        Field* f = &c->fields[i];
        f->cls = c;
        f->type = dexTypeName(dex, rd16(fid + 2));
        f->name = dexString(dex, rd32(fid + 4));
        f->isStatic = i < sf;
        if (!f->isStatic) f->slot = c->instanceSlots++;
    }
    c->methodCount = (int)(dm + vm);
    c->methods = calloc(dm + vm + 1, sizeof(Method));
    idx = 0;
    for (uint32_t i = 0; i < dm + vm; i++) {
        if (i == dm) idx = 0;
        idx += dexUleb(&p);
        uint32_t access = dexUleb(&p), codeOff = dexUleb(&p);
        const uint8_t* mid = dex->base + dex->methodOff + 8 * idx;
        Method* m = &c->methods[i];
        m->cls = c;
        m->name = dexString(dex, rd32(mid + 4));
        m->sig = protoSignature(dex, rd16(mid + 2));
        m->access = access;
        m->isStatic = (access & ACC_STATIC) != 0;
        describeSignature(m->sig, m->isStatic, &m->shorty, &m->argWords);
        readCode(m, dex, codeOff);
        if (access & 0x0100) m->native = nativeFor(c->name, m->name, m->sig);   // ACC_NATIVE
    }
    return c;
}

Class* findClass(const char* name)
{
    Class* c = lookupLoaded(name);
    if (c) return c;
    if (name[0] == '[') return arrayClass(name);
    if (name[1] == 0) return primitiveClass(name[0]);
    for (DexFile* dex = dexFiles; dex; dex = dex->next)
        for (uint32_t i = 0; i < dex->classCount; i++)
            if (strcmp(dexTypeName(dex, rd32(dex->base + dex->classOff + 32 * i)), name) == 0)
                return loadDexClass(dex, i);
    return NULL;
}

Class* requireClass(const char* name)
{
    Class* c = findClass(name);
    if (!c) vmFail("class %s is not available (neither in the dex files nor built in)", name);
    return c;
}

// ------------------------------------------------------------ native classes

Class* defineNativeClass(const char* name, const char* superName, size_t nativeSize,
                         const NativeMethodDef* methods, const NativeFieldDef* fields)
{
    Class* c = calloc(1, sizeof *c);
    c->name = name;
    c->super = superName ? requireClass(superName) : NULL;
    c->state = CLASS_READY;
    c->nativeSize = nativeSize;
    c->nativeSlot = c->super ? c->super->instanceSlots : 0;
    c->instanceSlots = c->nativeSlot + (int)((nativeSize + 7) / 8);
    int nm = 0, nf = 0;
    while (methods && methods[nm].name) nm++;
    while (fields && fields[nf].name) nf++;
    c->methods = calloc((size_t)nm + 1, sizeof(Method));
    c->methodCount = nm;
    for (int i = 0; i < nm; i++) {
        Method* m = &c->methods[i];
        m->cls = c;
        m->name = methods[i].name;
        m->sig = strdup(methods[i].sig);
        m->isStatic = methods[i].isStatic;
        m->native = methods[i].fn;
        describeSignature(m->sig, m->isStatic, &m->shorty, &m->argWords);
    }
    c->fields = calloc((size_t)nf + 1, sizeof(Field));
    c->fieldCount = nf;
    for (int i = 0; i < nf; i++) {
        Field* f = &c->fields[i];
        f->cls = c;
        f->name = fields[i].name;
        f->type = fields[i].type;
        f->isStatic = fields[i].isStatic;
        if (!f->isStatic) f->slot = c->instanceSlots++;
    }
    if (strcmp(name, "Ljava/lang/Object;") == 0) classObject = c;
    if (strcmp(name, "Ljava/lang/String;") == 0) classString = c;
    remember(c);
    return c;
}

// ------------------------------------------------------------ initialization

// encoded_value: a header byte (size - 1 << 5 | type), then the value's bytes,
// little-endian. Floats and doubles keep only their high bytes.
static uint64_t encodedValue(DexFile* dex, const uint8_t** pp)
{
    const uint8_t* p = *pp;
    int type = *p & 0x1f, arg = *p >> 5;
    p++;
    int size = arg + 1;
    uint64_t raw = 0;
    uint64_t v = 0;
    switch (type) {
    case 0x1e: v = 0; size = 0; break;                       // null
    case 0x1f: v = (uint64_t)arg; size = 0; break;           // boolean
    default:
        for (int i = 0; i < size; i++) raw |= (uint64_t)p[i] << (8 * i);
        switch (type) {
        case 0x00: v = (uint32_t)(int32_t)(int8_t)raw; break;          // byte
        case 0x02: v = (uint32_t)(int32_t)((int64_t)(raw << (64 - 8 * size)) >> (64 - 8 * size)); break; // short
        case 0x03: v = (uint32_t)raw; break;                             // char (zero-extended)
        case 0x04: v = (uint32_t)(int32_t)((int64_t)(raw << (64 - 8 * size)) >> (64 - 8 * size)); break; // int
        case 0x06: v = (uint64_t)((int64_t)(raw << (64 - 8 * size)) >> (64 - 8 * size)); break;           // long
        case 0x10: v = (uint32_t)(raw << (8 * (4 - size))); break;      // float
        case 0x11: v = raw << (8 * (8 - size)); break;                   // double
        case 0x17: v = (uint64_t)(uintptr_t)internString(dex, (uint32_t)raw); break;   // string
        case 0x18: v = 0; break;                                         // type (Class objects: not yet)
        default: vmFail("static value of type %#x is not supported yet", type);
        }
    }
    *pp = p + size;
    return v;
}

int initClass(Class* c)
{
    if (c->state != CLASS_LOADED) return 1;        // ready, or being initialized by this very call chain
    c->state = CLASS_INITIALIZING;
    if (c->super && !initClass(c->super)) return 0;
    if (c->dex) {
        const uint8_t* def = c->dex->base + c->dex->classOff + 32 * c->defIndex;
        uint32_t valuesOff = rd32(def + 28);
        if (valuesOff) {                            // initial values of the static fields, in order
            const uint8_t* p = c->dex->base + valuesOff;
            uint32_t n = dexUleb(&p);
            int k = 0;
            for (uint32_t i = 0; i < n; i++) {
                while (k < c->fieldCount && !c->fields[k].isStatic) k++;
                uint64_t v = encodedValue(c->dex, &p);
                if (k < c->fieldCount) c->fields[k++].staticValue = v;
            }
        }
    }
    for (int i = 0; i < c->methodCount; i++)
        if (strcmp(c->methods[i].name, "<clinit>") == 0) {
            invokeMethod(&c->methods[i], NULL);
            break;
        }
    c->state = CLASS_READY;
    return pendingException == NULL;
}

// ------------------------------------------------------------ lookups

int isSubclass(Class* sub, Class* super)
{
    if (!sub || !super) return 0;
    if (sub == super || super == classObject) return 1;
    if (sub->component && super->component) {
        if (sub->elemType != 'L' || super->elemType != 'L') return sub->elemType == super->elemType && sub->component == super->component;
        return isSubclass(sub->component, super->component);
    }
    for (Class* c = sub; c; c = c->super) {
        if (c == super) return 1;
        for (int i = 0; i < c->interfaceCount; i++)
            if (c->interfaces[i] && isSubclass(c->interfaces[i], super)) return 1;
    }
    return 0;
}

int instanceOf(Object* obj, Class* cls) { return obj && isSubclass(obj->cls, cls); }

Method* findMethod(Class* cls, const char* name, const char* sig)
{
    for (Class* c = cls; c; c = c->super)
        for (int i = 0; i < c->methodCount; i++)
            if (strcmp(c->methods[i].name, name) == 0 && strcmp(c->methods[i].sig, sig) == 0)
                return &c->methods[i];
    return NULL;
}

static Method* findInInterfaces(Class* cls, const char* name, const char* sig)
{
    for (Class* c = cls; c; c = c->super)
        for (int i = 0; i < c->interfaceCount; i++) {
            Class* in = c->interfaces[i];
            if (!in) continue;
            Method* m = findMethod(in, name, sig);
            if (m && (m->insns || m->native)) return m;     // a default method
            if ((m = findInInterfaces(in, name, sig))) return m;
        }
    return NULL;
}

Method* findVirtual(Class* cls, const char* name, const char* sig)
{
    Method* m = findMethod(cls, name, sig);
    if (m && (m->insns || m->native)) return m;
    Method* d = findInInterfaces(cls, name, sig);
    return d ? d : m;
}

Field* findField(Class* cls, const char* name, int isStatic)
{
    for (Class* c = cls; c; c = c->super) {
        for (int i = 0; i < c->fieldCount; i++)
            if (c->fields[i].isStatic == isStatic && strcmp(c->fields[i].name, name) == 0) return &c->fields[i];
        if (isStatic)                                        // constants of interfaces
            for (int i = 0; i < c->interfaceCount; i++) {
                Field* f = c->interfaces[i] ? findField(c->interfaces[i], name, 1) : NULL;
                if (f) return f;
            }
    }
    return NULL;
}

Field* staticField(Class* cls, const char* name) { return findField(cls, name, 1); }

// ------------------------------------------------------------ objects

Object* newObject(Class* cls)
{
    if (cls == classString) {                   // new String(...): its constructor fills it in
        StringObject* s = calloc(1, sizeof *s);
        s->cls = cls;
        return (Object*)s;
    }
    Object* o = calloc(1, sizeof(Object) + 8 * (size_t)cls->instanceSlots);
    if (!o) vmFail("out of memory");
    o->cls = cls;
    return o;
}

ArrayObject* newArray(Class* arrayCls, int32_t length)
{
    if (length < 0) {
        char msg[32];
        snprintf(msg, sizeof msg, "%d", length);
        throwNew("Ljava/lang/NegativeArraySizeException;", msg);
        return NULL;
    }
    ArrayObject* a = calloc(1, sizeof(ArrayObject) + (size_t)length * (size_t)arrayCls->elemSize);
    if (!a) vmFail("out of memory (array of %d)", length);
    a->cls = arrayCls;
    a->length = length;
    return a;
}

// ------------------------------------------------------------ strings

Object* newStringUtf16(const uint16_t* chars, int32_t length)
{
    StringObject* s = calloc(1, sizeof *s);
    s->cls = classString;
    s->length = length;
    s->chars = malloc(sizeof(uint16_t) * (size_t)(length ? length : 1));
    if (length) memcpy(s->chars, chars, sizeof(uint16_t) * (size_t)length);
    return (Object*)s;
}

// UTF-8 or MUTF-8 (the dex format's variant: 0 as C0 80, characters beyond
// U+FFFF as two 3-byte surrogates) into UTF-16
Object* newString(const char* utf8)
{
    size_t n = strlen(utf8);
    uint16_t* u = malloc(sizeof(uint16_t) * (n + 1));
    int32_t len = 0;
    const uint8_t* p = (const uint8_t*)utf8;
    while (*p) {
        uint32_t c = *p++;
        if (c >= 0xf0 && p[0] && p[1] && p[2]) {
            c = ((c & 7) << 18) | ((uint32_t)(p[0] & 0x3f) << 12) | ((uint32_t)(p[1] & 0x3f) << 6) | (p[2] & 0x3f);
            p += 3;
            c -= 0x10000;
            u[len++] = (uint16_t)(0xd800 + (c >> 10));
            u[len++] = (uint16_t)(0xdc00 + (c & 0x3ff));
            continue;
        }
        if (c >= 0xe0 && p[0] && p[1]) { c = ((c & 0xf) << 12) | ((uint32_t)(p[0] & 0x3f) << 6) | (p[1] & 0x3f); p += 2; }
        else if (c >= 0xc0 && p[0]) { c = ((c & 0x1f) << 6) | (p[0] & 0x3f); p += 1; }
        u[len++] = (uint16_t)c;
    }
    Object* s = newStringUtf16(u, len);
    free(u);
    return s;
}

char* stringToUtf8(Object* str)
{
    StringObject* s = (StringObject*)str;
    char* out = malloc(4 * (size_t)s->length + 1);
    size_t n = 0;
    for (int32_t i = 0; i < s->length; i++) {
        uint32_t c = s->chars[i];
        if (c >= 0xd800 && c < 0xdc00 && i + 1 < s->length && s->chars[i + 1] >= 0xdc00 && s->chars[i + 1] < 0xe000) {
            c = 0x10000 + ((c - 0xd800) << 10) + (s->chars[++i] - 0xdc00);
            out[n++] = (char)(0xf0 | (c >> 18));
            out[n++] = (char)(0x80 | ((c >> 12) & 0x3f));
            out[n++] = (char)(0x80 | ((c >> 6) & 0x3f));
            out[n++] = (char)(0x80 | (c & 0x3f));
        } else if (c < 0x80) out[n++] = (char)c;
        else if (c < 0x800) { out[n++] = (char)(0xc0 | (c >> 6)); out[n++] = (char)(0x80 | (c & 0x3f)); }
        else { out[n++] = (char)(0xe0 | (c >> 12)); out[n++] = (char)(0x80 | ((c >> 6) & 0x3f)); out[n++] = (char)(0x80 | (c & 0x3f)); }
    }
    out[n] = 0;
    return out;
}

Object* internString(DexFile* dex, uint32_t index)
{
    if (!dex->strings[index]) dex->strings[index] = newString(dexString(dex, index));
    return dex->strings[index];
}

// ------------------------------------------------------------ exceptions

void throwNew(const char* className, const char* message)
{
    Class* c = requireClass(className);
    Object* e = newObject(c);
    Field* f = findField(c, "detailMessage", 0);
    if (f && message) e->slots[f->slot] = (uint64_t)(uintptr_t)newString(message);
    pendingException = e;
    static int trace = -1;
    if (trace < 0) trace = getenv("DEXVM_TRACE") != NULL;
    if (trace) {
        fprintf(stderr, "dexvm: throw %s: %s\n", className, message ? message : "");
        printJavaStack();
    }
}
