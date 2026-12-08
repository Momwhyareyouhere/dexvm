// JNI: the bridge between Java code and native libraries (.so files).
//
// Android apps ship native code for ARM64 (lib/arm64-v8a/*.so); it runs in
// arm64emu (https://github.com/Momwhyareyouhere/arm64emu), which shares this
// program's memory, so a pointer means the same on both sides.
//
//   Java → native   System.loadLibrary loads a library into arm64emu and calls
//                   its JNI_OnLoad. A "native" method then runs its ARM64 code:
//                   Java_<class>_<method>, or what RegisterNatives gave.
//   native → Java   the native code gets a JNIEnv: a table of 236 functions
//                   (FindClass, CallIntMethod, GetStringUTFChars ...). Every
//                   entry is an arm64emu callback stub that lands in callback()
//                   below, with the ARM64 registers to read the arguments from.
//
// References (jobject, jclass ...) are plain Object pointers and jmethodID /
// jfieldID plain Method / Field pointers: dexvm has no garbage collector, so
// nothing moves or goes away, and local and global references are the same.
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

#include "vm.h"

#ifndef DEXVM_NO_JNI
#include "arm64emu.h"
#include "jninames.h"

#define ENV_SLOTS ((int)(sizeof jniEnvNames / sizeof jniEnvNames[0]))
#define VM_SLOTS ((int)(sizeof jniVmNames / sizeof jniVmNames[0]))
#define VM_ID_BASE 1000              // callback ids: JNIEnv slot i = i, JavaVM slot i = 1000 + i

static Cpu* mainCpu;                 // the ARM64 thread Java's thread runs native code on
static uint64_t envTable[ENV_SLOTS], vmTable[VM_SLOTS];
static uint64_t* envObject = envTable;   // a JNIEnv is a pointer to its function table
static uint64_t* vmObject = vmTable;     // and a JavaVM too
#define ENV ((uint64_t)(uintptr_t)&envObject)
#define JVM ((uint64_t)(uintptr_t)&vmObject)

#define REF(v) ((uint64_t)(uintptr_t)(v))
#define OBJ(v) ((Object*)(uintptr_t)(v))
#define CSTR(v) ((const char*)(uintptr_t)(v))

// ------------------------------------------------------------ values
//
// dexvm keeps an int-like value (int, boolean, byte, char, short, float) in
// the low 32 bits with the upper 32 bits 0, a byte or short sign-extended to 32
// bits first; a long, double or reference in all 64 bits.

// An int-like value from an ARM64 register (whose upper bits may be anything)
static uint64_t fromNative(char t, uint64_t raw)
{
    switch (t) {
    case 'Z': return (uint8_t)raw;
    case 'B': return (uint32_t)(int32_t)(int8_t)raw;
    case 'C': return (uint16_t)raw;
    case 'S': return (uint32_t)(int32_t)(int16_t)raw;
    case 'I': case 'F': return (uint32_t)raw;
    default: return raw;           // J, D, L, [
    }
}

// A Java value as a JNI function returns it: x0, or v0 for float and double
static void setResult(Cpu* c, char t, uint64_t v)
{
    switch (t) {
    case 'V': return;
    case 'F': memset(&c->vr[0], 0, sizeof c->vr[0]); c->vr[0].s[0] = (uint32_t)v; return;
    case 'D': memset(&c->vr[0], 0, sizeof c->vr[0]); c->vr[0].d[0] = v; return;
    case 'Z': c->x[0] = (uint8_t)v; return;
    case 'B': c->x[0] = (uint64_t)(int64_t)(int8_t)v; return;
    case 'C': c->x[0] = (uint16_t)v; return;
    case 'S': c->x[0] = (uint64_t)(int64_t)(int16_t)v; return;
    case 'I': c->x[0] = (uint64_t)(int64_t)(int32_t)v; return;
    default: c->x[0] = v; return;
    }
}

// ------------------------------------------------------------ the JNIEnv's slots
//
// Most JNI functions come in families that differ only in the type, and the
// name says which: CallStaticIntMethodV, GetFloatField, NewByteArray ... Each
// slot is sorted once by its name into an operation plus a type letter.

enum {
    OP_OTHER,
    OP_CALL, OP_CALL_NONVIRTUAL, OP_CALL_STATIC, OP_NEW_OBJECT,   // + how the arguments come (below)
    OP_GET_FIELD, OP_SET_FIELD, OP_GET_STATIC, OP_SET_STATIC,
    OP_NEW_ARRAY, OP_GET_ELEMENTS, OP_RELEASE_ELEMENTS, OP_GET_REGION, OP_SET_REGION,
};
enum { ARGS_VARIADIC, ARGS_VA_LIST, ARGS_JVALUES };   // f(..., ...), f(..., va_list), f(..., const jvalue*)

typedef struct { int op; char type; int args; } Slot;
static Slot slots[ENV_SLOTS];

static const char* const typeNames[] = {"Object", "Boolean", "Byte", "Char", "Short", "Int", "Long", "Float", "Double", "Void"};
static const char typeLetters[] = "LZBCSIJFDV";

// If name is prefix + <type> + suffix: the type's letter, else 0
static char typed(const char* name, const char* prefix, const char* suffix)
{
    size_t p = strlen(prefix);
    if (strncmp(name, prefix, p) != 0) return 0;
    for (int i = 0; i < 10; i++) {
        size_t t = strlen(typeNames[i]);
        if (strncmp(name + p, typeNames[i], t) == 0 && strcmp(name + p + t, suffix) == 0) return typeLetters[i];
    }
    return 0;
}

