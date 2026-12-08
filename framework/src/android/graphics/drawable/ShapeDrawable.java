package android.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.shapes.Shape;

public class ShapeDrawable extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shape shape;

    public ShapeDrawable() { }
    public ShapeDrawable(Shape s) { shape = s; }

    public Paint getPaint() { return paint; }
    public Shape getShape() { return shape; }
    public void setShape(Shape s) { shape = s; }

    @Override protected void onBoundsChange(Rect b) { if (shape != null) shape.resize(b.width(), b.height()); }

    @Override public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (shape == null) { canvas.drawRect(b, paint); return; }
        int count = canvas.save();
        canvas.translate(b.left, b.top);
        shape.draw(canvas, paint);
        canvas.restoreToCount(count);
    }
}
