package android.graphics;

/**
 * A font: the system's sans-serif, regular, light (fontFamily="sans-serif-light")
 * or bold. Italic is drawn upright.
 */
public class Typeface {
    public static final int NORMAL = 0, BOLD = 1, ITALIC = 2, BOLD_ITALIC = 3;
    /** The weights gfx.c knows (Canvas.nDrawText, Paint.nMeasureText) */
    static final int REGULAR = 0, LIGHT = 1, HEAVY = 2;

    public static final Typeface DEFAULT = new Typeface(REGULAR, NORMAL);
    public static final Typeface DEFAULT_BOLD = new Typeface(HEAVY, BOLD);
    public static final Typeface SANS_SERIF = DEFAULT;
    public static final Typeface SERIF = DEFAULT;
    public static final Typeface MONOSPACE = DEFAULT;
    private static final Typeface LIGHT_FACE = new Typeface(LIGHT, NORMAL);

    private final int weight, style;
    private Typeface(int weight, int style) { this.weight = weight; this.style = style; }

    public static Typeface create(String familyName, int style) {
        if ((style & BOLD) != 0) return new Typeface(HEAVY, style);
        if (familyName != null && familyName.endsWith("-light")) return LIGHT_FACE;
        return style == NORMAL ? DEFAULT : new Typeface(REGULAR, style);
    }
    public static Typeface create(Typeface family, int style) {
        if ((style & BOLD) != 0) return new Typeface(HEAVY, style);
        int w = family != null && family.weight == LIGHT ? LIGHT : REGULAR;
        return new Typeface(w, style);
    }
    public static Typeface defaultFromStyle(int style) { return create((Typeface) null, style); }

    public int getStyle() { return style; }
    public boolean isBold() { return (style & BOLD) != 0; }
    public boolean isItalic() { return (style & ITALIC) != 0; }
    public boolean isLight() { return weight == LIGHT; }
    int weight() { return weight; }
}
