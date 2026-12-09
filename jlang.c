// The Java standard classes the VM provides itself, written in C:
// java.lang (Object, Class, String, StringBuilder, System, Math, the boxes,
// the exceptions), java.io.PrintStream and java.util (ArrayList, Iterator).
// Only what programs have needed so far; "not implemented: ..." from the VM
// names what to add next.
#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#include "vm.h"

#define ARG_I(n) ((int32_t)args[(n)])
#define ARG_J(n) ((int64_t)args[(n)])
#define ARG_F(n) bitsToFloat((uint32_t)args[(n)])
#define ARG_D(n) bitsToDouble(args[(n)])
#define ARG_O(n) ((Object*)(uintptr_t)args[(n)])
#define RET_I(v) (*ret = (uint32_t)(int32_t)(v))
#define RET_J(v) (*ret = (uint64_t)(int64_t)(v))
#define RET_F(v) (*ret = floatToBits((float)(v)))
#define RET_D(v) (*ret = doubleToBits((double)(v)))
#define RET_O(v) (*ret = (uint64_t)(uintptr_t)(v))
#define STR(o) ((StringObject*)(o))

static float bitsToFloat(uint32_t b) { float f; memcpy(&f, &b, 4); return f; }
static double bitsToDouble(uint64_t b) { double d; memcpy(&d, &b, 8); return d; }
static uint64_t floatToBits(float f) { uint32_t b; memcpy(&b, &f, 4); return b; }
static uint64_t doubleToBits(double d) { uint64_t b; memcpy(&b, &d, 8); return b; }

static int nullCheck(Object* o, const char* what)
{
    if (o) return 1;
    char msg[256];
    snprintf(msg, sizeof msg, "Attempt to invoke '%s' on a null object reference", what);
    throwNew("Ljava/lang/NullPointerException;", msg);
    return 0;
}

// Calls obj.toString() (virtual: the object's own version)
static Object* toStringOf(Object* obj)
{
    if (!obj) return newString("null");
    Method* m = findVirtual(obj->cls, "toString", "()Ljava/lang/String;");
    uint64_t a[1] = {(uint64_t)(uintptr_t)obj};
    return (Object*)(uintptr_t)invokeMethod(m, a);
}

static int javaEquals(Object* a, Object* b)
{
    if (a == b) return 1;
    if (!a || !b) return 0;
    Method* m = findVirtual(a->cls, "equals", "(Ljava/lang/Object;)Z");
    uint64_t x[2] = {(uint64_t)(uintptr_t)a, (uint64_t)(uintptr_t)b};
    return (int)invokeMethod(m, x);
}

// "pkg.Name" from "Lpkg/Name;"
static char* javaName(const char* descriptor)
{
    char* s = strdup(descriptor[0] == 'L' ? descriptor + 1 : descriptor);
    size_t n = strlen(s);
    if (descriptor[0] == 'L' && n && s[n - 1] == ';') s[n - 1] = 0;
    for (char* p = s; *p; p++) if (*p == '/') *p = '.';
    return s;
}

// ------------------------------------------------------------ number formatting
//
// Java's Float.toString / Double.toString: the shortest decimal that reads
// back as the same value; plain notation for 10^-3 <= |v| < 10^7 ("0.001",
// "1234.5", always a digit after the point), else "1.0E7", "1.234E-5".
static void formatJava(double v, int isFloat, char* out, size_t size)
{
    if (isnan(v)) { snprintf(out, size, "NaN"); return; }
    if (isinf(v)) { snprintf(out, size, v > 0 ? "Infinity" : "-Infinity"); return; }
    if (v == 0) { snprintf(out, size, signbit(v) ? "-0.0" : "0.0"); return; }
    char buf[64];
    int maxDigits = isFloat ? 9 : 17;
    for (int p = 1; p <= maxDigits; p++) {
        snprintf(buf, sizeof buf, "%.*e", p - 1, v);
        if (isFloat ? strtof(buf, NULL) == (float)v : strtod(buf, NULL) == v) break;
    }
    // buf: [-]d.ddde[+-]XX
    char digits[32];
    int nd = 0, neg = buf[0] == '-';
    const char* p = buf + neg;
    for (; *p && *p != 'e'; p++) if (*p >= '0' && *p <= '9') digits[nd++] = *p;
    int exp = atoi(p + 1);
    while (nd > 1 && digits[nd - 1] == '0') nd--;
    digits[nd] = 0;
    char* o = out;
    size_t left = size;
#define PUT(...) do { int w = snprintf(o, left, __VA_ARGS__); if (w > 0 && (size_t)w < left) { o += w; left -= (size_t)w; } } while (0)
    if (neg) PUT("-");
    double a = fabs(v);
    if (a >= 1e-3 && a < 1e7) {
        if (exp >= 0) {
            for (int i = 0; i <= exp; i++) PUT("%c", i < nd ? digits[i] : '0');
            PUT(".");
            if (nd > exp + 1) PUT("%s", digits + exp + 1);
            else PUT("0");
        } else {
            PUT("0.");
            for (int i = 0; i < -exp - 1; i++) PUT("0");
            PUT("%s", digits);
        }
    } else {
        PUT("%c.", digits[0]);
        PUT("%s", nd > 1 ? digits + 1 : "0");
        PUT("E%d", exp);
    }
#undef PUT
}

static Object* stringOfFloat(float f) { char b[64]; formatJava(f, 1, b, sizeof b); return newString(b); }
static Object* stringOfDouble(double d) { char b[64]; formatJava(d, 0, b, sizeof b); return newString(b); }
static Object* stringOfInt(int32_t v) { char b[16]; snprintf(b, sizeof b, "%d", v); return newString(b); }
static Object* stringOfLong(int64_t v) { char b[24]; snprintf(b, sizeof b, "%lld", (long long)v); return newString(b); }
static Object* stringOfChar(uint16_t c) { return newStringUtf16(&c, 1); }
static Object* stringOfBool(int z) { return newString(z ? "true" : "false"); }

// ------------------------------------------------------------ java.lang.Object

static void obj_init(uint64_t* args, uint64_t* ret) { (void)args; (void)ret; }
static void obj_getClass(uint64_t* args, uint64_t* ret) { RET_O(classMirror(ARG_O(0)->cls)); }

// Class.getDeclaredField / getDeclaredMethod / getMethod: reflection on fields and
// methods is not there yet, so they are reported missing (apps that probe
// private framework fields catch this and carry on)
static void cls_noSuchField(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    char* name = ARG_O(1) ? stringToUtf8(ARG_O(1)) : NULL;
    throwNew("Ljava/lang/NoSuchFieldException;", name);
    free(name);
}
static void cls_noSuchMethod(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    char* name = ARG_O(1) ? stringToUtf8(ARG_O(1)) : NULL;
    throwNew("Ljava/lang/NoSuchMethodException;", name);
    free(name);
}

// Class.forName("a.b.C"): the class, or ClassNotFoundException if no dex file has it
static void cls_forName(uint64_t* args, uint64_t* ret)
{
    Object* nameObj = ARG_O(0);
    if (!nullCheck(nameObj, "Class.forName")) return;
    char* name = stringToUtf8(nameObj);
    size_t n = strlen(name);
    char* desc = malloc(n + 3);
    if (name[0] == '[') strcpy(desc, name);
    else snprintf(desc, n + 3, "L%s;", name);
    for (char* p = desc; *p; p++) if (*p == '.') *p = '/';
    Class* c = findClass(desc);
    if (c) RET_O(classMirror(c));
    else throwNew("Ljava/lang/ClassNotFoundException;", name);
    free(desc);
    free(name);
}
static void obj_hashCode(uint64_t* args, uint64_t* ret) { RET_I((int32_t)((uintptr_t)ARG_O(0) >> 4)); }
static void obj_equals(uint64_t* args, uint64_t* ret) { RET_I(ARG_O(0) == ARG_O(1)); }
static void obj_toString(uint64_t* args, uint64_t* ret)
{
    Object* o = ARG_O(0);
    char* n = javaName(o->cls->name);
    Method* hm = findVirtual(o->cls, "hashCode", "()I");
    uint64_t a[1] = {args[0]};
    int32_t h = (int32_t)invokeMethod(hm, a);
    char buf[512];
    snprintf(buf, sizeof buf, "%s@%x", n, (unsigned)h);
    free(n);
    RET_O(newString(buf));
}

// Object.clone(): arrays, and objects whose class implements Cloneable
static void obj_clone(uint64_t* args, uint64_t* ret)
{
    Object* o = ARG_O(0);
    if (o->cls->component) {
        ArrayObject* a = (ArrayObject*)o;
        ArrayObject* c = newArray(a->cls, a->length);
        memcpy(c->data, a->data, (size_t)a->length * (size_t)a->cls->elemSize);
        RET_O(c);
        return;
    }
    if (!isSubclass(o->cls, requireClass("Ljava/lang/Cloneable;")) || o->cls == classString) {
        char* n = javaName(o->cls->name);
        char msg[512];
        snprintf(msg, sizeof msg, "Class %s doesn't implement Cloneable", n);
        free(n);
        throwNew("Ljava/lang/CloneNotSupportedException;", msg);
        return;
    }
    size_t size = sizeof(Object) + 8 * (size_t)o->cls->instanceSlots;
    Object* c = newObject(o->cls);
    memcpy(c, o, size);
    RET_O(c);
}

// ------------------------------------------------------------ java.lang.Enum

static Field* enumField(Object* e, const char* name) { return findField(requireClass("Ljava/lang/Enum;"), name, 0); }
static void enum_init(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    Object* e = ARG_O(0);
    e->slots[enumField(e, "name")->slot] = args[1];
    e->slots[enumField(e, "ordinal")->slot] = (uint32_t)args[2];
}
static void enum_name(uint64_t* args, uint64_t* ret) { *ret = ARG_O(0)->slots[enumField(ARG_O(0), "name")->slot]; }
static void enum_ordinal(uint64_t* args, uint64_t* ret) { *ret = (uint32_t)ARG_O(0)->slots[enumField(ARG_O(0), "ordinal")->slot]; }
static void enum_compareTo(uint64_t* args, uint64_t* ret)
{
    if (!nullCheck(ARG_O(1), "Enum.compareTo")) return;
    RET_I((int32_t)ARG_O(0)->slots[enumField(ARG_O(0), "ordinal")->slot] - (int32_t)ARG_O(1)->slots[enumField(ARG_O(1), "ordinal")->slot]);
}
// Enum.valueOf(SomeEnum.class, "NAME"): the static field of that name
static void enum_valueOf(uint64_t* args, uint64_t* ret)
{
    if (!nullCheck(ARG_O(0), "Enum.valueOf") || !nullCheck(ARG_O(1), "Enum.valueOf")) return;
    Class* c = *(Class**)NATIVE_DATA(ARG_O(0), ARG_O(0)->cls);
    char* want = stringToUtf8(ARG_O(1));
    if (!initClass(c)) { free(want); return; }
    for (int i = 0; i < c->fieldCount; i++)
        if (c->fields[i].isStatic && strcmp(c->fields[i].name, want) == 0 && strcmp(c->fields[i].type, c->name) == 0) {
            RET_O(c->fields[i].staticValue);
            free(want);
            return;
        }
    char msg[512];
    char* n = javaName(c->name);
    snprintf(msg, sizeof msg, "No enum constant %s.%s", n, want);
    free(n); free(want);
    throwNew("Ljava/lang/IllegalArgumentException;", msg);
}

