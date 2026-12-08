package android.graphics;

/** A font: only Android's sans-serif, regular or light (fontFamily="sans-serif-light"). */
public class Typeface {
    public static final int NORMAL = 0, BOLD = 1, ITALIC = 2, BOLD_ITALIC = 3;
    public static final Typeface DEFAULT = new Typeface(false);
    public static final Typeface SANS_SERIF = DEFAULT;

    private final boolean light;
    private Typeface(boolean light) { this.light = light; }

    public static Typeface create(String familyName, int style) {
        return familyName != null && familyName.endsWith("-light") ? new Typeface(true) : DEFAULT;
    }
    public boolean isLight() { return light; }
}
