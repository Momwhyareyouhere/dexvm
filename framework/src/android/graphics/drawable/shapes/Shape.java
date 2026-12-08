package android.graphics.drawable.shapes;

import android.graphics.Canvas;
import android.graphics.Paint;

public abstract class Shape {
    private float width, height;
    public final float getWidth() { return width; }
    public final float getHeight() { return height; }
    public final void resize(float w, float h) { width = Math.max(0, w); height = Math.max(0, h); onResize(width, height); }
    protected void onResize(float w, float h) { }
    public abstract void draw(Canvas canvas, Paint paint);
}