static void sortSlots(void)
{
    static const struct { const char* prefix; int op; } calls[] = {
        {"CallNonvirtual", OP_CALL_NONVIRTUAL}, {"CallStatic", OP_CALL_STATIC}, {"Call", OP_CALL}};
    static const struct { const char* prefix; const char* suffix; int op; } families[] = {
        {"GetStatic", "Field", OP_GET_STATIC}, {"SetStatic", "Field", OP_SET_STATIC},
        {"Get", "Field", OP_GET_FIELD}, {"Set", "Field", OP_SET_FIELD},
        {"New", "Array", OP_NEW_ARRAY}, {"Get", "ArrayElements", OP_GET_ELEMENTS},
        {"Release", "ArrayElements", OP_RELEASE_ELEMENTS}, {"Get", "ArrayRegion", OP_GET_REGION},
        {"Set", "ArrayRegion", OP_SET_REGION}};
    static const char* const argSuffixes[] = {"Method", "MethodV", "MethodA"};
    for (int i = 0; i < ENV_SLOTS; i++) {
        const char* n = jniEnvNames[i];
        Slot* s = &slots[i];
        for (int a = 0; a < 3 && !s->op; a++) {
            static const char* const newObject[] = {"NewObject", "NewObjectV", "NewObjectA"};
            if (strcmp(n, newObject[a]) == 0) { s->op = OP_NEW_OBJECT; s->type = 'V'; s->args = a; break; }
            for (int k = 0; k < 3 && !s->op; k++) {
                char t = typed(n, calls[k].prefix, argSuffixes[a]);
                if (t) { s->op = calls[k].op; s->type = t; s->args = a; }
            }
        }
        for (int k = 0; k < 9 && !s->op; k++) {
            char t = typed(n, families[k].prefix, families[k].suffix);
            int isArray = families[k].op >= OP_NEW_ARRAY;
            // "NewObjectArray" and "GetObjectArrayElement" are not part of the primitive families
            if (t && t != 'V' && !(isArray && t == 'L')) { s->op = families[k].op; s->type = t; }
        }
    }
}

// ------------------------------------------------------------ helpers

static Class* classOf(uint64_t ref) { return ref ? mirrorClass(OBJ(ref)) : NULL; }

static int elementSize(char t)
{
    switch (t) {
    case 'Z': case 'B': return 1;
    case 'C': case 'S': return 2;
    case 'I': case 'F': return 4;
    default: return 8;
    }
}

// "java/lang/String" or "[I" (FindClass's spelling) → a descriptor
static char* descriptorOf(const char* name)
{
    size_t n = strlen(name);
    char* d = malloc(n + 3);
    if (name[0] == '[') { memcpy(d, name, n + 1); return d; }
    d[0] = 'L';
    memcpy(d + 1, name, n);
    d[n + 1] = ';';
    d[n + 2] = 0;
    return d;
}

// "Ljava/lang/String;" → "java.lang.String" (for messages)
static void javaName(const char* descriptor, char* out, size_t size)
{
    size_t n = strlen(descriptor), start = 0;
    if (descriptor[0] == 'L' && descriptor[n - 1] == ';') { start = 1; n--; }
    size_t k = 0;
    for (size_t i = start; i < n && k + 1 < size; i++) out[k++] = descriptor[i] == '/' ? '.' : descriptor[i];
    out[k] = 0;
}

static int checkBounds(ArrayObject* a, int64_t start, int64_t len)
{
    if (start < 0 || len < 0 || start + len > a->length) {
        char msg[128];
        snprintf(msg, sizeof msg, "length=%d; regionStart=%lld; regionLength=%lld", a->length, (long long)start, (long long)len);
        throwNew("Ljava/lang/ArrayIndexOutOfBoundsException;", msg);
        return 0;
    }
    return 1;
}

// ------------------------------------------------------------ arguments of Call...Method
//
// Three ways the arguments of a Java method come from native code:
//   CallIntMethod(env, obj, method, ...)          variadic: like any call, the
//       next free x registers and v registers, then the stack; float is passed
//       as double, and boolean, byte, char and short as int
//   CallIntMethodV(env, obj, method, va_list)     an AArch64 va_list (a pointer
//       to it): where the variadic function saved its registers, and its stack
//   CallIntMethodA(env, obj, method, jvalue*)     an array of 8-byte unions

typedef struct {
    void* stack;                     // the next argument on the stack
    uint8_t* grTop; uint8_t* vrTop;  // the ends of the saved x and v registers
    int32_t grOffs, vrOffs;          // < 0: the next one is at top + offs
} VaList;

typedef struct {
    int how;
    Cpu* c;
    int nx, nv;                      // ARGS_VARIADIC: the next x and v register
    uint8_t* stack;
    VaList va;                       // ARGS_VA_LIST
    const uint8_t* values;           // ARGS_JVALUES
} ArgReader;

static void startArgs(ArgReader* r, Cpu* c, int how, int fixed)
{
    memset(r, 0, sizeof *r);
    r->how = how;
    r->c = c;
    if (how == ARGS_VARIADIC) { r->nx = fixed; r->stack = (uint8_t*)(uintptr_t)c->sp; }
    else if (how == ARGS_VA_LIST) memcpy(&r->va, (void*)(uintptr_t)c->x[fixed], sizeof r->va);
    else r->values = (const uint8_t*)(uintptr_t)c->x[fixed];
}

