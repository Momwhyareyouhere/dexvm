package android.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.Rect;

/** Another drawable, drawn smaller than its bounds by the insets; the insets add to its padding. */
public class InsetDrawable extends Drawable implements Drawable.Callback {
    private final Drawable inner;
    private final int left, top, right, bottom;

    public InsetDrawable(Drawable d, int inset) { this(d, inset, inset, inset, inset); }
    public InsetDrawable(Drawable d, int l, int t, int r, int b) {
        inner = d;
        left = l; top = t; right = r; bottom = b;
        if (d != null) d.setCallback(this);
    }

    public Drawable getDrawable() { return inner; }

    @Override protected void onBoundsChange(Rect b) {
        if (inner != null) inner.setBounds(b.left + left, b.top + top, b.right - right, b.bottom - bottom);
    }

    @Override public void draw(Canvas canvas) { if (inner != null) inner.draw(canvas); }

    @Override public boolean getPadding(Rect p) {
        boolean has = inner != null && inner.getPadding(p);
        if (!has) p.set(0, 0, 0, 0);
        p.left += left; p.top += top; p.right += right; p.bottom += bottom;
        return true;
    }

    @Override public int getIntrinsicWidth() { return inner == null || inner.getIntrinsicWidth() < 0 ? -1 : inner.getIntrinsicWidth() + left + right; }
    @Override public int getIntrinsicHeight() { return inner == null || inner.getIntrinsicHeight() < 0 ? -1 : inner.getIntrinsicHeight() + top + bottom; }
    @Override public boolean isStateful() { return inner != null && inner.isStateful(); }
    @Override protected boolean onStateChange(int[] state) { return inner != null && inner.setState(state); }

    // the tint and filter go to the drawable inside, which does the drawing
    @Override public void setColorFilter(android.graphics.ColorFilter cf) { super.setColorFilter(cf); if (inner != null) inner.setColorFilter(cf); }
    @Override public void setTintList(android.content.res.ColorStateList t) { super.setTintList(t); if (inner != null) inner.setTintList(t); }
    @Override public void clearColorFilter() { super.clearColorFilter(); if (inner != null) inner.clearColorFilter(); }

    public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
    public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }
}
