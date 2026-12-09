package android.content.res;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.TypedValue;

/**
 * The values of some attributes of an element: for each wanted attribute,
 * its value from the layout (references to resources already followed).
 * With a theme (styled), ?attr/... values are looked up in it, and missing
 * attributes come from the view's style, its default style and the theme.
 */
public class TypedArray {
    private final Resources res;
    private final int[] types;
    private final int[] data;
    private final String[] strings;
    private final int[] resourceIds;
    private Resources.Theme theme;      // for ?attr values; null: none

    /** The attributes with these resource ids (the app's own R.styleable arrays). */
    public TypedArray(Resources res, AttributeSet set, int[] attrs) {
        this.res = res;
        int n = attrs.length;
        types = new int[n]; data = new int[n]; strings = new String[n]; resourceIds = new int[n];
        if (!(set instanceof BinaryXml)) return;
        BinaryXml x = (BinaryXml) set;
        for (int i = 0; i < n; i++)
            for (int a = 0; a < x.getAttributeCount(); a++)
                if (x.getAttributeNameResource(a) == attrs[i]) { take(i, x, a); break; }
    }

    /** Android's own attributes, by name ("layout_width"), for the framework's views. */
    public static TypedArray android(Resources res, AttributeSet set, String[] names) {
        TypedArray t = new TypedArray(res, null, new int[names.length]);
        if (!(set instanceof BinaryXml)) return t;
        BinaryXml x = (BinaryXml) set;
        for (int i = 0; i < names.length; i++) {
            int a = x.indexOf(BinaryXml.ANDROID, names[i]);
            if (a >= 0) t.take(i, x, a);
        }
        return t;
    }

    /**
     * Android's attributes by name (as android() takes them), looked up the
     * full way like obtainStyledAttributes: the XML element, its style="",
     * the style the theme names for defStyleAttr, then the theme.
     */
    public static TypedArray themed(android.content.Context c, AttributeSet set, String[] names, int defStyleAttr) {
        Resources res = c.getResources();
        int[] ids = new int[names.length];
        for (int i = 0; i < names.length; i++) ids[i] = Resources.androidAttr(res, names[i]);
        return styled(res, c.getTheme(), set, ids, defStyleAttr, 0);
    }

    /**
     * The attributes attrs, in Android's order: the XML element's own value,
     * else the style its style="" names, else the style the theme names for
     * defStyleAttr, else defStyleRes, else the theme's own value.
     */
    static TypedArray styled(Resources res, Resources.Theme theme, AttributeSet set, int[] attrs, int defStyleAttr, int defStyleRes) {
        TypedArray t = new TypedArray(res, null, attrs);
        t.theme = theme;
        BinaryXml x = set instanceof BinaryXml ? (BinaryXml) set : null;
        Style viewStyle = null, defStyle = null;
        if (x != null) {
            int a = -1;
            for (int k = 0; k < x.getAttributeCount(); k++) {
                String ns = x.getAttributeNamespace(k);
                if ("style".equals(x.getAttributeName(k)) && (ns == null || ns.isEmpty())) { a = k; break; }
            }
            if (a >= 0) {
                int ref = x.getAttributeData(a);
                if (x.getAttributeType(a) == TypedValue.TYPE_ATTRIBUTE && theme != null) {
                    TypedValue v = new TypedValue();
                    ref = theme.resolveAttribute(ref, v, false) ? v.data : 0;
                }
                if (ref != 0) viewStyle = res.style(ref);
            }
        }
        if (defStyleAttr != 0 && theme != null) {
            TypedValue v = new TypedValue();
            if (theme.resolveAttribute(defStyleAttr, v, false) && v.type == TypedValue.TYPE_REFERENCE) defStyle = res.style(v.data);
        }
        if (defStyle == null && defStyleRes != 0) defStyle = res.style(defStyleRes);
        TypedValue v = new TypedValue();
        for (int i = 0; i < attrs.length; i++) {
            if (x != null) {
                boolean found = false;
                for (int a = 0; a < x.getAttributeCount(); a++)
                    if (x.getAttributeNameResource(a) == attrs[i]) { t.take(i, x, a); found = true; break; }
                if (found && t.types[i] != TypedValue.TYPE_NULL) continue;
            }
            if (viewStyle != null && viewStyle.get(attrs[i], v)) { t.put(i, v.type, v.data, v.string); if (t.types[i] != TypedValue.TYPE_NULL) continue; }
            if (defStyle != null && defStyle.get(attrs[i], v)) { t.put(i, v.type, v.data, v.string); if (t.types[i] != TypedValue.TYPE_NULL) continue; }
            if (theme != null && theme.values.get(attrs[i], v)) t.put(i, v.type, v.data, v.string);
        }
        return t;
    }

    /** Sets value i, following ?attr through the theme and @references to their values. */
    private void put(int i, int type, int d, String string) {
        strings[i] = type == TypedValue.TYPE_STRING ? string : null;
        resourceIds[i] = 0;
        if (type == TypedValue.TYPE_ATTRIBUTE) {
            TypedValue v = new TypedValue();
            if (theme == null || !theme.resolveAttribute(d, v, false)) { types[i] = TypedValue.TYPE_NULL; return; }
            type = v.type; d = v.data; strings[i] = v.string;
        }
        if (type == TypedValue.TYPE_REFERENCE) {
            resourceIds[i] = d;
            TypedValue v = new TypedValue();
            try {
                res.getValue(d, v, true);
                type = v.type; d = v.data; strings[i] = v.string;
            } catch (Resources.NotFoundException e) {
                // a style or a file: keep the reference (getResourceId reads it)
            }
        }
        types[i] = type;
        data[i] = d;
    }

