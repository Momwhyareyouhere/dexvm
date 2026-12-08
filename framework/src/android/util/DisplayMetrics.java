package android.util;

public class DisplayMetrics {
    public static final int DENSITY_DEFAULT = 160;
    public int widthPixels;
    public int heightPixels;
    public float density;
    public int densityDpi;
    public float scaledDensity;
    public float xdpi;
    public float ydpi;

    public void setTo(DisplayMetrics o) {
        widthPixels = o.widthPixels; heightPixels = o.heightPixels; density = o.density;
        densityDpi = o.densityDpi; scaledDensity = o.scaledDensity; xdpi = o.xdpi; ydpi = o.ydpi;
    }
}
