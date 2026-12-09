package android.graphics.drawable;

import android.content.res.BinaryXml;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import java.util.ArrayList;

public abstract class Drawable {
    private final Rect bounds = new Rect();
    private int[] state = new int[0];

    public abstract void draw(Canvas canvas);

    public void setBounds(int l, int t, int r, int b) {
        if (bounds.left != l || bounds.top != t || bounds.right != r || bounds.bottom != b) {
            bounds.set(l, t, r, b);
            onBoundsChange(bounds);
        }
    }
    public void setBounds(Rect r) { setBounds(r.left, r.top, r.right, r.bottom); }
    public final Rect getBounds() { return bounds; }
    protected void onBoundsChange(Rect bounds) { }

    public boolean setState(int[] stateSet) {
        state = stateSet;
        return onStateChange(stateSet);
    }
    public int[] getState() { return state; }
    protected boolean onStateChange(int[] state) { return false; }
    public boolean isStateful() { return false; }

    public int getIntrinsicWidth() { return -1; }
    public int getIntrinsicHeight() { return -1; }
    public int getMinimumWidth() { return Math.max(0, getIntrinsicWidth()); }
    public int getMinimumHeight() { return Math.max(0, getIntrinsicHeight()); }
    public boolean getPadding(Rect padding) { padding.set(0, 0, 0, 0); return false; }
    public void setAlpha(int alpha) { }
    public int getAlpha() { return 0xff; }
    public int getOpacity() { return -3; }   // PixelFormat.TRANSLUCENT

    /** Told when a drawable wants to be redrawn (views set themselves). */
    public interface Callback {
        void invalidateDrawable(Drawable who);
        void scheduleDrawable(Drawable who, Runnable what, long when);
        void unscheduleDrawable(Drawable who, Runnable what);
    }

    /** What drawables made from the same resource share; newDrawable makes another. */
    public static abstract class ConstantState {
        public abstract Drawable newDrawable();
        public Drawable newDrawable(Resources res) { return newDrawable(); }
        public Drawable newDrawable(Resources res, Resources.Theme theme) { return newDrawable(res); }
        public abstract int getChangingConfigurations();
        public boolean canApplyTheme() { return false; }
    }

    private Callback callback;
    private int level;
    private boolean visible = true;
    /**
     * A color as it shows through this drawable's color filter or tint: with
     * SRC_IN or SRC_ATOP (AppCompat's tinting) the shape takes the filter's
     * color and keeps its own alpha. Other modes are not applied yet.
     */
    protected int filtered(int color) {
        int c;
        if (colorFilter instanceof android.graphics.PorterDuffColorFilter) {
            android.graphics.PorterDuffColorFilter f = (android.graphics.PorterDuffColorFilter) colorFilter;
            if (f.getMode() != android.graphics.PorterDuff.Mode.SRC_IN && f.getMode() != android.graphics.PorterDuff.Mode.SRC_ATOP) return color;
            c = f.getColor();
        } else if (tint != null) {
            c = tint.getColorForState(getState(), tint.getDefaultColor());
        } else return color;
        int alpha = (color >>> 24) * (c >>> 24) / 255;
        return (alpha << 24) | (c & 0xffffff);
    }

    // tint and color filter: applied by drawables that use filtered()
    private android.content.res.ColorStateList tint;
    private android.graphics.PorterDuff.Mode tintMode;
    private android.graphics.ColorFilter colorFilter;

    public final void setCallback(Callback cb) { callback = cb; }
    public Callback getCallback() { return callback; }
    public void invalidateSelf() { if (callback != null) callback.invalidateDrawable(this); }
    public void scheduleSelf(Runnable what, long when) { if (callback != null) callback.scheduleDrawable(this, what, when); }
    public void unscheduleSelf(Runnable what) { if (callback != null) callback.unscheduleDrawable(this, what); }

    public Drawable mutate() { return this; }
    public ConstantState getConstantState() { return null; }
    public Drawable getCurrent() { return this; }
    public int getChangingConfigurations() { return 0; }
    public void setChangingConfigurations(int configs) { }

