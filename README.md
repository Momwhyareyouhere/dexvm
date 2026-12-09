# dexvm

A virtual machine for Android's Dalvik bytecode (`classes.dex`), written in C,
with a small Android framework of its own. It runs Android apps without
Android: their Java code here, their native ARM64 code (JNI) in
[arm64emu](https://github.com/Momwhyareyouhere/arm64emu).

## Status

| Step | What | Status |
|---|---|---|
| 1 | Dex interpreter + the basic Java classes | done |
| 2 | Mini Android framework without graphics (Activity, Views, layouts, resources) | done |
| 3 | Window and drawing | done |
| 4 | Input and animation | done |
| 5 | JNI: native ARM64 libraries through arm64emu | done |
| 6 | AppCompat: apps built on Google's support library | first app runs |

The first app it ran is `example.apk`, a small Java-only "circle reveal" UI
demo. `demo/jni-app` is one with native code (see below). An Android Studio
"Empty Activity" app from about 2018 (AppCompat and ConstraintLayout, about 1,500
library classes) also runs and looks like it does on Android 4.4: the action bar
in the app's theme color with its title, and a Material button.

## The framework

Like real Android, the framework is Java: `framework/src` holds the
`android.*` classes, compiled into `framework.dex` and run by dexvm like the
app itself. Only what must be C is C (`android.c`, `apk.c`): reading files
from the APK, creating objects by class name, the clock.

What it has: `Activity` and the start-up from the manifest (`ActivityThread`),
a window (SDL2) and drawing (`Canvas` on cairo, in `gfx.c`; text in the system's
sans-serif via fontconfig, regular or light), touch input (`MotionEvent`,
pressed states, clicks), the keyboard (focus, `<requestFocus/>`, typed text in
any layout, Backspace and Enter),
resources (`resources.arsc`, binary XML layouts and drawables), `LayoutInflater`,
`View`/`ViewGroup` with Android's measuring rules, `FrameLayout`, `LinearLayout`
(with weights), `TextView`, `Button`, `CheckBox`, `EditText` (text goes at the
end: no moving the cursor yet), `ListView` (only its space: no adapters yet), `Paint`/`Path`/`Matrix`,
drawables (`ColorDrawable`, `ShapeDrawable`, `<shape>` with round corners and
padding, `<selector>`, `<inset>`, `<layer-list>`, `<transition>`; tints), `ImageView`,
animators (`ValueAnimator`, `ObjectAnimator`, `view.animate()`), `Handler` with
`Message`s, themes and styles (Android's own resources come from the SDK's
`android.jar`: a view's attributes come from its XML, its `style=`, its default
style from the theme, then the theme), `Activity` on `ContextThemeWrapper` with
Android's lifecycle order, `java.util` collections (`HashMap`, `Arrays`,
`Collections` ...).

It imitates a 480x800 phone at 240 dpi (1.5 pixels per dp) running Android 4.4
with the Holo Light theme when an app brings no theme of its own. Not there:
images (PNG drawables), scrolling, list items, menus. A drawable XML kind it
does not know is drawn as nothing (with a warning) instead of stopping the app.

Step 1 covers all Dalvik opcodes (0x00-0xe2 without the Android 8+ invoke-custom /
invoke-polymorphic), class loading and static initialization from dex files,
virtual and interface calls, exceptions with try/catch/finally, arrays
(also multi-dimensional) and strings (UTF-16, like Java). Built in, in C:
`java.lang` (Object, Class, String, StringBuilder, System, Math, the number
boxes, the exception classes), `java.io.PrintStream`, `java.util.ArrayList`.

There is no garbage collector yet: nothing is ever freed.

## JNI: native code

Apps often have native code: C or C++ compiled for ARM64, in the APK's
`lib/arm64-v8a/*.so`. `jni.c` connects it with arm64emu, which runs ARM64 code
on the PC and shares dexvm's memory (a pointer means the same on both sides):

