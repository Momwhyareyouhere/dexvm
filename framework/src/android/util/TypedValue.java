package android.util;

/** Resource value types and units, as stored in resources.arsc and layout files. */
public class TypedValue {
    public static final int TYPE_NULL = 0x00;
    public static final int TYPE_REFERENCE = 0x01;
    public static final int TYPE_ATTRIBUTE = 0x02;
    public static final int TYPE_STRING = 0x03;
    public static final int TYPE_FLOAT = 0x04;
    public static final int TYPE_DIMENSION = 0x05;
    public static final int TYPE_FRACTION = 0x06;
    public static final int TYPE_FIRST_INT = 0x10;
    public static final int TYPE_INT_DEC = 0x10;
    public static final int TYPE_INT_HEX = 0x11;
    public static final int TYPE_INT_BOOLEAN = 0x12;
    public static final int TYPE_FIRST_COLOR_INT = 0x1c;
    public static final int TYPE_LAST_COLOR_INT = 0x1f;
    public static final int TYPE_LAST_INT = 0x1f;

    public static final int COMPLEX_UNIT_PX = 0;
    public static final int COMPLEX_UNIT_DIP = 1;
    public static final int COMPLEX_UNIT_SP = 2;
    public static final int COMPLEX_UNIT_PT = 3;
    public static final int COMPLEX_UNIT_IN = 4;
    public static final int COMPLEX_UNIT_MM = 5;

    // the mantissa sits in the top 24 bits (hence the extra 1/256); the radix says where its point is
    private static final float MANTISSA = 1.0f / (1 << 8);
    private static final float[] RADIX = {MANTISSA, MANTISSA / (1 << 7), MANTISSA / (1 << 15), MANTISSA / (1 << 23)};

    public int type;
    public int data;
    public String string;
    public int resourceId;
    public int assetCookie;
    public int changingConfigurations;
    public int density;
    public int sourceResourceId;

    public static final int TYPE_INT_COLOR_ARGB8 = 0x1c, TYPE_INT_COLOR_RGB8 = 0x1d,
            TYPE_INT_COLOR_ARGB4 = 0x1e, TYPE_INT_COLOR_RGB4 = 0x1f;
    public static final int DATA_NULL_UNDEFINED = 0, DATA_NULL_EMPTY = 1;

    public final float getFloat() { return Float.intBitsToFloat(data); }
    public float getDimension(DisplayMetrics metrics) { return complexToDimension(data, metrics); }
    public float getFraction(float base, float pbase) {
        float f = complexToFloat(data);
        return ((data >> 4) & 0xf) == 0 ? f * base : f * pbase;
    }
    public int getComplexUnit() { return data & 0xf; }

    public final CharSequence coerceToString() {
        switch (type) {
            case TYPE_NULL: return null;
            case TYPE_STRING: return string;
            case TYPE_REFERENCE: return "@" + data;
            case TYPE_ATTRIBUTE: return "?" + data;
            case TYPE_FLOAT: return Float.toString(getFloat());
            case TYPE_INT_BOOLEAN: return data != 0 ? "true" : "false";
            case TYPE_INT_HEX: return "0x" + Integer.toHexString(data);
        }
        if (type >= TYPE_FIRST_COLOR_INT && type <= TYPE_LAST_COLOR_INT) return "#" + Integer.toHexString(data);
        if (type >= TYPE_FIRST_INT && type <= TYPE_LAST_INT) return Integer.toString(data);
        return null;
    }

    public void setTo(TypedValue other) {
        type = other.type; data = other.data; string = other.string; resourceId = other.resourceId;
        assetCookie = other.assetCookie; changingConfigurations = other.changingConfigurations; density = other.density;
    }

    public static float applyDimension(int unit, float value, DisplayMetrics metrics) {
        switch (unit) {
            case COMPLEX_UNIT_PX: return value;
            case COMPLEX_UNIT_DIP: return value * metrics.density;
            case COMPLEX_UNIT_SP: return value * metrics.scaledDensity;
            case COMPLEX_UNIT_PT: return value * metrics.xdpi * (1.0f / 72);
            case COMPLEX_UNIT_IN: return value * metrics.xdpi;
            case COMPLEX_UNIT_MM: return value * metrics.xdpi * (1.0f / 25.4f);
        }
        return 0;
    }

    /** The number of a dimension's "complex" data (24-bit mantissa, radix in bits 4-5). */
    public static float complexToFloat(int complex) {
        return (complex & 0xffffff00) * RADIX[(complex >> 4) & 3];
    }

    public static float complexToDimension(int data, DisplayMetrics metrics) {
        return applyDimension(data & 0xf, complexToFloat(data), metrics);
    }

    /** As Android: a size of at least one pixel stays at least one pixel. */
    public static int complexToDimensionPixelSize(int data, DisplayMetrics metrics) {
        float value = complexToFloat(data);
        float f = applyDimension(data & 0xf, value, metrics);
        int res = (int) (f >= 0 ? f + 0.5f : f - 0.5f);
        if (res != 0) return res;
        if (value == 0) return 0;
        return value > 0 ? 1 : -1;
    }

    public static int complexToDimensionPixelOffset(int data, DisplayMetrics metrics) {
        return (int) applyDimension(data & 0xf, complexToFloat(data), metrics);
    }
}