// ------------------------------------------------------------ java.lang.Class

Object* classMirror(Class* cls)
{
    if (!cls->mirror) {
        Class* cc = requireClass("Ljava/lang/Class;");
        Object* m = newObject(cc);
        *(Class**)NATIVE_DATA(m, cc) = cls;
        cls->mirror = m;
    }
    return cls->mirror;
}
Class* mirrorClass(Object* mirror) { return *(Class**)NATIVE_DATA(mirror, mirror->cls); }
static void cls_getName(uint64_t* args, uint64_t* ret)
{
    char* n = javaName(mirrorClass(ARG_O(0))->name);
    RET_O(newString(n));
    free(n);
}
static void cls_desiredAssertionStatus(uint64_t* args, uint64_t* ret) { (void)args; RET_I(0); }

static void cls_getComponentType(uint64_t* args, uint64_t* ret)
{
    Class* c = mirrorClass(ARG_O(0));
    RET_O(c->component ? classMirror(c->component) : NULL);
}

static void cls_isArray(uint64_t* args, uint64_t* ret) { RET_I(mirrorClass(ARG_O(0))->component != NULL); }
static void cls_isInterface(uint64_t* args, uint64_t* ret) { RET_I(mirrorClass(ARG_O(0))->isInterface != 0); }

static void cls_getSuperclass(uint64_t* args, uint64_t* ret)
{
    Class* c = mirrorClass(ARG_O(0));
    RET_O(c->super && !c->isInterface ? classMirror(c->super) : NULL);
}

static void cls_isAssignableFrom(uint64_t* args, uint64_t* ret)
{
    Object* other = ARG_O(1);
    if (!other) { throwNew("Ljava/lang/NullPointerException;", "isAssignableFrom(null)"); return; }
    RET_I(isSubclass(mirrorClass(other), mirrorClass(ARG_O(0))));
}

static void cls_isInstance(uint64_t* args, uint64_t* ret)
{
    Object* o = ARG_O(1);
    RET_I(o != NULL && instanceOf(o, mirrorClass(ARG_O(0))));
}

static void cls_getSimpleName(uint64_t* args, uint64_t* ret)
{
    char* n = javaName(mirrorClass(ARG_O(0))->name);
    char* s = strrchr(n, '.');
    s = s ? s + 1 : n;
    char* d = strrchr(s, '$');                   // inner classes: the part after the last $
    RET_O(newString(d ? d + 1 : s));
    free(n);
}
static void cls_getClassLoader(uint64_t* args, uint64_t* ret) { (void)args; RET_O(NULL); }
static void cls_toString(uint64_t* args, uint64_t* ret)
{
    Class* c = mirrorClass(ARG_O(0));
    char* n = javaName(c->name);
    char buf[512];
    snprintf(buf, sizeof buf, "%s %s", c->isInterface ? "interface" : "class", n);
    free(n);
    RET_O(newString(buf));
}

// ------------------------------------------------------------ java.lang.String

static int32_t stringHash(StringObject* s)
{
    if (s->hash == 0) {
        uint32_t h = 0;
        for (int32_t i = 0; i < s->length; i++) h = 31 * h + s->chars[i];
        s->hash = (int32_t)h;
    }
    return s->hash;
}
static int stringEquals(Object* a, Object* b)
{
    if (a == b) return 1;
    if (!a || !b || b->cls != classString) return 0;
    StringObject *x = STR(a), *y = STR(b);
    return x->length == y->length && memcmp(x->chars, y->chars, 2 * (size_t)x->length) == 0;
}

static void str_init(uint64_t* args, uint64_t* ret) { (void)ret; STR(ARG_O(0))->chars = malloc(2); }
static void str_initString(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    StringObject *s = STR(ARG_O(0)), *from = STR(ARG_O(1));
    s->length = from->length;
    s->chars = malloc(2 * (size_t)(from->length + 1));
    memcpy(s->chars, from->chars, 2 * (size_t)from->length);
}
static void str_initChars(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    StringObject* s = STR(ARG_O(0));
    ArrayObject* a = (ArrayObject*)ARG_O(1);
    if (!nullCheck((Object*)a, "String(char[])")) return;
    s->length = a->length;
    s->chars = malloc(2 * (size_t)(a->length + 1));
    memcpy(s->chars, a->data, 2 * (size_t)a->length);
}
static void str_initCharsRange(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    StringObject* s = STR(ARG_O(0));
    ArrayObject* a = (ArrayObject*)ARG_O(1);
    int32_t off = ARG_I(2), n = ARG_I(3);
    if (!nullCheck((Object*)a, "String(char[], int, int)")) return;
    if (off < 0 || n < 0 || off > a->length - n) {
        char msg[96];
        snprintf(msg, sizeof msg, "offset %d, count %d, length %d", off, n, a->length);
        throwNew("Ljava/lang/StringIndexOutOfBoundsException;", msg);
        return;
    }
    s->length = n;
    s->chars = malloc(2 * (size_t)(n + 1));
    memcpy(s->chars, (uint16_t*)a->data + off, 2 * (size_t)n);
}
static void str_length(uint64_t* args, uint64_t* ret) { RET_I(STR(ARG_O(0))->length); }
static void str_isEmpty(uint64_t* args, uint64_t* ret) { RET_I(STR(ARG_O(0))->length == 0); }
static void str_charAt(uint64_t* args, uint64_t* ret)
{
    StringObject* s = STR(ARG_O(0));
    int32_t i = ARG_I(1);
    if (i < 0 || i >= s->length) {
        char msg[64];
        snprintf(msg, sizeof msg, "index=%d length=%d", i, s->length);
        throwNew("Ljava/lang/StringIndexOutOfBoundsException;", msg);
        return;
    }
    RET_I(s->chars[i]);
}
static void str_equals(uint64_t* args, uint64_t* ret) { RET_I(stringEquals(ARG_O(0), ARG_O(1))); }
static void str_hashCode(uint64_t* args, uint64_t* ret) { RET_I(stringHash(STR(ARG_O(0)))); }
static void str_toString(uint64_t* args, uint64_t* ret) { RET_O(ARG_O(0)); }
static void str_concat(uint64_t* args, uint64_t* ret)
{
    StringObject *a = STR(ARG_O(0)), *b = STR(ARG_O(1));
    if (!nullCheck((Object*)b, "String.concat")) return;
    uint16_t* u = malloc(2 * (size_t)(a->length + b->length + 1));
    memcpy(u, a->chars, 2 * (size_t)a->length);
    memcpy(u + a->length, b->chars, 2 * (size_t)b->length);
    RET_O(newStringUtf16(u, a->length + b->length));
    free(u);
}
static void str_substring2(uint64_t* args, uint64_t* ret)
{
    StringObject* s = STR(ARG_O(0));
    int32_t b = ARG_I(1), e = ARG_I(2);
    if (b < 0 || e > s->length || b > e) {
        char msg[96];
        snprintf(msg, sizeof msg, "begin %d, end %d, length %d", b, e, s->length);
        throwNew("Ljava/lang/StringIndexOutOfBoundsException;", msg);
        return;
    }
    RET_O(newStringUtf16(s->chars + b, e - b));
}
static void str_substring1(uint64_t* args, uint64_t* ret)
{
    uint64_t a[3] = {args[0], args[1], (uint32_t)STR(ARG_O(0))->length};
    str_substring2(a, ret);
}
static void str_indexOfChar(uint64_t* args, uint64_t* ret)
{
    StringObject* s = STR(ARG_O(0));
    for (int32_t i = 0; i < s->length; i++) if (s->chars[i] == (uint32_t)ARG_I(1)) { RET_I(i); return; }
    RET_I(-1);
}
static void str_indexOfCharFrom(uint64_t* args, uint64_t* ret)
{
    StringObject* s = STR(ARG_O(0));
    for (int32_t i = ARG_I(2) < 0 ? 0 : ARG_I(2); i < s->length; i++)
        if (s->chars[i] == (uint32_t)ARG_I(1)) { RET_I(i); return; }
    RET_I(-1);
}
static void str_indexOfStringFrom(uint64_t* args, uint64_t* ret)
{
    StringObject *s = STR(ARG_O(0)), *t = STR(ARG_O(1));
    if (!nullCheck((Object*)t, "String.indexOf")) return;
    for (int32_t i = ARG_I(2) < 0 ? 0 : ARG_I(2); i + t->length <= s->length; i++)
        if (memcmp(s->chars + i, t->chars, 2 * (size_t)t->length) == 0) { RET_I(i); return; }
    RET_I(-1);
}
static void str_indexOfString(uint64_t* args, uint64_t* ret)
{
    uint64_t a[3] = {args[0], args[1], 0};
    str_indexOfStringFrom(a, ret);
}
static void str_startsWith(uint64_t* args, uint64_t* ret)
{
    StringObject *s = STR(ARG_O(0)), *t = STR(ARG_O(1));
    if (!nullCheck((Object*)t, "String.startsWith")) return;
    RET_I(t->length <= s->length && memcmp(s->chars, t->chars, 2 * (size_t)t->length) == 0);
}
static int isJavaSpace(uint16_t c) { return c <= ' '; }   // what String.trim removes
static void str_trim(uint64_t* args, uint64_t* ret)
{
    StringObject* s = STR(ARG_O(0));
    int32_t b = 0, e = s->length;
    while (b < e && isJavaSpace(s->chars[b])) b++;
    while (e > b && isJavaSpace(s->chars[e - 1])) e--;
    if (b == 0 && e == s->length) { RET_O(ARG_O(0)); return; }
    RET_O(newStringUtf16(s->chars + b, e - b));
}
static int32_t lastIndexOfChars(StringObject* s, const uint16_t* t, int32_t n, int32_t from)
{
    if (from > s->length - n) from = s->length - n;
    for (int32_t i = from; i >= 0; i--)
        if (memcmp(s->chars + i, t, 2 * (size_t)n) == 0) return i;
    return -1;
}
static void str_lastIndexOfChar(uint64_t* args, uint64_t* ret)
{
    StringObject* s = STR(ARG_O(0));
    uint16_t c = (uint16_t)ARG_I(1);
    RET_I(lastIndexOfChars(s, &c, 1, s->length - 1));
}
static void str_lastIndexOfString(uint64_t* args, uint64_t* ret)
{
    StringObject *s = STR(ARG_O(0)), *t = STR(ARG_O(1));
    if (!nullCheck((Object*)t, "String.lastIndexOf")) return;
    RET_I(lastIndexOfChars(s, t->chars, t->length, s->length));
}
static void str_contains(uint64_t* args, uint64_t* ret)
{
    StringObject* s = STR(ARG_O(0));
    Object* o = ARG_O(1);
    if (!nullCheck(o, "String.contains")) return;
    if (o->cls != requireClass("Ljava/lang/String;")) vmFail("not implemented: String.contains with a %s", o->cls->name);
    StringObject* t = STR(o);
    int32_t found = 0;
    for (int32_t i = 0; i + t->length <= s->length && !found; i++)
        found = memcmp(s->chars + i, t->chars, 2 * (size_t)t->length) == 0;
    RET_I(found);
}
static void str_replaceChar(uint64_t* args, uint64_t* ret)
{
    StringObject* s = STR(ARG_O(0));
    uint16_t from = (uint16_t)ARG_I(1), to = (uint16_t)ARG_I(2);
    uint16_t* c = malloc(2 * (size_t)s->length + 2);
    for (int32_t i = 0; i < s->length; i++) c[i] = s->chars[i] == from ? to : s->chars[i];
    RET_O(newStringUtf16(c, s->length));
    free(c);
}
static uint16_t lowerChar(uint16_t c) { return (c >= 'A' && c <= 'Z') || (c >= 0xc0 && c <= 0xde && c != 0xd7) ? c + 32 : c; }
static uint16_t upperChar(uint16_t c) { return (c >= 'a' && c <= 'z') || (c >= 0xe0 && c <= 0xfe && c != 0xf7) ? c - 32 : c; }
static void str_caseMap(uint64_t* args, uint64_t* ret, uint16_t (*map)(uint16_t))
{
    StringObject* s = STR(ARG_O(0));
    uint16_t* c = malloc(2 * (size_t)s->length + 2);
    for (int32_t i = 0; i < s->length; i++) c[i] = map(s->chars[i]);
    RET_O(newStringUtf16(c, s->length));
    free(c);
}
static void str_toLowerCase(uint64_t* args, uint64_t* ret) { str_caseMap(args, ret, lowerChar); }
static void str_toUpperCase(uint64_t* args, uint64_t* ret) { str_caseMap(args, ret, upperChar); }
static void str_equalsIgnoreCase(uint64_t* args, uint64_t* ret)
{
    StringObject* s = STR(ARG_O(0));
    Object* o = ARG_O(1);
    if (!o || o->cls != s->cls) { RET_I(0); return; }
    StringObject* t = STR(o);
    if (t->length != s->length) { RET_I(0); return; }
    for (int32_t i = 0; i < s->length; i++)
        if (lowerChar(s->chars[i]) != lowerChar(t->chars[i])) { RET_I(0); return; }
    RET_I(1);
}
static void str_startsWithAt(uint64_t* args, uint64_t* ret)
{
    StringObject *s = STR(ARG_O(0)), *t = STR(ARG_O(1));
    int32_t at = ARG_I(2);
    if (!nullCheck((Object*)t, "String.startsWith")) return;
    RET_I(at >= 0 && at + t->length <= s->length && memcmp(s->chars + at, t->chars, 2 * (size_t)t->length) == 0);
}

