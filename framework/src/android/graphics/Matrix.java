package android.graphics;

/** A 3x3 transform for 2D points (Android's layout: values[0..8], row by row). */
public class Matrix {
    private final float[] m = new float[9];

    public Matrix() { reset(); }
    public Matrix(Matrix src) { set(src); }

    public void reset() { for (int i = 0; i < 9; i++) m[i] = 0; m[0] = m[4] = m[8] = 1; }
    public void set(Matrix src) { if (src == null) reset(); else System.arraycopy(src.m, 0, m, 0, 9); }
    public void getValues(float[] values) { System.arraycopy(m, 0, values, 0, 9); }
    public boolean isIdentity() { return m[0] == 1 && m[1] == 0 && m[2] == 0 && m[3] == 0 && m[4] == 1 && m[5] == 0 && m[6] == 0 && m[7] == 0 && m[8] == 1; }

    // this = a * b
    private void multiply(float[] a, float[] b) {
        float[] r = new float[9];
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 3; col++)
                r[row * 3 + col] = a[row * 3] * b[col] + a[row * 3 + 1] * b[3 + col] + a[row * 3 + 2] * b[6 + col];
        System.arraycopy(r, 0, m, 0, 9);
    }
    private static float[] translate(float dx, float dy) { return new float[] {1, 0, dx, 0, 1, dy, 0, 0, 1}; }
    private static float[] scale(float sx, float sy) { return new float[] {sx, 0, 0, 0, sy, 0, 0, 0, 1}; }
    private static float[] rotate(float degrees) {
        double r = Math.toRadians(degrees);
        float c = (float) Math.cos(r), s = (float) Math.sin(r);
        return new float[] {c, -s, 0, s, c, 0, 0, 0, 1};
    }

    public void setTranslate(float dx, float dy) { reset(); m[2] = dx; m[5] = dy; }
    public void setScale(float sx, float sy) { reset(); m[0] = sx; m[4] = sy; }
    public void setRotate(float degrees) { reset(); multiply(m.clone(), rotate(degrees)); }
    // pre: the new transform happens first (this * T); post: last (T * this)
    public boolean preTranslate(float dx, float dy) { multiply(m.clone(), translate(dx, dy)); return true; }
    public boolean postTranslate(float dx, float dy) { multiply(translate(dx, dy), m.clone()); return true; }
    public boolean preScale(float sx, float sy) { multiply(m.clone(), scale(sx, sy)); return true; }
    public boolean postScale(float sx, float sy) { multiply(scale(sx, sy), m.clone()); return true; }
    public boolean preRotate(float degrees) { multiply(m.clone(), rotate(degrees)); return true; }
    public boolean postRotate(float degrees) { multiply(rotate(degrees), m.clone()); return true; }
    public boolean preConcat(Matrix other) { multiply(m.clone(), other.m.clone()); return true; }
    public boolean postConcat(Matrix other) { multiply(other.m.clone(), m.clone()); return true; }

    /** Transforms points given as x0, y0, x1, y1, ... in place. */
    public void mapPoints(float[] pts) { mapPoints(pts, 0, pts, 0, pts.length / 2); }
    public void mapPoints(float[] dst, float[] src) { mapPoints(dst, 0, src, 0, src.length / 2); }
    public void mapPoints(float[] dst, int dstIndex, float[] src, int srcIndex, int pointCount) {
        for (int i = 0; i < pointCount; i++) {
            float x = src[srcIndex + 2 * i], y = src[srcIndex + 2 * i + 1];
            float w = m[6] * x + m[7] * y + m[8];
            dst[dstIndex + 2 * i] = (m[0] * x + m[1] * y + m[2]) / w;
            dst[dstIndex + 2 * i + 1] = (m[3] * x + m[4] * y + m[5]) / w;
        }
    }
}
