// The C side of tests/JniTest.java. Built twice: for the PC (the real JVM
// loads it) and for ARM64 (dexvm runs it in arm64emu). It uses JNI only, no C
// library, so the ARM64 build needs nothing but a compiler.
#include <jni.h>
#include <stdarg.h>

// ---- Java → C

JNIEXPORT jint JNICALL Java_JniTest_add(JNIEnv* env, jclass c, jint a, jint b) { return a + b; }

// Ten ints and ten doubles: the registers run out (x0-x7, v0-v7), the rest is on the stack
JNIEXPORT jdouble JNICALL Java_JniTest_mix(JNIEnv* env, jclass c, jint a0, jdouble d0, jint a1, jdouble d1, jint a2, jdouble d2,
                                           jint a3, jdouble d3, jint a4, jdouble d4, jint a5, jdouble d5, jint a6, jdouble d6,
                                           jint a7, jdouble d7, jint a8, jdouble d8, jint a9, jdouble d9)
{
    long ints = a0 + 2 * a1 + 3 * a2 + 4 * a3 + 5 * a4 + 6 * a5 + 7 * a6 + 8 * a7 + 9 * a8 + 10 * a9;
    double fps = d0 + 2 * d1 + 3 * d2 + 4 * d3 + 5 * d4 + 6 * d5 + 7 * d6 + 8 * d7 + 9 * d8 + 10 * d9;
    return ints * 1000.0 + fps;
}

JNIEXPORT jfloat JNICALL Java_JniTest_half(JNIEnv* env, jclass c, jfloat f) { return f / 2; }
JNIEXPORT jboolean JNICALL Java_JniTest_invert(JNIEnv* env, jclass c, jboolean b) { return !b; }
JNIEXPORT jbyte JNICALL Java_JniTest_negByte(JNIEnv* env, jclass c, jbyte b) { return (jbyte)-b; }
JNIEXPORT jchar JNICALL Java_JniTest_nextChar(JNIEnv* env, jclass c, jchar ch) { return (jchar)(ch + 1); }
JNIEXPORT jshort JNICALL Java_JniTest_negShort(JNIEnv* env, jclass c, jshort s) { return (jshort)-s; }
JNIEXPORT jlong JNICALL Java_JniTest_times3(JNIEnv* env, jclass c, jlong v) { return v * 3; }
JNIEXPORT jint JNICALL Java_JniTest_twice__I(JNIEnv* env, jclass c, jint x) { return x * 2; }
JNIEXPORT jint JNICALL Java_JniTest_twice__Ljava_lang_String_2(JNIEnv* env, jclass c, jstring s)
{
    return (*env)->GetStringLength(env, s) * 2;
}

// "Hi, <who>! (label)", built by hand (no C library)
static int append(char* out, int at, const char* s)
{
    while (*s) out[at++] = *s++;
    out[at] = 0;
    return at;
}

JNIEXPORT jstring JNICALL Java_JniTest_greet(JNIEnv* env, jobject self, jstring who)
{
    char buf[256];
    const char* name = (*env)->GetStringUTFChars(env, who, 0);
    jfieldID labelId = (*env)->GetFieldID(env, (*env)->GetObjectClass(env, self), "label", "Ljava/lang/String;");
    jstring label = (jstring)(*env)->GetObjectField(env, self, labelId);
    const char* l = (*env)->GetStringUTFChars(env, label, 0);
    int n = append(buf, 0, "Hi, ");
    n = append(buf, n, name);
    n = append(buf, n, "! (");
    n = append(buf, n, l);
    append(buf, n, ")");
    (*env)->ReleaseStringUTFChars(env, who, name);
    (*env)->ReleaseStringUTFChars(env, label, l);
    return (*env)->NewStringUTF(env, buf);
}

// ---- C → Java

JNIEXPORT jstring JNICALL Java_JniTest_callBack(JNIEnv* env, jclass c, jobject t)
{
    jmethodID combine = (*env)->GetMethodID(env, c, "combine", "(IJCSBZIIFDLjava/lang/String;)Ljava/lang/String;");
    // variadic: 5 int-like values fit in x3-x7, the rest of them go on the stack; the float travels as a double
    return (jstring)(*env)->CallObjectMethod(env, t, combine, 1, (jlong)2 << 33, (jchar)'z', (jshort)-7, (jbyte)-3,
                                             (jboolean)1, 70000, -8, 2.5f, 0.75, (*env)->NewStringUTF(env, "end"));
}

// CallStaticDoubleMethodV gets a va_list: ten floats, so some are in saved registers and some on the stack
static jdouble callStaticDoubleV(JNIEnv* env, jclass c, jmethodID m, ...)
{
    va_list ap;
    va_start(ap, m);
    jdouble r = (*env)->CallStaticDoubleMethodV(env, c, m, ap);
    va_end(ap);
    return r;
}

