package android.graphics;

/** Tints with one color in a blend mode (SRC_IN: the shape, in that color). */
public class PorterDuffColorFilter extends ColorFilter {
    final int color;
    final PorterDuff.Mode mode;

    public PorterDuffColorFilter(int color, PorterDuff.Mode mode) {
        this.color = color;
        this.mode = mode;
    }

    public int getColor() { return color; }
    public PorterDuff.Mode getMode() { return mode; }
}