- `System.loadLibrary("foo")` finds `libfoo.so` in the APK (the APK's libraries
  go to a temporary folder for the time dexvm runs), or else in a folder of
  `DEXVM_LIBRARY_PATH`. arm64emu loads it with the libraries it needs, and
  dexvm calls its `JNI_OnLoad`.
- A `native` method runs `Java_<class>_<method>` (or the long, overloaded
  name, or what `RegisterNatives` gave), with its arguments in the ARM64
  registers and on the stack as the ARM64 calling convention has them.
- The native code gets a `JNIEnv`: all 236 JNI functions are arm64emu callback
  stubs that land in `jni.c`. Families like `CallStaticIntMethodV` or
  `SetFloatField` are sorted by name, so all their types are covered:
  calls (variadic, `va_list` and `jvalue` forms), fields, strings, arrays,
  exceptions, references, `RegisterNatives`, `GetEnv`/`AttachCurrentThread`.

References are plain pointers: with no garbage collector nothing moves, so
`Get<Type>ArrayElements` gives the array itself. Not there yet: direct
`ByteBuffer`s, reflection (`FromReflectedMethod` ...), and Java calls from
other native threads (dexvm runs Java on one thread; it stops with a message).

Without arm64emu next to this folder (`../arm64emu`, or `make ARM64EMU=path`),
dexvm still builds; loading a library then throws `UnsatisfiedLinkError`.

`demo/jni-app` is a small app built like a real one: an activity whose text
comes from C (`jni/native-lib.c`, compiled for ARM64, formatting with
`snprintf` and logging with `__android_log_print`):

    make demo                          # build/jni-demo.apk
    ./dexvm --apk build/jni-demo.apk

## Building and testing

    make            # ./dexvm
    make test       # tests/*.java: javac, then d8 into dex; runs each on the
                    # real JVM and on dexvm, the output must be the same

`make` also builds `framework.dex`. Both need a JDK and the Android SDK
(`d8`, `android.jar`, see the Makefile), zlib, SDL2, cairo and fontconfig.

A test with a C file (`tests/JniTest.java` + `tests/JniTest.c`) tests JNI: the
C file is compiled twice, for the PC (the real JVM loads it) and for ARM64
(dexvm runs it in arm64emu), and both must print the same. The ARM64 build
needs clang and lld, but no Android NDK: the test uses JNI only, no C library
(`tests/arm64-include/stdio.h` stands in for the one header `jni.h` includes).

## Running

    ./dexvm --apk app.apk

starts the app's launcher activity in a window (Esc or closing it quits).
With test steps after the APK there is no window: it prints the view tree,
runs a second of frames, then the steps: `click:btn_1` (the view with that id),
`tap:x,y` and `press:x,y` (touches, in window pixels), `wait:300` (300 ms of
frames), `tree` (the view tree again), `png:file.png` (the current picture),
`type:text` (typed into the focused view), `key:del` and `key:enter`:

    ./dexvm --apk example.apk click:btn_1 wait:200 tree png:after.png

Or, for plain Java code:

    ./dexvm file.dex [more.dex ...] pkg.Class [method]

Runs `main(String[])`, or a static method without arguments. Several dex
files can be given: classes are looked up in all of them (for example the
app's `classes.dex` plus a small test harness).

When a program needs something the VM does not have yet, it stops with
`dexvm: not implemented: ...`, naming the class, method or field to add.

## Files

| File | What |
|---|---|
| `dex.c` | reading the dex file format |
| `vm.c` | classes (loading, linking, initialization), objects, arrays, strings, exceptions |
| `interp.c` | the bytecode interpreter |
| `jlang.c` | the Java classes written in C |
| `android.c`, `apk.c` | the framework's C parts; reading APKs (zip) |
| `gfx.c` | drawing (cairo), text, the window (SDL2) |
| `jni.c` | JNI: native libraries in arm64emu (`jninames.h`: the JNI table's slots, from `tools/jninames.py`) |
| `demo/jni-app` | a demo app with native code (`make demo`) |
| `framework/src` | the Android framework, in Java |
| `main.c` | the command line |
| `vm.h` | shared definitions |

## License

GPL v3, like rbxrt and arm64emu.
