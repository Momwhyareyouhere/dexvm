// The interpreter: runs a method's Dalvik bytecode.
//
// Each method call gets its own registers (64 bits each; a long or double
// sits in the first register of its pair). Instructions are 16-bit code
// units; the low byte of the first unit is the opcode.
#include <math.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "vm.h"

static uint32_t rd32(const void* p) { uint32_t v; memcpy(&v, p, 4); return v; }
static uint16_t rd16(const void* p) { uint16_t v; memcpy(&v, p, 2); return v; }

// ------------------------------------------------------------ value helpers

static float asFloat(uint64_t v) { uint32_t b = (uint32_t)v; float f; memcpy(&f, &b, 4); return f; }
static double asDouble(uint64_t v) { double d; memcpy(&d, &v, 8); return d; }
static uint64_t fromFloat(float f) { uint32_t b; memcpy(&b, &f, 4); return b; }
static uint64_t fromDouble(double d) { uint64_t b; memcpy(&b, &d, 8); return b; }

// Java's conversions: NaN becomes 0, values out of range saturate
static int32_t toInt(double v)
{
    if (isnan(v)) return 0;
    if (v >= 2147483647.0) return INT32_MAX;
    if (v <= -2147483648.0) return INT32_MIN;
    return (int32_t)v;
}
static int64_t toLong(double v)
{
    if (isnan(v)) return 0;
    if (v >= 9223372036854775807.0) return INT64_MAX;
    if (v <= -9223372036854775808.0) return INT64_MIN;
    return (int64_t)v;
}

// cmpl: NaN gives -1, cmpg: NaN gives 1
static int32_t compare(double a, double b, int nanResult)
{
    if (a < b) return -1;
    if (a > b) return 1;
    if (a == b) return 0;
    return nanResult;
}

// ------------------------------------------------------------ resolving references

static Class* resolveType(DexFile* dex, uint32_t idx)
{
    if (!dex->resolvedTypes[idx]) dex->resolvedTypes[idx] = findClass(dexTypeName(dex, idx));
    return dex->resolvedTypes[idx];
}

// A method reference: the method found by class, name and signature. If the
// class does not have it (an interface method, or one the built-in framework
// lacks), a stand-in keeps the name and signature for virtual dispatch.
static Method* resolveMethod(DexFile* dex, uint32_t idx)
{
    if (dex->resolvedMethods[idx]) return dex->resolvedMethods[idx];
    const uint8_t* mid = dex->base + dex->methodOff + 8 * idx;
    const char* className = dexTypeName(dex, rd16(mid));
    const char* name = dexString(dex, rd32(mid + 4));
    // the signature, built the way the class loader does (via a throwaway lookup key)
    const uint8_t* proto = dex->base + dex->protoOff + 12 * rd16(mid + 2);
    char sig[512];
    size_t len = 0;
    sig[len++] = '(';
    uint32_t paramsOff = rd32(proto + 8);
    uint32_t count = paramsOff ? rd32(dex->base + paramsOff) : 0;
    for (uint32_t i = 0; i < count; i++) {
        const char* t = dexTypeName(dex, rd16(dex->base + paramsOff + 4 + 2 * i));
        size_t tl = strlen(t);
        if (len + tl + 2 >= sizeof sig) vmFail("signature too long");
        memcpy(sig + len, t, tl);
        len += tl;
    }
    sig[len++] = ')';
    snprintf(sig + len, sizeof sig - len, "%s", dexTypeName(dex, rd32(proto + 4)));

    Class* cls = findClass(className);
    Method* m = cls ? findVirtual(cls, name, sig) : NULL;
    if (!m) {
        m = calloc(1, sizeof *m);              // the stand-in
        m->cls = cls;
        m->name = name;
        m->sig = strdup(sig);
        m->access = 0x10000000;                // marks a stand-in (see callTarget)
        // a stand-in is never static: static methods must exist where they are named
        describeSignature(m->sig, 0, &m->shorty, &m->argWords);
    }
    dex->resolvedMethods[idx] = m;
    return m;
}