static uint64_t nextArg(ArgReader* r, char t)
{
    int fp = t == 'F' || t == 'D';
    uint64_t raw;
    if (r->how == ARGS_JVALUES) {
        const uint8_t* p = r->values;
        r->values += 8;
        switch (t) {
        case 'Z': case 'B': raw = *p; break;
        case 'C': case 'S': { uint16_t v; memcpy(&v, p, 2); raw = v; break; }
        case 'I': case 'F': { uint32_t v; memcpy(&v, p, 4); raw = v; break; }
        default: memcpy(&raw, p, 8); break;
        }
        return fromNative(t, raw);
    }
    if (r->how == ARGS_VARIADIC) {
        if (fp && r->nv < 8) raw = r->c->vr[r->nv++].d[0];
        else if (!fp && r->nx < 8) raw = r->c->x[r->nx++];
        else { memcpy(&raw, r->stack, 8); r->stack += 8; }
    } else if (fp) {
        if (r->va.vrOffs < 0) { memcpy(&raw, r->va.vrTop + r->va.vrOffs, 8); r->va.vrOffs += 16; }
        else { memcpy(&raw, r->va.stack, 8); r->va.stack = (uint8_t*)r->va.stack + 8; }
    } else {
        if (r->va.grOffs < 0) { memcpy(&raw, r->va.grTop + r->va.grOffs, 8); r->va.grOffs += 8; }
        else { memcpy(&raw, r->va.stack, 8); r->va.stack = (uint8_t*)r->va.stack + 8; }
    }
    if (t == 'F') {                  // passed as double: back to a float
        double d;
        float f;
        memcpy(&d, &raw, 8);
        f = (float)d;
        uint32_t bits;
        memcpy(&bits, &f, 4);
        return bits;
    }
    return fromNative(t, raw);
}

// Runs a Java method for native code: the arguments come from r; the result
// goes back as type t. kind: OP_CALL (virtual), OP_CALL_NONVIRTUAL, OP_CALL_STATIC.
static void callJava(Cpu* c, int kind, char t, Object* receiver, Method* m, ArgReader* r)
{
    if (!m) { throwNew("Ljava/lang/NullPointerException;", "jmethodID is null"); setResult(c, t, 0); return; }
    uint64_t args[260];
    int n = 0;
    if (kind != OP_CALL_STATIC) args[n++] = REF(receiver);
    for (const char* p = m->shorty + 1; *p; p++) args[n++] = nextArg(r, *p);   // all read before running Java
    if (kind != OP_CALL_STATIC && !receiver) {
        char msg[300];
        snprintf(msg, sizeof msg, "null receiver for %s%s", m->name, m->sig);
        throwNew("Ljava/lang/NullPointerException;", msg);
        setResult(c, t, 0);
        return;
    }
    Method* target = m;
    if (kind == OP_CALL && !m->isStatic && strcmp(m->name, "<init>") != 0) {
        target = findVirtual(receiver->cls, m->name, m->sig);
        if (!target) target = m;
    }
    if (kind == OP_CALL_STATIC && !initClass(m->cls)) { setResult(c, t, 0); return; }
    uint64_t v = invokeMethod(target, args);
    setResult(c, t, pendingException ? 0 : v);
}

// ------------------------------------------------------------ the JNI functions

// Looks up a method or field of clazz for GetMethodID and friends; NULL with
// NoSuchMethodError / NoSuchFieldError pending if there is none
static Method* lookupMethod(Class* cls, const char* name, const char* sig, int isStatic)
{
    if (!cls || !initClass(cls)) return NULL;
    Method* m = findMethod(cls, name, sig);
    if (!m && !isStatic) m = findVirtual(cls, name, sig);
    if (!m || m->isStatic != isStatic) {
        char msg[600], cn[300];
        javaName(cls->name, cn, sizeof cn);
        snprintf(msg, sizeof msg, "no %s method \"L%s;.%s%s\"", isStatic ? "static" : "non-static", cls->name[0] == 'L' ? cn : cls->name, name, sig);
        for (char* p = msg; *p; p++) if (*p == '.' && p > msg && p[-1] != ';') *p = '/';
        throwNew("Ljava/lang/NoSuchMethodError;", msg);
        return NULL;
    }
    return m;
}

static Field* lookupField(Class* cls, const char* name, const char* sig, int isStatic)
{
    if (!cls || !initClass(cls)) return NULL;
    Field* f = findField(cls, name, isStatic);
    if (!f || strcmp(f->type, sig) != 0) {
        char msg[600];
        snprintf(msg, sizeof msg, "no \"%s\" field \"%s\" in class \"%s\" or its superclasses", sig, name, cls->name);
        throwNew("Ljava/lang/NoSuchFieldError;", msg);
        return NULL;
    }
    return f;
}

static void describeException(void)
{
    Object* e = pendingException;
    pendingException = NULL;
    Method* ts = findVirtual(e->cls, "toString", "()Ljava/lang/String;");
    uint64_t a[1] = {REF(e)};
    Object* text = ts ? OBJ(invokeMethod(ts, a)) : NULL;
    char* u = text && !pendingException ? stringToUtf8(text) : strdup(e->cls->name);
    pendingException = NULL;
    fflush(stdout);
    fprintf(stderr, "%s\n", u);
    free(u);
}

