package android.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.Paint;

public class ColorDrawable extends Drawable {
    private final Paint paint = new Paint();

    public ColorDrawable() { this(0); }
    public ColorDrawable(int color) { paint.setColor(color); }

    public int getColor() { return paint.getColor(); }
    public void setColor(int color) { paint.setColor(color); }

    @Override public void draw(Canvas canvas) {
        if ((paint.getColor() >>> 24) != 0) canvas.drawRect(getBounds(), paint);
    }
}
