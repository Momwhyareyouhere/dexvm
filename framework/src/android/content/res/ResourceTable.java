package android.content.res;

import android.util.TypedValue;

/**
 * resources.arsc: for each resource id (0xPPTTEEEE: package, type, entry) its
 * value. A resource can have several values for different devices
 * ("configurations"); this takes the default one, else the first.
 *
 * Simple entries hold one value; complex ones ("bags") hold a parent and a
 * list of attribute -> value pairs: styles and themes.
 */
final class ResourceTable {
    private final byte[] b;
    private String[] values = new String[0];     // the global string pool: string values
    private String[] keys = new String[0];       // entry names
    private String[] types = new String[0];      // type names ("layout", "color" ...)
    private int packageId;
    // per type id, per entry: the offset of its entry in b (0: none)
    private int[][] entries = new int[256][];
    private boolean[][] fromDefault = new boolean[256][];

    ResourceTable(byte[] data) {
        b = data;
        if (b == null) return;
        int header = Chunks.u16(b, 2);
        for (int p = header; p < b.length; ) {
            int type = Chunks.u16(b, p), size = Chunks.u32(b, p + 4);
            if (type == 0x0001) values = Chunks.stringPool(b, p);
            else if (type == 0x0200) readPackage(p);
            p += size;
        }
    }

    private boolean havePackage;

    private void readPackage(int p) {
        // Android's own table has small extra packages with the same id after
        // the main one (resources staged for newer versions), each with its
        // own type and name lists: only the first package is read.
        if (havePackage) return;
        havePackage = true;
        int header = Chunks.u16(b, p + 2), size = Chunks.u32(b, p + 4);
        packageId = Chunks.u32(b, p + 8);
        int typeStrings = Chunks.u32(b, p + 268), keyStrings = Chunks.u32(b, p + 276);
        types = Chunks.stringPool(b, p + typeStrings);
        keys = Chunks.stringPool(b, p + keyStrings);
        for (int c = p + header; c < p + size; ) {
            int type = Chunks.u16(b, c), csize = Chunks.u32(b, c + 4);
            if (type == 0x0201) readType(c);
            c += csize;
        }
    }

    int packageId() { return packageId; }

    private void readType(int c) {
        int header = Chunks.u16(b, c + 2);
        int id = Chunks.u8(b, c + 8);
        int flags = Chunks.u8(b, c + 9);   // 1: sparse, 2: 16-bit offsets
        int count = Chunks.u32(b, c + 12), entriesStart = Chunks.u32(b, c + 16);
        boolean isDefault = isDefaultConfig(c + 20);
        if (entries[id] == null || entries[id].length < count) {
            int[] e = new int[count];
            boolean[] d = new boolean[count];
            if (entries[id] != null)
                for (int i = 0; i < entries[id].length; i++) { e[i] = entries[id][i]; d[i] = fromDefault[id][i]; }
            entries[id] = e;
            fromDefault[id] = d;
        }
        for (int i = 0; i < count; i++) {
            int index = i, off;
            if ((flags & 1) != 0) {             // sparse: (entry index, offset / 4) pairs
                index = Chunks.u16(b, c + header + 4 * i);
                off = Chunks.u16(b, c + header + 4 * i + 2) * 4;
            } else if ((flags & 2) != 0) {      // 16-bit offsets / 4, 0xffff: none
                int o = Chunks.u16(b, c + header + 2 * i);
                if (o == 0xffff) continue;
                off = o * 4;
            } else {
                off = Chunks.u32(b, c + header + 4 * i);
                if (off == -1) continue;
            }
            if (index >= entries[id].length) grow(id, index + 1);
            if (entries[id][index] != 0 && (fromDefault[id][index] || !isDefault)) continue;   // keep the default
            entries[id][index] = c + entriesStart + off;
            fromDefault[id][index] = isDefault;
        }
    }

    private void grow(int id, int n) {
        int[] e = new int[n];
        boolean[] d = new boolean[n];
        for (int i = 0; i < entries[id].length; i++) { e[i] = entries[id][i]; d[i] = fromDefault[id][i]; }
        entries[id] = e;
        fromDefault[id] = d;
    }

    private static final int FLAG_COMPLEX = 1, FLAG_COMPACT = 8;

    private int flags(int p) { return Chunks.u16(b, p + 2); }
    private int key(int p) { return (flags(p) & FLAG_COMPACT) != 0 ? Chunks.u16(b, p) : Chunks.u32(b, p + 4); }

    /** A configuration with nothing set (only its size): the default one. */
    private boolean isDefaultConfig(int p) {
        int size = Chunks.u32(b, p);
        for (int i = 4; i < size; i++) if (b[p + i] != 0) return false;
        return true;
    }

    private int entry(int id) {
        if ((id >>> 24) != packageId) return 0;
        int t = (id >> 16) & 0xff, e = id & 0xffff;
        if (entries[t] == null || e >= entries[t].length) return 0;
        return entries[t][e];
    }

    /** Fills v with a simple value; false if there is none (or it is a style). */
    boolean getValue(int id, TypedValue v) {
        int p = entry(id);
        if (p == 0 || (flags(p) & FLAG_COMPLEX) != 0) return false;    // missing, or complex (a style)
        if ((flags(p) & FLAG_COMPACT) != 0) {      // the value is inside the entry
            v.type = flags(p) >>> 8;
            v.data = Chunks.u32(b, p + 4);
        } else {
            int value = p + Chunks.u16(b, p);
            v.type = Chunks.u8(b, value + 3);
            v.data = Chunks.u32(b, value + 4);
        }
        v.string = v.type == TypedValue.TYPE_STRING ? values[v.data] : null;
        v.resourceId = id;
        return true;
    }

    /** True if the resource exists and is a style (a bag). */
    boolean isBag(int id) {
        int p = entry(id);
        return p != 0 && (flags(p) & FLAG_COMPLEX) != 0;
    }

    /** A style's parent (0: none). */
    int bagParent(int id) {
        int p = entry(id);
        return p != 0 && (flags(p) & FLAG_COMPLEX) != 0 ? Chunks.u32(b, p + 8) : 0;
    }

    /**
     * A style's own items (not its parent's): for each, calls into with the
     * attribute id and its value.
     */
    void bagItems(int id, Style into) {
        int p = entry(id);
        if (p == 0 || (flags(p) & FLAG_COMPLEX) == 0) return;
        int count = Chunks.u32(b, p + 12);
        int m = p + Chunks.u16(b, p);
        for (int i = 0; i < count; i++, m += 12) {
            int type = Chunks.u8(b, m + 7), data = Chunks.u32(b, m + 8);
            into.put(Chunks.u32(b, m), type, data, type == TypedValue.TYPE_STRING ? values[data] : null);
        }
    }

    /** The id of the resource "type/name" in this table, or 0. */
    int identifier(String type, String name) {
        for (int t = 1; t <= types.length; t++) {
            if (!types[t - 1].equals(type) || entries[t] == null) continue;
            for (int e = 0; e < entries[t].length; e++) {
                int p = entries[t][e];
                if (p != 0 && keys[key(p)].equals(name)) return (packageId << 24) | (t << 16) | e;
            }
        }
        return 0;
    }

    /** "type/name" of a resource, for messages */
    String name(int id) {
        int p = entry(id);
        int t = (id >> 16) & 0xff;
        if (p == 0 || t == 0 || t > types.length) return "0x" + Integer.toHexString(id);
        String pkg = packageId == 1 ? "android:" : "";
        return pkg + types[t - 1] + "/" + keys[key(p)];
    }
}