static ArrayObject* newPrimitiveArray(char t, int64_t length)
{
    if (length < 0) {
        char msg[64];
        snprintf(msg, sizeof msg, "%lld", (long long)length);
        throwNew("Ljava/lang/NegativeArraySizeException;", msg);
        return NULL;
    }
    char name[3] = {'[', t, 0};
    return newArray(requireClass(name), (int32_t)length);
}

static void registerNative(Cpu* c, Class* cls, const uint8_t* table, int count)
{
    for (int i = 0; i < count; i++) {   // JNINativeMethod: {const char* name, const char* signature, void* fnPtr}
        uint64_t e[3];
        memcpy(e, table + 24 * i, 24);
        Method* m = NULL;
        for (int k = 0; k < cls->methodCount && !m; k++)
            if (strcmp(cls->methods[k].name, CSTR(e[0])) == 0 && strcmp(cls->methods[k].sig, CSTR(e[1])) == 0) m = &cls->methods[k];
        if (!m || !(m->access & 0x0100)) {
            char msg[600];
            snprintf(msg, sizeof msg, "%s method \"%s.%s%s\"", m ? "non-native" : "no", cls->name, CSTR(e[0]), CSTR(e[1]));
            throwNew("Ljava/lang/NoSuchMethodError;", msg);
            c->x[0] = (uint64_t)-1;
            return;
        }
        m->jniCode = e[2];
    }
    c->x[0] = 0;
}