static void str_endsWith(uint64_t* args, uint64_t* ret)
{
    StringObject *s = STR(ARG_O(0)), *t = STR(ARG_O(1));
    if (!nullCheck((Object*)t, "String.endsWith")) return;
    RET_I(t->length <= s->length && memcmp(s->chars + s->length - t->length, t->chars, 2 * (size_t)t->length) == 0);
}
static void str_compareTo(uint64_t* args, uint64_t* ret)
{
    StringObject *a = STR(ARG_O(0)), *b = STR(ARG_O(1));
    if (!nullCheck((Object*)b, "String.compareTo")) return;
    int32_t n = a->length < b->length ? a->length : b->length;
    for (int32_t i = 0; i < n; i++) if (a->chars[i] != b->chars[i]) { RET_I((int32_t)a->chars[i] - b->chars[i]); return; }
    RET_I(a->length - b->length);
}
static void str_toCharArray(uint64_t* args, uint64_t* ret)
{
    StringObject* s = STR(ARG_O(0));
    ArrayObject* a = newArray(requireClass("[C"), s->length);
    memcpy(a->data, s->chars, 2 * (size_t)s->length);
    RET_O(a);
}
static void str_valueOfObject(uint64_t* args, uint64_t* ret) { RET_O(toStringOf(ARG_O(0))); }
static void str_valueOfInt(uint64_t* args, uint64_t* ret) { RET_O(stringOfInt(ARG_I(0))); }
static void str_valueOfLong(uint64_t* args, uint64_t* ret) { RET_O(stringOfLong(ARG_J(0))); }
static void str_valueOfChar(uint64_t* args, uint64_t* ret) { RET_O(stringOfChar((uint16_t)ARG_I(0))); }
static void str_valueOfBool(uint64_t* args, uint64_t* ret) { RET_O(stringOfBool(ARG_I(0))); }
static void str_valueOfFloat(uint64_t* args, uint64_t* ret) { RET_O(stringOfFloat(ARG_F(0))); }
static void str_valueOfDouble(uint64_t* args, uint64_t* ret) { RET_O(stringOfDouble(ARG_D(0))); }

// ------------------------------------------------------------ java.lang.StringBuilder

typedef struct { uint16_t* chars; int32_t length, capacity; } Builder;
static Builder* builder(Object* o) { return (Builder*)NATIVE_DATA(o, requireClass("Ljava/lang/StringBuilder;")); }
static void builderAdd(Builder* b, const uint16_t* u, int32_t n)
{
    if (b->length + n > b->capacity) {
        b->capacity = (b->length + n) * 2 + 16;
        b->chars = realloc(b->chars, 2 * (size_t)b->capacity);
    }
    memcpy(b->chars + b->length, u, 2 * (size_t)n);
    b->length += n;
}
static void builderAddString(Builder* b, Object* s) { builderAdd(b, STR(s)->chars, STR(s)->length); }

static void sb_init(uint64_t* args, uint64_t* ret) { (void)args; (void)ret; }
static void sb_initString(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    if (!nullCheck(ARG_O(1), "StringBuilder(String)")) return;
    builderAddString(builder(ARG_O(0)), ARG_O(1));
}
#define SB_APPEND(fname, expr) \
    static void fname(uint64_t* args, uint64_t* ret) { builderAddString(builder(ARG_O(0)), (expr)); RET_O(ARG_O(0)); }
SB_APPEND(sb_appendString, ARG_O(1) ? ARG_O(1) : newString("null"))
SB_APPEND(sb_appendObject, toStringOf(ARG_O(1)))
SB_APPEND(sb_appendInt, stringOfInt(ARG_I(1)))
SB_APPEND(sb_appendLong, stringOfLong(ARG_J(1)))
SB_APPEND(sb_appendChar, stringOfChar((uint16_t)ARG_I(1)))
SB_APPEND(sb_appendBool, stringOfBool(ARG_I(1)))
SB_APPEND(sb_appendFloat, stringOfFloat(ARG_F(1)))
SB_APPEND(sb_appendDouble, stringOfDouble(ARG_D(1)))
static void sb_toString(uint64_t* args, uint64_t* ret) { Builder* b = builder(ARG_O(0)); RET_O(newStringUtf16(b->chars, b->length)); }
static void sb_length(uint64_t* args, uint64_t* ret) { RET_I(builder(ARG_O(0))->length); }
static void sb_setLength(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    Builder* b = builder(ARG_O(0));
    int32_t n = ARG_I(1);
    while (b->length < n) { uint16_t z = 0; builderAdd(b, &z, 1); }
    b->length = n;
}
static void sb_reverse(uint64_t* args, uint64_t* ret)
{
    Builder* b = builder(ARG_O(0));
    for (int32_t i = 0, j = b->length - 1; i < j; i++, j--) { uint16_t t = b->chars[i]; b->chars[i] = b->chars[j]; b->chars[j] = t; }
    RET_O(ARG_O(0));
}

// ------------------------------------------------------------ java.lang.System, java.io.PrintStream

static void sys_currentTimeMillis(uint64_t* args, uint64_t* ret)
{
    (void)args;
    struct timespec t;
    clock_gettime(CLOCK_REALTIME, &t);
    RET_J((int64_t)t.tv_sec * 1000 + t.tv_nsec / 1000000);
}
static void sys_nanoTime(uint64_t* args, uint64_t* ret)
{
    (void)args;
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    RET_J((int64_t)t.tv_sec * 1000000000 + t.tv_nsec);
}
static void sys_identityHashCode(uint64_t* args, uint64_t* ret) { RET_I((int32_t)((uintptr_t)ARG_O(0) >> 4)); }
// System.loadLibrary("foo") loads libfoo.so, System.load a full path (see jni.c)
static void sys_loadLibrary(uint64_t* args, uint64_t* ret) { (void)ret; jniLoadLibrary(ARG_O(0), 0); }
static void sys_load(uint64_t* args, uint64_t* ret) { (void)ret; jniLoadLibrary(ARG_O(0), 1); }

static void sys_arraycopy(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    ArrayObject *src = (ArrayObject*)ARG_O(0), *dst = (ArrayObject*)ARG_O(2);
    int32_t sp = ARG_I(1), dp = ARG_I(3), n = ARG_I(4);
    if (!src || !dst) { throwNew("Ljava/lang/NullPointerException;", "System.arraycopy with a null array"); return; }
    if (!src->cls->component || !dst->cls->component || src->cls->elemType != dst->cls->elemType) {
        throwNew("Ljava/lang/ArrayStoreException;", "System.arraycopy: incompatible arrays");
        return;
    }
    if (n < 0 || sp < 0 || dp < 0 || sp > src->length - n || dp > dst->length - n) {
        char msg[128];
        snprintf(msg, sizeof msg, "src.length=%d srcPos=%d dst.length=%d dstPos=%d length=%d", src->length, sp, dst->length, dp, n);
        throwNew("Ljava/lang/ArrayIndexOutOfBoundsException;", msg);
        return;
    }
    size_t es = (size_t)src->cls->elemSize;
    memmove(dst->data + es * (size_t)dp, src->data + es * (size_t)sp, es * (size_t)n);
}

