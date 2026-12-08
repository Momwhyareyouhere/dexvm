package android.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** A <shape> from XML: a filled rectangle or oval (gradients are not supported yet). */
public class GradientDrawable extends Drawable {
    public static final int RECTANGLE = 0, OVAL = 1;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int shape = RECTANGLE;
    private float radius;

    public GradientDrawable() { paint.setColor(0); }
    public void setShape(int shape) { this.shape = shape; }
    public void setColor(int color) { paint.setColor(color); }
    public void setCornerRadius(float r) { radius = r; }
    public int getShape() { return shape; }
    public int getColor() { return paint.getColor(); }

    @Override public void draw(Canvas canvas) {
        if ((paint.getColor() >>> 24) == 0) return;
        RectF r = new RectF(getBounds());
        if (shape == OVAL) canvas.drawOval(r, paint);
        else canvas.drawRect(r, paint);
    }
}