static void envFunction(Cpu* c, int id)
{
    uint64_t* x = c->x;
    Slot* s = &slots[id];
    const char* name = jniEnvNames[id];

    switch (s->op) {
    case OP_CALL: case OP_CALL_STATIC: case OP_CALL_NONVIRTUAL: case OP_NEW_OBJECT: {
        ArgReader r;
        if (s->op == OP_CALL_NONVIRTUAL) {       // (env, obj, clazz, method, args)
            startArgs(&r, c, s->args, 4);
            callJava(c, OP_CALL_NONVIRTUAL, s->type, OBJ(x[1]), (Method*)(uintptr_t)x[3], &r);
        } else if (s->op == OP_NEW_OBJECT) {     // (env, clazz, constructor, args)
            Class* cls = classOf(x[1]);
            Method* ctor = (Method*)(uintptr_t)x[2];
            startArgs(&r, c, s->args, 3);
            if (!cls || !initClass(cls)) { x[0] = 0; return; }
            Object* o = newObject(cls);
            callJava(c, OP_CALL_NONVIRTUAL, 'V', o, ctor, &r);
            x[0] = pendingException ? 0 : REF(o);
        } else {                                 // (env, obj or clazz, method, args)
            startArgs(&r, c, s->args, 3);
            callJava(c, s->op, s->type, s->op == OP_CALL ? OBJ(x[1]) : NULL, (Method*)(uintptr_t)x[2], &r);
        }
        return;
    }
    case OP_GET_FIELD: case OP_SET_FIELD: case OP_GET_STATIC: case OP_SET_STATIC: {
        Field* f = (Field*)(uintptr_t)x[2];
        uint64_t* where;
        if (s->op == OP_GET_STATIC || s->op == OP_SET_STATIC) {
            if (!initClass(f->cls)) { setResult(c, s->type, 0); return; }
            where = &f->staticValue;
        } else {
            Object* o = OBJ(x[1]);
            if (!o) { throwNew("Ljava/lang/NullPointerException;", f->name); setResult(c, s->type, 0); return; }
            where = &o->slots[f->slot];
        }
        if (s->op == OP_GET_FIELD || s->op == OP_GET_STATIC) { setResult(c, s->type, *where); return; }
        // the value: the 4th argument, in x3 or (float, double) v0
        uint64_t v = s->type == 'F' ? c->vr[0].s[0] : s->type == 'D' ? c->vr[0].d[0] : x[3];
        *where = fromNative(s->type, v);
        return;
    }
    case OP_NEW_ARRAY: x[0] = REF(newPrimitiveArray(s->type, (int32_t)x[1])); return;
    case OP_GET_ELEMENTS: {                      // the array's own memory: nothing moves here
        if (x[2]) *(uint8_t*)(uintptr_t)x[2] = 0;
        x[0] = x[1] ? REF(((ArrayObject*)OBJ(x[1]))->data) : 0;
        return;
    }
    case OP_RELEASE_ELEMENTS: return;
    case OP_GET_REGION: case OP_SET_REGION: {    // (env, array, start, length, buffer)
        ArrayObject* a = (ArrayObject*)OBJ(x[1]);
        int64_t start = (int32_t)x[2], len = (int32_t)x[3];
        if (!a) { throwNew("Ljava/lang/NullPointerException;", NULL); return; }
        if (!checkBounds(a, start, len)) return;
        int size = elementSize(s->type);
        uint8_t* buf = (uint8_t*)(uintptr_t)x[4];
        if (s->op == OP_GET_REGION) memcpy(buf, a->data + size * start, (size_t)(size * len));
        else memcpy(a->data + size * start, buf, (size_t)(size * len));
        return;
    }
    default: break;
    }

    // ---- everything else, by name
#define IS(n) (strcmp(name, n) == 0)
    if (IS("GetVersion")) { x[0] = 0x00010006; return; }
    if (IS("FindClass")) {
        char* d = descriptorOf(CSTR(x[1]));
        Class* cls = findClass(d);
        if (!cls) {
            throwNew("Ljava/lang/NoClassDefFoundError;", CSTR(x[1]));
            x[0] = 0;
        } else x[0] = initClass(cls) ? REF(classMirror(cls)) : 0;
        free(d);
        return;
    }
    if (IS("GetSuperclass")) {
        Class* cls = classOf(x[1]);
        x[0] = cls && cls->super && !cls->isInterface ? REF(classMirror(cls->super)) : 0;
        return;
    }
    if (IS("IsAssignableFrom")) { x[0] = isSubclass(classOf(x[1]), classOf(x[2])); return; }
    if (IS("Throw")) { pendingException = OBJ(x[1]); x[0] = 0; return; }
    if (IS("ThrowNew")) { throwNew(classOf(x[1])->name, CSTR(x[2])); x[0] = 0; return; }
    if (IS("ExceptionOccurred")) { x[0] = REF(pendingException); return; }
    if (IS("ExceptionDescribe")) { if (pendingException) describeException(); return; }
    if (IS("ExceptionClear")) { pendingException = NULL; return; }
    if (IS("ExceptionCheck")) { x[0] = pendingException != NULL; return; }
    if (IS("FatalError")) vmFail("the native library called FatalError: %s", CSTR(x[1]));
    if (IS("PushLocalFrame") || IS("EnsureLocalCapacity")) { x[0] = 0; return; }
    if (IS("PopLocalFrame") || IS("NewGlobalRef") || IS("NewLocalRef") || IS("NewWeakGlobalRef")) { x[0] = x[1]; return; }
    if (IS("DeleteGlobalRef") || IS("DeleteLocalRef") || IS("DeleteWeakGlobalRef")) return;
    if (IS("IsSameObject")) { x[0] = x[1] == x[2]; return; }
    if (IS("GetObjectRefType")) { x[0] = x[1] ? 1 : 0; return; }   // JNILocalRefType
    if (IS("AllocObject")) {
        Class* cls = classOf(x[1]);
        x[0] = cls && initClass(cls) ? REF(newObject(cls)) : 0;
        return;
    }
    if (IS("GetObjectClass")) { x[0] = x[1] ? REF(classMirror(OBJ(x[1])->cls)) : 0; return; }
    if (IS("IsInstanceOf")) { x[0] = !x[1] || instanceOf(OBJ(x[1]), classOf(x[2])); return; }
    if (IS("GetMethodID") || IS("GetStaticMethodID")) {
        x[0] = REF(lookupMethod(classOf(x[1]), CSTR(x[2]), CSTR(x[3]), IS("GetStaticMethodID")));
        return;
    }
    if (IS("GetFieldID") || IS("GetStaticFieldID")) {
        x[0] = REF(lookupField(classOf(x[1]), CSTR(x[2]), CSTR(x[3]), IS("GetStaticFieldID")));
        return;
    }
    // ---- strings (UTF-16 inside; "UTF" means modified UTF-8, here plain UTF-8)
    if (IS("NewString")) { x[0] = REF(newStringUtf16((const uint16_t*)(uintptr_t)x[1], (int32_t)x[2])); return; }
    if (IS("GetStringLength")) { x[0] = (uint32_t)((StringObject*)OBJ(x[1]))->length; return; }
    if (IS("GetStringChars") || IS("GetStringCritical")) {
        StringObject* str = (StringObject*)OBJ(x[1]);
        uint16_t* copy = malloc(2 * (size_t)str->length + 2);
        memcpy(copy, str->chars, 2 * (size_t)str->length);
        copy[str->length] = 0;
        if (x[2]) *(uint8_t*)(uintptr_t)x[2] = 1;
        x[0] = REF(copy);
        return;
    }
    if (IS("ReleaseStringChars") || IS("ReleaseStringCritical") || IS("ReleaseStringUTFChars")) {
        free((void*)(uintptr_t)x[2]);
        return;
    }
    if (IS("NewStringUTF")) { x[0] = x[1] ? REF(newString(CSTR(x[1]))) : 0; return; }
    if (IS("GetStringUTFLength")) {
        char* u = stringToUtf8(OBJ(x[1]));
        x[0] = strlen(u);
        free(u);
        return;
    }
    if (IS("GetStringUTFChars")) {
        if (x[2]) *(uint8_t*)(uintptr_t)x[2] = 1;
        x[0] = REF(stringToUtf8(OBJ(x[1])));
        return;
    }
    if (IS("GetStringRegion") || IS("GetStringUTFRegion")) {   // (env, string, start, length, buffer)
        StringObject* str = (StringObject*)OBJ(x[1]);
        int64_t start = (int32_t)x[2], len = (int32_t)x[3];
        if (start < 0 || len < 0 || start + len > str->length) {
            throwNew("Ljava/lang/StringIndexOutOfBoundsException;", NULL);
            return;
        }
        if (IS("GetStringRegion")) { memcpy((void*)(uintptr_t)x[4], str->chars + start, 2 * (size_t)len); return; }
        Object* part = newStringUtf16(str->chars + start, (int32_t)len);
        char* u = stringToUtf8(part);
        strcpy((char*)(uintptr_t)x[4], u);
        free(u);
        return;
    }
    // ---- arrays
    if (IS("GetArrayLength")) { x[0] = (uint32_t)((ArrayObject*)OBJ(x[1]))->length; return; }
    if (IS("NewObjectArray")) {                      // (env, length, elementClass, initialElement)
        int32_t len = (int32_t)x[1];
        Class* elem = classOf(x[2]);
        if (len < 0) { newPrimitiveArray('I', len); x[0] = 0; return; }
        size_t n = strlen(elem->name);
        char* d = malloc(n + 2);
        d[0] = '[';
        memcpy(d + 1, elem->name, n + 1);
        ArrayObject* a = newArray(requireClass(d), len);
        free(d);
        for (int32_t i = 0; i < len; i++) memcpy(a->data + 8 * i, &x[3], 8);
        x[0] = REF(a);
        return;
    }
    if (IS("GetObjectArrayElement") || IS("SetObjectArrayElement")) {   // (env, array, index[, value])
        ArrayObject* a = (ArrayObject*)OBJ(x[1]);
        int64_t i = (int32_t)x[2];
        if (i < 0 || i >= a->length) {
            char msg[64];
            snprintf(msg, sizeof msg, "length=%d; index=%lld", a->length, (long long)i);
            throwNew("Ljava/lang/ArrayIndexOutOfBoundsException;", msg);
            x[0] = 0;
            return;
        }
        if (IS("GetObjectArrayElement")) memcpy(&x[0], a->data + 8 * i, 8);
        else memcpy(a->data + 8 * i, &x[3], 8);
        return;
    }
    if (IS("GetPrimitiveArrayCritical")) {
        if (x[2]) *(uint8_t*)(uintptr_t)x[2] = 0;
        x[0] = REF(((ArrayObject*)OBJ(x[1]))->data);
        return;
    }
    if (IS("ReleasePrimitiveArrayCritical")) return;
    // ---- the rest
    if (IS("RegisterNatives")) { registerNative(c, classOf(x[1]), (const uint8_t*)(uintptr_t)x[2], (int)(int32_t)x[3]); return; }
    if (IS("UnregisterNatives")) {
        Class* cls = classOf(x[1]);
        for (int k = 0; k < cls->methodCount; k++) cls->methods[k].jniCode = 0;
        x[0] = 0;
        return;
    }
    if (IS("MonitorEnter") || IS("MonitorExit")) { x[0] = 0; return; }   // one Java thread: nothing to lock
    if (IS("GetJavaVM")) { *(uint64_t*)(uintptr_t)x[1] = JVM; x[0] = 0; return; }
#undef IS
    vmFail("the native library called the JNI function %s, which dexvm does not have yet", name);
}

