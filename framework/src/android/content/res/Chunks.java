package android.content.res;

/**
 * Reading Android's binary resource formats: little-endian numbers and the
 * string pool that resources.arsc and binary XML files both use.
 */
final class Chunks {
    static int u8(byte[] b, int p) { return b[p] & 0xff; }
    static int u16(byte[] b, int p) { return (b[p] & 0xff) | (b[p + 1] & 0xff) << 8; }
    static int u32(byte[] b, int p) { return u16(b, p) | u16(b, p + 2) << 16; }

    /** A string pool chunk (type 0x0001) at p: its strings. */
    static String[] stringPool(byte[] b, int p) {
        int headerSize = u16(b, p + 2);
        int count = u32(b, p + 8);
        int flags = u32(b, p + 16);
        int stringsStart = u32(b, p + 20);
        boolean utf8 = (flags & 0x100) != 0;
        String[] out = new String[count];
        for (int i = 0; i < count; i++) {
            int s = p + stringsStart + u32(b, p + headerSize + 4 * i);
            out[i] = utf8 ? utf8String(b, s) : utf16String(b, s);
        }
        return out;
    }

    private static String utf16String(byte[] b, int p) {
        int len = u16(b, p);
        p += 2;
        if ((len & 0x8000) != 0) { len = (len & 0x7fff) << 16 | u16(b, p); p += 2; }
        char[] c = new char[len];
        for (int i = 0; i < len; i++) c[i] = (char) u16(b, p + 2 * i);
        return new String(c);
    }

    private static String utf8String(byte[] b, int p) {
        // the length in UTF-16 units, then in bytes (each 1 or 2 bytes long)
        int n = u8(b, p++);
        if ((n & 0x80) != 0) p++;
        int bytes = u8(b, p++);
        if ((bytes & 0x80) != 0) bytes = (bytes & 0x7f) << 8 | u8(b, p++);
        char[] c = new char[bytes];
        int len = 0, end = p + bytes;
        while (p < end) {
            int x = u8(b, p++);
            if (x >= 0xe0 && p + 1 < end) { x = (x & 0x0f) << 12 | (u8(b, p) & 0x3f) << 6 | (u8(b, p + 1) & 0x3f); p += 2; }
            else if (x >= 0xc0 && p < end) { x = (x & 0x1f) << 6 | (u8(b, p) & 0x3f); p++; }
            c[len++] = (char) x;
        }
        return new String(c, 0, len);
    }
}