static void printJava(Object* s, int newline)
{
    char* u = stringToUtf8(s);
    fputs(u, stdout);
    if (newline) fputc('\n', stdout);
    free(u);
}
#define PRINT(fname, expr, nl) static void fname(uint64_t* args, uint64_t* ret) { (void)ret; printJava((expr), nl); }
PRINT(ps_printlnString, ARG_O(1) ? ARG_O(1) : newString("null"), 1)
PRINT(ps_printlnObject, toStringOf(ARG_O(1)), 1)
PRINT(ps_printlnInt, stringOfInt(ARG_I(1)), 1)
PRINT(ps_printlnLong, stringOfLong(ARG_J(1)), 1)
PRINT(ps_printlnChar, stringOfChar((uint16_t)ARG_I(1)), 1)
PRINT(ps_printlnBool, stringOfBool(ARG_I(1)), 1)
PRINT(ps_printlnFloat, stringOfFloat(ARG_F(1)), 1)
PRINT(ps_printlnDouble, stringOfDouble(ARG_D(1)), 1)
PRINT(ps_printString, ARG_O(1) ? ARG_O(1) : newString("null"), 0)
PRINT(ps_printInt, stringOfInt(ARG_I(1)), 0)
PRINT(ps_printChar, stringOfChar((uint16_t)ARG_I(1)), 0)
static void ps_println(uint64_t* args, uint64_t* ret) { (void)args; (void)ret; fputc('\n', stdout); }

// ------------------------------------------------------------ java.lang.Math

#define MATH1(fname, ctype, getter, setter, expr) \
    static void fname(uint64_t* args, uint64_t* ret) { ctype a = getter(0); setter(expr); }
#define MATH2(fname, ctype, getter, setter, expr) \
    static void fname(uint64_t* args, uint64_t* ret) { ctype a = getter(0), b = getter(1); setter(expr); }
MATH1(m_sqrt, double, ARG_D, RET_D, sqrt(a))
MATH1(m_sin, double, ARG_D, RET_D, sin(a))
MATH1(m_cos, double, ARG_D, RET_D, cos(a))
MATH1(m_tan, double, ARG_D, RET_D, tan(a))
MATH1(m_floor, double, ARG_D, RET_D, floor(a))
MATH1(m_ceil, double, ARG_D, RET_D, ceil(a))
MATH1(m_exp, double, ARG_D, RET_D, exp(a))
MATH1(m_log, double, ARG_D, RET_D, log(a))
MATH1(m_toRadians, double, ARG_D, RET_D, a / 180.0 * M_PI)
MATH1(m_toDegrees, double, ARG_D, RET_D, a * 180.0 / M_PI)
MATH2(m_atan2, double, ARG_D, RET_D, atan2(a, b))
MATH2(m_pow, double, ARG_D, RET_D, pow(a, b))
MATH2(m_hypot, double, ARG_D, RET_D, hypot(a, b))
MATH2(m_minI, int32_t, ARG_I, RET_I, a < b ? a : b)
MATH2(m_maxI, int32_t, ARG_I, RET_I, a > b ? a : b)
MATH2(m_minJ, int64_t, ARG_J, RET_J, a < b ? a : b)
MATH2(m_maxJ, int64_t, ARG_J, RET_J, a > b ? a : b)
MATH1(m_absI, int32_t, ARG_I, RET_I, a < 0 ? (int32_t)(0u - (uint32_t)a) : a)
MATH1(m_absJ, int64_t, ARG_J, RET_J, a < 0 ? (int64_t)(0ull - (uint64_t)a) : a)
MATH1(m_absF, float, ARG_F, RET_F, fabsf(a))
MATH1(m_absD, double, ARG_D, RET_D, fabs(a))
// Java's min/max: NaN wins, and -0.0 is smaller than 0.0
static double jmin(double a, double b) { if (isnan(a) || isnan(b)) return NAN; if (a == 0 && b == 0) return signbit(a) ? a : b; return a < b ? a : b; }
static double jmax(double a, double b) { if (isnan(a) || isnan(b)) return NAN; if (a == 0 && b == 0) return signbit(a) ? b : a; return a > b ? a : b; }
MATH2(m_minF, float, ARG_F, RET_F, jmin(a, b))
MATH2(m_maxF, float, ARG_F, RET_F, jmax(a, b))
MATH2(m_minD, double, ARG_D, RET_D, jmin(a, b))
MATH2(m_maxD, double, ARG_D, RET_D, jmax(a, b))
// Math.round: floor(x + 0.5), with Java's saturation and NaN -> 0
static void m_roundF(uint64_t* args, uint64_t* ret)
{
    float a = ARG_F(0);
    if (isnan(a)) { RET_I(0); return; }
    double r = floor((double)a + 0.5);
    RET_I(r >= 2147483647.0 ? INT32_MAX : r <= -2147483648.0 ? INT32_MIN : (int32_t)r);
}
static void m_roundD(uint64_t* args, uint64_t* ret)
{
    double a = ARG_D(0);
    if (isnan(a)) { RET_J(0); return; }
    long double r = floorl((long double)a + 0.5L);
    RET_J(r >= 9223372036854775807.0L ? INT64_MAX : r <= -9223372036854775808.0L ? INT64_MIN : (int64_t)r);
}
MATH1(m_signumF, float, ARG_F, RET_F, (a > 0) ? 1.0f : (a < 0) ? -1.0f : a)

// ------------------------------------------------------------ boxes and number helpers

static void flt_floatToIntBits(uint64_t* args, uint64_t* ret)
{
    float f = ARG_F(0);
    RET_I(isnan(f) ? 0x7fc00000 : (int32_t)(uint32_t)args[0]);     // one canonical NaN
}
static void flt_floatToRawIntBits(uint64_t* args, uint64_t* ret) { RET_I((int32_t)(uint32_t)args[0]); }
static void flt_intBitsToFloat(uint64_t* args, uint64_t* ret) { *ret = (uint32_t)args[0]; }
static void flt_isNaN(uint64_t* args, uint64_t* ret) { RET_I(isnan(ARG_F(0))); }

// Float.parseFloat / Double.parseDouble: leading and trailing blanks are allowed,
// as in Java; anything else that is not a number throws NumberFormatException
static int parseJavaDouble(Object* str, double* out)
{
    char* u = str ? stringToUtf8(str) : NULL;
    char* p = u;
    while (p && *p && (unsigned char)*p <= ' ') p++;
    char* end = NULL;
    double v = p && *p ? strtod(p, &end) : 0;
    if (end) {
        if (*end == 'f' || *end == 'F' || *end == 'd' || *end == 'D') end++;
        while (*end && (unsigned char)*end <= ' ') end++;
    }
    int ok = p && *p && end && end != p && !*end;
    if (!ok) {
        char msg[256];
        snprintf(msg, sizeof msg, str ? "For input string: \"%s\"" : "null", u ? u : "");
        throwNew(str ? "Ljava/lang/NumberFormatException;" : "Ljava/lang/NullPointerException;", msg);
    }
    free(u);
    *out = v;
    return ok;
}
static void flt_parseFloat(uint64_t* args, uint64_t* ret)
{
    double v;
    if (!parseJavaDouble(ARG_O(0), &v)) return;
    float f = (float)v;
    uint32_t bits;
    memcpy(&bits, &f, 4);
    *ret = bits;
}
static void dbl_parseDouble(uint64_t* args, uint64_t* ret)
{
    double v;
    if (!parseJavaDouble(ARG_O(0), &v)) return;
    memcpy(ret, &v, 8);
}
static void flt_toString(uint64_t* args, uint64_t* ret) { RET_O(stringOfFloat(ARG_F(0))); }
static void flt_compare(uint64_t* args, uint64_t* ret)
{
    float a = ARG_F(0), b = ARG_F(1);
    if (a < b) { RET_I(-1); return; }
    if (a > b) { RET_I(1); return; }
    int32_t x = isnan(a) ? 0x7fc00000 : (int32_t)(uint32_t)args[0], y = isnan(b) ? 0x7fc00000 : (int32_t)(uint32_t)args[1];
    RET_I(x == y ? 0 : x < y ? -1 : 1);                             // -0.0 < 0.0, NaN largest
}
static void dbl_doubleToLongBits(uint64_t* args, uint64_t* ret)
{
    RET_J(isnan(ARG_D(0)) ? 0x7ff8000000000000LL : (int64_t)args[0]);
}
static void dbl_doubleToRawLongBits(uint64_t* args, uint64_t* ret) { *ret = args[0]; }
static void dbl_longBitsToDouble(uint64_t* args, uint64_t* ret) { *ret = args[0]; }
static void dbl_isNaN(uint64_t* args, uint64_t* ret) { RET_I(isnan(ARG_D(0))); }
static void dbl_toString(uint64_t* args, uint64_t* ret) { RET_O(stringOfDouble(ARG_D(0))); }

static void int_toHexString(uint64_t* args, uint64_t* ret) { char b[16]; snprintf(b, sizeof b, "%x", (uint32_t)args[0]); RET_O(newString(b)); }
static void int_toBinaryString(uint64_t* args, uint64_t* ret)
{
    uint32_t v = (uint32_t)args[0];
    char b[40];
    int n = 0;
    for (int i = 31; i >= 0; i--) if (n || (v >> i) & 1 || i == 0) b[n++] = (char)('0' + ((v >> i) & 1));
    b[n] = 0;
    RET_O(newString(b));
}
static void int_toString(uint64_t* args, uint64_t* ret) { RET_O(stringOfInt(ARG_I(0))); }
static void int_parseInt(uint64_t* args, uint64_t* ret)
{
    Object* s = ARG_O(0);
    char* u = s ? stringToUtf8(s) : NULL;
    char* end = NULL;
    long long v = u && *u ? strtoll(u, &end, 10) : 0;
    if (!u || !*u || *end || v < INT32_MIN || v > INT32_MAX) {
        char msg[256];
        snprintf(msg, sizeof msg, "For input string: \"%s\"", u ? u : "null");
        throwNew("Ljava/lang/NumberFormatException;", msg);
    } else RET_I((int32_t)v);
    free(u);
}
static void lng_toHexString(uint64_t* args, uint64_t* ret) { char b[24]; snprintf(b, sizeof b, "%llx", (unsigned long long)args[0]); RET_O(newString(b)); }
static void lng_toString(uint64_t* args, uint64_t* ret) { RET_O(stringOfLong(ARG_J(0))); }
static void bool_parseBoolean(uint64_t* args, uint64_t* ret)
{
    Object* s = ARG_O(0);
    if (!s) { RET_I(0); return; }
    char* u = stringToUtf8(s);
    RET_I(strcasecmp(u, "true") == 0);
    free(u);
}

// Integer, Boolean, Float boxes: one value slot
static Object* box(const char* cls, uint64_t v)
{
    Class* c = requireClass(cls);
    Object* o = newObject(c);
    o->slots[findField(c, "value", 0)->slot] = v;
    return o;
}
static uint64_t unbox(Object* o) { return o->slots[findField(o->cls, "value", 0)->slot]; }
static void int_valueOf(uint64_t* args, uint64_t* ret) { RET_O(box("Ljava/lang/Integer;", (uint32_t)args[0])); }

