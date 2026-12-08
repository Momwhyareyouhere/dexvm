# dexvm

A virtual machine for Android's Dalvik bytecode (`classes.dex`), written in C,
with a small Android framework of its own. The goal: run a small Java-only
Android app (`example.apk`, a "circle reveal" UI demo) without Android.

## Status

| Step | What | Status |
|---|---|---|
| 1 | Dex interpreter + the basic Java classes | done |
| 2 | Mini Android framework without graphics (Activity, Views, layouts, resources) | done |
| 3 | Window and drawing | done |
| 4 | Input and animation | done |

## The framework

Like real Android, the framework is Java: `framework/src` holds the
`android.*` classes, compiled into `framework.dex` and run by dexvm like the
app itself. Only what must be C is C (`android.c`, `apk.c`): reading files
from the APK, creating objects by class name, the clock.

What it has: `Activity` and the start-up from the manifest (`ActivityThread`),
a window (SDL2) and drawing (`Canvas` on cairo, in `gfx.c`; text in the system's
sans-serif via fontconfig, regular or light), touch input (`MotionEvent`,
pressed states, clicks),
resources (`resources.arsc`, binary XML layouts and drawables), `LayoutInflater`,
`View`/`ViewGroup` with Android's measuring rules, `FrameLayout`, `LinearLayout`
(with weights), `TextView`, `Button`, `CheckBox`, `Paint`/`Path`/`Matrix`,
drawables (`ColorDrawable`, `ShapeDrawable`, `<shape>`, `<selector>`), animators
(`ValueAnimator`, `ObjectAnimator`, `view.animate()`), posted `Runnable`s.

It imitates a 480x800 phone at 240 dpi (1.5 pixels per dp) running Android 4.4
with the Holo Light theme. Not there: images (PNG drawables), themes and styles
from the app (Holo's look is built in), scrolling, keyboards, menus.

Step 1 covers all Dalvik opcodes (0x00-0xe2 without the Android 8+ invoke-custom /
invoke-polymorphic), class loading and static initialization from dex files,
virtual and interface calls, exceptions with try/catch/finally, arrays
(also multi-dimensional) and strings (UTF-16, like Java). Built in, in C:
`java.lang` (Object, Class, String, StringBuilder, System, Math, the number
boxes, the exception classes), `java.io.PrintStream`, `java.util.ArrayList`.

There is no garbage collector yet: nothing is ever freed.

## Building and testing

    make            # ./dexvm
    make test       # tests/*.java: javac, then d8 into dex; runs each on the
                    # real JVM and on dexvm, the output must be the same

`make` also builds `framework.dex`. Both need a JDK and the Android SDK
(`d8`, `android.jar`, see the Makefile), zlib, SDL2, cairo and fontconfig.

## Running

    ./dexvm --apk app.apk

starts the app's launcher activity in a window (Esc or closing it quits).
With test steps after the APK there is no window: it prints the view tree,
runs a second of frames, then the steps: `click:btn_1` (the view with that id),
`tap:x,y` and `press:x,y` (touches, in window pixels), `wait:300` (300 ms of
frames), `tree` (the view tree again), `png:file.png` (the current picture):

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
| `framework/src` | the Android framework, in Java |
| `main.c` | the command line |
| `vm.h` | shared definitions |

## License

GPL v3, like rbxrt and arm64emu.
