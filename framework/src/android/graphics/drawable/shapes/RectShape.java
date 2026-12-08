package android.graphics.drawable.shapes;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

public class RectShape extends Shape {
    private final RectF rect = new RectF();
    protected final RectF rect() { return rect; }
    @Override protected void onResize(float w, float h) { rect.set(0, 0, w, h); }
    @Override public void draw(Canvas canvas, Paint paint) { canvas.drawRect(rect, paint); }
}