    public final boolean setLevel(int level) {
        if (this.level == level) return false;
        this.level = level;
        return onLevelChange(level);
    }
    public final int getLevel() { return level; }
    protected boolean onLevelChange(int level) { return false; }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = this.visible != visible;
        this.visible = visible;
        return changed;
    }
    public final boolean isVisible() { return visible; }

    public void setTint(int color) { setTintList(android.content.res.ColorStateList.valueOf(color)); }
    public void setTintList(android.content.res.ColorStateList tint) { this.tint = tint; }
    public void setTintMode(android.graphics.PorterDuff.Mode mode) { tintMode = mode; }
    public void setColorFilter(android.graphics.ColorFilter cf) { colorFilter = cf; }
    public void setColorFilter(int color, android.graphics.PorterDuff.Mode mode) {
        setColorFilter(new android.graphics.PorterDuffColorFilter(color, mode));
    }
    public void clearColorFilter() { colorFilter = null; }
    public android.graphics.ColorFilter getColorFilter() { return colorFilter; }

    public void jumpToCurrentState() { }
    public void setDither(boolean dither) { }
    public void setFilterBitmap(boolean filter) { }
    public void setAutoMirrored(boolean mirrored) { }
    public boolean isAutoMirrored() { return false; }
    public int getLayoutDirection() { return 0; }
    public boolean setLayoutDirection(int dir) { return false; }
    public void setHotspot(float x, float y) { }
    public void setHotspotBounds(int l, int t, int r, int b) { }
    public void copyBounds(Rect out) { out.set(bounds); }
    public Rect copyBounds() { return new Rect(bounds); }
    public boolean canApplyTheme() { return false; }
    public void applyTheme(Resources.Theme t) { }
    public void inflate(Resources r, org.xmlpull.v1.XmlPullParser parser, android.util.AttributeSet attrs, Resources.Theme theme) { }
    public void inflate(Resources r, org.xmlpull.v1.XmlPullParser parser, android.util.AttributeSet attrs) { inflate(r, parser, attrs, null); }

    /** A drawable from a compiled XML file: <selector>, <shape>, <inset>, <layer-list>, <transition> or <color>. */
    public static Drawable createFromXml(Resources res, BinaryXml x) {
        int t;
        while ((t = x.next()) != BinaryXml.START_TAG && t != BinaryXml.END_DOCUMENT) { }
        if (t != BinaryXml.START_TAG) return null;
        return inflate(res, x);
    }

    /** The element the parser is on (a start tag), up to its end tag. */
    static Drawable inflate(Resources res, BinaryXml x) {
        String name = x.getName();
        int depth = x.getDepth();
        if (name.equals("selector")) {
            StateListDrawable list = new StateListDrawable();
            int t;
            while ((t = x.next()) != BinaryXml.END_DOCUMENT && !(t == BinaryXml.END_TAG && x.getDepth() <= depth)) {
                if (t != BinaryXml.START_TAG || !x.getName().equals("item")) continue;
                // the states: attributes like state_pressed=true (+id) or false (-id)
                ArrayList<Integer> states = new ArrayList<Integer>();
                Drawable d = null;
                for (int a = 0; a < x.getAttributeCount(); a++) {
                    String an = x.getAttributeName(a);
                    if (an.startsWith("state_")) {
                        int id = x.getAttributeNameResource(a);
                        states.add(Integer.valueOf(x.getAttributeData(a) != 0 ? id : -id));
                    } else if (an.equals("drawable")) {
                        d = res.getDrawable(x.getAttributeData(a));
                    }
                }
                int itemDepth = x.getDepth();
                while ((t = x.next()) != BinaryXml.END_DOCUMENT && !(t == BinaryXml.END_TAG && x.getDepth() <= itemDepth))
                    if (t == BinaryXml.START_TAG && d == null) d = inflate(res, x);
                int[] set = new int[states.size()];
                for (int i = 0; i < set.length; i++) set[i] = states.get(i).intValue();
                if (d != null) list.addState(set, d);
            }
            return list;
        }
        if (name.equals("shape")) {
            GradientDrawable g = new GradientDrawable();
            int a = x.indexOf(BinaryXml.ANDROID, "shape");
            if (a >= 0) g.setShape(x.getAttributeData(a));
            int t;
            while ((t = x.next()) != BinaryXml.END_DOCUMENT && !(t == BinaryXml.END_TAG && x.getDepth() <= depth)) {
                if (t != BinaryXml.START_TAG) continue;
                if (x.getName().equals("solid")) {
                    int c = x.indexOf(BinaryXml.ANDROID, "color");
                    if (c >= 0) g.setColor(colorOf(res, x, c));
                } else if (x.getName().equals("corners")) {
                    int r = x.indexOf(BinaryXml.ANDROID, "radius");
                    if (r >= 0) g.setCornerRadius(dimOf(res, x, r));
                } else if (x.getName().equals("padding")) {
                    g.setPadding(dimAttr(res, x, "left"), dimAttr(res, x, "top"), dimAttr(res, x, "right"), dimAttr(res, x, "bottom"));
                } else if (x.getName().equals("stroke")) {
                    int c = x.indexOf(BinaryXml.ANDROID, "color");
                    g.setStroke(dimAttr(res, x, "width"), c >= 0 ? colorOf(res, x, c) : 0);
                } else if (x.getName().equals("size")) {
                    g.setSize(dimAttr(res, x, "width"), dimAttr(res, x, "height"));
                }
            }
            return g;
        }
        if (name.equals("inset")) {
            int all = dimAttr(res, x, "inset");
            int l = x.indexOf(BinaryXml.ANDROID, "insetLeft") >= 0 ? dimAttr(res, x, "insetLeft") : all;
            int tp = x.indexOf(BinaryXml.ANDROID, "insetTop") >= 0 ? dimAttr(res, x, "insetTop") : all;
            int r = x.indexOf(BinaryXml.ANDROID, "insetRight") >= 0 ? dimAttr(res, x, "insetRight") : all;
            int b = x.indexOf(BinaryXml.ANDROID, "insetBottom") >= 0 ? dimAttr(res, x, "insetBottom") : all;
            Drawable inner = null;
            int d = x.indexOf(BinaryXml.ANDROID, "drawable");
            if (d >= 0) inner = res.getDrawable(x.getAttributeData(d));
            int t;
            while ((t = x.next()) != BinaryXml.END_DOCUMENT && !(t == BinaryXml.END_TAG && x.getDepth() <= depth))
                if (t == BinaryXml.START_TAG && inner == null) inner = inflate(res, x);
            return new InsetDrawable(inner, l, tp, r, b);
        }
        if (name.equals("color")) {
            int c = x.indexOf(BinaryXml.ANDROID, "color");
            return new ColorDrawable(c >= 0 ? colorOf(res, x, c) : Color.TRANSPARENT);
        }
        if (name.equals("transition") || name.equals("layer-list")) {
            ArrayList<Drawable> layers = new ArrayList<Drawable>();
            ArrayList<int[]> insets = new ArrayList<int[]>();
            ArrayList<Integer> ids = new ArrayList<Integer>();
            int t;
            while ((t = x.next()) != BinaryXml.END_DOCUMENT && !(t == BinaryXml.END_TAG && x.getDepth() <= depth)) {
                if (t != BinaryXml.START_TAG || !x.getName().equals("item")) continue;
                Drawable d = null;
                int a = x.indexOf(BinaryXml.ANDROID, "drawable");
                if (a >= 0) d = res.getDrawable(x.getAttributeData(a));
                int idAttr = x.indexOf(BinaryXml.ANDROID, "id");
                ids.add(idAttr >= 0 ? x.getAttributeData(idAttr) : 0);
                insets.add(new int[] {dimAttr(res, x, "left"), dimAttr(res, x, "top"), dimAttr(res, x, "right"), dimAttr(res, x, "bottom")});
                int itemDepth = x.getDepth();
                while ((t = x.next()) != BinaryXml.END_DOCUMENT && !(t == BinaryXml.END_TAG && x.getDepth() <= itemDepth))
                    if (t == BinaryXml.START_TAG && d == null) d = inflate(res, x);
                layers.add(d);
            }
            Drawable[] arr = layers.toArray(new Drawable[0]);
            LayerDrawable l = name.equals("transition") ? new TransitionDrawable(arr) : new LayerDrawable(arr);
            for (int i = 0; i < arr.length; i++) {
                int[] in = insets.get(i);
                l.setLayerInset(i, in[0], in[1], in[2], in[3]);
                l.setId(i, ids.get(i));
            }
            return l;
        }
        // a kind this framework cannot draw yet: draw nothing rather than stop the app
        System.err.println("dexvm: drawable XML <" + name + "> is not supported yet, drawing nothing");
        skip(x, depth);
        return new ColorDrawable(Color.TRANSPARENT);
    }

    private static void skip(BinaryXml x, int depth) {
        int t;
        while ((t = x.next()) != BinaryXml.END_DOCUMENT && !(t == BinaryXml.END_TAG && x.getDepth() <= depth)) { }
    }

    /** A size attribute in pixels: a dimension, or a reference to one (@dimen/...); 0 if absent. */
    private static int dimAttr(Resources res, BinaryXml x, String attr) {
        int a = x.indexOf(BinaryXml.ANDROID, attr);
        return a < 0 ? 0 : Math.round(dimOf(res, x, a));
    }

    private static float dimOf(Resources res, BinaryXml x, int a) {
        int type = x.getAttributeType(a);
        if (type == android.util.TypedValue.TYPE_REFERENCE) return res.getDimension(x.getAttributeData(a));
        if (type == android.util.TypedValue.TYPE_DIMENSION) return android.util.TypedValue.complexToDimension(x.getAttributeData(a), res.getDisplayMetrics());
        return x.getAttributeData(a);
    }

    private static int colorOf(Resources res, BinaryXml x, int a) {
        int type = x.getAttributeType(a);
        if (type == android.util.TypedValue.TYPE_REFERENCE) return res.getColor(x.getAttributeData(a));
        return x.getAttributeData(a);
    }

    /** An image file (PNG): drawing images comes with step 3. */
    public static Drawable createFromFile(String path) { return new ColorDrawable(Color.TRANSPARENT); }
}
