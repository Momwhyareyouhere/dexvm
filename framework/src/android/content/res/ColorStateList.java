package android.content.res;

import android.util.TypedValue;

/**
 * Colors for view states: a list of (states, color), and the first entry all
 * of whose states are set wins. From a <selector> color file or one color.
 */
public class ColorStateList {
    private final int[][] specs;
    private final int[] colors;

    public ColorStateList(int[][] states, int[] colors) {
        this.specs = states;
        this.colors = colors;
    }

    public static ColorStateList valueOf(int color) { return new ColorStateList(new int[][] {new int[0]}, new int[] {color}); }

    /** A <selector> of <item android:color="..." android:state_xxx="true|false"/>; ?attr colors come from theme. */
    static ColorStateList fromXml(Resources res, BinaryXml x, Resources.Theme theme) {
        java.util.ArrayList<int[]> states = new java.util.ArrayList<int[]>();
        java.util.ArrayList<Integer> cols = new java.util.ArrayList<Integer>();
        int t;
        while ((t = x.next()) != BinaryXml.END_DOCUMENT) {
            if (t != BinaryXml.START_TAG || !x.getName().equals("item")) continue;
            int color = 0, alphaPct = -1;
            float alpha = 1;
            int[] st = new int[x.getAttributeCount()];
            int n = 0;
            for (int i = 0; i < x.getAttributeCount(); i++) {
                int id = x.getAttributeNameResource(i), type = x.getAttributeType(i), data = x.getAttributeData(i);
                if (id == 0x010101a5) color = resolveColor(res, theme, type, data);           // android:color
                else if (id == 0x0101031f) alpha = resolveFloat(res, theme, type, data);      // android:alpha
                else if (id != 0 && (type == TypedValue.TYPE_INT_BOOLEAN)) st[n++] = data != 0 ? id : -id;
            }
            int[] spec = new int[n];
            System.arraycopy(st, 0, spec, 0, n);
            if (alpha < 1) color = (color & 0xffffff) | (Math.round(((color >>> 24) * alpha)) << 24);
            states.add(spec);
            cols.add(color);
        }
        int[][] s = states.toArray(new int[0][]);
        int[] c = new int[cols.size()];
        for (int i = 0; i < c.length; i++) c[i] = cols.get(i);
        return new ColorStateList(s, c);
    }

    private static int resolveColor(Resources res, Resources.Theme theme, int type, int data) {
        TypedValue v = new TypedValue();
        if (type == TypedValue.TYPE_ATTRIBUTE) {
            if (theme == null || !theme.resolveAttribute(data, v, true)) return 0;
            type = v.type; data = v.data;
            if (type == TypedValue.TYPE_REFERENCE || type == TypedValue.TYPE_STRING) return res.getColorStateList(v.resourceId, theme).getDefaultColor();
        }
        if (type == TypedValue.TYPE_REFERENCE) {
            try { return res.getColorStateList(data, theme).getDefaultColor(); } catch (RuntimeException e) { return 0; }
        }
        return data;
    }

    private static float resolveFloat(Resources res, Resources.Theme theme, int type, int data) {
        TypedValue v = new TypedValue();
        if (type == TypedValue.TYPE_ATTRIBUTE && theme != null && theme.resolveAttribute(data, v, true)) { type = v.type; data = v.data; }
        if (type == TypedValue.TYPE_REFERENCE) {
            try { res.getValue(data, v, true); type = v.type; data = v.data; } catch (RuntimeException e) { return 1; }
        }
        return type == TypedValue.TYPE_FLOAT ? Float.intBitsToFloat(data) : 1;
    }

    public int getColorForState(int[] stateSet, int defaultColor) {
        for (int i = 0; i < specs.length; i++) if (matches(specs[i], stateSet)) return colors[i];
        return defaultColor;
    }

    private static boolean matches(int[] spec, int[] stateSet) {
        for (int s : spec) {
            boolean want = s > 0, has = false;
            int id = Math.abs(s);
            if (stateSet != null) for (int x : stateSet) if (x == id) { has = true; break; }
            if (has != want) return false;
        }
        return true;
    }

    /** The color of the entry without state conditions (Android's rule), else the first color. */
    public int getDefaultColor() {
        for (int i = 0; i < specs.length; i++) if (specs[i].length == 0) return colors[i];
        return colors.length > 0 ? colors[0] : 0;
    }
    public boolean isStateful() { return specs.length > 1 || (specs.length == 1 && specs[0].length > 0); }
    public ColorStateList withAlpha(int alpha) {
        int[] c = colors.clone();
        for (int i = 0; i < c.length; i++) c[i] = (c[i] & 0xffffff) | (alpha << 24);
        return new ColorStateList(specs, c);
    }
}