static void vmFunction(Cpu* c, int id)
{
    const char* name = jniVmNames[id];
    if (strcmp(name, "GetEnv") == 0 || strcmp(name, "AttachCurrentThread") == 0 ||
        strcmp(name, "AttachCurrentThreadAsDaemon") == 0) {
        if (c != mainCpu) vmFail("a native thread asked for a JNIEnv: dexvm runs Java on one thread only (for now)");
        *(uint64_t*)(uintptr_t)c->x[1] = ENV;
        c->x[0] = 0;   // JNI_OK
        return;
    }
    if (strcmp(name, "DetachCurrentThread") == 0 || strcmp(name, "DestroyJavaVM") == 0) { c->x[0] = 0; return; }
    vmFail("the native library called the JavaVM function %s, which dexvm does not have yet", name);
}

// Every JNIEnv and JavaVM function lands here (see a64_callback_stub)
static void callback(Cpu* c, int64_t id)
{
    if (id >= VM_ID_BASE) { vmFunction(c, (int)(id - VM_ID_BASE)); return; }
    if (c != mainCpu) vmFail("a native thread called %s: dexvm runs Java on one thread only (for now)", jniEnvNames[id]);
    envFunction(c, (int)id);
}

// arm64emu asks for each name a library imports: everything is its own
// (libc, liblog ...); JNI reaches the VM through the function table instead
static int resolve(const char* name, uint64_t* value)
{
    (void)name; (void)value;
    return A64_NONE;
}

static void startJni(void)
{
    if (mainCpu) return;
    a64_set_resolver(resolve, callback);
    mainCpu = a64_new_thread(8 << 20);   // 8 MB, like an Android main thread
    sortSlots();
    for (int i = 0; i < ENV_SLOTS; i++)
        if (strncmp(jniEnvNames[i], "reserved", 8) != 0) envTable[i] = a64_callback_stub(i, jniEnvNames[i]);
    for (int i = 0; i < VM_SLOTS; i++)
        if (strncmp(jniVmNames[i], "reserved", 8) != 0) vmTable[i] = a64_callback_stub(VM_ID_BASE + i, jniVmNames[i]);
}

// ------------------------------------------------------------ loading libraries

#define MAX_LIBRARIES 64
static A64Library* loaded[MAX_LIBRARIES];
static int loadedCount;
static char* extractDir;             // where the APK's lib/arm64-v8a/*.so went

