package android.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.Rect;

/** Drawables stacked on each other, the first at the bottom; each may be inset. */
public class LayerDrawable extends Drawable implements Drawable.Callback {
    private Drawable[] layers;
    private int[] ids, insetL, insetT, insetR, insetB;

    public LayerDrawable(Drawable[] layers) {
        this.layers = layers.clone();
        int n = layers.length;
        ids = new int[n]; insetL = new int[n]; insetT = new int[n]; insetR = new int[n]; insetB = new int[n];
        for (Drawable d : this.layers) if (d != null) d.setCallback(this);
    }

    public int getNumberOfLayers() { return layers.length; }
    public Drawable getDrawable(int i) { return layers[i]; }
    public void setId(int i, int id) { ids[i] = id; }
    public int getId(int i) { return ids[i]; }

    public Drawable findDrawableByLayerId(int id) {
        for (int i = layers.length - 1; i >= 0; i--) if (ids[i] == id) return layers[i];
        return null;
    }

    public boolean setDrawableByLayerId(int id, Drawable d) {
        for (int i = 0; i < layers.length; i++)
            if (ids[i] == id) {
                layers[i] = d;
                if (d != null) { d.setCallback(this); placeLayer(i); }
                invalidateSelf();
                return true;
            }
        return false;
    }

    public void setDrawable(int i, Drawable d) {
        layers[i] = d;
        if (d != null) { d.setCallback(this); placeLayer(i); }
        invalidateSelf();
    }

    public void setLayerInset(int i, int l, int t, int r, int b) {
        insetL[i] = l; insetT[i] = t; insetR[i] = r; insetB[i] = b;
        placeLayer(i);
    }

    private void placeLayer(int i) {
        Rect b = getBounds();
        if (layers[i] != null) layers[i].setBounds(b.left + insetL[i], b.top + insetT[i], b.right - insetR[i], b.bottom - insetB[i]);
    }

    @Override protected void onBoundsChange(Rect bounds) {
        for (int i = 0; i < layers.length; i++) placeLayer(i);
    }

    @Override public void draw(Canvas canvas) {
        for (Drawable d : layers) if (d != null) d.draw(canvas);
    }

    @Override public boolean isStateful() {
        for (Drawable d : layers) if (d != null && d.isStateful()) return true;
        return false;
    }

    @Override protected boolean onStateChange(int[] state) {
        boolean changed = false;
        for (Drawable d : layers) if (d != null && d.isStateful()) changed |= d.setState(state);
        return changed;
    }

    @Override protected boolean onLevelChange(int level) {
        boolean changed = false;
        for (Drawable d : layers) if (d != null) changed |= d.setLevel(level);
        return changed;
    }

    @Override public int getIntrinsicWidth() {
        int w = -1;
        for (int i = 0; i < layers.length; i++)
            if (layers[i] != null) w = Math.max(w, layers[i].getIntrinsicWidth() + insetL[i] + insetR[i]);
        return w;
    }

    @Override public int getIntrinsicHeight() {
        int h = -1;
        for (int i = 0; i < layers.length; i++)
            if (layers[i] != null) h = Math.max(h, layers[i].getIntrinsicHeight() + insetT[i] + insetB[i]);
        return h;
    }

    @Override public boolean getPadding(Rect padding) {
        padding.set(0, 0, 0, 0);
        Rect p = new Rect();
        boolean any = false;
        for (Drawable d : layers)
            if (d != null && d.getPadding(p)) {
                padding.left = Math.max(padding.left, p.left); padding.top = Math.max(padding.top, p.top);
                padding.right = Math.max(padding.right, p.right); padding.bottom = Math.max(padding.bottom, p.bottom);
                any = true;
            }
        return any;
    }

    @Override public void setAlpha(int alpha) { for (Drawable d : layers) if (d != null) d.setAlpha(alpha); }

    // Drawable.Callback: a layer that changes redraws the whole stack
    public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
    public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }
}
