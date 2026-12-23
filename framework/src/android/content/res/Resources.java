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
    private final Configuration configuration = new Configuration();

    /** Android's own resources (package 0x01), read once from the SDK's android.jar. */
    private static ResourceTable system;
    private static boolean systemTried;

    static ResourceTable system() {
        if (!systemTried) {
            systemTried = true;
            byte[] arsc = AssetManager.readSystemFile("resources.arsc");
            if (arsc != null) system = new ResourceTable(arsc);
        }
        return system;
    }

    private final AssetManager assets;

    public Resources(byte[] arsc, DisplayMetrics metrics) {
        this(new AssetManager(new ResourceTable(arsc)), metrics, null);
    }

    /** Resources on the same table as another's (AppCompat's wrappers make these). */
    public Resources(AssetManager assets, DisplayMetrics metrics, Configuration config) {
        this.assets = assets;
        table = assets.table;
        this.metrics = metrics;
        if (config != null) configuration.setTo(config);
    }

    public final AssetManager getAssets() { return assets; }

    /** The table an id belongs to: the app's, or Android's (ids 0x01......). */
    private ResourceTable tableOf(int id) {
        if ((id >>> 24) == 1) {
            ResourceTable sys = system();
            if (sys != null) return sys;
        }
        return table;
    }

    public DisplayMetrics getDisplayMetrics() { return metrics; }

    public Configuration getConfiguration() { return configuration; }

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
            if (!tableOf(id).getValue(id, v) && !systemValue(id, v))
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

    public String getResourceName(int id) { return tableOf(id).name(id); }

    /**
     * A style with all its parents applied: the root parent first, so each
     * child's items replace its parent's. Empty if id is not a style.
     */
    Style style(int id) {
        Style s = new Style();
        int[] chain = new int[32];
        int n = 0;
        for (int cur = id; cur != 0 && n < chain.length; ) {
            ResourceTable t = tableOf(cur);
            if (!t.isBag(cur)) break;
            chain[n++] = cur;
            cur = t.bagParent(cur);
        }
        for (int i = n - 1; i >= 0; i--) tableOf(chain[i]).bagItems(chain[i], s);
        return s;
    }

    public final Theme newTheme() { return new Theme(this); }

    /** A theme: the attribute values of the styles applied to it. */
    public static final class Theme {
        private final Resources res;
        final Style values = new Style();

        Theme(Resources res) { this.res = res; }

        public Resources getResources() { return res; }

        /** Applies a style (with its parents); force: its values replace ones already set. */
        public void applyStyle(int resId, boolean force) {
            Style s = res.style(resId);
            values.force = force;
            values.copyFrom(s);
            values.force = true;
        }

        public void setTo(Theme other) { values.copyFrom(other.values); }

        /**
         * The value of a theme attribute. ?attr references are followed; with
         * resolveRefs, @references to simple values are too.
         */
        public boolean resolveAttribute(int attr, TypedValue out, boolean resolveRefs) {
            for (int i = 0; i < 20; i++) {
                if (!values.get(attr, out)) return false;
                if (out.type != TypedValue.TYPE_ATTRIBUTE) break;
                attr = out.data;
            }
            if (out.type == TypedValue.TYPE_REFERENCE && resolveRefs) {
                int ref = out.data;
                try {
                    res.getValue(ref, out, true);
                } catch (NotFoundException e) {
                    // a style or a file resource: the reference itself is the value
                    out.type = TypedValue.TYPE_REFERENCE;
                    out.data = ref;
                }
                if (out.resourceId == 0) out.resourceId = ref;
            }
            return true;
        }

        public TypedArray obtainStyledAttributes(int[] attrs) {
            return TypedArray.styled(res, this, null, attrs, 0, 0);
        }

        public TypedArray obtainStyledAttributes(int resId, int[] attrs) {
            return TypedArray.styled(res, this, null, attrs, 0, resId);
        }

        public TypedArray obtainStyledAttributes(android.util.AttributeSet set, int[] attrs, int defStyleAttr, int defStyleRes) {
            return TypedArray.styled(res, this, set, attrs, defStyleAttr, defStyleRes);
        }

        public android.graphics.drawable.Drawable getDrawable(int id) { return res.getDrawable(id); }
        public int getChangingConfigurations() { return 0; }
    }

    public int getInteger(int id) {
        TypedValue v = value(id);
        if (v.type < TypedValue.TYPE_FIRST_INT || v.type > TypedValue.TYPE_LAST_INT) throw new NotFoundException(tableOf(id).name(id) + " is not an integer");
        return v.data;
    }

    public boolean getBoolean(int id) { return getInteger(id) != 0; }

    public int getColor(int id) {
        TypedValue v = value(id);
        if (v.type >= TypedValue.TYPE_FIRST_INT && v.type <= TypedValue.TYPE_LAST_INT) return v.data;
        if (v.type == TypedValue.TYPE_STRING && v.string.startsWith("#")) return Color.parseColor(v.string);
        throw new NotFoundException(tableOf(id).name(id) + " is not a color");
    }

    /** A resource's id by name: "android:attr/background", or name plus type and package; 0 if unknown. */
    public int getIdentifier(String name, String defType, String defPackage) {
        String pkg = defPackage, type = defType;
        int colon = name.indexOf(':'), slash = name.indexOf('/');
        if (colon >= 0) { pkg = name.substring(0, colon); name = name.substring(colon + 1); slash = name.indexOf('/'); }
        if (slash >= 0) { type = name.substring(0, slash); name = name.substring(slash + 1); }
        if (type == null) return 0;
        if ("android".equals(pkg)) {
            ResourceTable sys = system();
            return sys == null ? 0 : sys.identifier(type, name);
        }
        return table.identifier(type, name);
    }

    private static final java.util.HashMap<String, Integer> androidAttrs = new java.util.HashMap<String, Integer>();

    /**
     * The id of android:attr/name, or 0: from Android's own table (the SDK's
     * android.jar) when there is one, else as learned from the resource maps
     * of the binary XML files read so far (every layout names the ids of the
     * Android attributes it uses), so apps run without the SDK too.
     */
    public static int androidAttr(Resources res, String name) {
        Integer id = androidAttrs.get(name);
        if (id != null) return id;
        int found = system() != null ? res.getIdentifier(name, "attr", "android") : builtInAttr(name);
        if (found != 0) androidAttrs.put(name, found);
        return found;
    }

    private static java.util.HashMap<String, Integer> builtIn;

    /** The id from the list built into the framework (AndroidAttrIds), or 0. */
    private static int builtInAttr(String name) {
        if (builtIn == null) {
            builtIn = new java.util.HashMap<String, Integer>();
            String d = AndroidAttrIds.DATA;
            for (int at = 0; at < d.length(); ) {
                int nl = d.indexOf('\n', at), sp = d.indexOf(' ', at);
                if (nl < 0 || sp < 0 || sp > nl) break;
                int id = 0;
                for (int k = sp + 1; k < nl; k++) id = id << 4 | Character.digit(d.charAt(k), 16);
                builtIn.put(d.substring(at, sp), id);
                at = nl + 1;
            }
        }
        Integer id = builtIn.get(name);
        return id == null ? 0 : id;
    }

    /** Remembers the id of android:attr/name, seen in a binary XML file. */
    static void learnAndroidAttr(String name, int id) {
        if (name != null && !name.isEmpty() && !androidAttrs.containsKey(name)) androidAttrs.put(name, id);
    }

    public ColorStateList getColorStateList(int id) { return getColorStateList(id, null); }

    /** One color, or a <selector> color file (its ?attr colors from theme). */
    public ColorStateList getColorStateList(int id, Theme theme) {
        TypedValue v = value(id);
        if (v.type >= TypedValue.TYPE_FIRST_INT && v.type <= TypedValue.TYPE_LAST_INT) return ColorStateList.valueOf(v.data);
        if (v.type == TypedValue.TYPE_STRING && v.string.endsWith(".xml")) return ColorStateList.fromXml(this, (BinaryXml) getXml(id), theme);
        if (v.type == TypedValue.TYPE_STRING && v.string.startsWith("#")) return ColorStateList.valueOf(Color.parseColor(v.string));
        throw new NotFoundException(tableOf(id).name(id) + " is not a color");
    }

    public int getColor(int id, Theme theme) { return getColorStateList(id, theme).getDefaultColor(); }

    public String getString(int id) {
        TypedValue v = value(id);
        if (v.type != TypedValue.TYPE_STRING) throw new NotFoundException(tableOf(id).name(id) + " is not a string");
        return v.string;
    }

    public CharSequence getText(int id) { return getString(id); }

    public float getDimension(int id) {
        TypedValue v = value(id);
        if (v.type != TypedValue.TYPE_DIMENSION) throw new NotFoundException(tableOf(id).name(id) + " is not a dimension");
        return TypedValue.complexToDimension(v.data, metrics);
    }

    public int getDimensionPixelSize(int id) {
        TypedValue v = value(id);
        if (v.type != TypedValue.TYPE_DIMENSION) throw new NotFoundException(tableOf(id).name(id) + " is not a dimension");
        return TypedValue.complexToDimensionPixelSize(v.data, metrics);
    }

    public int getDimensionPixelOffset(int id) {
        TypedValue v = value(id);
        if (v.type != TypedValue.TYPE_DIMENSION) throw new NotFoundException(tableOf(id).name(id) + " is not a dimension");
        return TypedValue.complexToDimensionPixelOffset(v.data, metrics);
    }

    /** A file resource (layout, XML drawable): the parsed binary XML. */
    public XmlResourceParser getXml(int id) {
        TypedValue v = value(id);
        if (v.type != TypedValue.TYPE_STRING || !v.string.endsWith(".xml"))
            throw new NotFoundException(tableOf(id).name(id) + " is not an XML file");
        byte[] data = (id >>> 24) == 1 ? AssetManager.readSystemFile(v.string) : AssetManager.readFile(v.string);
        if (data == null) throw new NotFoundException(v.string + " is missing");
        return new BinaryXml(data);
    }

    public XmlResourceParser getLayout(int id) { return getXml(id); }
    public XmlResourceParser getAnimation(int id) { return getXml(id); }

    public Drawable getDrawable(int id) {
        TypedValue v = value(id);
        if (v.type >= TypedValue.TYPE_FIRST_COLOR_INT && v.type <= TypedValue.TYPE_LAST_COLOR_INT) return new ColorDrawable(v.data);
        if (v.type == TypedValue.TYPE_STRING && v.string.endsWith(".xml")) return Drawable.createFromXml(this, (BinaryXml) getXml(id));
        if (v.type == TypedValue.TYPE_STRING) {
            byte[] b = readFileResource(id);
            android.graphics.Bitmap bm = b == null ? null : android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length);
            return bm != null ? new android.graphics.drawable.BitmapDrawable(this, bm) : Drawable.createFromFile(v.string);
        }
        throw new NotFoundException(tableOf(id).name(id) + " is not a drawable");
    }

    /** The bytes of a file resource (a picture, raw/), or null when it is not a file. */
    public byte[] readFileResource(int id) {
        TypedValue v = value(id);
        if (v.type != TypedValue.TYPE_STRING) return null;
        return (id >>> 24) == 1 ? AssetManager.readSystemFile(v.string) : AssetManager.readFile(v.string);
    }

    public java.io.InputStream openRawResource(int id) {
        byte[] b = readFileResource(id);
        if (b == null) throw new NotFoundException(tableOf(id).name(id) + " is not a file");
        return new java.io.ByteArrayInputStream(b);
    }
}