// At exit: the files dexvm wrote there (listed in .files), then the folder
static void removeExtracted(void)
{
    if (!extractDir) return;
    char listPath[4200];
    snprintf(listPath, sizeof listPath, "%s/.files", extractDir);
    FILE* f = fopen(listPath, "r");
    if (f) {
        char name[1100];
        while (fgets(name, sizeof name, f)) {
            name[strcspn(name, "\n")] = 0;
            char full[4400];
            snprintf(full, sizeof full, "%s/%s", extractDir, name);
            unlink(full);
        }
        fclose(f);
        unlink(listPath);
    }
    rmdir(extractDir);
}

static void extractOne(const char* name, void* ctx)
{
    FILE* list = ctx;
    const char* prefix = "lib/arm64-v8a/";
    size_t p = strlen(prefix);
    if (strncmp(name, prefix, p) != 0 || strchr(name + p, '/') || !name[p]) return;
    size_t size = 0;
    uint8_t* data = apkRead(name, &size);
    if (!data) return;
    char path[4400];
    snprintf(path, sizeof path, "%s/%s", extractDir, name + p);
    FILE* f = fopen(path, "wb");
    if (!f || fwrite(data, 1, size, f) != size) vmFail("cannot write %s", path);
    fclose(f);
    free(data);
    fprintf(list, "%s\n", name + p);
}

// The APK's native libraries, written to a temporary folder once (arm64emu
// loads from files, and finds the libraries a library needs next to it)
static const char* extractLibraries(void)
{
    if (extractDir) return extractDir;
    const char* tmp = getenv("TMPDIR");
    char templ[4096];
    snprintf(templ, sizeof templ, "%s/dexvm-libs-XXXXXX", tmp && *tmp ? tmp : "/tmp");
    if (!mkdtemp(templ)) vmFail("cannot make a folder for the APK's native libraries in %s", templ);
    extractDir = strdup(templ);
    atexit(removeExtracted);
    char listPath[4200];
    snprintf(listPath, sizeof listPath, "%s/.files", extractDir);
    FILE* list = fopen(listPath, "w");
    if (!list) vmFail("cannot write in %s", extractDir);
    apkList(extractOne, list);
    fclose(list);
    return extractDir;
}

static int exists(const char* path) { return access(path, R_OK) == 0; }

// Where libNAME.so is: in the APK (lib/arm64-v8a), else in a folder of
// DEXVM_LIBRARY_PATH (folders separated by ':'); NULL if nowhere
static char* findLibrary(const char* file)
{
    char path[4400];
    char inApk[1200];
    snprintf(inApk, sizeof inApk, "lib/arm64-v8a/%s", file);
    size_t size;
    uint8_t* probe = apkRead(inApk, &size);
    if (probe) {
        free(probe);
        snprintf(path, sizeof path, "%s/%s", extractLibraries(), file);
        return strdup(path);
    }
    const char* dirs = getenv("DEXVM_LIBRARY_PATH");
    while (dirs && *dirs) {
        size_t n = strcspn(dirs, ":");
        snprintf(path, sizeof path, "%.*s/%s", (int)n, dirs, file);
        if (n && exists(path)) return strdup(path);
        dirs += n + (dirs[n] == ':');
    }
    return NULL;
}

void jniLoadLibrary(Object* nameObj, int isPath)
{
    if (!nameObj) { throwNew("Ljava/lang/NullPointerException;", "libName == null"); return; }
    char* name = stringToUtf8(nameObj);
    char file[1100];
    snprintf(file, sizeof file, isPath ? "%s" : "lib%s.so", name);
    char* path = isPath ? (exists(name) ? strdup(name) : NULL) : findLibrary(file);
    free(name);
    if (!path) {
        char msg[1300];
        snprintf(msg, sizeof msg, "dlopen failed: library \"%s\" not found", file);
        throwNew("Ljava/lang/UnsatisfiedLinkError;", msg);
        return;
    }
    // only ARM64 libraries: check the ELF header before handing it over
    FILE* f = fopen(path, "rb");
    uint8_t h[20] = {0};
    size_t got = f ? fread(h, 1, sizeof h, f) : 0;
    if (f) fclose(f);
    if (got < 20 || memcmp(h, "\x7f" "ELF", 4) != 0 || h[4] != 2 || h[18] != 183) {   // 64-bit, EM_AARCH64
        char msg[4600];
        snprintf(msg, sizeof msg, "dlopen failed: \"%s\" is not an ARM64 library", path);
        free(path);
        throwNew("Ljava/lang/UnsatisfiedLinkError;", msg);
        return;
    }
    startJni();
    A64Library* lib = a64_open(mainCpu, path);
    if (!lib) {
        char msg[4600];
        snprintf(msg, sizeof msg, "dlopen failed: cannot load \"%s\"", path);
        free(path);
        throwNew("Ljava/lang/UnsatisfiedLinkError;", msg);
        return;
    }
    free(path);
    for (int i = 0; i < loadedCount; i++)
        if (loaded[i] == lib) return;      // loaded before: JNI_OnLoad ran already
    if (loadedCount == MAX_LIBRARIES) vmFail("more than %d native libraries", MAX_LIBRARIES);
    loaded[loadedCount++] = lib;
    uint64_t onLoad = a64_library_symbol(lib, "JNI_OnLoad");
    if (!onLoad) return;
    uint64_t args[2] = {JVM, 0};
    uint32_t version = (uint32_t)a64_call(mainCpu, onLoad, args, 2);
    if (pendingException) return;
    if (version != 0x00010002 && version != 0x00010004 && version != 0x00010006) {
        char msg[128];
        snprintf(msg, sizeof msg, "Bad JNI version returned from JNI_OnLoad: 0x%x", version);
        throwNew("Ljava/lang/UnsatisfiedLinkError;", msg);
    }
}

