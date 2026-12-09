// The parts of the Android framework that must be C: the framework itself is
// Java (framework/src, compiled into framework.dex) and declares these
// methods "native".
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#include "vm.h"

#define ARG_O(n) ((Object*)(uintptr_t)args[(n)])
#define RET_O(v) (*ret = (uint64_t)(uintptr_t)(v))

// "pkg.Name" (or "pkg/Name") → "Lpkg/Name;"
static char* descriptorFor(Object* javaName)
{
    char* n = stringToUtf8(javaName);
    size_t len = strlen(n);
    char* d = malloc(len + 3);
    d[0] = 'L';
    for (size_t i = 0; i < len; i++) d[i + 1] = n[i] == '.' ? '/' : n[i];
    d[len + 1] = ';';
    d[len + 2] = 0;
    free(n);
    return d;
}

// AssetManager.readFile(String name): the file's bytes from the APK, or null
static void am_readFile(uint64_t* args, uint64_t* ret)
{
    char* name = stringToUtf8(ARG_O(0));
    size_t size = 0;
    uint8_t* data = apkRead(name, &size);
    free(name);
    if (!data) { RET_O(NULL); return; }
    ArrayObject* a = newArray(requireClass("[B"), (int32_t)size);
    memcpy(a->data, data, size);
    free(data);
    RET_O(a);
}

// AssetManager.readSystemFile(String name): a file of Android's own resources, or null
static void am_readSystemFile(uint64_t* args, uint64_t* ret)
{
    char* name = stringToUtf8(ARG_O(0));
    size_t size = 0;
    uint8_t* data = systemRead(name, &size);
    free(name);
    if (!data) { RET_O(NULL); return; }
    ArrayObject* a = newArray(requireClass("[B"), (int32_t)size);
    memcpy(a->data, data, size);
    free(data);
    RET_O(a);
}

// SystemClock.uptimeMillis(): milliseconds since boot
static void clock_uptimeMillis(uint64_t* args, uint64_t* ret)
{
    (void)args;
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    *ret = (uint64_t)((int64_t)t.tv_sec * 1000 + t.tv_nsec / 1000000);
}

// Creates an object of the named class with the constructor of the given
// signature; NULL (no exception) if the class or constructor does not exist
static Object* construct(Object* className, const char* sig, uint64_t* ctorArgs, int argCount)
{
    char* d = descriptorFor(className);
    Class* c = findClass(d);
    free(d);
    if (!c || !initClass(c)) return NULL;
    Method* ctor = NULL;
    for (int i = 0; i < c->methodCount; i++)
        if (strcmp(c->methods[i].name, "<init>") == 0 && strcmp(c->methods[i].sig, sig) == 0) ctor = &c->methods[i];
    if (!ctor) return NULL;
    Object* o = newObject(c);
    uint64_t a[8];
    a[0] = (uint64_t)(uintptr_t)o;
    for (int i = 0; i < argCount; i++) a[1 + i] = ctorArgs[i];
    invokeMethod(ctor, a);
    return pendingException ? NULL : o;
}

// LayoutInflater.createView(String className, Context, AttributeSet): a view
// made with its (Context, AttributeSet) constructor, as a layout file does
static void inflater_createView(uint64_t* args, uint64_t* ret)
{
    RET_O(construct(ARG_O(0), "(Landroid/content/Context;Landroid/util/AttributeSet;)V", args + 1, 2));
}

// ActivityThread.newInstance(String className): an object made with its
// constructor without arguments (the activity named in the manifest)
static void thread_newInstance(uint64_t* args, uint64_t* ret)
{
    RET_O(construct(ARG_O(0), "()V", NULL, 0));
}

// ObjectAnimator.setProperty(Object target, String setterName, float value):
// calls target.setterName(value), as ObjectAnimator.ofFloat(view, "scaleX") does
static void animator_setProperty(uint64_t* args, uint64_t* ret)
{
    (void)ret;
    Object* target = ARG_O(0);
    char* name = stringToUtf8(ARG_O(1));
    Method* m = target ? findVirtual(target->cls, name, "(F)V") : NULL;
    if (!m) {
        char msg[256];
        snprintf(msg, sizeof msg, "no method %s(float) on %s", name, target ? target->cls->name : "null");
        free(name);
        throwNew("Ljava/lang/IllegalArgumentException;", msg);
        return;
    }
    free(name);
    uint64_t a[2] = {(uint64_t)(uintptr_t)target, args[2]};
    invokeMethod(m, a);
}

void registerAndroid(void)
{
    static const NativeMethodDef assets[] = {{"readFile", "(Ljava/lang/String;)[B", am_readFile, 1},
        {"readSystemFile", "(Ljava/lang/String;)[B", am_readSystemFile, 1}, {NULL, NULL, NULL, 0}};
    registerNatives("Landroid/content/res/AssetManager;", assets);
    static const NativeMethodDef clock[] = {{"uptimeMillis", "()J", clock_uptimeMillis, 1}, {NULL, NULL, NULL, 0}};
    registerNatives("Landroid/os/SystemClock;", clock);
    static const NativeMethodDef inflater[] = {
        {"createView", "(Ljava/lang/String;Landroid/content/Context;Landroid/util/AttributeSet;)Landroid/view/View;", inflater_createView, 1},
        {NULL, NULL, NULL, 0}};
    registerNatives("Landroid/view/LayoutInflater;", inflater);
    static const NativeMethodDef thread[] = {
        {"newInstance", "(Ljava/lang/String;)Ljava/lang/Object;", thread_newInstance, 1}, {NULL, NULL, NULL, 0}};
    registerNatives("Landroid/app/ActivityThread;", thread);
    static const NativeMethodDef animator[] = {
        {"setProperty", "(Ljava/lang/Object;Ljava/lang/String;F)V", animator_setProperty, 1}, {NULL, NULL, NULL, 0}};
    registerNatives("Landroid/animation/ObjectAnimator;", animator);
}