// Integer's bit functions
static void int_highestOneBit(uint64_t* args, uint64_t* ret) { uint32_t v = (uint32_t)args[0]; RET_I(v ? (int32_t)(1u << (31 - __builtin_clz(v))) : 0); }
static void int_lowestOneBit(uint64_t* args, uint64_t* ret) { uint32_t v = (uint32_t)args[0]; RET_I((int32_t)(v & -v)); }
static void int_numberOfLeadingZeros(uint64_t* args, uint64_t* ret) { uint32_t v = (uint32_t)args[0]; RET_I(v ? __builtin_clz(v) : 32); }
static void int_numberOfTrailingZeros(uint64_t* args, uint64_t* ret) { uint32_t v = (uint32_t)args[0]; RET_I(v ? __builtin_ctz(v) : 32); }
static void int_bitCount(uint64_t* args, uint64_t* ret) { RET_I(__builtin_popcount((uint32_t)args[0])); }
static void int_rotateLeft(uint64_t* args, uint64_t* ret) { uint32_t v = (uint32_t)args[0], d = (uint32_t)args[1] & 31; RET_I((int32_t)(d ? (v << d) | (v >> (32 - d)) : v)); }
static void int_rotateRight(uint64_t* args, uint64_t* ret) { uint32_t v = (uint32_t)args[0], d = (uint32_t)args[1] & 31; RET_I((int32_t)(d ? (v >> d) | (v << (32 - d)) : v)); }
static void int_signum(uint64_t* args, uint64_t* ret) { int32_t v = ARG_I(0); RET_I((v > 0) - (v < 0)); }
static void int_compare(uint64_t* args, uint64_t* ret) { int32_t a = ARG_I(0), b = ARG_I(1); RET_I((a > b) - (a < b)); }
static void int_intValue(uint64_t* args, uint64_t* ret) { *ret = (uint32_t)unbox(ARG_O(0)); }
static void int_hashCode(uint64_t* args, uint64_t* ret) { *ret = (uint32_t)unbox(ARG_O(0)); }
static void int_equals(uint64_t* args, uint64_t* ret)
{
    Object *a = ARG_O(0), *b = ARG_O(1);
    RET_I(b && b->cls == a->cls && unbox(a) == unbox(b));
}
static void int_boxToString(uint64_t* args, uint64_t* ret) { RET_O(stringOfInt((int32_t)unbox(ARG_O(0)))); }
static void bool_valueOf(uint64_t* args, uint64_t* ret) { RET_O(box("Ljava/lang/Boolean;", (uint32_t)args[0] & 1)); }
static void bool_booleanValue(uint64_t* args, uint64_t* ret) { *ret = (uint32_t)unbox(ARG_O(0)); }
static void bool_boxToString(uint64_t* args, uint64_t* ret) { RET_O(stringOfBool((int)unbox(ARG_O(0)))); }
static void flt_valueOf(uint64_t* args, uint64_t* ret) { RET_O(box("Ljava/lang/Float;", (uint32_t)args[0])); }
static void flt_floatValue(uint64_t* args, uint64_t* ret) { *ret = (uint32_t)unbox(ARG_O(0)); }
static void flt_boxToString(uint64_t* args, uint64_t* ret) { RET_O(stringOfFloat(bitsToFloat((uint32_t)unbox(ARG_O(0))))); }

static void lng_valueOf(uint64_t* args, uint64_t* ret) { RET_O(box("Ljava/lang/Long;", args[0])); }
static void lng_longValue(uint64_t* args, uint64_t* ret) { *ret = unbox(ARG_O(0)); }
static void lng_equals(uint64_t* args, uint64_t* ret)
{
    Object *a = ARG_O(0), *b = ARG_O(1);
    RET_I(b && b->cls == a->cls && unbox(a) == unbox(b));
}
static void lng_hashCode(uint64_t* args, uint64_t* ret) { uint64_t v = unbox(ARG_O(0)); RET_I((int32_t)(v ^ (v >> 32))); }
static void lng_boxToString(uint64_t* args, uint64_t* ret) { RET_O(stringOfLong((int64_t)unbox(ARG_O(0)))); }

// Character: ASCII and Latin-1 are enough for now
static void chr_digit(uint64_t* args, uint64_t* ret)
{
    int32_t c = ARG_I(0), radix = ARG_I(1), d = -1;
    if (c >= '0' && c <= '9') d = c - '0';
    else if (c >= 'a' && c <= 'z') d = c - 'a' + 10;
    else if (c >= 'A' && c <= 'Z') d = c - 'A' + 10;
    RET_I(d >= 0 && d < radix ? d : -1);
}
static void chr_toUpperCase(uint64_t* args, uint64_t* ret)
{
    int32_t c = ARG_I(0);
    RET_I((c >= 'a' && c <= 'z') || (c >= 0xe0 && c <= 0xfe && c != 0xf7) ? c - 32 : c);
}
static void chr_toLowerCase(uint64_t* args, uint64_t* ret)
{
    int32_t c = ARG_I(0);
    RET_I((c >= 'A' && c <= 'Z') || (c >= 0xc0 && c <= 0xde && c != 0xd7) ? c + 32 : c);
}
static void chr_isDigit(uint64_t* args, uint64_t* ret) { RET_I(ARG_I(0) >= '0' && ARG_I(0) <= '9'); }
static void chr_isHighSurrogate(uint64_t* args, uint64_t* ret) { RET_I(ARG_I(0) >= 0xd800 && ARG_I(0) <= 0xdbff); }
static void chr_isLowSurrogate(uint64_t* args, uint64_t* ret) { RET_I(ARG_I(0) >= 0xdc00 && ARG_I(0) <= 0xdfff); }
static void chr_isWhitespace(uint64_t* args, uint64_t* ret) { int32_t c = ARG_I(0); RET_I(c == ' ' || (c >= 9 && c <= 13) || (c >= 0x1c && c <= 0x1f)); }

// Thread.sleep(ms): there is only one thread
static void thread_sleep(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    int64_t ms = ARG_J(0);
    if (ms < 0) { throwNew("Ljava/lang/IllegalArgumentException;", "timeout value is negative"); return; }
    struct timespec t = {(time_t)(ms / 1000), (long)(ms % 1000) * 1000000};
    while (nanosleep(&t, &t) != 0) { }
}

// Thread.get/setDefaultUncaughtExceptionHandler: kept, never called (an
// uncaught exception ends dexvm)
static Object* defaultHandler;
static void thread_getDefaultHandler(uint64_t* args, uint64_t* ret) { (void)args; RET_O(defaultHandler); }
static void thread_setDefaultHandler(uint64_t* args, uint64_t* ret) { (void)ret; defaultHandler = ARG_O(0); }

// ------------------------------------------------------------ exceptions

static Field* messageField(Object* e) { return findField(e->cls, "detailMessage", 0); }
static void thr_init(uint64_t* args, uint64_t* ret) { (void)args; (void)ret; }
static void thr_initMessage(uint64_t* args, uint64_t* ret) { (void)ret; ARG_O(0)->slots[messageField(ARG_O(0))->slot] = args[1]; }
static void thr_initMessageCause(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    Object* e = ARG_O(0);
    e->slots[messageField(e)->slot] = args[1];
    e->slots[findField(e->cls, "cause", 0)->slot] = args[2];
}
static void thr_initCause(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    Object* e = ARG_O(0);
    Object* cause = ARG_O(1);
    e->slots[findField(e->cls, "cause", 0)->slot] = args[1];
    if (cause) e->slots[messageField(e)->slot] = (uint64_t)(uintptr_t)toStringOf(cause);
}
static void thr_getMessage(uint64_t* args, uint64_t* ret) { *ret = ARG_O(0)->slots[messageField(ARG_O(0))->slot]; }
static void thr_getCause(uint64_t* args, uint64_t* ret) { *ret = ARG_O(0)->slots[findField(ARG_O(0)->cls, "cause", 0)->slot]; }
static void thr_toString(uint64_t* args, uint64_t* ret)
{
    Object* e = ARG_O(0);
    Method* gm = findVirtual(e->cls, "getLocalizedMessage", "()Ljava/lang/String;");
    if (!gm) gm = findVirtual(e->cls, "getMessage", "()Ljava/lang/String;");
    uint64_t a[1] = {args[0]};
    Object* msg = (Object*)(uintptr_t)invokeMethod(gm, a);
    char* n = javaName(e->cls->name);
    char* m = msg ? stringToUtf8(msg) : NULL;
    size_t len = strlen(n) + (m ? strlen(m) : 0) + 4;
    char* buf = malloc(len);
    snprintf(buf, len, m ? "%s: %s" : "%s", n, m);
    RET_O(newString(buf));
    free(buf); free(n); free(m);
}
static void thr_printStackTrace(uint64_t* args, uint64_t* ret)
{
    uint64_t r = 0;
    thr_toString(args, &r);
    char* u = stringToUtf8((Object*)(uintptr_t)r);
    fflush(stdout);
    fprintf(stderr, "%s\n", u);
    free(u);
    (void)ret;
}

// ------------------------------------------------------------ java.util

typedef struct { Object** items; int32_t size, capacity; } List;
static List* list(Object* o) { return (List*)NATIVE_DATA(o, requireClass("Ljava/util/ArrayList;")); }
static void listAdd(List* l, int32_t at, Object* item)
{
    if (l->size == l->capacity) {
        l->capacity = l->capacity * 2 + 8;
        l->items = realloc(l->items, sizeof(Object*) * (size_t)l->capacity);
    }
    memmove(l->items + at + 1, l->items + at, sizeof(Object*) * (size_t)(l->size - at));
    l->items[at] = item;
    l->size++;
}
static int listIndexOk(List* l, int32_t i, int forAdd)
{
    if (i >= 0 && (i < l->size || (forAdd && i == l->size))) return 1;
    char msg[64];
    snprintf(msg, sizeof msg, "Index: %d, Size: %d", i, l->size);
    throwNew("Ljava/lang/IndexOutOfBoundsException;", msg);
    return 0;
}
static void al_init(uint64_t* args, uint64_t* ret) { (void)args; (void)ret; }
static void al_add(uint64_t* args, uint64_t* ret) { List* l = list(ARG_O(0)); listAdd(l, l->size, ARG_O(1)); RET_I(1); }
static void al_addAt(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    List* l = list(ARG_O(0));
    if (listIndexOk(l, ARG_I(1), 1)) listAdd(l, ARG_I(1), ARG_O(2));
}
static void al_get(uint64_t* args, uint64_t* ret) { List* l = list(ARG_O(0)); if (listIndexOk(l, ARG_I(1), 0)) RET_O(l->items[ARG_I(1)]); }
// toArray(): an Object[]; toArray(a): a if the items fit, else a new array of a's type
static void al_toArray(uint64_t* args, uint64_t* ret)
{
    List* l = list(ARG_O(0));
    ArrayObject* a = newArray(requireClass("[Ljava/lang/Object;"), l->size);
    memcpy(a->data, l->items, sizeof(Object*) * (size_t)l->size);
    RET_O(a);
}
static void al_toArrayTyped(uint64_t* args, uint64_t* ret)
{
    List* l = list(ARG_O(0));
    ArrayObject* a = (ArrayObject*)ARG_O(1);
    if (!nullCheck((Object*)a, "ArrayList.toArray")) return;
    if (a->length < l->size) a = newArray(a->cls, l->size);
    memcpy(a->data, l->items, sizeof(Object*) * (size_t)l->size);
    if (a->length > l->size) ((Object**)a->data)[l->size] = NULL;
    RET_O(a);
}

