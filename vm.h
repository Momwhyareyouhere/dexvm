// dexvm: a virtual machine for Android's Dalvik bytecode (classes.dex).
//
// Shared definitions: the dex file, classes, methods, fields, objects and the
// interpreter's entry points.
#ifndef DEXVM_H
#define DEXVM_H

#include <stddef.h>
#include <stdint.h>

// ------------------------------------------------------------ the dex file

typedef struct DexFile {
    const uint8_t* base;
    size_t size;
    uint32_t stringCount, stringOff, typeCount, typeOff, protoCount, protoOff;
    uint32_t fieldCount, fieldOff, methodCount, methodOff, classCount, classOff;
    struct Class** resolvedTypes;     // per type index (filled on first use)
    struct Method** resolvedMethods;  // per method index
    struct Field** resolvedFields;    // per field index
    struct Object** strings;          // per string index: the interned String objects
    struct DexFile* next;
} DexFile;

DexFile* dexOpen(const char* path);
DexFile* dexOpenMemory(const uint8_t* base, size_t size, const char* name);

// APK files (zip): a file's bytes, malloc'ed; NULL if the APK has no such file
int apkOpen(const char* path);
uint8_t* apkRead(const char* name, size_t* size);
uint8_t* systemRead(const char* name, size_t* size);   // Android's own resources (android.jar), or NULL
void apkList(void (*visit)(const char* name, void* ctx), void* ctx);   // every file's name
void registerAndroid(void);
void registerGraphics(void);
const char* dexString(DexFile* dex, uint32_t index);      // MUTF-8 text of a string
const char* dexTypeName(DexFile* dex, uint32_t typeIndex); // a descriptor such as "Ljava/lang/String;"
uint32_t dexUleb(const uint8_t** p);
int32_t dexSleb(const uint8_t** p);

// ------------------------------------------------------------ the runtime

typedef struct Class Class;
typedef struct Object Object;
typedef struct Method Method;
typedef struct Field Field;

// Every object starts with its class. Plain objects then have one 64-bit slot
// per instance field (fields of superclasses first).
struct Object {
    Class* cls;
    uint64_t slots[];
};

// Arrays: the length, then the elements (1, 2, 4 or 8 bytes each)
typedef struct {
    Class* cls;
    int32_t length;
    int32_t pad;
    uint8_t data[];
} ArrayObject;

// java.lang.String: UTF-16, as in Java (length() and charAt() count UTF-16 units)
typedef struct {
    Class* cls;
    int32_t length;
    int32_t hash;
    uint16_t* chars;
} StringObject;

// A native method: args holds one entry per parameter ("this" first, a long or
// double in a single entry); the result goes to *ret.
typedef void (*NativeFn)(uint64_t* args, uint64_t* ret);

struct Method {
    Class* cls;
    const char* name;
    char* sig;              // "(IF)V"
    char* shorty;           // return type then parameters, one letter each: "VIF"
    uint32_t access;
    int isStatic;
    int argWords;           // registers the arguments take (a long/double takes 2, "this" 1)
    // bytecode (dex methods)
    uint16_t registers, ins, outs, tries;
    const uint16_t* insns;
    uint32_t insnsSize;
    // or C code (native methods)
    NativeFn native;
    // or ARM64 code in a native library (JNI, see jni.c): its address, 0 until first called
    uint64_t jniCode;
};

struct Field {
    Class* cls;
    const char* name;
    const char* type;       // descriptor
    int isStatic;
    int slot;               // instance fields: index into Object.slots
    uint64_t staticValue;   // static fields: the value itself
};

enum { CLASS_LOADED, CLASS_INITIALIZING, CLASS_READY };

struct Class {
    const char* name;       // descriptor: "Ljava/lang/String;", "[I"
    Class* super;
    Class** interfaces;
    int interfaceCount;
    uint32_t access;
    int isInterface;
    Method* methods;
    int methodCount;
    Field* fields;
    int fieldCount;
    int instanceSlots;      // slots an instance needs (all superclasses included)
    int state;
    // dex classes
    DexFile* dex;
    uint32_t defIndex;
    // arrays
    Class* component;       // element class, NULL if not an array
    int elemSize;           // bytes per element
    char elemType;          // 'I', 'F', 'L' ... ('L' also for arrays of arrays)
    // native classes: bytes of C data in each instance (a View's state, ...),
    // kept in the slots from nativeSlot on (after the superclasses' slots)
    size_t nativeSize;
    int nativeSlot;
    Object* mirror;         // its java.lang.Class object (made on first use)
    Class* next;            // all classes, for lookup by name
};

// The VM's one piece of global state: a pending exception (NULL if none)
extern Object* pendingException;
extern Class* classObject;
extern Class* classString;

// The C data of a native class's instance (see Class.nativeSlot)
#define NATIVE_DATA(obj, cls) ((void*)&(obj)->slots[(cls)->nativeSlot])

void addDex(DexFile* dex);                          // classes are looked up in every added dex

// Classes
Class* findClass(const char* descriptor);          // loads it if needed; NULL if unknown
Class* requireClass(const char* descriptor);       // the same, but stops the VM if unknown
int initClass(Class* cls);                         // runs <clinit> once; 0 if it threw
int isSubclass(Class* sub, Class* super);          // also interfaces
int instanceOf(Object* obj, Class* cls);

// Native classes (jlang.c and, later, the Android framework)
typedef struct { const char* name; const char* sig; NativeFn fn; int isStatic; } NativeMethodDef;
typedef struct { const char* name; const char* type; int isStatic; } NativeFieldDef;
Class* defineNativeClass(const char* name, const char* superName, size_t nativeSize,
                         const NativeMethodDef* methods, const NativeFieldDef* fields);
void registerJavaLang(void);
// C code for the methods a dex class declares "native" (the framework's way
// into C); bound when the class loads, by class, name and signature
void registerNatives(const char* className, const NativeMethodDef* methods);
Object* classMirror(Class* cls);                   // the java.lang.Class object of a class
Class* mirrorClass(Object* mirror);                // and back

// Methods and fields
void describeSignature(const char* sig, int isStatic, char** shorty, int* argWords);
Method* findMethod(Class* cls, const char* name, const char* sig);  // walks the superclasses
Method* findVirtual(Class* cls, const char* name, const char* sig); // also interfaces' defaults
Field* findField(Class* cls, const char* name, int isStatic);
Field* staticField(Class* cls, const char* name);

// Objects
Object* newObject(Class* cls);
ArrayObject* newArray(Class* arrayClass, int32_t length);
Object* newString(const char* utf8);
Object* newStringUtf16(const uint16_t* chars, int32_t length);
char* stringToUtf8(Object* str);                   // a malloc'ed copy
Object* internString(DexFile* dex, uint32_t index);

// Exceptions: creates and makes pending an exception of the named class
void throwNew(const char* className, const char* message);
void printJavaStack(void);

// Running code
uint64_t invokeMethod(Method* m, uint64_t* args);  // args: one entry per parameter (see NativeFn)

// JNI (jni.c): native libraries run in arm64emu
void jniLoadLibrary(Object* name, int isPath);     // System.loadLibrary(name) / System.load(path)
uint64_t jniCall(Method* m, uint64_t* args);       // runs a "native" method without C code
_Noreturn void vmFail(const char* fmt, ...);

#endif
