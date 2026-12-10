package android.content.res;

import android.util.AttributeSet;
import android.util.TypedValue;

/**
 * A compiled ("binary") XML file from an APK: layouts, drawables, the
 * manifest. Walk it with next(); while on a start tag, it is that element's
 * AttributeSet.
 */
public final class BinaryXml implements XmlResourceParser {
    public static final int START_DOCUMENT = 0;
    public static final int END_DOCUMENT = 1;
    public static final int START_TAG = 2;
    public static final int END_TAG = 3;
    public static final String ANDROID = "http://schemas.android.com/apk/res/android";

    private final byte[] b;
    private String[] strings = new String[0];
    private int[] resourceIds = new int[0];      // per attribute-name string: its resource id
    private int pos;
    private int depth;
    // the current element
    private int element = -1;                    // where its attributes start
    private int attrSize, attrCount;
    private String name;
    private int event = START_DOCUMENT;

    public BinaryXml(byte[] data) {
        b = data;
        if (Chunks.u16(b, 0) != 0x0003) throw new IllegalArgumentException("not a binary XML file");
        pos = Chunks.u16(b, 2);
    }

    /** Moves to the next start tag, end tag or the end of the document. */
    public int next() {
        if (event == END_TAG) depth--;                    // leaving the element that just ended
        while (pos < b.length) {
            int type = Chunks.u16(b, pos), header = Chunks.u16(b, pos + 2), size = Chunks.u32(b, pos + 4);
            int at = pos;
            pos += size;
            if (type == 0x0001) strings = Chunks.stringPool(b, at);
            else if (type == 0x0180) {
                resourceIds = new int[(size - header) / 4];
                for (int i = 0; i < resourceIds.length; i++) {
                    resourceIds[i] = Chunks.u32(b, at + header + 4 * i);
                    // the map gives the ids of the attribute names (string i):
                    // Android's are learned, for when its own table is missing
                    if ((resourceIds[i] >>> 24) == 1) Resources.learnAndroidAttr(str(i), resourceIds[i]);
                }
            } else if (type == 0x0102) {                   // start of an element
                int ext = at + header;
                name = str(Chunks.u32(b, ext + 4));
                int attrStart = Chunks.u16(b, ext + 8);
                attrSize = Chunks.u16(b, ext + 10);
                attrCount = Chunks.u16(b, ext + 12);
                element = ext + attrStart;
                depth++;
                return event = START_TAG;
            } else if (type == 0x0103) {                   // end of an element
                name = str(Chunks.u32(b, at + header + 4));
                attrCount = 0;
                return event = END_TAG;                   // depth drops on the next call, as in Android
            }
        }
        return event = END_DOCUMENT;
    }

    // XmlPullParser: this reader skips text, so only tags and the end come as events
    public int getEventType() { return event; }
    public int nextTag() { return next(); }
    public String getNamespace() { return ""; }
    public String getText() { return null; }
    public String getPositionDescription() { return "binary XML, element " + name + " at depth " + depth; }
    public boolean isEmptyElementTag() { return false; }
    public void require(int type, String namespace, String name) throws org.xmlpull.v1.XmlPullParserException {
        if (type != event || (name != null && !name.equals(this.name)))
            throw new org.xmlpull.v1.XmlPullParserException("expected " + name + " (event " + type + "), at " + this.name + " (event " + event + ")");
    }
    public void close() { }

    // AttributeSet's typed getters
    public int getAttributeResourceValue(int i, int def) {
        return getAttributeType(i) == TypedValue.TYPE_REFERENCE ? getAttributeData(i) : def;
    }
    public int getAttributeResourceValue(String ns, String attr, int def) {
        int i = indexOf(ns, attr);
        return i < 0 ? def : getAttributeResourceValue(i, def);
    }
    private boolean isIntType(int i) { int t = getAttributeType(i); return t >= TypedValue.TYPE_FIRST_INT && t <= TypedValue.TYPE_LAST_INT; }
    public int getAttributeIntValue(int i, int def) { return isIntType(i) ? getAttributeData(i) : def; }
    public int getAttributeIntValue(String ns, String attr, int def) {
        int i = indexOf(ns, attr);
        return i < 0 ? def : getAttributeIntValue(i, def);
    }
    public int getAttributeUnsignedIntValue(String ns, String attr, int def) { return getAttributeIntValue(ns, attr, def); }
    public boolean getAttributeBooleanValue(int i, boolean def) { return isIntType(i) ? getAttributeData(i) != 0 : def; }
    public boolean getAttributeBooleanValue(String ns, String attr, boolean def) {
        int i = indexOf(ns, attr);
        return i < 0 ? def : getAttributeBooleanValue(i, def);
    }
    public float getAttributeFloatValue(String ns, String attr, float def) {
        int i = indexOf(ns, attr);
        return i >= 0 && getAttributeType(i) == TypedValue.TYPE_FLOAT ? Float.intBitsToFloat(getAttributeData(i)) : def;
    }
    public String getIdAttribute() { return getAttributeValue(null, "id"); }
    public int getIdAttributeResourceValue(int def) { return getAttributeResourceValue(ANDROID, "id", def); }
    public int getStyleAttribute() {
        for (int i = 0; i < attrCount; i++) {
            String ns = getAttributeNamespace(i);
            if ("style".equals(getAttributeName(i)) && (ns == null || ns.isEmpty())) return getAttributeData(i);
        }
        return 0;
    }
    public String getClassAttribute() { return getAttributeValue(null, "class"); }

    public String getName() { return name; }
    public int getDepth() { return depth; }

    private String str(int index) { return index >= 0 && index < strings.length ? strings[index] : null; }
    private int attr(int i) { return element + i * attrSize; }

    // ---- AttributeSet
    public int getAttributeCount() { return attrCount; }
    public String getAttributeName(int i) { return str(Chunks.u32(b, attr(i) + 4)); }
    public String getAttributeNamespace(int i) { return str(Chunks.u32(b, attr(i))); }
    public int getAttributeNameResource(int i) {
        int n = Chunks.u32(b, attr(i) + 4);
        return n < resourceIds.length ? resourceIds[n] : 0;
    }
    public int getAttributeType(int i) { return Chunks.u8(b, attr(i) + 15); }
    public int getAttributeData(int i) { return Chunks.u32(b, attr(i) + 16); }

    /** The value as text: the original string if there is one, else a rendering of the typed value. */
    public String getAttributeValue(int i) {
        int raw = Chunks.u32(b, attr(i) + 8);
        if (raw != -1) return str(raw);
        int type = getAttributeType(i), data = getAttributeData(i);
        if (type == TypedValue.TYPE_STRING) return str(data);
        if (type == TypedValue.TYPE_INT_BOOLEAN) return data != 0 ? "true" : "false";
        if (type == TypedValue.TYPE_REFERENCE) return "@" + Integer.toHexString(data);
        if (type >= TypedValue.TYPE_FIRST_COLOR_INT && type <= TypedValue.TYPE_LAST_COLOR_INT) return "#" + Integer.toHexString(data);
        return Integer.toString(data);
    }

    public String getAttributeValue(String namespace, String attrName) {
        int i = indexOf(namespace, attrName);
        return i < 0 ? null : getAttributeValue(i);
    }

    /** The index of an attribute, or -1 (namespace null: any namespace). */
    public int indexOf(String namespace, String attrName) {
        for (int i = 0; i < attrCount; i++)
            if (attrName.equals(getAttributeName(i))) {
                String ns = getAttributeNamespace(i);
                if (namespace == null || namespace.equals(ns)) return i;
            }
        return -1;
    }
}