// ------------------------------------------------------------ native methods

// JNI's name mangling: letters and digits stay, '/' becomes '_', and
// '_' ';' '[' and everything else become _1 _2 _3 _0xxxx
static void mangle(char* out, size_t size, const char* s, size_t len)
{
    size_t k = strlen(out);
    for (size_t i = 0; i < len && k + 7 < size; i++) {
        unsigned char ch = (unsigned char)s[i];
        if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9')) out[k++] = (char)ch;
        else if (ch == '/') out[k++] = '_';
        else if (ch == '_' || ch == ';' || ch == '[') { out[k++] = '_'; out[k++] = ch == '_' ? '1' : ch == ';' ? '2' : '3'; }
        else {
            // a UTF-8 sequence: its code point as UTF-16 units
            uint32_t cp = ch;
            int more = ch >= 0xf0 ? 3 : ch >= 0xe0 ? 2 : ch >= 0xc0 ? 1 : 0;
            if (more) cp = ch & (0x3f >> more);
            for (int m = 0; m < more && i + 1 < len; m++) cp = (cp << 6) | ((unsigned char)s[++i] & 0x3f);
            if (cp >= 0x10000) {
                cp -= 0x10000;
                k += (size_t)snprintf(out + k, size - k, "_0%04x_0%04x", 0xd800 + (cp >> 10), 0xdc00 + (cp & 0x3ff));
            } else k += (size_t)snprintf(out + k, size - k, "_0%04x", cp);
        }
    }
    out[k < size ? k : size - 1] = 0;
}

// The ARM64 address of a native method's code; 0 with UnsatisfiedLinkError pending
static uint64_t bindMethod(Method* m)
{
    if (m->jniCode) return m->jniCode;
    char shortName[1024] = "Java_", longName[1400];
    const char* cls = m->cls->name;          // "Lpkg/Name;"
    mangle(shortName, sizeof shortName, cls + 1, strlen(cls) - 2);
    strcat(shortName, "_");
    mangle(shortName, sizeof shortName, m->name, strlen(m->name));
    snprintf(longName, sizeof longName, "%s__", shortName);
    const char* close = strchr(m->sig, ')');
    mangle(longName, sizeof longName, m->sig + 1, (size_t)(close - m->sig - 1));
    if (mainCpu) {
        for (int i = 0; i < loadedCount && !m->jniCode; i++) {
            m->jniCode = a64_library_symbol(loaded[i], shortName);
            if (!m->jniCode) m->jniCode = a64_library_symbol(loaded[i], longName);
        }
    }
    if (!m->jniCode) {
        char msg[3200], cn[600];
        javaName(cls, cn, sizeof cn);
        snprintf(msg, sizeof msg, "No implementation found for %s.%s%s (tried %s and %s)", cn, m->name, m->sig, shortName, longName);
        throwNew("Ljava/lang/UnsatisfiedLinkError;", msg);
    }
    return m->jniCode;
}

// Runs a native method: (JNIEnv*, this or the class, the arguments) in the
// registers and on the stack as the ARM64 calling convention has them
uint64_t jniCall(Method* m, uint64_t* args)
{
    uint64_t code = bindMethod(m);
    if (!code) return 0;
    A64Args a;
    memset(&a, 0, sizeof a);
    uint64_t stack[260];
    int n = 0;
    a.x[a.nx++] = ENV;
    a.x[a.nx++] = m->isStatic ? REF(classMirror(m->cls)) : args[n++];
    for (const char* t = m->shorty + 1; *t; t++) {
        uint64_t v = args[n++];
        if (*t == 'F' || *t == 'D') {
            uint64_t bits = *t == 'F' ? (uint32_t)v : v;
            if (a.nv < 8) a.v[a.nv++] = bits; else stack[a.nstack++] = bits;
        } else {
            // a narrow value sign- or zero-extended to 64 bits (the callee may not rely on it, but it is tidy)
            if (*t == 'I' || *t == 'B' || *t == 'S') v = (uint64_t)(int64_t)(int32_t)v;
            if (a.nx < 8) a.x[a.nx++] = v; else stack[a.nstack++] = v;
        }
    }
    a.stack = stack;
    uint64_t fp = 0;
    uint64_t r = a64_call_args(mainCpu, code, &a, &fp);
    if (pendingException) return 0;
    char ret = m->shorty[0];
    if (ret == 'V') return 0;
    if (ret == 'F') return (uint32_t)fp;
    if (ret == 'D') return fp;
    return fromNative(ret, r);
}

#else   // built without arm64emu: no native libraries

void jniLoadLibrary(Object* nameObj, int isPath)
{
    (void)nameObj; (void)isPath;
    throwNew("Ljava/lang/UnsatisfiedLinkError;", "dexvm was built without arm64emu: it cannot load native libraries");
}

uint64_t jniCall(Method* m, uint64_t* args)
{
    (void)args;
    char msg[600];
    snprintf(msg, sizeof msg, "No implementation found for %s.%s%s (dexvm was built without arm64emu)", m->cls->name, m->name, m->sig);
    throwNew("Ljava/lang/UnsatisfiedLinkError;", msg);
    return 0;
}

#endif
