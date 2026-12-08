package android.graphics;

public class Color {
    public static final int BLACK = 0xff000000;
    public static final int WHITE = 0xffffffff;
    public static final int TRANSPARENT = 0;
    public static final int RED = 0xffff0000;
    public static final int GREEN = 0xff00ff00;
    public static final int BLUE = 0xff0000ff;
    public static final int GRAY = 0xff888888;

    public static int alpha(int c) { return c >>> 24; }
    public static int red(int c) { return (c >> 16) & 0xff; }
    public static int green(int c) { return (c >> 8) & 0xff; }
    public static int blue(int c) { return c & 0xff; }
    public static int rgb(int r, int g, int b) { return 0xff000000 | (r << 16) | (g << 8) | b; }
    public static int argb(int a, int r, int g, int b) { return (a << 24) | (r << 16) | (g << 8) | b; }

    /** "#rrggbb" or "#aarrggbb" */
    public static int parseColor(String s) {
        if (s.length() > 0 && s.charAt(0) == '#') {
            long v = 0;
            for (int i = 1; i < s.length(); i++) {
                int d = Character.digit(s.charAt(i), 16);
                if (d < 0) throw new IllegalArgumentException("Unknown color");
                v = v * 16 + d;
            }
            if (s.length() == 7) return (int) (v | 0xff000000L);
            if (s.length() == 9) return (int) v;
        }
        throw new IllegalArgumentException("Unknown color");
    }
}