static void al_set(uint64_t* args, uint64_t* ret)
{
    List* l = list(ARG_O(0));
    if (!listIndexOk(l, ARG_I(1), 0)) return;
    RET_O(l->items[ARG_I(1)]);
    l->items[ARG_I(1)] = ARG_O(2);
}
static void al_removeAt(uint64_t* args, uint64_t* ret)
{
    List* l = list(ARG_O(0));
    int32_t i = ARG_I(1);
    if (!listIndexOk(l, i, 0)) return;
    RET_O(l->items[i]);
    memmove(l->items + i, l->items + i + 1, sizeof(Object*) * (size_t)(l->size - i - 1));
    l->size--;
}
static void al_size(uint64_t* args, uint64_t* ret) { RET_I(list(ARG_O(0))->size); }
static void al_isEmpty(uint64_t* args, uint64_t* ret) { RET_I(list(ARG_O(0))->size == 0); }
static void al_clear(uint64_t* args, uint64_t* ret) { (void)ret; list(ARG_O(0))->size = 0; }
static int32_t listFind(List* l, Object* o, int last)
{
    for (int32_t k = 0; k < l->size; k++) {
        int32_t i = last ? l->size - 1 - k : k;
        if (o ? javaEquals(o, l->items[i]) : !l->items[i]) return i;
        if (pendingException) return -1;
    }
    return -1;
}
static void al_contains(uint64_t* args, uint64_t* ret) { RET_I(listFind(list(ARG_O(0)), ARG_O(1), 0) >= 0); }
static void al_indexOf(uint64_t* args, uint64_t* ret) { RET_I(listFind(list(ARG_O(0)), ARG_O(1), 0)); }
static void al_lastIndexOf(uint64_t* args, uint64_t* ret) { RET_I(listFind(list(ARG_O(0)), ARG_O(1), 1)); }
static void al_removeObject(uint64_t* args, uint64_t* ret)
{
    List* l = list(ARG_O(0));
    int32_t i = listFind(l, ARG_O(1), 0);
    if (i < 0) { RET_I(0); return; }
    memmove(l->items + i, l->items + i + 1, sizeof(Object*) * (size_t)(l->size - i - 1));
    l->size--;
    RET_I(1);
}
static void al_addAll(uint64_t* args, uint64_t* ret)
{
    List *l = list(ARG_O(0));
    Object* other = ARG_O(1);
    if (!nullCheck(other, "addAll")) return;
    if (!isSubclass(other->cls, requireClass("Ljava/util/ArrayList;"))) vmFail("not implemented: addAll from a %s", other->cls->name);
    List* o = list(other);
    int32_t n = o->size;
    for (int32_t i = 0; i < n; i++) listAdd(l, l->size, o->items[i]);
    RET_I(n > 0);
}
typedef struct { Object* list; int32_t next; } Iter;
static void al_iterator(uint64_t* args, uint64_t* ret)
{
    Class* ic = requireClass("Ljava/util/ArrayList$Itr;");
    Object* it = newObject(ic);
    ((Iter*)NATIVE_DATA(it, ic))->list = ARG_O(0);
    RET_O(it);
}
static Iter* iter(Object* o) { return (Iter*)NATIVE_DATA(o, o->cls); }
static void it_hasNext(uint64_t* args, uint64_t* ret) { Iter* i = iter(ARG_O(0)); RET_I(i->next < list(i->list)->size); }
static void it_next(uint64_t* args, uint64_t* ret)
{
    Iter* i = iter(ARG_O(0));
    List* l = list(i->list);
    if (i->next >= l->size) { throwNew("Ljava/util/NoSuchElementException;", NULL); return; }
    RET_O(l->items[i->next++]);
}

// ------------------------------------------------------------ java.lang.reflect.Array

// new int[3][4] becomes Array.newInstance(int.class, new int[] {3, 4})
static ArrayObject* newMultiArray(Class* elem, const int32_t* dims, int count)
{
    size_t n = strlen(elem->name);
    char* name = malloc(n + (size_t)count + 1);
    memset(name, '[', (size_t)count);
    memcpy(name + count, elem->name, n + 1);
    Class* cls = requireClass(name);
    free(name);
    ArrayObject* a = newArray(cls, dims[0]);
    if (!a || count == 1) return a;
    for (int32_t i = 0; i < dims[0]; i++) {
        ArrayObject* sub = newMultiArray(elem, dims + 1, count - 1);
        if (!sub) return NULL;
        memcpy(a->data + 8 * (size_t)i, &sub, 8);
    }
    return a;
}
static void arr_newInstanceDims(uint64_t* args, uint64_t* ret)
{
    ArrayObject* dims = (ArrayObject*)ARG_O(1);
    if (!nullCheck(ARG_O(0), "Array.newInstance") || !nullCheck((Object*)dims, "Array.newInstance")) return;
    if (dims->length == 0) { throwNew("Ljava/lang/IllegalArgumentException;", "Empty dimensions array"); return; }
    for (int32_t i = 0; i < dims->length; i++)
        if (((int32_t*)dims->data)[i] < 0) {
            char msg[32];
            snprintf(msg, sizeof msg, "%d", ((int32_t*)dims->data)[i]);
            throwNew("Ljava/lang/NegativeArraySizeException;", msg);
            return;
        }
    RET_O(newMultiArray(mirrorClass(ARG_O(0)), (int32_t*)dims->data, dims->length));
}
static void arr_newInstance(uint64_t* args, uint64_t* ret)
{
    if (!nullCheck(ARG_O(0), "Array.newInstance")) return;
    int32_t n = ARG_I(1);
    RET_O(newMultiArray(mirrorClass(ARG_O(0)), &n, 1));
}

// ------------------------------------------------------------ registration

#define V(name, sig, fn) {name, sig, fn, 0}
#define S(name, sig, fn) {name, sig, fn, 1}
#define END {NULL, NULL, NULL, 0}

static void implement(const char* cls, const char* interface)
{
    Class* c = requireClass(cls);
    c->interfaces = realloc(c->interfaces, sizeof(Class*) * (size_t)(c->interfaceCount + 1));
    c->interfaces[c->interfaceCount++] = requireClass(interface);
}

static Class* nativeInterface(const char* name)
{
    Class* c = defineNativeClass(name, "Ljava/lang/Object;", 0, NULL, NULL);
    c->isInterface = 1;
    return c;
}

