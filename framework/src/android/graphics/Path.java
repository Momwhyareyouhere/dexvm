package android.graphics;

/** Lines and curves, kept as a list of operations (verb, then points). */
public class Path {
    public static final int MOVE = 0, LINE = 1, QUAD = 2, CUBIC = 3, CLOSE = 4;
    private float[] ops = new float[32];
    private int length;

    public Path() { }
    public Path(Path src) { set(src); }

    private void add(float v) {
        if (length == ops.length) {
            float[] bigger = new float[ops.length * 2];
            System.arraycopy(ops, 0, bigger, 0, length);
            ops = bigger;
        }
        ops[length++] = v;
    }

    public void reset() { length = 0; }
    public void rewind() { length = 0; }
    public void set(Path src) { ops = src.ops.clone(); length = src.length; }
    public boolean isEmpty() { return length == 0; }
    public void moveTo(float x, float y) { add(MOVE); add(x); add(y); }
    public void lineTo(float x, float y) { add(LINE); add(x); add(y); }
    public void quadTo(float x1, float y1, float x2, float y2) { add(QUAD); add(x1); add(y1); add(x2); add(y2); }
    public void cubicTo(float x1, float y1, float x2, float y2, float x3, float y3) {
        add(CUBIC); add(x1); add(y1); add(x2); add(y2); add(x3); add(y3);
    }
    public void close() { add(CLOSE); }

    /** For drawing: the operations and how many floats of them are used. */
    public float[] ops() { return ops; }
    public int opsLength() { return length; }
}
