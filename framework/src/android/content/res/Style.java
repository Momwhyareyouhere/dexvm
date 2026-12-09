package android.content.res;

import android.util.TypedValue;

/**
 * Attribute -> value pairs: a style with all its parents applied, or a
 * theme. Later puts replace earlier ones unless told not to.
 */
final class Style {
    private int[] attrs = new int[16];
    private int[] types = new int[16];
    private int[] data = new int[16];
    private String[] strings = new String[16];
    private int size;
    boolean force = true;      // whether put replaces a value that is already there

    private int find(int attr) {
        for (int i = 0; i < size; i++) if (attrs[i] == attr) return i;
        return -1;
    }

    void put(int attr, int type, int d, String string) {
        int i = find(attr);
        if (i >= 0) {
            if (!force) return;
        } else {
            if (size == attrs.length) {
                int n = size * 2;
                int[] a = new int[n], t = new int[n], v = new int[n];
                String[] s = new String[n];
                for (int k = 0; k < size; k++) { a[k] = attrs[k]; t[k] = types[k]; v[k] = data[k]; s[k] = strings[k]; }
                attrs = a; types = t; data = v; strings = s;
            }
            i = size++;
            attrs[i] = attr;
        }
        types[i] = type;
        data[i] = d;
        strings[i] = string;
    }

    /** The value of attr, unresolved; false if the style does not set it. */
    boolean get(int attr, TypedValue v) {
        int i = find(attr);
        if (i < 0) return false;
        v.type = types[i];
        v.data = data[i];
        v.string = strings[i];
        v.resourceId = 0;
        return true;
    }

    void copyFrom(Style other) {
        for (int i = 0; i < other.size; i++) put(other.attrs[i], other.types[i], other.data[i], other.strings[i]);
    }
}