JNIEXPORT jdouble JNICALL Java_JniTest_sumFloatsV(JNIEnv* env, jclass c)
{
    jmethodID m = (*env)->GetStaticMethodID(env, c, "sumFloats", "(FFFFFFFFFF)D");
    return callStaticDoubleV(env, c, m, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 7.0f, 8.0f, 9.5f, 10.25f);
}

JNIEXPORT jint JNICALL Java_JniTest_scaleA(JNIEnv* env, jclass c)
{
    jmethodID m = (*env)->GetStaticMethodID(env, c, "scale", "(IFJ)I");
    jvalue args[3];
    args[0].i = 7;
    args[1].f = 1.5f;
    args[2].j = 1000000;
    return (*env)->CallStaticIntMethodA(env, c, m, args);
}

// A Child overrides who(): a normal call gets 2, a nonvirtual call of JniTest's gets 1
JNIEXPORT jint JNICALL Java_JniTest_nonvirtualWho(JNIEnv* env, jclass c, jobject t)
{
    jmethodID who = (*env)->GetMethodID(env, c, "who", "()I");
    return 10 * (*env)->CallIntMethod(env, t, who) + (*env)->CallNonvirtualIntMethod(env, t, c, who);
}

JNIEXPORT void JNICALL Java_JniTest_touchFields(JNIEnv* env, jobject self)
{
    jclass c = (*env)->GetObjectClass(env, self);
    jfieldID f;
    f = (*env)->GetFieldID(env, c, "count", "I");
    (*env)->SetIntField(env, self, f, (*env)->GetIntField(env, self, f) + 10);
    f = (*env)->GetFieldID(env, c, "ratio", "F");
    (*env)->SetFloatField(env, self, f, (*env)->GetFloatField(env, self, f) * 2);
    f = (*env)->GetFieldID(env, c, "flag", "Z");
    (*env)->SetBooleanField(env, self, f, !(*env)->GetBooleanField(env, self, f));
    f = (*env)->GetFieldID(env, c, "small", "B");
    (*env)->SetByteField(env, self, f, (jbyte)((*env)->GetByteField(env, self, f) - 1));
    f = (*env)->GetFieldID(env, c, "letter", "C");
    (*env)->SetCharField(env, self, f, (jchar)((*env)->GetCharField(env, self, f) + 1));
    f = (*env)->GetFieldID(env, c, "medium", "S");
    (*env)->SetShortField(env, self, f, (jshort)((*env)->GetShortField(env, self, f) * 2));
    f = (*env)->GetFieldID(env, c, "big", "J");
    (*env)->SetLongField(env, self, f, (*env)->GetLongField(env, self, f) + 1);
    f = (*env)->GetFieldID(env, c, "precise", "D");
    (*env)->SetDoubleField(env, self, f, (*env)->GetDoubleField(env, self, f) * 3);
    f = (*env)->GetFieldID(env, c, "label", "Ljava/lang/String;");
    (*env)->SetObjectField(env, self, f, (*env)->NewStringUTF(env, "changed"));
    // static fields: counter = counter * 10 + the old greeting's length, then a new greeting
    jfieldID g = (*env)->GetStaticFieldID(env, c, "greeting", "Ljava/lang/String;");
    jfieldID n = (*env)->GetStaticFieldID(env, c, "counter", "I");
    jstring old = (jstring)(*env)->GetStaticObjectField(env, c, g);
    (*env)->SetStaticIntField(env, c, n, (*env)->GetStaticIntField(env, c, n) * 10 + (*env)->GetStringLength(env, old));
    (*env)->SetStaticObjectField(env, c, g, (*env)->NewStringUTF(env, "goodbye"));
}

JNIEXPORT jobject JNICALL Java_JniTest_make(JNIEnv* env, jclass c, jint count)
{
    jmethodID ctor = (*env)->GetMethodID(env, c, "<init>", "(I)V");
    return (*env)->NewObject(env, c, ctor, count);
}

JNIEXPORT jint JNICALL Java_JniTest_classInfo(JNIEnv* env, jclass c, jobject o)
{
    jclass string = (*env)->FindClass(env, "java/lang/String");
    jclass oc = (*env)->GetObjectClass(env, o);
    int bits = 0;
    if ((*env)->IsInstanceOf(env, o, string)) bits |= 1;
    if ((*env)->IsInstanceOf(env, o, c)) bits |= 2;
    if ((*env)->IsAssignableFrom(env, oc, c)) bits |= 4;
    if ((*env)->IsSameObject(env, (*env)->GetSuperclass(env, oc), c)) bits |= 8;
    if ((*env)->IsSameObject(env, o, o)) bits |= 16;
    if ((*env)->IsInstanceOf(env, 0, string)) bits |= 32;   // null is an instance of everything
    return bits;
}

static jint registeredImpl(JNIEnv* env, jclass c, jint x) { return x * x + 1; }

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* reserved)
{
    JNIEnv* env;
    if ((*vm)->GetEnv(vm, (void**)&env, JNI_VERSION_1_6) != JNI_OK) return -1;
    jclass c = (*env)->FindClass(env, "JniTest");
    JNINativeMethod methods[] = {{"registered", "(I)I", (void*)registeredImpl}};
    if ((*env)->RegisterNatives(env, c, methods, 1) != 0) return -1;
    return JNI_VERSION_1_6;
}

