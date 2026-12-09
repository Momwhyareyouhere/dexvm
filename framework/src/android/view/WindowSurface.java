package android.view;

import android.graphics.Canvas;

/** The window on the desktop that shows the app (SDL2, in gfx.c). */
public final class WindowSurface {
    public static final int QUIT = 0, PRESS = 1, MOVE = 2, RELEASE = 3;
    public static final int TEXT = 4, KEY = 5;      // a typed UTF-16 unit / a KeyEvent key code, in the low bits

    private static native boolean nOpen(int width, int height, String title);
    private static native void nPresent(long target);
    private static native long nPoll();

    public static boolean open(int width, int height, String title) { return nOpen(width, height, title); }
    public static void present(Canvas canvas) { nPresent(canvas.nativeTarget()); }
    /** The next input event (type << 40 | x << 20 | y), or -1 if there is none. */
    public static long poll() { return nPoll(); }
}