static Field* resolveField(DexFile* dex, uint32_t idx, int isStatic)
{
    if (dex->resolvedFields[idx]) return dex->resolvedFields[idx];
    const uint8_t* fid = dex->base + dex->fieldOff + 8 * idx;
    const char* className = dexTypeName(dex, rd16(fid));
    const char* name = dexString(dex, rd32(fid + 4));
    Class* cls = requireClass(className);
    Field* f = findField(cls, name, isStatic);
    if (!f) vmFail("not implemented: %s field %s.%s", isStatic ? "static" : "instance", className, name);
    dex->resolvedFields[idx] = f;
    return f;
}

// ------------------------------------------------------------ calls

static uint64_t runBytecode(Method* m, const uint64_t* words);

// The bytecode methods running now, innermost last (for DEXVM_TRACE)
static Method* callStack[1024];
static int callDepth;

void printJavaStack(void)
{
    for (int i = callDepth - 1; i >= 0 && i >= callDepth - 25; i--)
        fprintf(stderr, "    at %s.%s%s\n", callStack[i]->cls->name, callStack[i]->name, callStack[i]->sig);
}

// Register words (a long/double = 2 words, the value in the first) into
// per-parameter arguments for a native method, using the shorty
static int wordsToArgs(Method* m, const uint64_t* words, uint64_t* args)
{
    int w = 0, n = 0;
    if (!m->isStatic) args[n++] = words[w++];
    for (const char* t = m->shorty + 1; *t; t++) {
        args[n++] = words[w];
        w += (*t == 'J' || *t == 'D') ? 2 : 1;
    }
    return n;
}

// Registers holding an int (or float, boolean ...) keep the upper 32 bits 0, so
// that if-eq can compare whole registers (references are 64-bit pointers)
static uint64_t normalize(Method* m, uint64_t v)
{
    char t = m->shorty[0];
    return (t == 'J' || t == 'D' || t == 'L') ? v : (uint32_t)v;
}

static uint64_t callWithWords(Method* m, const uint64_t* words)
{
    if (m->native) {
        uint64_t args[260], ret = 0;
        wordsToArgs(m, words, args);
        m->native(args, &ret);
        return normalize(m, ret);
    }
    if (!m->insns && (m->access & 0x0100)) {   // ACC_NATIVE: code in a native library (JNI)
        uint64_t args[260];
        wordsToArgs(m, words, args);
        return normalize(m, jniCall(m, args));
    }
    if (!m->insns) {
        char msg[512];
        snprintf(msg, sizeof msg, "%s.%s%s", m->cls ? m->cls->name : "?", m->name, m->sig);
        throwNew("Ljava/lang/AbstractMethodError;", msg);
        return 0;
    }
    return runBytecode(m, words);
}

uint64_t invokeMethod(Method* m, uint64_t* args)
{
    if (m->native) {
        uint64_t ret = 0;
        m->native(args, &ret);
        return normalize(m, ret);
    }
    uint64_t words[260];
    int w = 0, n = 0;
    if (!m->isStatic) words[w++] = args[n++];
    for (const char* t = m->shorty + 1; *t; t++) {
        words[w++] = args[n++];
        if (*t == 'J' || *t == 'D') words[w++] = 0;
    }
    return callWithWords(m, words);
}

// The method a call instruction really runs (kind: 0 virtual, 1 super,
// 2 direct, 3 static, 4 interface); NULL with an exception pending if none.
static Method* callTarget(Method* caller, Method* ref, int kind, Object* receiver)
{
    if (kind != 3 && !receiver) {
        char msg[512];
        snprintf(msg, sizeof msg, "Attempt to invoke method '%s%s' on a null object reference", ref->name, ref->sig);
        throwNew("Ljava/lang/NullPointerException;", msg);
        return NULL;
    }
    Method* m = ref;
    if (kind == 0 || kind == 4) m = findVirtual(receiver->cls, ref->name, ref->sig);
    else if (kind == 1) m = findVirtual(caller->cls->super, ref->name, ref->sig);
    if (!m || (m->access & 0x10000000) || (!m->insns && !m->native && !m->cls->dex)) {
        // Nowhere, or a built-in class without it: "not written yet" in this VM
        Class* where = (kind == 0 || kind == 4) ? receiver->cls : ref->cls;
        vmFail("not implemented: %s%s (on %s, called from %s.%s)", ref->name, ref->sig,
               where ? where->name : "?", caller->cls->name, caller->name);
    }
    // an abstract method of the app's own code: callWithWords throws AbstractMethodError
    if (kind == 3 && !initClass(m->cls)) return NULL;
    return m;
}

