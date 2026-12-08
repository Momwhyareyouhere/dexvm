// dexvm: runs an Android app, or a static method of a class in dex files.
//
//   dexvm --apk app.apk [test steps ...]
//   dexvm [file.dex ...] <Lpkg/Class;|pkg.Class> [method]
//
// An app runs on the framework in framework.dex (next to this program),
// starting at android.app.ActivityThread.main. Otherwise the method defaults
// to main(String[]); another method must take no arguments, and its result
// (if any) is printed.
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

#include "vm.h"

// "pkg.Class" → "Lpkg/Class;"
static char* descriptorOf(const char* name)
{
    if (name[0] == 'L' && name[strlen(name) - 1] == ';') return strdup(name);
    size_t n = strlen(name);
    char* d = malloc(n + 3);
    d[0] = 'L';
    for (size_t i = 0; i < n; i++) d[i + 1] = name[i] == '.' ? '/' : name[i];
    d[n + 1] = ';';
    d[n + 2] = 0;
    return d;
}

static void reportUncaught(void)
{
    Object* e = pendingException;
    pendingException = NULL;
    Method* ts = findVirtual(e->cls, "toString", "()Ljava/lang/String;");
    uint64_t a[1] = {(uint64_t)(uintptr_t)e};
    Object* text = (Object*)(uintptr_t)invokeMethod(ts, a);
    char* u = text && !pendingException ? stringToUtf8(text) : strdup(e->cls->name);
    fflush(stdout);
    fprintf(stderr, "Exception in thread \"main\" %s\n", u);
    free(u);
}

// framework.dex lives next to the dexvm program
static char* frameworkPath(void)
{
    static char path[4096];
    ssize_t n = readlink("/proc/self/exe", path, sizeof path - 32);
    if (n <= 0) vmFail("cannot find where the dexvm program is");
    path[n] = 0;
    char* slash = strrchr(path, '/');
    strcpy(slash + 1, "framework.dex");
    return path;
}

static int runApk(const char* apkPath, char** extra, int extraCount)
{
    registerJavaLang();
    registerAndroid();
    registerGraphics();
    addDex(dexOpen(frameworkPath()));
    if (!apkOpen(apkPath)) vmFail("cannot open %s as an APK", apkPath);
    size_t size = 0;
    uint8_t* dex = apkRead("classes.dex", &size);
    if (!dex) vmFail("%s has no classes.dex (no Java code)", apkPath);
    addDex(dexOpenMemory(dex, size, "classes.dex"));

    Class* thread = requireClass("Landroid/app/ActivityThread;");
    if (!initClass(thread)) { reportUncaught(); return 1; }
    Method* m = findMethod(thread, "main", "([Ljava/lang/String;)V");
    if (!m) vmFail("framework.dex has no ActivityThread.main");
    // the words after the APK go to main(String[]) (test steps, see ActivityThread)
    ArrayObject* jargs = newArray(requireClass("[Ljava/lang/String;"), extraCount);
    for (int i = 0; i < extraCount; i++) {
        Object* s = newString(extra[i]);
        memcpy(jargs->data + 8 * i, &s, 8);
    }
    uint64_t args[1] = {(uint64_t)(uintptr_t)jargs};
    invokeMethod(m, args);
    fflush(stdout);
    if (pendingException) { reportUncaught(); return 1; }
    return 0;
}

int main(int argc, char** argv)
{
    if (argc >= 3 && strcmp(argv[1], "--apk") == 0) return runApk(argv[2], argv + 3, argc - 3);
    int dexCount = 0;
    while (1 + dexCount < argc && strstr(argv[1 + dexCount], ".dex")) dexCount++;
    if (dexCount == 0 || 1 + dexCount >= argc) {
        fprintf(stderr, "usage: dexvm --apk app.apk\n       dexvm file.dex [more.dex ...] <pkg.Class> [method]\n");
        return 2;
    }
    registerJavaLang();
    for (int i = 0; i < dexCount; i++) addDex(dexOpen(argv[1 + i]));

    char* clsName = descriptorOf(argv[1 + dexCount]);
    const char* methodName = 2 + dexCount < argc ? argv[2 + dexCount] : NULL;
    Class* cls = requireClass(clsName);
    if (!initClass(cls)) { reportUncaught(); return 1; }

    Method* m = NULL;
    uint64_t args[1] = {0};
    if (!methodName) {
        m = findMethod(cls, "main", "([Ljava/lang/String;)V");
        if (!m) vmFail("%s has no main(String[])", clsName);
        args[0] = (uint64_t)(uintptr_t)newArray(requireClass("[Ljava/lang/String;"), 0);
    } else {
        for (int i = 0; i < cls->methodCount; i++)
            if (cls->methods[i].isStatic && strcmp(cls->methods[i].name, methodName) == 0 &&
                strncmp(cls->methods[i].sig, "()", 2) == 0)
                m = &cls->methods[i];
        if (!m) vmFail("%s has no static %s() without arguments", clsName, methodName);
    }
    uint64_t r = invokeMethod(m, args);
    fflush(stdout);
    if (pendingException) { reportUncaught(); return 1; }
    if (methodName && m->shorty[0] != 'V') printf("%s returned 0x%llx\n", methodName, (unsigned long long)r);
    return 0;
}
