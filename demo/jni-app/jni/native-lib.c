// The demo app's native code, compiled for ARM64 (like an app built with the
// Android NDK). On a PC it runs in dexvm through arm64emu.
#include <jni.h>

// from Android's C library and liblog (no headers here: see the Makefile)
int snprintf(char* out, unsigned long size, const char* format, ...);
int __android_log_print(int priority, const char* tag, const char* format, ...);

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* reserved)
{
    __android_log_print(4, "jnidemo", "native-lib loaded");
    return JNI_VERSION_1_6;
}

JNIEXPORT jstring JNICALL Java_dev_dexvm_jnidemo_MainActivity_hello(JNIEnv* env, jclass c)
{
    return (*env)->NewStringUTF(env, "Hello from C, running as ARM64 code!");
}

JNIEXPORT jstring JNICALL Java_dev_dexvm_jnidemo_MainActivity_fibonacci(JNIEnv* env, jclass c, jint n)
{
    unsigned long long a = 0, b = 1;
    for (int i = 0; i < n; i++) {
        unsigned long long next = a + b;
        a = b;
        b = next;
    }
    char text[64];
    snprintf(text, sizeof text, "fib(%d) = %llu", n, a);
    return (*env)->NewStringUTF(env, text);
}