void registerJavaLang(void)
{
    static const NativeMethodDef object[] = {
        V("<init>", "()V", obj_init), V("getClass", "()Ljava/lang/Class;", obj_getClass),
        V("hashCode", "()I", obj_hashCode), V("equals", "(Ljava/lang/Object;)Z", obj_equals),
        V("toString", "()Ljava/lang/String;", obj_toString), V("clone", "()Ljava/lang/Object;", obj_clone), END};
    defineNativeClass("Ljava/lang/Object;", NULL, 0, object, NULL);

    static const NativeMethodDef klass[] = {
        V("getName", "()Ljava/lang/String;", cls_getName), V("getSimpleName", "()Ljava/lang/String;", cls_getSimpleName),
        V("getClassLoader", "()Ljava/lang/ClassLoader;", cls_getClassLoader),
        S("forName", "(Ljava/lang/String;)Ljava/lang/Class;", cls_forName),
        V("getDeclaredField", "(Ljava/lang/String;)Ljava/lang/reflect/Field;", cls_noSuchField),
        V("getField", "(Ljava/lang/String;)Ljava/lang/reflect/Field;", cls_noSuchField),
        V("getDeclaredMethod", "(Ljava/lang/String;[Ljava/lang/Class;)Ljava/lang/reflect/Method;", cls_noSuchMethod),
        V("getMethod", "(Ljava/lang/String;[Ljava/lang/Class;)Ljava/lang/reflect/Method;", cls_noSuchMethod),
        S("forName", "(Ljava/lang/String;ZLjava/lang/ClassLoader;)Ljava/lang/Class;", cls_forName),
        V("toString", "()Ljava/lang/String;", cls_toString),
        V("desiredAssertionStatus", "()Z", cls_desiredAssertionStatus),
        V("isAssignableFrom", "(Ljava/lang/Class;)Z", cls_isAssignableFrom),
        V("isInstance", "(Ljava/lang/Object;)Z", cls_isInstance),
        V("getComponentType", "()Ljava/lang/Class;", cls_getComponentType),
        V("isArray", "()Z", cls_isArray), V("isInterface", "()Z", cls_isInterface),
        V("getSuperclass", "()Ljava/lang/Class;", cls_getSuperclass), END};
    defineNativeClass("Ljava/lang/Class;", "Ljava/lang/Object;", sizeof(Class*), klass, NULL);
    defineNativeClass("Ljava/lang/ClassLoader;", "Ljava/lang/Object;", 0, NULL, NULL);
    nativeInterface("Ljava/lang/CharSequence;");
    nativeInterface("Ljava/lang/Comparable;");
    nativeInterface("Ljava/lang/Runnable;");
    nativeInterface("Ljava/lang/Thread$UncaughtExceptionHandler;");
    nativeInterface("Ljava/lang/Cloneable;");
    nativeInterface("Ljava/io/Serializable;");

    static const NativeMethodDef enumMethods[] = {
        V("<init>", "(Ljava/lang/String;I)V", enum_init), V("name", "()Ljava/lang/String;", enum_name),
        V("toString", "()Ljava/lang/String;", enum_name), V("ordinal", "()I", enum_ordinal),
        V("compareTo", "(Ljava/lang/Enum;)I", enum_compareTo), V("compareTo", "(Ljava/lang/Object;)I", enum_compareTo),
        S("valueOf", "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;", enum_valueOf), END};
    static const NativeFieldDef enumFields[] = {{"name", "Ljava/lang/String;", 0}, {"ordinal", "I", 0}, {NULL, NULL, 0}};

    static const NativeMethodDef string[] = {
        V("trim", "()Ljava/lang/String;", str_trim), V("lastIndexOf", "(I)I", str_lastIndexOfChar),
        V("lastIndexOf", "(Ljava/lang/String;)I", str_lastIndexOfString), V("contains", "(Ljava/lang/CharSequence;)Z", str_contains),
        V("replace", "(CC)Ljava/lang/String;", str_replaceChar), V("toLowerCase", "()Ljava/lang/String;", str_toLowerCase),
        V("toUpperCase", "()Ljava/lang/String;", str_toUpperCase), V("equalsIgnoreCase", "(Ljava/lang/String;)Z", str_equalsIgnoreCase),
        // the Locale is not used: case mapping here is the same for every language
        V("toUpperCase", "(Ljava/util/Locale;)Ljava/lang/String;", str_toUpperCase),
        V("toLowerCase", "(Ljava/util/Locale;)Ljava/lang/String;", str_toLowerCase),
        V("startsWith", "(Ljava/lang/String;I)Z", str_startsWithAt),
        V("<init>", "()V", str_init), V("<init>", "(Ljava/lang/String;)V", str_initString), V("<init>", "([C)V", str_initChars), V("<init>", "([CII)V", str_initCharsRange),
        V("length", "()I", str_length), V("isEmpty", "()Z", str_isEmpty), V("charAt", "(I)C", str_charAt),
        V("equals", "(Ljava/lang/Object;)Z", str_equals), V("hashCode", "()I", str_hashCode),
        V("toString", "()Ljava/lang/String;", str_toString), V("concat", "(Ljava/lang/String;)Ljava/lang/String;", str_concat),
        V("substring", "(I)Ljava/lang/String;", str_substring1), V("substring", "(II)Ljava/lang/String;", str_substring2),
        V("indexOf", "(I)I", str_indexOfChar), V("indexOf", "(Ljava/lang/String;)I", str_indexOfString),
        V("indexOf", "(II)I", str_indexOfCharFrom), V("indexOf", "(Ljava/lang/String;I)I", str_indexOfStringFrom),
        V("startsWith", "(Ljava/lang/String;)Z", str_startsWith), V("endsWith", "(Ljava/lang/String;)Z", str_endsWith),
        V("compareTo", "(Ljava/lang/String;)I", str_compareTo), V("compareTo", "(Ljava/lang/Object;)I", str_compareTo),
        V("toCharArray", "()[C", str_toCharArray),
        S("valueOf", "(Ljava/lang/Object;)Ljava/lang/String;", str_valueOfObject), S("valueOf", "(I)Ljava/lang/String;", str_valueOfInt),
        S("valueOf", "(J)Ljava/lang/String;", str_valueOfLong), S("valueOf", "(C)Ljava/lang/String;", str_valueOfChar),
        S("valueOf", "(Z)Ljava/lang/String;", str_valueOfBool), S("valueOf", "(F)Ljava/lang/String;", str_valueOfFloat),
        S("valueOf", "(D)Ljava/lang/String;", str_valueOfDouble), END};
    defineNativeClass("Ljava/lang/String;", "Ljava/lang/Object;", 0, string, NULL);
    implement("Ljava/lang/String;", "Ljava/lang/CharSequence;");
    implement("Ljava/lang/String;", "Ljava/lang/Comparable;");
    defineNativeClass("Ljava/lang/Enum;", "Ljava/lang/Object;", 0, enumMethods, enumFields);
    implement("Ljava/lang/Enum;", "Ljava/lang/Comparable;");

    static const NativeMethodDef sb[] = {
        V("<init>", "()V", sb_init), V("<init>", "(I)V", sb_init), V("<init>", "(Ljava/lang/String;)V", sb_initString),
        V("append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;", sb_appendString),
        V("append", "(Ljava/lang/CharSequence;)Ljava/lang/StringBuilder;", sb_appendObject),
        V("append", "(Ljava/lang/Object;)Ljava/lang/StringBuilder;", sb_appendObject),
        V("append", "(I)Ljava/lang/StringBuilder;", sb_appendInt), V("append", "(J)Ljava/lang/StringBuilder;", sb_appendLong),
        V("append", "(C)Ljava/lang/StringBuilder;", sb_appendChar), V("append", "(Z)Ljava/lang/StringBuilder;", sb_appendBool),
        V("append", "(F)Ljava/lang/StringBuilder;", sb_appendFloat), V("append", "(D)Ljava/lang/StringBuilder;", sb_appendDouble),
        V("toString", "()Ljava/lang/String;", sb_toString), V("length", "()I", sb_length),
        V("setLength", "(I)V", sb_setLength), V("reverse", "()Ljava/lang/StringBuilder;", sb_reverse), END};
    defineNativeClass("Ljava/lang/StringBuilder;", "Ljava/lang/Object;", sizeof(Builder), sb, NULL);

    static const NativeMethodDef ps[] = {
        V("println", "(Ljava/lang/String;)V", ps_printlnString), V("println", "(Ljava/lang/Object;)V", ps_printlnObject),
        V("println", "(I)V", ps_printlnInt), V("println", "(J)V", ps_printlnLong), V("println", "(C)V", ps_printlnChar),
        V("println", "(Z)V", ps_printlnBool), V("println", "(F)V", ps_printlnFloat), V("println", "(D)V", ps_printlnDouble),
        V("println", "()V", ps_println), V("print", "(Ljava/lang/String;)V", ps_printString),
        V("print", "(I)V", ps_printInt), V("print", "(C)V", ps_printChar), END};
    Class* printStream = defineNativeClass("Ljava/io/PrintStream;", "Ljava/lang/Object;", 0, ps, NULL);

    static const NativeMethodDef sys[] = {
        S("currentTimeMillis", "()J", sys_currentTimeMillis), S("nanoTime", "()J", sys_nanoTime),
        S("identityHashCode", "(Ljava/lang/Object;)I", sys_identityHashCode),
        S("arraycopy", "(Ljava/lang/Object;ILjava/lang/Object;II)V", sys_arraycopy),
        S("loadLibrary", "(Ljava/lang/String;)V", sys_loadLibrary), S("load", "(Ljava/lang/String;)V", sys_load), END};
    static const NativeFieldDef sysFields[] = {{"out", "Ljava/io/PrintStream;", 1}, {"err", "Ljava/io/PrintStream;", 1}, {NULL, NULL, 0}};
    Class* system = defineNativeClass("Ljava/lang/System;", "Ljava/lang/Object;", 0, sys, sysFields);
    staticField(system, "out")->staticValue = (uint64_t)(uintptr_t)newObject(printStream);
    staticField(system, "err")->staticValue = (uint64_t)(uintptr_t)newObject(printStream);

    static const NativeMethodDef math[] = {
        S("sqrt", "(D)D", m_sqrt), S("sin", "(D)D", m_sin), S("cos", "(D)D", m_cos), S("tan", "(D)D", m_tan),
        S("floor", "(D)D", m_floor), S("ceil", "(D)D", m_ceil), S("exp", "(D)D", m_exp), S("log", "(D)D", m_log),
        S("atan2", "(DD)D", m_atan2), S("pow", "(DD)D", m_pow), S("hypot", "(DD)D", m_hypot),
        S("toRadians", "(D)D", m_toRadians), S("toDegrees", "(D)D", m_toDegrees),
        S("min", "(II)I", m_minI), S("max", "(II)I", m_maxI), S("min", "(JJ)J", m_minJ), S("max", "(JJ)J", m_maxJ),
        S("min", "(FF)F", m_minF), S("max", "(FF)F", m_maxF), S("min", "(DD)D", m_minD), S("max", "(DD)D", m_maxD),
        S("abs", "(I)I", m_absI), S("abs", "(J)J", m_absJ), S("abs", "(F)F", m_absF), S("abs", "(D)D", m_absD),
        S("round", "(F)I", m_roundF), S("round", "(D)J", m_roundD), S("signum", "(F)F", m_signumF), END};
    defineNativeClass("Ljava/lang/Math;", "Ljava/lang/Object;", 0, math, NULL);

    defineNativeClass("Ljava/lang/Number;", "Ljava/lang/Object;", 0, NULL, NULL);
    static const NativeFieldDef value[] = {{"value", "I", 0}, {NULL, NULL, 0}};
    static const NativeMethodDef integer[] = {
        S("toHexString", "(I)Ljava/lang/String;", int_toHexString), S("toBinaryString", "(I)Ljava/lang/String;", int_toBinaryString),
        S("toString", "(I)Ljava/lang/String;", int_toString), S("parseInt", "(Ljava/lang/String;)I", int_parseInt),
        S("valueOf", "(I)Ljava/lang/Integer;", int_valueOf), V("intValue", "()I", int_intValue),
        S("highestOneBit", "(I)I", int_highestOneBit), S("lowestOneBit", "(I)I", int_lowestOneBit),
        S("numberOfLeadingZeros", "(I)I", int_numberOfLeadingZeros), S("numberOfTrailingZeros", "(I)I", int_numberOfTrailingZeros),
        S("bitCount", "(I)I", int_bitCount), S("rotateLeft", "(II)I", int_rotateLeft), S("rotateRight", "(II)I", int_rotateRight),
        S("signum", "(I)I", int_signum), S("compare", "(II)I", int_compare),
        V("hashCode", "()I", int_hashCode), V("equals", "(Ljava/lang/Object;)Z", int_equals),
        V("toString", "()Ljava/lang/String;", int_boxToString), END};
    defineNativeClass("Ljava/lang/Integer;", "Ljava/lang/Number;", 0, integer, value);
    static const NativeMethodDef lng[] = {
        S("toHexString", "(J)Ljava/lang/String;", lng_toHexString), S("toString", "(J)Ljava/lang/String;", lng_toString),
        S("valueOf", "(J)Ljava/lang/Long;", lng_valueOf), V("longValue", "()J", lng_longValue),
        V("equals", "(Ljava/lang/Object;)Z", lng_equals), V("hashCode", "()I", lng_hashCode),
        V("toString", "()Ljava/lang/String;", lng_boxToString), END};
    static const NativeFieldDef longValue[] = {{"value", "J", 0}, {NULL, NULL, 0}};
    defineNativeClass("Ljava/lang/Long;", "Ljava/lang/Number;", 0, lng, longValue);
    static const NativeMethodDef flt[] = {
        S("floatToIntBits", "(F)I", flt_floatToIntBits), S("floatToRawIntBits", "(F)I", flt_floatToRawIntBits),
        S("intBitsToFloat", "(I)F", flt_intBitsToFloat), S("isNaN", "(F)Z", flt_isNaN),
        S("parseFloat", "(Ljava/lang/String;)F", flt_parseFloat),
        S("toString", "(F)Ljava/lang/String;", flt_toString), S("compare", "(FF)I", flt_compare),
        S("valueOf", "(F)Ljava/lang/Float;", flt_valueOf), V("floatValue", "()F", flt_floatValue),
        V("toString", "()Ljava/lang/String;", flt_boxToString), END};
    defineNativeClass("Ljava/lang/Float;", "Ljava/lang/Number;", 0, flt, value);
    static const NativeMethodDef dbl[] = {
        S("doubleToLongBits", "(D)J", dbl_doubleToLongBits), S("doubleToRawLongBits", "(D)J", dbl_doubleToRawLongBits),
        S("longBitsToDouble", "(J)D", dbl_longBitsToDouble), S("isNaN", "(D)Z", dbl_isNaN),
        S("parseDouble", "(Ljava/lang/String;)D", dbl_parseDouble),
        S("toString", "(D)Ljava/lang/String;", dbl_toString), END};
    defineNativeClass("Ljava/lang/Double;", "Ljava/lang/Number;", 0, dbl, NULL);
    static const NativeMethodDef boolean[] = {
        S("parseBoolean", "(Ljava/lang/String;)Z", bool_parseBoolean), S("valueOf", "(Z)Ljava/lang/Boolean;", bool_valueOf),
        V("booleanValue", "()Z", bool_booleanValue), V("equals", "(Ljava/lang/Object;)Z", int_equals),
        V("hashCode", "()I", int_hashCode), V("toString", "()Ljava/lang/String;", bool_boxToString), END};
    defineNativeClass("Ljava/lang/Boolean;", "Ljava/lang/Object;", 0, boolean, value);
    static const NativeMethodDef character[] = {
        S("digit", "(CI)I", chr_digit), S("toUpperCase", "(C)C", chr_toUpperCase), S("toLowerCase", "(C)C", chr_toLowerCase),
        S("isDigit", "(C)Z", chr_isDigit), S("isWhitespace", "(C)Z", chr_isWhitespace),
        S("isHighSurrogate", "(C)Z", chr_isHighSurrogate), S("isLowSurrogate", "(C)Z", chr_isLowSurrogate), END};
    defineNativeClass("Ljava/lang/Character;", "Ljava/lang/Object;", 0, character, value);
    static const NativeMethodDef thread[] = {S("sleep", "(J)V", thread_sleep),
        S("getDefaultUncaughtExceptionHandler", "()Ljava/lang/Thread$UncaughtExceptionHandler;", thread_getDefaultHandler),
        S("setDefaultUncaughtExceptionHandler", "(Ljava/lang/Thread$UncaughtExceptionHandler;)V", thread_setDefaultHandler), END};
    defineNativeClass("Ljava/lang/Thread;", "Ljava/lang/Object;", 0, thread, NULL);
    defineNativeClass("Ljava/lang/Byte;", "Ljava/lang/Number;", 0, NULL, value);
    defineNativeClass("Ljava/lang/Short;", "Ljava/lang/Number;", 0, NULL, value);

    // int.class and the others: Integer.TYPE ...
    static const char* boxes[][2] = {
        {"Ljava/lang/Integer;", "I"}, {"Ljava/lang/Long;", "J"}, {"Ljava/lang/Float;", "F"},
        {"Ljava/lang/Double;", "D"}, {"Ljava/lang/Boolean;", "Z"}, {"Ljava/lang/Character;", "C"},
        {"Ljava/lang/Byte;", "B"}, {"Ljava/lang/Short;", "S"}, {NULL, NULL}};
    for (int i = 0; boxes[i][0]; i++) {
        Class* c = requireClass(boxes[i][0]);
        c->fields = realloc(c->fields, sizeof(Field) * (size_t)(c->fieldCount + 2));
        Field* f = &c->fields[c->fieldCount++];
        memset(f, 0, sizeof *f);
        f->cls = c;
        f->name = "TYPE";
        f->type = "Ljava/lang/Class;";
        f->isStatic = 1;
        f->staticValue = (uint64_t)(uintptr_t)classMirror(requireClass(boxes[i][1]));
    }
    static const NativeMethodDef array[] = {
        S("newInstance", "(Ljava/lang/Class;[I)Ljava/lang/Object;", arr_newInstanceDims),
        S("newInstance", "(Ljava/lang/Class;I)Ljava/lang/Object;", arr_newInstance), END};
    defineNativeClass("Ljava/lang/reflect/Array;", "Ljava/lang/Object;", 0, array, NULL);

    static const NativeMethodDef throwable[] = {
        V("<init>", "()V", thr_init), V("<init>", "(Ljava/lang/String;)V", thr_initMessage),
        V("<init>", "(Ljava/lang/String;Ljava/lang/Throwable;)V", thr_initMessageCause),
        V("<init>", "(Ljava/lang/Throwable;)V", thr_initCause),
        V("getMessage", "()Ljava/lang/String;", thr_getMessage), V("getLocalizedMessage", "()Ljava/lang/String;", thr_getMessage),
        V("getCause", "()Ljava/lang/Throwable;", thr_getCause), V("toString", "()Ljava/lang/String;", thr_toString),
        V("printStackTrace", "()V", thr_printStackTrace), END};
    static const NativeFieldDef throwableFields[] = {
        {"detailMessage", "Ljava/lang/String;", 0}, {"cause", "Ljava/lang/Throwable;", 0}, {NULL, NULL, 0}};
    defineNativeClass("Ljava/lang/Throwable;", "Ljava/lang/Object;", 0, throwable, throwableFields);
    static const char* hierarchy[][2] = {
        {"Ljava/lang/Exception;", "Ljava/lang/Throwable;"},
        {"Ljava/lang/Error;", "Ljava/lang/Throwable;"},
        {"Ljava/lang/RuntimeException;", "Ljava/lang/Exception;"},
        {"Ljava/lang/ArithmeticException;", "Ljava/lang/RuntimeException;"},
        {"Ljava/lang/NullPointerException;", "Ljava/lang/RuntimeException;"},
        {"Ljava/lang/IndexOutOfBoundsException;", "Ljava/lang/RuntimeException;"},
        {"Ljava/lang/ArrayIndexOutOfBoundsException;", "Ljava/lang/IndexOutOfBoundsException;"},
        {"Ljava/lang/StringIndexOutOfBoundsException;", "Ljava/lang/IndexOutOfBoundsException;"},
        {"Ljava/lang/ClassCastException;", "Ljava/lang/RuntimeException;"},
        {"Ljava/lang/NegativeArraySizeException;", "Ljava/lang/RuntimeException;"},
        {"Ljava/lang/ArrayStoreException;", "Ljava/lang/RuntimeException;"},
        {"Ljava/lang/IllegalArgumentException;", "Ljava/lang/RuntimeException;"},
        {"Ljava/lang/NumberFormatException;", "Ljava/lang/IllegalArgumentException;"},
        {"Ljava/lang/ReflectiveOperationException;", "Ljava/lang/Exception;"},
        {"Ljava/lang/ClassNotFoundException;", "Ljava/lang/ReflectiveOperationException;"},
        {"Ljava/lang/NoSuchFieldException;", "Ljava/lang/ReflectiveOperationException;"},
        {"Ljava/lang/NoSuchMethodException;", "Ljava/lang/ReflectiveOperationException;"},
        {"Ljava/lang/IllegalStateException;", "Ljava/lang/RuntimeException;"},
        {"Ljava/lang/UnsupportedOperationException;", "Ljava/lang/RuntimeException;"},
        {"Ljava/lang/CloneNotSupportedException;", "Ljava/lang/Exception;"},
        {"Ljava/lang/InterruptedException;", "Ljava/lang/Exception;"},
        {"Ljava/io/IOException;", "Ljava/lang/Exception;"},
        {"Ljava/util/NoSuchElementException;", "Ljava/lang/RuntimeException;"},
        {"Ljava/lang/LinkageError;", "Ljava/lang/Error;"},
        {"Ljava/lang/IncompatibleClassChangeError;", "Ljava/lang/LinkageError;"},
        {"Ljava/lang/UnsatisfiedLinkError;", "Ljava/lang/LinkageError;"},
        {"Ljava/lang/NoClassDefFoundError;", "Ljava/lang/LinkageError;"},
        {"Ljava/lang/NoSuchMethodError;", "Ljava/lang/IncompatibleClassChangeError;"},
        {"Ljava/lang/NoSuchFieldError;", "Ljava/lang/IncompatibleClassChangeError;"},
        {"Ljava/lang/AbstractMethodError;", "Ljava/lang/IncompatibleClassChangeError;"},
        {NULL, NULL}};
    for (int i = 0; hierarchy[i][0]; i++) defineNativeClass(hierarchy[i][0], hierarchy[i][1], 0, NULL, NULL);

    nativeInterface("Ljava/lang/Iterable;");
    nativeInterface("Ljava/util/Collection;");
    nativeInterface("Ljava/util/List;");
    nativeInterface("Ljava/util/Iterator;");
    static const NativeMethodDef al[] = {
        V("<init>", "()V", al_init), V("<init>", "(I)V", al_init),
        V("add", "(Ljava/lang/Object;)Z", al_add), V("add", "(ILjava/lang/Object;)V", al_addAt),
        V("get", "(I)Ljava/lang/Object;", al_get), V("set", "(ILjava/lang/Object;)Ljava/lang/Object;", al_set),
        V("toArray", "()[Ljava/lang/Object;", al_toArray), V("toArray", "([Ljava/lang/Object;)[Ljava/lang/Object;", al_toArrayTyped),
        V("remove", "(I)Ljava/lang/Object;", al_removeAt), V("size", "()I", al_size), V("isEmpty", "()Z", al_isEmpty),
        V("clear", "()V", al_clear), V("contains", "(Ljava/lang/Object;)Z", al_contains),
        V("indexOf", "(Ljava/lang/Object;)I", al_indexOf), V("lastIndexOf", "(Ljava/lang/Object;)I", al_lastIndexOf),
        V("remove", "(Ljava/lang/Object;)Z", al_removeObject),
        V("addAll", "(Ljava/util/Collection;)Z", al_addAll), V("iterator", "()Ljava/util/Iterator;", al_iterator), END};
    defineNativeClass("Ljava/util/ArrayList;", "Ljava/lang/Object;", sizeof(List), al, NULL);
    implement("Ljava/util/ArrayList;", "Ljava/util/List;");
    implement("Ljava/util/List;", "Ljava/util/Collection;");
    implement("Ljava/util/Collection;", "Ljava/lang/Iterable;");
    static const NativeMethodDef itr[] = {V("hasNext", "()Z", it_hasNext), V("next", "()Ljava/lang/Object;", it_next), END};
    defineNativeClass("Ljava/util/ArrayList$Itr;", "Ljava/lang/Object;", sizeof(Iter), itr, NULL);
    implement("Ljava/util/ArrayList$Itr;", "Ljava/util/Iterator;");
}