// ------------------------------------------------------------ the interpreter

// Finds the catch handler for the instruction at pc; -1 if none
static int64_t findHandler(Method* m, uint32_t pc, Object* exc)
{
    if (!m->tries) return -1;
    uintptr_t after = (uintptr_t)(m->insns + m->insnsSize);
    const uint8_t* tries = (const uint8_t*)((after + 3) & ~(uintptr_t)3);
    const uint8_t* handlers = tries + 8 * m->tries;
    for (int i = 0; i < m->tries; i++) {
        const uint8_t* t = tries + 8 * i;
        uint32_t start = rd32(t), count = rd16(t + 4), off = rd16(t + 6);
        if (pc < start || pc >= start + count) continue;
        const uint8_t* p = handlers + off;
        int32_t size = dexSleb(&p);
        for (int32_t k = 0; k < (size < 0 ? -size : size); k++) {
            uint32_t typeIdx = dexUleb(&p), addr = dexUleb(&p);
            Class* c = resolveType(m->cls->dex, typeIdx);
            if (c && instanceOf(exc, c)) return addr;
        }
        if (size <= 0) return dexUleb(&p);   // catch-all (finally)
        return -1;                            // tries do not overlap: no other one applies
    }
    return -1;
}

static void throwArrayIndex(int32_t length, int32_t index)
{
    char msg[64];
    snprintf(msg, sizeof msg, "length=%d; index=%d", length, index);
    throwNew("Ljava/lang/ArrayIndexOutOfBoundsException;", msg);
}

static void throwNullArray(void)
{
    throwNew("Ljava/lang/NullPointerException;", "Attempt to read from or write to a null array");
}

static uint64_t runBytecodeIn(Method* m, const uint64_t* words);

static uint64_t runBytecode(Method* m, const uint64_t* words)
{
    if (callDepth < 1024) callStack[callDepth] = m;
    callDepth++;
    uint64_t r = runBytecodeIn(m, words);
    callDepth--;
    return r;
}

