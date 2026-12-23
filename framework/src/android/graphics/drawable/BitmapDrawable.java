package android.graphics.drawable;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

/** Draws a Bitmap stretched into its bounds. */
public class BitmapDrawable extends Drawable {
    private final Bitmap bitmap;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);

    public BitmapDrawable(Bitmap bitmap) { this.bitmap = bitmap; }
    public BitmapDrawable(Resources res, Bitmap bitmap) { this.bitmap = bitmap; }

    public final Bitmap getBitmap() { return bitmap; }
    public final Paint getPaint() { return paint; }

    @Override public int getIntrinsicWidth() { return bitmap != null ? bitmap.getWidth() : -1; }
    @Override public int getIntrinsicHeight() { return bitmap != null ? bitmap.getHeight() : -1; }
    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public int getAlpha() { return paint.getAlpha(); }

    @Override public void draw(Canvas canvas) {
        if (bitmap != null && !bitmap.isRecycled()) canvas.drawBitmap(bitmap, null, getBounds(), paint);
    }
}
