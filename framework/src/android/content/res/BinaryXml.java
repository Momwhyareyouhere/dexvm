package android.content.res;

import android.util.AttributeSet;
import android.util.TypedValue;

/**
 * A compiled ("binary") XML file from an APK: layouts, drawables, the
 * manifest. Walk it with next(); while on a start tag, it is that element's
 * AttributeSet.
 */
public final class BinaryXml implements AttributeSet {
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

    public BinaryXml(byte[] data) {
        b = data;
        if (Chunks.u16(b, 0) != 0x0003) throw new IllegalArgumentException("not a binary XML file");
        pos = Chunks.u16(b, 2);
    }

    /** Moves to the next start tag, end tag or the end of the document. */
    public int next() {
        while (pos < b.length) {
            int type = Chunks.u16(b, pos), header = Chunks.u16(b, pos + 2), size = Chunks.u32(b, pos + 4);
            int at = pos;
            pos += size;
            if (type == 0x0001) strings = Chunks.stringPool(b, at);
            else if (type == 0x0180) {
                resourceIds = new int[(size - header) / 4];
                for (int i = 0; i < resourceIds.length; i++) resourceIds[i] = Chunks.u32(b, at + header + 4 * i);
            } else if (type == 0x0102) {                   // start of an element
                int ext = at + header;
                name = str(Chunks.u32(b, ext + 4));
                int attrStart = Chunks.u16(b, ext + 8);
                attrSize = Chunks.u16(b, ext + 10);
                attrCount = Chunks.u16(b, ext + 12);
                element = ext + attrStart;
                depth++;
                return START_TAG;
            } else if (type == 0x0103) {                   // end of an element
                name = str(Chunks.u32(b, at + header + 4));
                attrCount = 0;
                depth--;
                return END_TAG;
            }
        }
        return END_DOCUMENT;
    }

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
