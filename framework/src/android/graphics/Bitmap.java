package android.graphics;

/** A picture in memory (a cairo image in gfx.c), made by BitmapFactory. */
public final class Bitmap {
    public enum Config { ALPHA_8, RGB_565, ARGB_4444, ARGB_8888, RGBA_F16, HARDWARE }
    public enum CompressFormat { JPEG, PNG, WEBP, WEBP_LOSSY, WEBP_LOSSLESS }

    private long handle;
    private final int width, height;

    static native long nDecode(byte[] data, int offset, int length, int sampleSize, int[] size);
    private static native void nFree(long handle);

    Bitmap(long handle, int width, int height) { this.handle = handle; this.width = width; this.height = height; }

    long nativeHandle() { return handle; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getScaledWidth(int density) { return width; }
    public int getScaledHeight(int density) { return height; }
    public int getDensity() { return 160; }
    public void setDensity(int density) { }
    public Config getConfig() { return Config.ARGB_8888; }
    public boolean hasAlpha() { return true; }
    public int getByteCount() { return width * height * 4; }
    public int getAllocationByteCount() { return getByteCount(); }
    public boolean isMutable() { return false; }
    public boolean isRecycled() { return handle == 0; }
    public void recycle() { if (handle != 0) { nFree(handle); handle = 0; } }
}