    private void take(int i, BinaryXml x, int a) {
        int type = x.getAttributeType(a), d = x.getAttributeData(a);
        if (theme != null) { put(i, type, d, type == TypedValue.TYPE_STRING ? x.getAttributeValue(a) : null); return; }
        if (type == TypedValue.TYPE_STRING) strings[i] = x.getAttributeValue(a);
        if (type == TypedValue.TYPE_REFERENCE) {
            resourceIds[i] = d;
            TypedValue v = new TypedValue();
            try {
                res.getValue(d, v, true);
                type = v.type; d = v.data; strings[i] = v.string;
            } catch (Resources.NotFoundException e) {
                type = TypedValue.TYPE_NULL;
            }
        }
        if (type == TypedValue.TYPE_ATTRIBUTE) type = TypedValue.TYPE_NULL;     // a theme attribute: not supported
        types[i] = type;
        data[i] = d;
    }

    public int length() { return types.length; }
    public boolean hasValue(int i) { return types[i] != TypedValue.TYPE_NULL; }
    private boolean isInt(int i) { return types[i] >= TypedValue.TYPE_FIRST_INT && types[i] <= TypedValue.TYPE_LAST_INT; }

    public int getInt(int i, int def) { return isInt(i) ? data[i] : def; }
    public int getInteger(int i, int def) { return getInt(i, def); }
    public boolean getBoolean(int i, boolean def) { return isInt(i) ? data[i] != 0 : def; }
    public float getFloat(int i, float def) {
        if (types[i] == TypedValue.TYPE_FLOAT) return Float.intBitsToFloat(data[i]);
        return isInt(i) ? data[i] : def;
    }

    public int getColor(int i, int def) {
        if (isInt(i)) return data[i];
        if (types[i] == TypedValue.TYPE_STRING && strings[i] != null && strings[i].endsWith(".xml") && resourceIds[i] != 0)
            return res.getColorStateList(resourceIds[i], theme).getDefaultColor();
        if (types[i] == TypedValue.TYPE_STRING && strings[i] != null && strings[i].startsWith("#")) return Color.parseColor(strings[i]);
        return def;
    }

    public String getString(int i) { return types[i] == TypedValue.TYPE_STRING ? strings[i] : null; }
    public CharSequence getText(int i) { return getString(i); }
    public int getResourceId(int i, int def) { return resourceIds[i] != 0 ? resourceIds[i] : def; }

    public float getDimension(int i, float def) {
        if (types[i] != TypedValue.TYPE_DIMENSION) return def;
        return TypedValue.complexToDimension(data[i], res.getDisplayMetrics());
    }
    public int getDimensionPixelSize(int i, int def) {
        if (types[i] != TypedValue.TYPE_DIMENSION) return def;
        return TypedValue.complexToDimensionPixelSize(data[i], res.getDisplayMetrics());
    }
    public int getDimensionPixelOffset(int i, int def) {
        if (types[i] != TypedValue.TYPE_DIMENSION) return def;
        return TypedValue.complexToDimensionPixelOffset(data[i], res.getDisplayMetrics());
    }
    /** A size that may also be match_parent (-1) or wrap_content (-2), given as integers. */
    public int getLayoutDimension(int i, int def) {
        if (isInt(i)) return data[i];
        return getDimensionPixelSize(i, def);
    }

    public int getType(int i) { return types[i]; }
    public boolean getValue(int i, TypedValue out) {
        out.type = types[i]; out.data = data[i]; out.string = strings[i]; out.resourceId = resourceIds[i];
        return types[i] != TypedValue.TYPE_NULL;
    }
    public TypedValue peekValue(int i) {
        if (types[i] == TypedValue.TYPE_NULL) return null;
        TypedValue v = new TypedValue();
        getValue(i, v);
        return v;
    }
    public int getIndexCount() { int n = 0; for (int t : types) if (t != TypedValue.TYPE_NULL) n++; return n; }
    public int getIndex(int at) {
        for (int i = 0; i < types.length; i++) if (types[i] != TypedValue.TYPE_NULL && at-- == 0) return i;
        return -1;
    }
    public Resources getResources() { return res; }
    public CharSequence[] getTextArray(int i) { return null; }
    public android.content.res.ColorStateList getColorStateList(int i) {
        if (!hasValue(i)) return null;
        if (types[i] == TypedValue.TYPE_STRING && strings[i] != null && strings[i].endsWith(".xml") && resourceIds[i] != 0)
            return res.getColorStateList(resourceIds[i], theme);
        return ColorStateList.valueOf(getColor(i, 0));
    }

    public Drawable getDrawable(int i) {
        if (resourceIds[i] != 0 && types[i] != TypedValue.TYPE_NULL) {
            try { return res.getDrawable(resourceIds[i]); } catch (Resources.NotFoundException e) { return null; }
        }
        if (types[i] >= TypedValue.TYPE_FIRST_COLOR_INT && types[i] <= TypedValue.TYPE_LAST_COLOR_INT) return new ColorDrawable(data[i]);
        return null;
    }

    public void recycle() { }
}
