package android.graphics;

import android.content.res.Resources;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Decodes PNG and JPEG pictures (in gfx.c: PNG with cairo, JPEG with the system's libturbojpeg). */
public class BitmapFactory {
    public static class Options {
        public boolean inJustDecodeBounds;
        public int inSampleSize;
        public Bitmap.Config inPreferredConfig = Bitmap.Config.ARGB_8888;
        public boolean inScaled = true, inMutable, inDither, inPurgeable, inInputShareable;
        public int inDensity, inTargetDensity, inScreenDensity;
        public int outWidth, outHeight;
        public String outMimeType;
        public Bitmap inBitmap;
        public byte[] inTempStorage;
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length) { return decodeByteArray(data, offset, length, null); }
    public static Bitmap decodeByteArray(byte[] data, int offset, int length, Options opts) {
        if (data == null || offset < 0 || length < 0 || offset + length > data.length) throw new ArrayIndexOutOfBoundsException();
        int sample = 1;
        if (opts != null && opts.inSampleSize > 1) while (sample * 2 <= opts.inSampleSize) sample *= 2;   // a power of 2, as Android
        boolean boundsOnly = opts != null && opts.inJustDecodeBounds;
        int[] size = new int[2];
        long h = Bitmap.nDecode(data, offset, length, boundsOnly ? -sample : sample, size);
        if (opts != null) {
            opts.outWidth = h != 0 || boundsOnly ? size[0] : -1;
            opts.outHeight = h != 0 || boundsOnly ? size[1] : -1;
            opts.outMimeType = mime(data, offset, length);
        }
        if (h == 0 || boundsOnly) return null;
        return new Bitmap(h, size[0], size[1]);
    }

    public static Bitmap decodeStream(InputStream in) { return decodeStream(in, null, null); }
    public static Bitmap decodeStream(InputStream in, Rect outPadding, Options opts) {
        if (in == null) return null;
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            byte[] b = out.toByteArray();
            return decodeByteArray(b, 0, b.length, opts);
        } catch (IOException e) {
            return null;
        }
    }

    public static Bitmap decodeResource(Resources res, int id) { return decodeResource(res, id, null); }
    public static Bitmap decodeResource(Resources res, int id, Options opts) {
        byte[] b = res.readFileResource(id);
        return b == null ? null : decodeByteArray(b, 0, b.length, opts);
    }

    public static Bitmap decodeFile(String path) { return decodeFile(path, null); }
    public static Bitmap decodeFile(String path, Options opts) {
        try {
            return decodeStream(new java.io.FileInputStream(path), null, opts);
        } catch (IOException e) {
            return null;
        }
    }

    private static String mime(byte[] d, int o, int n) {
        if (n >= 8 && (d[o] & 0xff) == 0x89 && d[o + 1] == 'P' && d[o + 2] == 'N' && d[o + 3] == 'G') return "image/png";
        if (n >= 3 && (d[o] & 0xff) == 0xff && (d[o + 1] & 0xff) == 0xd8) return "image/jpeg";
        return null;
    }
}
