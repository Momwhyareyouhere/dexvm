package android.view;

import android.content.Context;

/** Touch and timing limits for the UI (the usual Android values, scaled for the screen density). */
public class ViewConfiguration {
    private final float density;

    private ViewConfiguration(float density) { this.density = density; }

    public static ViewConfiguration get(Context context) {
        return new ViewConfiguration(context.getResources().getDisplayMetrics().density);
    }

    private int dp(int v) { return (int) (v * density + 0.5f); }

    public int getScaledTouchSlop() { return dp(8); }
    public int getScaledPagingTouchSlop() { return dp(16); }
    public int getScaledDoubleTapSlop() { return dp(100); }
    public int getScaledWindowTouchSlop() { return dp(16); }
    public int getScaledMinimumFlingVelocity() { return dp(50); }
    public int getScaledMaximumFlingVelocity() { return dp(8000); }
    public int getScaledOverscrollDistance() { return 0; }
    public int getScaledOverflingDistance() { return dp(6); }
    public int getScaledEdgeSlop() { return dp(12); }
    public int getScaledFadingEdgeLength() { return dp(12); }
    public int getScaledScrollBarSize() { return dp(4); }
    public int getScaledHoverSlop() { return dp(4); }
    public float getScaledHorizontalScrollFactor() { return dp(64); }
    public float getScaledVerticalScrollFactor() { return dp(64); }
    public boolean hasPermanentMenuKey() { return false; }

    public static int getTouchSlop() { return 8; }
    public static int getTapTimeout() { return 100; }
    public static int getJumpTapTimeout() { return 500; }
    public static int getLongPressTimeout() { return 500; }
    public static int getDoubleTapTimeout() { return 300; }
    public static int getPressedStateDuration() { return 64; }
    public static int getKeyRepeatTimeout() { return 500; }
    public static int getKeyRepeatDelay() { return 50; }
    public static int getScrollBarFadeDuration() { return 250; }
    public static int getScrollDefaultDelay() { return 300; }
    public static long getZoomControlsTimeout() { return 3000; }
    public static long getGlobalActionKeyTimeout() { return 500; }
    public static int getMinimumFlingVelocity() { return 50; }
    public static int getMaximumFlingVelocity() { return 8000; }
    public static float getScrollFriction() { return 0.015f; }
}
