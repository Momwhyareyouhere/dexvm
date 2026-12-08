package android.content.res;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.TypedValue;

/**
 * The values of some attributes of an element: for each wanted attribute,
 * its value from the layout (references to resources already followed).
 * Theme attributes (?attr/...) are not supported: they count as missing.
 */
public class TypedArray {
    private final Resources res;
    private final int[] types;
    private final int[] data;
    private final String[] strings;
    private final int[] resourceIds;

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

    private void take(int i, BinaryXml x, int a) {
        int type = x.getAttributeType(a), d = x.getAttributeData(a);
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

    public Drawable getDrawable(int i) {
        if (resourceIds[i] != 0 && types[i] != TypedValue.TYPE_NULL) return res.getDrawable(resourceIds[i]);
        if (types[i] >= TypedValue.TYPE_FIRST_COLOR_INT && types[i] <= TypedValue.TYPE_LAST_COLOR_INT) return new ColorDrawable(data[i]);
        return null;
    }

    public void recycle() { }
}
