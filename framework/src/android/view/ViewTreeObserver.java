package android.view;

import java.util.ArrayList;

/** Listeners for things that happen to a whole view tree (layout, drawing, focus). */
public final class ViewTreeObserver {
    public interface OnGlobalLayoutListener { void onGlobalLayout(); }
    public interface OnPreDrawListener { boolean onPreDraw(); }
    public interface OnScrollChangedListener { void onScrollChanged(); }
    public interface OnGlobalFocusChangeListener { void onGlobalFocusChanged(View oldFocus, View newFocus); }
    public interface OnTouchModeChangeListener { void onTouchModeChanged(boolean isInTouchMode); }
    public interface OnDrawListener { void onDraw(); }

    private final ArrayList<OnGlobalLayoutListener> layout = new ArrayList<OnGlobalLayoutListener>();
    private final ArrayList<OnPreDrawListener> preDraw = new ArrayList<OnPreDrawListener>();

    public boolean isAlive() { return true; }
    public void addOnGlobalLayoutListener(OnGlobalLayoutListener l) { layout.add(l); }
    public void removeOnGlobalLayoutListener(OnGlobalLayoutListener l) { layout.remove(l); }
    public void removeGlobalOnLayoutListener(OnGlobalLayoutListener l) { layout.remove(l); }
    public void addOnPreDrawListener(OnPreDrawListener l) { preDraw.add(l); }
    public void removeOnPreDrawListener(OnPreDrawListener l) { preDraw.remove(l); }
    public void addOnScrollChangedListener(OnScrollChangedListener l) { }
    public void removeOnScrollChangedListener(OnScrollChangedListener l) { }
    public void addOnGlobalFocusChangeListener(OnGlobalFocusChangeListener l) { }
    public void removeOnGlobalFocusChangeListener(OnGlobalFocusChangeListener l) { }
    public void addOnTouchModeChangeListener(OnTouchModeChangeListener l) { }
    public void removeOnTouchModeChangeListener(OnTouchModeChangeListener l) { }
    public void addOnDrawListener(OnDrawListener l) { }
    public void removeOnDrawListener(OnDrawListener l) { }

    /** After a layout pass. */
    public void dispatchOnGlobalLayout() {
        for (Object l : layout.toArray()) ((OnGlobalLayoutListener) l).onGlobalLayout();
    }

    /** Before drawing: false from any listener cancels this frame's draw. */
    public boolean dispatchOnPreDraw() {
        boolean draw = true;
        for (Object l : preDraw.toArray()) draw &= ((OnPreDrawListener) l).onPreDraw();
        return draw;
    }
}
