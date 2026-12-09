package android.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

/** A <shape> from XML: a filled rectangle (corners may be round) or oval. Gradients are not supported yet. */
public class GradientDrawable extends Drawable {
    public static final int RECTANGLE = 0, OVAL = 1, LINE = 2, RING = 3;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int shape = RECTANGLE, color, strokeWidth, strokeColor;
    private float radius;
    private Rect padding;
    private int width = -1, height = -1;

    public GradientDrawable() { }
    public void setShape(int shape) { this.shape = shape; invalidateSelf(); }
    public void setColor(int color) { this.color = color; invalidateSelf(); }
    public void setColor(android.content.res.ColorStateList c) { setColor(c == null ? 0 : c.getDefaultColor()); }
    public void setCornerRadius(float r) { radius = r; invalidateSelf(); }
    public float getCornerRadius() { return radius; }
    public void setStroke(int width, int color) { strokeWidth = width; strokeColor = color; invalidateSelf(); }
    public void setSize(int w, int h) { width = w; height = h; }
    public int getShape() { return shape; }
    public int getColor() { return color; }

    void setPadding(int l, int t, int r, int b) { padding = new Rect(l, t, r, b); }

    @Override public boolean getPadding(Rect p) {
        if (padding == null) return super.getPadding(p);
        p.set(padding.left, padding.top, padding.right, padding.bottom);
        return true;
    }

    @Override public int getIntrinsicWidth() { return width; }
    @Override public int getIntrinsicHeight() { return height; }

    @Override public void draw(Canvas canvas) {
        RectF r = new RectF(getBounds());
        int c = filtered(color);
        if ((c >>> 24) != 0) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(c);
            fill(canvas, r);
        }
        if (strokeWidth > 0 && (strokeColor >>> 24) != 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(strokeWidth);
            paint.setColor(filtered(strokeColor));
            float h = strokeWidth / 2f;
            fill(canvas, new RectF(r.left + h, r.top + h, r.right - h, r.bottom - h));
        }
    }

    private void fill(Canvas canvas, RectF r) {
        if (shape == OVAL) canvas.drawOval(r, paint);
        else if (radius > 0) canvas.drawRoundRect(r, radius, radius, paint);
        else canvas.drawRect(r, paint);
    }
}
