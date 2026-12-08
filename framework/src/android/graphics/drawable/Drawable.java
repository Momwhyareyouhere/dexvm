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
    public int getOpacity() { return -3; }   // PixelFormat.TRANSLUCENT

    /** A drawable from a compiled XML file: <selector>, <shape> or <color>. */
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
            while ((t = x.next()) != BinaryXml.END_DOCUMENT && !(t == BinaryXml.END_TAG && x.getDepth() < depth)) {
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
                while ((t = x.next()) != BinaryXml.END_DOCUMENT && !(t == BinaryXml.END_TAG && x.getDepth() < itemDepth))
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
            while ((t = x.next()) != BinaryXml.END_DOCUMENT && !(t == BinaryXml.END_TAG && x.getDepth() < depth)) {
                if (t != BinaryXml.START_TAG) continue;
                if (x.getName().equals("solid")) {
                    int c = x.indexOf(BinaryXml.ANDROID, "color");
                    if (c >= 0) g.setColor(colorOf(res, x, c));
                } else if (x.getName().equals("corners")) {
                    int r = x.indexOf(BinaryXml.ANDROID, "radius");
                    if (r >= 0) g.setCornerRadius(android.util.TypedValue.complexToDimension(x.getAttributeData(r), res.getDisplayMetrics()));
                }
            }
            return g;
        }
        if (name.equals("color")) {
            int c = x.indexOf(BinaryXml.ANDROID, "color");
            return new ColorDrawable(c >= 0 ? colorOf(res, x, c) : Color.TRANSPARENT);
        }
        throw new RuntimeException("drawable XML <" + name + "> is not supported yet");
    }

    private static int colorOf(Resources res, BinaryXml x, int a) {
        int type = x.getAttributeType(a);
        if (type == android.util.TypedValue.TYPE_REFERENCE) return res.getColor(x.getAttributeData(a));
        return x.getAttributeData(a);
    }

    /** An image file (PNG): drawing images comes with step 3. */
    public static Drawable createFromFile(String path) { return new ColorDrawable(Color.TRANSPARENT); }
}
