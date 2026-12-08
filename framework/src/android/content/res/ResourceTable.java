package android.content.res;

import android.util.TypedValue;

/**
 * resources.arsc: for each resource id (0x7fTTEEEE: package, type, entry) its
 * value. A resource can have several values for different devices
 * ("configurations"); this takes the default one, else the first.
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

    private void readPackage(int p) {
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

    private void readType(int c) {
        int header = Chunks.u16(b, c + 2);
        int id = Chunks.u8(b, c + 8);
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
            int off = Chunks.u32(b, c + header + 4 * i);
            if (off == -1) continue;
            if (entries[id][i] != 0 && (fromDefault[id][i] || !isDefault)) continue;   // keep the default
            entries[id][i] = c + entriesStart + off;
            fromDefault[id][i] = isDefault;
        }
    }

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
        if (p == 0 || (Chunks.u16(b, p + 2) & 1) != 0) return false;    // missing, or complex (a style)
        int value = p + Chunks.u16(b, p);
        v.type = Chunks.u8(b, value + 3);
        v.data = Chunks.u32(b, value + 4);
        v.string = v.type == TypedValue.TYPE_STRING ? values[v.data] : null;
        v.resourceId = id;
        return true;
    }

    /** "type/name" of a resource, for messages */
    String name(int id) {
        int p = entry(id);
        int t = (id >> 16) & 0xff;
        if (p == 0 || t == 0 || t > types.length) return "0x" + Integer.toHexString(id);
        return types[t - 1] + "/" + keys[Chunks.u32(b, p + 4)];
    }
}
