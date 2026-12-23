package android.graphics;

/**
 * What views draw on: an image in memory, drawn with cairo (gfx.c). A Canvas
 * made without a size draws nothing; it only counts the drawing calls.
 */
public class Canvas {
    private final long target;          // the C DrawTarget, 0 for none
    private final int width, height;
    private int saveCount = 1;
    private int[] layers = new int[16];  // per save: the layer's alpha, or -1 if not a layer
    public int drawCalls;

    private static native long nCreate(int width, int height);
    private static native void nPaint(long t, int color, int style, float strokeWidth, int cap, int join, boolean antiAlias);
    private static native void nSave(long t);
    private static native void nRestore(long t);
    private static native void nPushLayer(long t);
    private static native void nPopLayer(long t, int alpha);
    private static native void nTranslate(long t, float dx, float dy);
    private static native void nScale(long t, float sx, float sy);
    private static native void nRotate(long t, float degrees);
    private static native void nConcat(long t, float[] matrix);
    private static native void nClipRect(long t, float l, float top, float r, float b);
    private static native void nDrawColor(long t, int color);
    private static native void nDrawRect(long t, float l, float top, float r, float b);
    private static native void nDrawOval(long t, float l, float top, float r, float b);
    private static native void nDrawLine(long t, float x0, float y0, float x1, float y1);
    private static native void nDrawPath(long t, float[] ops, int length);
    private static native void nDrawText(long t, String text, float x, float y, float size, int weight);
    private static native void nDrawBitmap(long t, long bitmap, float sl, float st, float sr, float sb,
                                           float dl, float dt, float dr, float db, int alpha);
    private static native boolean nWritePng(long t, String path);

