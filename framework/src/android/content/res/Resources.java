package android.content.res;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;

/** The app's resources (from resources.arsc) and a few of Android's own. */
public class Resources {
    public static class NotFoundException extends RuntimeException {
        public NotFoundException(String name) { super(name); }
    }

    private final ResourceTable table;
    private final DisplayMetrics metrics;

    public Resources(byte[] arsc, DisplayMetrics metrics) {
        table = new ResourceTable(arsc);
        this.metrics = metrics;
    }

    public DisplayMetrics getDisplayMetrics() { return metrics; }

    /** Android's own resources (0x01......) that apps use: a few colors. */
    private static boolean systemValue(int id, TypedValue v) {
        int color;
        switch (id) {
            case 0x0106000b: color = Color.WHITE; break;          // android.R.color.white
            case 0x0106000c: color = Color.BLACK; break;          // android.R.color.black
            case 0x0106000d: color = Color.TRANSPARENT; break;    // android.R.color.transparent
            default: return false;
        }
        v.type = TypedValue.TYPE_FIRST_COLOR_INT;
        v.data = color;
        v.string = null;
        v.resourceId = id;
        return true;
    }

    /** The value of a resource, following references to other resources. */
    public void getValue(int id, TypedValue v, boolean resolveRefs) {
        for (int i = 0; i < 20; i++) {
            if (!systemValue(id, v) && !table.getValue(id, v))
                throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id));
            if (!resolveRefs || v.type != TypedValue.TYPE_REFERENCE) return;
            id = v.data;
        }
        throw new NotFoundException("Resource ID #0x" + Integer.toHexString(id) + ": references loop");
    }

    private TypedValue value(int id) {
        TypedValue v = new TypedValue();
        getValue(id, v, true);
        return v;
    }

    public String getResourceName(int id) { return table.name(id); }

    public int getInteger(int id) {
        TypedValue v = value(id);
        if (v.type < TypedValue.TYPE_FIRST_INT || v.type > TypedValue.TYPE_LAST_INT) throw new NotFoundException(table.name(id) + " is not an integer");
        return v.data;
    }

    public boolean getBoolean(int id) { return getInteger(id) != 0; }

    public int getColor(int id) {
        TypedValue v = value(id);
        if (v.type >= TypedValue.TYPE_FIRST_INT && v.type <= TypedValue.TYPE_LAST_INT) return v.data;
        if (v.type == TypedValue.TYPE_STRING && v.string.startsWith("#")) return Color.parseColor(v.string);
        throw new NotFoundException(table.name(id) + " is not a color");
    }

    public String getString(int id) {
        TypedValue v = value(id);
        if (v.type != TypedValue.TYPE_STRING) throw new NotFoundException(table.name(id) + " is not a string");
        return v.string;
    }

    public CharSequence getText(int id) { return getString(id); }

    public float getDimension(int id) {
        TypedValue v = value(id);
        if (v.type != TypedValue.TYPE_DIMENSION) throw new NotFoundException(table.name(id) + " is not a dimension");
        return TypedValue.complexToDimension(v.data, metrics);
    }

    public int getDimensionPixelSize(int id) {
        TypedValue v = value(id);
        if (v.type != TypedValue.TYPE_DIMENSION) throw new NotFoundException(table.name(id) + " is not a dimension");
        return TypedValue.complexToDimensionPixelSize(v.data, metrics);
    }

    public int getDimensionPixelOffset(int id) {
        TypedValue v = value(id);
        if (v.type != TypedValue.TYPE_DIMENSION) throw new NotFoundException(table.name(id) + " is not a dimension");
        return TypedValue.complexToDimensionPixelOffset(v.data, metrics);
    }

    /** A file resource (layout, XML drawable): the parsed binary XML. */
    public BinaryXml getXml(int id) {
        TypedValue v = value(id);
        if (v.type != TypedValue.TYPE_STRING || !v.string.endsWith(".xml"))
            throw new NotFoundException(table.name(id) + " is not an XML file");
        byte[] data = AssetManager.readFile(v.string);
        if (data == null) throw new NotFoundException(v.string + " is missing from the APK");
        return new BinaryXml(data);
    }

    public BinaryXml getLayout(int id) { return getXml(id); }

    public Drawable getDrawable(int id) {
        TypedValue v = value(id);
        if (v.type >= TypedValue.TYPE_FIRST_COLOR_INT && v.type <= TypedValue.TYPE_LAST_COLOR_INT) return new ColorDrawable(v.data);
        if (v.type == TypedValue.TYPE_STRING && v.string.endsWith(".xml")) return Drawable.createFromXml(this, getXml(id));
        if (v.type == TypedValue.TYPE_STRING) return Drawable.createFromFile(v.string);
        throw new NotFoundException(table.name(id) + " is not a drawable");
    }
}
