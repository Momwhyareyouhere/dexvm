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
    /** Who hears the keys no view used: the activity. */
    public interface KeyTarget {
        boolean dispatchKeyEvent(KeyEvent event);
        boolean onKeyDown(int keyCode, KeyEvent event);
        boolean onKeyUp(int keyCode, KeyEvent event);
    }
    private KeyTarget keyTarget;
    public void setKeyTarget(KeyTarget t) { keyTarget = t; }

    /**
     * A key that is not text (KeyEvent.KEYCODE_...), in Android's order: the
     * activity's dispatchKeyEvent, the focused view, the activity's onKeyDown,
     * and last the arrows move the focus. Then the key goes up (onKeyUp: Back).
     */
    public void dispatchKey(int keyCode) {
        if (focused != null && !inThisWindow(focused)) setFocus(null);   // taken out of the window: no focus (as Android)
        KeyEvent down = new KeyEvent(KeyEvent.ACTION_DOWN, keyCode);
        boolean used = keyTarget != null && keyTarget.dispatchKeyEvent(down);
        if (!used && focused != null) used = focused.onKeyDown(keyCode, down);
        if (!used && keyTarget != null) used = keyTarget.onKeyDown(keyCode, down);
        if (!used) used = moveFocus(keyCode);
        KeyEvent up = new KeyEvent(KeyEvent.ACTION_UP, keyCode);
        if (keyTarget != null && !keyTarget.dispatchKeyEvent(up)) keyTarget.onKeyUp(keyCode, up);
    }

    private boolean inThisWindow(View v) {
        Object p = v;
        while (p instanceof View) {
            if (((View) p).getVisibility() != View.VISIBLE) return false;
            p = ((View) p).getParent();
        }
        return p == this;
    }

    /** The arrows: the focus goes to the nearest focusable view that way (its centre must lie that way). */
    private boolean moveFocus(int keyCode) {
        int dx = 0, dy = 0;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT: dx = -1; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dx = 1; break;
            case KeyEvent.KEYCODE_DPAD_UP: dy = -1; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: dy = 1; break;
            default: return false;
        }
        java.util.ArrayList<View> all = new java.util.ArrayList<View>();
        collectFocusable(view, all);
        if (all.isEmpty()) return false;
        if (focused == null || !all.contains(focused)) return all.get(0).requestFocus();
        float[] from = centre(focused);
        View best = null;
        float bestScore = Float.MAX_VALUE;
        for (View v : all) {
            if (v == focused) continue;
            float[] c = centre(v);
            float along = (c[0] - from[0]) * dx + (c[1] - from[1]) * dy;            // how far that way
            float across = Math.abs((c[0] - from[0]) * dy) + Math.abs((c[1] - from[1]) * dx);
            if (along <= 0) continue;
            float score = along + 2 * across;                                       // straight on is best
            if (score < bestScore) { bestScore = score; best = v; }
        }
        return best != null && best.requestFocus();
    }

    private static void collectFocusable(View v, java.util.ArrayList<View> out) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v.isFocusable() && v.isEnabled()) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectFocusable(g.getChildAt(i), out);
        }
    }

    private static float[] centre(View v) {
        int[] at = new int[2];
        v.getLocationInWindow(at);
        return new float[] {at[0] + v.getWidth() / 2f, at[1] + v.getHeight() / 2f};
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
