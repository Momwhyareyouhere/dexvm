package android.graphics;

public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;
    public static final int FILTER_BITMAP_FLAG = 2;

    public enum Style { FILL, STROKE, FILL_AND_STROKE }
    public enum Cap { BUTT, ROUND, SQUARE }
    public enum Join { MITER, ROUND, BEVEL }

    private int flags;
    private int color = Color.BLACK;
    private Style style = Style.FILL;
    private Cap cap = Cap.BUTT;
    private Join join = Join.MITER;
    private float strokeWidth;
    private float textSize = 12;
    private Typeface typeface = Typeface.DEFAULT;
    private float shadowRadius, shadowDx, shadowDy;
    private int shadowColor;

    public Paint() { }
    public Paint(int flags) { this.flags = flags; }
    public Paint(Paint p) { set(p); }

    public void set(Paint p) {
        flags = p.flags; color = p.color; style = p.style; cap = p.cap; join = p.join;
        strokeWidth = p.strokeWidth; textSize = p.textSize; typeface = p.typeface;
        shadowRadius = p.shadowRadius; shadowDx = p.shadowDx; shadowDy = p.shadowDy; shadowColor = p.shadowColor;
    }

    public int getFlags() { return flags; }
    public void setFlags(int f) { flags = f; }
    public void setAntiAlias(boolean on) { flags = on ? flags | ANTI_ALIAS_FLAG : flags & ~ANTI_ALIAS_FLAG; }
    public boolean isAntiAlias() { return (flags & ANTI_ALIAS_FLAG) != 0; }
    public int getColor() { return color; }
    public void setColor(int c) { color = c; }
    public int getAlpha() { return color >>> 24; }
    public void setAlpha(int a) { color = (color & 0xffffff) | (a << 24); }
    public void setARGB(int a, int r, int g, int b) { color = Color.argb(a, r, g, b); }
    public Style getStyle() { return style; }
    public void setStyle(Style s) { style = s; }
    public Cap getStrokeCap() { return cap; }
    public void setStrokeCap(Cap c) { cap = c; }
    public Join getStrokeJoin() { return join; }
    public void setStrokeJoin(Join j) { join = j; }
    public float getStrokeWidth() { return strokeWidth; }
    public void setStrokeWidth(float w) { strokeWidth = w; }
    public float getTextSize() { return textSize; }
    public void setTextSize(float s) { textSize = s; }

    public Typeface getTypeface() { return typeface; }
    public Typeface setTypeface(Typeface t) { typeface = t == null ? Typeface.DEFAULT : t; return typeface; }

    /** In C, with the system's sans-serif font: the width the text takes. */
    private static native float nMeasureText(String text, float size, int weight);
    public float measureText(String text) { return nMeasureText(text, textSize, typeface.weight()); }

    /** A shadow under text (Canvas.drawText draws it; other shapes have none here). */
    public void setShadowLayer(float radius, float dx, float dy, int color) {
        shadowRadius = radius; shadowDx = dx; shadowDy = dy; shadowColor = color;
    }
    public void clearShadowLayer() { shadowRadius = 0; }
    public float getShadowLayerRadius() { return shadowRadius; }
    public float getShadowLayerDx() { return shadowDx; }
    public float getShadowLayerDy() { return shadowDy; }
    public int getShadowLayerColor() { return shadowColor; }
    /** Distance from the baseline up to the top of the text (negative, as Android); Roboto's proportions. */
    public float ascent() { return -0.928f * textSize; }
    public float descent() { return 0.244f * textSize; }
}
