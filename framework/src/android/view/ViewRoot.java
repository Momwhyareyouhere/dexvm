package android.view;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.CompoundButton;
import android.widget.TextView;

/**
 * The top of a window's view tree: each frame it runs posted work and
 * animations, then measures and lays out the tree if needed, then draws it.
 */
public final class ViewRoot implements ViewParent {
    private final View view;
    private final int width, height;
    private boolean layoutRequested = true, dirty = true;

    public ViewRoot(View view, int width, int height) {
        this.view = view;
        this.width = width;
        this.height = height;
        view.mParent = this;
        view.dispatchAttachedToWindow();
    }

    public ViewParent getParent() { return null; }
    public void requestLayout() { layoutRequested = true; }
    public void invalidate() { dirty = true; }
    public View getView() { return view; }

    /** One frame; true if something was drawn. */
    public boolean doFrame(Canvas canvas) {
        Looper.runDue();
        ValueAnimator.doFrame(SystemClock.uptimeMillis());
        if (layoutRequested || view.mLayoutRequested) {
            layoutRequested = false;
            view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            view.layout(0, 0, width, height);
        }
        if (!dirty) return false;
        dirty = false;
        view.draw(canvas);
        return true;
    }

    private long downTime;
    private View focused;

    /** The view that gets the keyboard (View.requestFocus). */
    void setFocus(View v) {
        if (focused == v) return;
        View old = focused;
        focused = v;
        if (old != null) old.setFocusedInternal(false);
        if (v != null) v.setFocusedInternal(true);
    }
    public View getFocusedView() { return focused; }

    /** Typed text from the window (or a test step) for the focused view. */
    public void dispatchText(String text) { if (focused != null) focused.onTextInput(text); }
    /** A key that is not text (KeyEvent.KEYCODE_DEL, KEYCODE_ENTER) for the focused view. */
    public void dispatchKey(int keyCode) {
        if (focused != null) focused.onKeyDown(keyCode, new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
    }

    /** A touch from the window (or a test step) at x, y in window pixels. */
    public void dispatchTouch(int action, float x, float y) {
        long now = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) downTime = now;
        view.dispatchTouchEvent(MotionEvent.obtain(downTime, now, action, x, y, 0));
    }

    /** The view tree as text: class, id, place on screen and state. */
    public static String describe(View v) {
        StringBuilder sb = new StringBuilder();
        describe(v, "", sb);
        return sb.toString();
    }

    private static void describe(View v, String indent, StringBuilder sb) {
        int[] at = new int[2];
        v.getLocationInWindow(at);
        sb.append(indent).append(v.getClass().getSimpleName());
        if (v.getId() != View.NO_ID) {
            String name = v.getResources().getResourceName(v.getId());
            sb.append(" #").append(name.startsWith("id/") ? name.substring(3) : name);
        }
        sb.append("  [").append(at[0]).append(',').append(at[1]).append(" ").append(v.getWidth()).append('x').append(v.getHeight()).append(']');
        if (v.getVisibility() == View.INVISIBLE) sb.append(" invisible");
        if (v.getVisibility() == View.GONE) sb.append(" gone");
        if (v instanceof TextView) sb.append(" \"").append(((TextView) v).getText()).append('"');
        if (v instanceof CompoundButton) sb.append(((CompoundButton) v).isChecked() ? " checked" : " unchecked");
        if (v.isFocused()) sb.append(" focused");
        if (v.getScaleX() != 1 || v.getScaleY() != 1) sb.append(" scale=").append(v.getScaleX()).append(',').append(v.getScaleY());
        sb.append('\n');
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) describe(g.getChildAt(i), indent + "  ", sb);
        }
    }
}