// ---- strings and arrays

JNIEXPORT jint JNICALL Java_JniTest_unicode(JNIEnv* env, jclass c, jstring s)
{
    jsize len = (*env)->GetStringLength(env, s);
    const jchar* chars = (*env)->GetStringChars(env, s, 0);
    int sum = 0;
    for (jsize i = 0; i < len; i++) sum += chars[i];
    (*env)->ReleaseStringChars(env, s, chars);
    jchar region[2];
    (*env)->GetStringRegion(env, s, 4, 2, region);   // "o€"
    return sum * 100 + (*env)->GetStringUTFLength(env, s) * 10 + len + (region[1] == 0x20ac ? 1000000000 : 0);
}

JNIEXPORT jstring JNICALL Java_JniTest_fromChars(JNIEnv* env, jclass c)
{
    jchar chars[] = {'O', 0x00e4, 'k', 0x20ac};
    return (*env)->NewString(env, chars, 4);
}

JNIEXPORT jint JNICALL Java_JniTest_sumArray(JNIEnv* env, jclass c, jintArray a)
{
    jsize n = (*env)->GetArrayLength(env, a);
    jint* e = (*env)->GetIntArrayElements(env, a, 0);
    jint sum = 0;
    for (jsize i = 0; i < n; i++) sum += e[i];
    (*env)->ReleaseIntArrayElements(env, a, e, 0);
    return sum;
}

JNIEXPORT void JNICALL Java_JniTest_fillSquares(JNIEnv* env, jclass c, jdoubleArray d)
{
    jdouble values[16];
    jsize n = (*env)->GetArrayLength(env, d);
    for (jsize i = 0; i < n && i < 16; i++) values[i] = (i + 0.5) * (i + 0.5);
    (*env)->SetDoubleArrayRegion(env, d, 0, n, values);
}

JNIEXPORT jbyteArray JNICALL Java_JniTest_bytesOf(JNIEnv* env, jclass c, jint n)
{
    jbyteArray a = (*env)->NewByteArray(env, n);
    jbyte values[64];
    for (jint i = 0; i < n && i < 64; i++) values[i] = (jbyte)(i * 37);
    (*env)->SetByteArrayRegion(env, a, 0, n, values);
    return a;
}

JNIEXPORT jobjectArray JNICALL Java_JniTest_split3(JNIEnv* env, jclass c, jstring a, jstring b, jstring s3)
{
    jobjectArray arr = (*env)->NewObjectArray(env, 3, (*env)->FindClass(env, "java/lang/String"), 0);
    (*env)->SetObjectArrayElement(env, arr, 0, a);
    (*env)->SetObjectArrayElement(env, arr, 1, b);
    (*env)->SetObjectArrayElement(env, arr, 2, s3);
    return arr;
}

JNIEXPORT jint JNICALL Java_JniTest_outOfBounds(JNIEnv* env, jclass c, jintArray a)
{
    jint buf[8];
    (*env)->GetIntArrayRegion(env, a, 1, 5, buf);   // the array has 3: throws
    return (*env)->ExceptionCheck(env) ? -1 : 0;
}

// ---- exceptions and references

JNIEXPORT void JNICALL Java_JniTest_throwFromNative(JNIEnv* env, jclass c, jstring message)
{
    const char* m = (*env)->GetStringUTFChars(env, message, 0);
    (*env)->ThrowNew(env, (*env)->FindClass(env, "java/lang/IllegalStateException"), m);
    (*env)->ReleaseStringUTFChars(env, message, m);
}

JNIEXPORT jint JNICALL Java_JniTest_catchJavaException(JNIEnv* env, jclass c)
{
    jmethodID boom = (*env)->GetStaticMethodID(env, c, "boom", "()V");
    (*env)->CallStaticVoidMethod(env, c, boom);
    int had = (*env)->ExceptionCheck(env);
    (*env)->ExceptionClear(env);
    return 40 + had * 2 + ((*env)->ExceptionCheck(env) ? 100 : 0);
}

JNIEXPORT void JNICALL Java_JniTest_rethrow(JNIEnv* env, jclass c)
{
    jmethodID boom = (*env)->GetStaticMethodID(env, c, "boom", "()V");
    (*env)->CallStaticVoidMethod(env, c, boom);
    jthrowable e = (*env)->ExceptionOccurred(env);
    (*env)->ExceptionClear(env);
    (*env)->Throw(env, e);
}

static jobject saved;

JNIEXPORT void JNICALL Java_JniTest_keep(JNIEnv* env, jclass c, jobject o) { saved = (*env)->NewGlobalRef(env, o); }
JNIEXPORT jobject JNICALL Java_JniTest_kept(JNIEnv* env, jclass c) { return saved; }