static uint64_t runBytecodeIn(Method* m, const uint64_t* words)
{
    uint64_t regsLocal[64];
    uint64_t* r = m->registers <= 64 ? regsLocal : calloc(m->registers, 8);
    if (r == regsLocal) memset(r, 0, 8 * (size_t)m->registers);
    memcpy(r + (m->registers - m->ins), words, 8 * (size_t)m->ins);

    DexFile* dex = m->cls->dex;
    const uint16_t* code = m->insns;
    uint32_t pc = 0, at = 0;          // pc: next instruction; at: the current one
    uint64_t result = 0;              // from the last call or filled-new-array
    Object* caught = NULL;
    uint64_t ret = 0;

#define INSN code[at]
#define OP (INSN & 0xff)
#define A4 ((INSN >> 8) & 0xf)
#define B4 (INSN >> 12)
#define AA (INSN >> 8)
#define U1 code[at + 1]
#define U2 code[at + 2]
#define S1 ((int16_t)code[at + 1])
#define I32(at_) ((int32_t)((uint32_t)code[(at_)] | ((uint32_t)code[(at_) + 1] << 16)))
#define RI(x) ((int32_t)r[(x)])
#define RJ(x) ((int64_t)r[(x)])
#define RF(x) asFloat(r[(x)])
#define RD(x) asDouble(r[(x)])
#define RO(x) ((Object*)(uintptr_t)r[(x)])
#define SETI(x, v) (r[(x)] = (uint32_t)(int32_t)(v))
#define SETJ(x, v) (r[(x)] = (uint64_t)(int64_t)(v))
#define SETF(x, v) (r[(x)] = fromFloat((float)(v)))
#define SETD(x, v) (r[(x)] = fromDouble((double)(v)))
#define SETO(x, v) (r[(x)] = (uint64_t)(uintptr_t)(v))
#define NEXT(n) do { pc = at + (n); goto next; } while (0)
#define BRANCH(off) do { pc = (uint32_t)((int64_t)at + (off)); goto next; } while (0)
#define CHECK do { if (pendingException) goto exception; } while (0)
#define THROW(cls, msg) do { throwNew(cls, msg); goto exception; } while (0)

next:
    for (;;) {
        at = pc;
        if (at >= m->insnsSize) vmFail("%s.%s ran past its end", m->cls->name, m->name);
        switch (OP) {
        case 0x00: NEXT(1);                                               // nop
        // ---- moves
        case 0x01: case 0x04: case 0x07: r[A4] = r[B4]; NEXT(1);          // move, move-wide, move-object
        case 0x02: case 0x05: case 0x08: r[AA] = r[U1]; NEXT(2);          // .../from16
        case 0x03: case 0x06: case 0x09: r[U1] = r[U2]; NEXT(3);          // .../16
        case 0x0a: case 0x0b: case 0x0c: r[AA] = result; NEXT(1);         // move-result(-wide/-object)
        case 0x0d: SETO(AA, caught); NEXT(1);                             // move-exception
        // ---- returns
        case 0x0e: ret = 0; goto done;                                    // return-void
        case 0x0f: ret = (uint32_t)r[AA]; goto done;                      // return
        case 0x10: case 0x11: ret = r[AA]; goto done;                     // return-wide, return-object
        // ---- constants
        case 0x12: SETI(A4, (int16_t)INSN >> 12); NEXT(1);                // const/4 (a signed nibble)
        case 0x13: SETI(AA, S1); NEXT(2);                                 // const/16
        case 0x14: SETI(AA, I32(at + 1)); NEXT(3);                        // const
        case 0x15: SETI(AA, (int32_t)((uint32_t)U1 << 16)); NEXT(2);      // const/high16
        case 0x16: SETJ(AA, S1); NEXT(2);                                 // const-wide/16
        case 0x17: SETJ(AA, I32(at + 1)); NEXT(3);                        // const-wide/32
        case 0x18: r[AA] = (uint64_t)code[at + 1] | ((uint64_t)code[at + 2] << 16) |
                          ((uint64_t)code[at + 3] << 32) | ((uint64_t)code[at + 4] << 48); NEXT(5);  // const-wide
        case 0x19: r[AA] = (uint64_t)U1 << 48; NEXT(2);                  // const-wide/high16
        case 0x1a: SETO(AA, internString(dex, U1)); NEXT(2);              // const-string
        case 0x1b: SETO(AA, internString(dex, (uint32_t)I32(at + 1))); NEXT(3);   // const-string/jumbo
        case 0x1c: {                                                       // const-class
            Class* c = resolveType(dex, U1);
            if (!c) vmFail("const-class: class %s is not available", dexTypeName(dex, U1));
            SETO(AA, classMirror(c));
            NEXT(2);
        }
        // ---- monitors (one thread: only the null check matters)
        case 0x1d: case 0x1e:
            if (!RO(AA)) THROW("Ljava/lang/NullPointerException;", "monitor on a null object");
            NEXT(1);
        // ---- types
        case 0x1f: {                                                       // check-cast
            Object* o = RO(AA);
            Class* c = resolveType(dex, U1);
            if (o && c && !instanceOf(o, c)) {
                char msg[512];
                snprintf(msg, sizeof msg, "%s cannot be cast to %s", o->cls->name, c->name);
                THROW("Ljava/lang/ClassCastException;", msg);
            }
            NEXT(2);
        }
        case 0x20: {                                                       // instance-of
            Class* c = resolveType(dex, U1);
            SETI(A4, c ? instanceOf(RO(B4), c) : 0);
            NEXT(2);
        }
        case 0x21: {                                                       // array-length
            ArrayObject* a = (ArrayObject*)RO(B4);
            if (!a) THROW("Ljava/lang/NullPointerException;", "Attempt to get length of null array");
            SETI(A4, a->length);
            NEXT(1);
        }
        case 0x22: {                                                       // new-instance
            Class* c = resolveType(dex, U1);
            if (!c) vmFail("new-instance: class %s is not available", dexTypeName(dex, U1));
            if (!initClass(c)) goto exception;
            SETO(AA, newObject(c));
            NEXT(2);
        }
        case 0x23: {                                                       // new-array
            Class* c = resolveType(dex, U1);
            ArrayObject* a = newArray(c, RI(B4));
            CHECK;
            SETO(A4, a);
            NEXT(2);
        }
        case 0x24: case 0x25: {                                            // filled-new-array(/range)
            Class* c = resolveType(dex, U1);
            int count = OP == 0x24 ? B4 : AA;
            ArrayObject* a = newArray(c, count);
            CHECK;
            for (int i = 0; i < count; i++) {
                int reg = OP == 0x24 ? (int)((code[at + 2] >> (4 * i)) & 0xf) : (int)code[at + 2] + i;
                if (i == 4 && OP == 0x24) reg = A4;
                if (c->elemSize == 4) { uint32_t v = (uint32_t)r[reg]; memcpy(a->data + 4 * i, &v, 4); }
                else memcpy(a->data + 8 * i, &r[reg], 8);
            }
            result = (uint64_t)(uintptr_t)a;
            NEXT(3);
        }
        case 0x26: {                                                       // fill-array-data
            ArrayObject* a = (ArrayObject*)RO(AA);
            if (!a) THROW("Ljava/lang/NullPointerException;", "fill-array-data on a null array");
            const uint16_t* payload = code + at + I32(at + 1);
            uint32_t width = payload[1], size = (uint32_t)payload[2] | ((uint32_t)payload[3] << 16);
            if ((int32_t)size > a->length) throwArrayIndex(a->length, (int32_t)size - 1);
            CHECK;
            memcpy(a->data, payload + 4, (size_t)width * size);
            NEXT(3);
        }
        case 0x27: {                                                       // throw
            Object* e = RO(AA);
            if (!e) THROW("Ljava/lang/NullPointerException;", "throw with a null exception");
            pendingException = e;
            goto exception;
        }
        // ---- jumps
        case 0x28: BRANCH((int8_t)AA);                                    // goto
        case 0x29: BRANCH(S1);                                            // goto/16
        case 0x2a: BRANCH(I32(at + 1));                                   // goto/32
        case 0x2b: {                                                       // packed-switch
            const uint16_t* p = code + at + I32(at + 1);
            int32_t key = RI(AA), first = (int32_t)((uint32_t)p[2] | ((uint32_t)p[3] << 16));
            uint32_t size = p[1];
            int64_t index = (int64_t)key - first;
            if (index >= 0 && index < size) BRANCH((int32_t)((uint32_t)p[4 + 2 * index] | ((uint32_t)p[5 + 2 * index] << 16)));
            NEXT(3);
        }
        case 0x2c: {                                                       // sparse-switch
            const uint16_t* p = code + at + I32(at + 1);
            uint32_t size = p[1];
            int32_t key = RI(AA);
            for (uint32_t i = 0; i < size; i++) {
                int32_t k = (int32_t)((uint32_t)p[2 + 2 * i] | ((uint32_t)p[3 + 2 * i] << 16));
                if (k == key) {
                    const uint16_t* t = p + 2 + 2 * size + 2 * i;
                    BRANCH((int32_t)((uint32_t)t[0] | ((uint32_t)t[1] << 16)));
                }
            }
            NEXT(3);
        }
        // ---- compares
        case 0x2d: SETI(AA, compare(RF(U1 & 0xff), RF(U1 >> 8), -1)); NEXT(2);   // cmpl-float
        case 0x2e: SETI(AA, compare(RF(U1 & 0xff), RF(U1 >> 8), 1)); NEXT(2);    // cmpg-float
        case 0x2f: SETI(AA, compare(RD(U1 & 0xff), RD(U1 >> 8), -1)); NEXT(2);   // cmpl-double
        case 0x30: SETI(AA, compare(RD(U1 & 0xff), RD(U1 >> 8), 1)); NEXT(2);    // cmpg-double
        case 0x31: {                                                       // cmp-long
            int64_t a = RJ(U1 & 0xff), b = RJ(U1 >> 8);
            SETI(AA, a < b ? -1 : a > b ? 1 : 0);
            NEXT(2);
        }
        case 0x32: if (r[A4] == r[B4]) BRANCH(S1); NEXT(2);             // if-eq, if-ne: ints or references,
        case 0x33: if (r[A4] != r[B4]) BRANCH(S1); NEXT(2);             //  so whole registers (see normalize)
        case 0x34: if (RI(A4) < RI(B4)) BRANCH(S1); NEXT(2);
        case 0x35: if (RI(A4) >= RI(B4)) BRANCH(S1); NEXT(2);
        case 0x36: if (RI(A4) > RI(B4)) BRANCH(S1); NEXT(2);
        case 0x37: if (RI(A4) <= RI(B4)) BRANCH(S1); NEXT(2);
        case 0x38: if (r[AA] == 0) BRANCH(S1); NEXT(2);                 // if-eqz (int or reference)
        case 0x39: if (r[AA] != 0) BRANCH(S1); NEXT(2);
        case 0x3a: if (RI(AA) < 0) BRANCH(S1); NEXT(2);
        case 0x3b: if (RI(AA) >= 0) BRANCH(S1); NEXT(2);
        case 0x3c: if (RI(AA) > 0) BRANCH(S1); NEXT(2);
        case 0x3d: if (RI(AA) <= 0) BRANCH(S1); NEXT(2);
        // ---- arrays: aget/aput, then -wide, -object, -boolean, -byte, -char, -short
        case 0x44: case 0x45: case 0x46: case 0x47: case 0x48: case 0x49: case 0x4a:
        case 0x4b: case 0x4c: case 0x4d: case 0x4e: case 0x4f: case 0x50: case 0x51: {
            ArrayObject* a = (ArrayObject*)RO(U1 & 0xff);
            int32_t i = RI(U1 >> 8);
            int kind = (OP - 0x44) % 7, put = OP >= 0x4b;
            if (!a) { throwNullArray(); goto exception; }
            if (i < 0 || i >= a->length) { throwArrayIndex(a->length, i); goto exception; }
            uint8_t* e = a->data + (size_t)i * (size_t)a->cls->elemSize;
            if (put) {
                uint64_t v = r[AA];
                switch (kind) {
                case 0: { uint32_t x = (uint32_t)v; memcpy(e, &x, 4); break; }
                case 1: memcpy(e, &v, 8); break;
                case 2: {
                    Object* o = (Object*)(uintptr_t)v;
                    if (o && !isSubclass(o->cls, a->cls->component)) {
                        char msg[512];
                        snprintf(msg, sizeof msg, "%s cannot be stored in an array of type %s", o->cls->name, a->cls->name);
                        THROW("Ljava/lang/ArrayStoreException;", msg);
                    }
                    memcpy(e, &v, 8);
                    break;
                }
                case 3: case 4: *e = (uint8_t)v; break;
                case 5: case 6: { uint16_t x = (uint16_t)v; memcpy(e, &x, 2); break; }
                }
            } else {
                switch (kind) {
                case 0: { uint32_t x; memcpy(&x, e, 4); r[AA] = x; break; }
                case 1: case 2: memcpy(&r[AA], e, 8); break;
                case 3: SETI(AA, *e); break;
                case 4: SETI(AA, (int8_t)*e); break;
                case 5: { uint16_t x; memcpy(&x, e, 2); SETI(AA, x); break; }
                case 6: { int16_t x; memcpy(&x, e, 2); SETI(AA, x); break; }
                }
            }
            NEXT(2);
        }
        // ---- instance fields: iget/iput, -wide, -object, -boolean, -byte, -char, -short
        case 0x52: case 0x53: case 0x54: case 0x55: case 0x56: case 0x57: case 0x58:
        case 0x59: case 0x5a: case 0x5b: case 0x5c: case 0x5d: case 0x5e: case 0x5f: {
            Field* f = resolveField(dex, U1, 0);
            Object* o = RO(B4);
            int kind = (OP - 0x52) % 7;
            if (!o) {
                char msg[256];
                snprintf(msg, sizeof msg, "Attempt to %s field '%s' on a null object reference",
                         OP >= 0x59 ? "write to" : "read from", f->name);
                THROW("Ljava/lang/NullPointerException;", msg);
            }
            if (OP >= 0x59) {
                uint64_t v = r[A4];
                if (kind == 0 || kind >= 3) v = (uint32_t)v;
                o->slots[f->slot] = v;
            } else {
                uint64_t v = o->slots[f->slot];
                r[A4] = (kind == 0 || kind >= 3) ? (uint32_t)v : v;
            }
            NEXT(2);
        }
        // ---- static fields
        case 0x60: case 0x61: case 0x62: case 0x63: case 0x64: case 0x65: case 0x66:
        case 0x67: case 0x68: case 0x69: case 0x6a: case 0x6b: case 0x6c: case 0x6d: {
            Field* f = resolveField(dex, U1, 1);
            int kind = (OP - 0x60) % 7;
            if (!initClass(f->cls)) goto exception;
            if (OP >= 0x67) {
                uint64_t v = r[AA];
                f->staticValue = (kind == 0 || kind >= 3) ? (uint32_t)v : v;
            } else {
                r[AA] = f->staticValue;
            }
            NEXT(2);
        }
        // ---- calls: invoke-virtual/super/direct/static/interface, then the /range forms
        case 0x6e: case 0x6f: case 0x70: case 0x71: case 0x72:
        case 0x74: case 0x75: case 0x76: case 0x77: case 0x78: {
            int range = OP >= 0x74, kind = OP - (range ? 0x74 : 0x6e);
            Method* ref = resolveMethod(dex, U1);
            uint64_t argv[256];
            int count = range ? AA : B4;
            for (int i = 0; i < count; i++) {
                int reg = range ? (int)U2 + i : (i == 4 ? A4 : (int)((U2 >> (4 * i)) & 0xf));
                argv[i] = r[reg];
            }
            Method* target = callTarget(m, ref, kind, kind == 3 ? NULL : (Object*)(uintptr_t)argv[0]);
            if (!target) goto exception;
            result = callWithWords(target, argv);
            CHECK;
            NEXT(3);
        }
        // ---- unary operations and conversions
        case 0x7b: SETI(A4, -(uint32_t)RI(B4)); NEXT(1);                 // neg-int
        case 0x7c: SETI(A4, ~RI(B4)); NEXT(1);                           // not-int
        case 0x7d: SETJ(A4, -(uint64_t)RJ(B4)); NEXT(1);                 // neg-long
        case 0x7e: SETJ(A4, ~RJ(B4)); NEXT(1);                           // not-long
        case 0x7f: SETF(A4, -RF(B4)); NEXT(1);                           // neg-float
        case 0x80: SETD(A4, -RD(B4)); NEXT(1);                           // neg-double
        case 0x81: SETJ(A4, (int64_t)RI(B4)); NEXT(1);                   // int-to-long
        case 0x82: SETF(A4, (float)RI(B4)); NEXT(1);                     // int-to-float
        case 0x83: SETD(A4, (double)RI(B4)); NEXT(1);                    // int-to-double
        case 0x84: SETI(A4, (int32_t)RJ(B4)); NEXT(1);                   // long-to-int
        case 0x85: SETF(A4, (float)RJ(B4)); NEXT(1);                     // long-to-float
        case 0x86: SETD(A4, (double)RJ(B4)); NEXT(1);                    // long-to-double
        case 0x87: SETI(A4, toInt(RF(B4))); NEXT(1);                     // float-to-int
        case 0x88: SETJ(A4, toLong(RF(B4))); NEXT(1);                    // float-to-long
        case 0x89: SETD(A4, (double)RF(B4)); NEXT(1);                    // float-to-double
        case 0x8a: SETI(A4, toInt(RD(B4))); NEXT(1);                     // double-to-int
        case 0x8b: SETJ(A4, toLong(RD(B4))); NEXT(1);                    // double-to-long
        case 0x8c: SETF(A4, (float)RD(B4)); NEXT(1);                     // double-to-float
        case 0x8d: SETI(A4, (int8_t)RI(B4)); NEXT(1);                    // int-to-byte
        case 0x8e: SETI(A4, (uint16_t)RI(B4)); NEXT(1);                  // int-to-char
        case 0x8f: SETI(A4, (int16_t)RI(B4)); NEXT(1);                   // int-to-short
        default: break;
        }

        // ---- binary operations: vAA = vBB op vCC (0x90-0xaf), vA = vA op vB (0xb0-0xcf)
        int op = OP;
        if (op >= 0x90 && op <= 0xcf) {
            int twoAddr = op >= 0xb0;
            int k = (op - (twoAddr ? 0xb0 : 0x90));
            int dst = twoAddr ? A4 : AA, x = twoAddr ? A4 : (U1 & 0xff), y = twoAddr ? B4 : (U1 >> 8);
            int len = twoAddr ? 1 : 2;
            if (k < 11) {                                         // int
                int32_t a = RI(x), b = RI(y);
                uint32_t ua = (uint32_t)a, ub = (uint32_t)b;
                switch (k) {
                case 0: SETI(dst, ua + ub); break;
                case 1: SETI(dst, ua - ub); break;
                case 2: SETI(dst, ua * ub); break;
                case 3: case 4:
                    if (b == 0) THROW("Ljava/lang/ArithmeticException;", "divide by zero");
                    if (a == INT32_MIN && b == -1) SETI(dst, k == 3 ? INT32_MIN : 0);
                    else SETI(dst, k == 3 ? a / b : a % b);
                    break;
                case 5: SETI(dst, a & b); break;
                case 6: SETI(dst, a | b); break;
                case 7: SETI(dst, a ^ b); break;
                case 8: SETI(dst, ua << (b & 31)); break;
                case 9: SETI(dst, a >> (b & 31)); break;
                case 10: SETI(dst, ua >> (b & 31)); break;
                }
            } else if (k < 22) {                                  // long (shift amounts are ints)
                int64_t a = RJ(x), b = RJ(y);
                uint64_t ua = (uint64_t)a, ub = (uint64_t)b;
                int sh = RI(y) & 63;
                switch (k - 11) {
                case 0: SETJ(dst, ua + ub); break;
                case 1: SETJ(dst, ua - ub); break;
                case 2: SETJ(dst, ua * ub); break;
                case 3: case 4:
                    if (b == 0) THROW("Ljava/lang/ArithmeticException;", "divide by zero");
                    if (a == INT64_MIN && b == -1) SETJ(dst, k - 11 == 3 ? INT64_MIN : 0);
                    else SETJ(dst, k - 11 == 3 ? a / b : a % b);
                    break;
                case 5: SETJ(dst, a & b); break;
                case 6: SETJ(dst, a | b); break;
                case 7: SETJ(dst, a ^ b); break;
                case 8: SETJ(dst, ua << sh); break;
                case 9: SETJ(dst, a >> sh); break;
                case 10: SETJ(dst, ua >> sh); break;
                }
            } else if (k < 27) {                                  // float
                float a = RF(x), b = RF(y);
                switch (k - 22) {
                case 0: SETF(dst, a + b); break;
                case 1: SETF(dst, a - b); break;
                case 2: SETF(dst, a * b); break;
                case 3: SETF(dst, a / b); break;
                case 4: SETF(dst, fmodf(a, b)); break;
                }
            } else {                                              // double
                double a = RD(x), b = RD(y);
                switch (k - 27) {
                case 0: SETD(dst, a + b); break;
                case 1: SETD(dst, a - b); break;
                case 2: SETD(dst, a * b); break;
                case 3: SETD(dst, a / b); break;
                case 4: SETD(dst, fmod(a, b)); break;
                }
            }
            NEXT(len);
        }
        // ---- with a constant: /lit16 (0xd0-0xd7: vA = vB op #CCCC), /lit8 (0xd8-0xe2: vAA = vBB op #CC)
        if (op >= 0xd0 && op <= 0xe2) {
            int lit8 = op >= 0xd8;
            int k = op - (lit8 ? 0xd8 : 0xd0);
            int dst = lit8 ? AA : A4;
            int32_t a = lit8 ? RI(U1 & 0xff) : RI(B4);
            int32_t b = lit8 ? (int8_t)(U1 >> 8) : S1;
            uint32_t ua = (uint32_t)a, ub = (uint32_t)b;
            switch (k) {
            case 0: SETI(dst, ua + ub); break;
            case 1: SETI(dst, ub - ua); break;                // rsub
            case 2: SETI(dst, ua * ub); break;
            case 3: case 4:
                if (b == 0) THROW("Ljava/lang/ArithmeticException;", "divide by zero");
                if (a == INT32_MIN && b == -1) SETI(dst, k == 3 ? INT32_MIN : 0);
                else SETI(dst, k == 3 ? a / b : a % b);
                break;
            case 5: SETI(dst, a & b); break;
            case 6: SETI(dst, a | b); break;
            case 7: SETI(dst, a ^ b); break;
            case 8: SETI(dst, ua << (b & 31)); break;
            case 9: SETI(dst, a >> (b & 31)); break;
            case 10: SETI(dst, ua >> (b & 31)); break;
            }
            NEXT(2);
        }
        vmFail("unknown or unsupported opcode %#04x in %s.%s at %#x", op, m->cls->name, m->name, at);

    exception: {
            Object* e = pendingException;
            int64_t handler = findHandler(m, at, e);
            if (handler < 0) { ret = 0; goto done; }       // not caught here: the caller gets it
            pendingException = NULL;
            caught = e;
            pc = (uint32_t)handler;
        }
    }

done:
    if (r != regsLocal) free(r);
    return ret;
}