    public Canvas() { target = 0; width = height = 0; }
    public Canvas(int width, int height) {
        this.width = width;
        this.height = height;
        target = nCreate(width, height);
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    /** For the window (WindowSurface): the picture's handle */
    public long nativeTarget() { return target; }
    public boolean writePng(String path) { return nWritePng(target, path); }

    private int push(int layerAlpha) {
        if (saveCount == layers.length) {
            int[] bigger = new int[layers.length * 2];
            System.arraycopy(layers, 0, bigger, 0, layers.length);
            layers = bigger;
        }
        layers[saveCount] = layerAlpha;
        nSave(target);
        if (layerAlpha >= 0) nPushLayer(target);
        return saveCount++;
    }

    public int save() { return push(-1); }
    public int saveLayerAlpha(float l, float t, float r, float b, int alpha, int flags) { return push(Math.max(0, Math.min(255, alpha))); }
    public void restore() {
        if (saveCount <= 1) throw new IllegalStateException("Underflow in restore - more restores than saves");
        saveCount--;
        if (layers[saveCount] >= 0) nPopLayer(target, layers[saveCount]);
        nRestore(target);
    }
    public void restoreToCount(int count) { while (saveCount > Math.max(1, count)) restore(); }
    public int getSaveCount() { return saveCount; }

    public void translate(float dx, float dy) { nTranslate(target, dx, dy); }
    public void scale(float sx, float sy) { nScale(target, sx, sy); }
    public final void scale(float sx, float sy, float px, float py) { translate(px, py); scale(sx, sy); translate(-px, -py); }
    public void rotate(float degrees) { nRotate(target, degrees); }
    public final void rotate(float degrees, float px, float py) { translate(px, py); rotate(degrees); translate(-px, -py); }
    public void concat(Matrix matrix) {
        if (matrix == null) return;
        float[] v = new float[9];
        matrix.getValues(v);
        nConcat(target, v);
    }
    public boolean clipRect(float l, float t, float r, float b) { nClipRect(target, l, t, r, b); return r > l && b > t; }
    public boolean clipRect(int l, int t, int r, int b) { return clipRect((float) l, (float) t, (float) r, (float) b); }
    public boolean clipRect(Rect r) { return clipRect((float) r.left, r.top, r.right, r.bottom); }

    private void use(Paint p) {
        drawCalls++;
        nPaint(target, p.getColor(), p.getStyle().ordinal(), p.getStrokeWidth(), p.getStrokeCap().ordinal(),
                p.getStrokeJoin().ordinal(), p.isAntiAlias());
    }

    public void drawColor(int color) { drawCalls++; nDrawColor(target, color); }
    public void drawRect(float l, float t, float r, float b, Paint paint) { use(paint); nDrawRect(target, l, t, r, b); }
    public void drawRect(Rect r, Paint paint) { drawRect(r.left, r.top, r.right, r.bottom, paint); }
    public void drawRect(RectF r, Paint paint) { drawRect(r.left, r.top, r.right, r.bottom, paint); }
    public void drawOval(RectF oval, Paint paint) { use(paint); nDrawOval(target, oval.left, oval.top, oval.right, oval.bottom); }
    public void drawCircle(float cx, float cy, float radius, Paint paint) { use(paint); nDrawOval(target, cx - radius, cy - radius, cx + radius, cy + radius); }
    /** A rectangle with rounded corners (each a quarter ellipse, from Bezier curves). */
    public void drawRoundRect(RectF r, float rx, float ry, Paint paint) {
        rx = Math.min(rx, r.width() / 2);
        ry = Math.min(ry, r.height() / 2);
        if (rx <= 0 || ry <= 0) { drawRect(r, paint); return; }
        final float k = 0.5522848f;                       // Bezier handle length for a quarter circle
        float l = r.left, t = r.top, R = r.right, b = r.bottom, kx = rx * k, ky = ry * k;
        Path p = new Path();
        p.moveTo(l + rx, t);
        p.lineTo(R - rx, t);
        p.cubicTo(R - rx + kx, t, R, t + ry - ky, R, t + ry);
        p.lineTo(R, b - ry);
        p.cubicTo(R, b - ry + ky, R - rx + kx, b, R - rx, b);
        p.lineTo(l + rx, b);
        p.cubicTo(l + rx - kx, b, l, b - ry + ky, l, b - ry);
        p.lineTo(l, t + ry);
        p.cubicTo(l, t + ry - ky, l + rx - kx, t, l + rx, t);
        p.close();
        drawPath(p, paint);
    }
    public void drawRoundRect(float l, float t, float r, float b, float rx, float ry, Paint paint) { drawRoundRect(new RectF(l, t, r, b), rx, ry, paint); }

    public void drawLine(float x0, float y0, float x1, float y1, Paint paint) { use(paint); nDrawLine(target, x0, y0, x1, y1); }
    public void drawPath(Path path, Paint paint) { use(paint); nDrawPath(target, path.ops(), path.opsLength()); }
    public void drawText(String text, float x, float y, Paint paint) {
        float r = paint.getShadowLayerRadius();
        int sc = paint.getShadowLayerColor();
        if (r > 0 && (sc >>> 24) != 0) {
            // A blurred shadow, roughly: copies of the text in rings around it, each faint
            drawCalls++;
            int a = Math.max(1, (sc >>> 24) * (paint.getColor() >>> 24) / 255 / 6);
            nPaint(target, (sc & 0xffffff) | (a << 24), 0, 0, 0, 0, true);
            float sx = x + paint.getShadowLayerDx(), sy = y + paint.getShadowLayerDy();
            for (int ring = 1; ring <= 3; ring++) {
                float d = r * ring / 4;
                for (int k = 0; k < 8; k++) {
                    double angle = Math.PI / 4 * k;
                    nDrawText(target, text, sx + (float) Math.cos(angle) * d, sy + (float) Math.sin(angle) * d,
                            paint.getTextSize(), paint.getTypeface().weight());
                }
            }
        }
        use(paint);
        nDrawText(target, text, x, y, paint.getTextSize(), paint.getTypeface().weight());
    }

    public void drawBitmap(Bitmap bitmap, Rect src, RectF dst, Paint paint) {
        if (dst == null) return;
        bitmap(bitmap, src, dst.left, dst.top, dst.right, dst.bottom, paint);
    }
    public void drawBitmap(Bitmap bitmap, Rect src, Rect dst, Paint paint) {
        if (dst == null) return;
        bitmap(bitmap, src, dst.left, dst.top, dst.right, dst.bottom, paint);
    }
    public void drawBitmap(Bitmap bitmap, float left, float top, Paint paint) {
        bitmap(bitmap, null, left, top, left + bitmap.getWidth(), top + bitmap.getHeight(), paint);
    }
    private void bitmap(Bitmap b, Rect src, float l, float t, float r, float bottom, Paint paint) {
        if (b.isRecycled()) throw new RuntimeException("Canvas: trying to use a recycled bitmap " + b);
        drawCalls++;
        float sl = 0, st = 0, sr = b.getWidth(), sb = b.getHeight();
        if (src != null) { sl = src.left; st = src.top; sr = src.right; sb = src.bottom; }
        nDrawBitmap(target, b.nativeHandle(), sl, st, sr, sb, l, t, r, bottom, paint != null ? paint.getAlpha() : 255);
    }
}
