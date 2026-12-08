package android.view;

/** A touch: where (in the receiving view's coordinates) and what (down, move, up). */
public final class MotionEvent {
    public static final int ACTION_DOWN = 0, ACTION_UP = 1, ACTION_MOVE = 2, ACTION_CANCEL = 3;

    private int action;
    private float x, y;
    private final long downTime, eventTime;

    private MotionEvent(long downTime, long eventTime, int action, float x, float y) {
        this.downTime = downTime; this.eventTime = eventTime; this.action = action; this.x = x; this.y = y;
    }

    public static MotionEvent obtain(long downTime, long eventTime, int action, float x, float y, int metaState) {
        return new MotionEvent(downTime, eventTime, action, x, y);
    }
    public static MotionEvent obtain(MotionEvent o) { return new MotionEvent(o.downTime, o.eventTime, o.action, o.x, o.y); }
    public void recycle() { }

    public int getAction() { return action; }
    public int getActionMasked() { return action; }
    public void setAction(int a) { action = a; }
    public float getX() { return x; }
    public float getY() { return y; }
    public float getRawX() { return x; }
    public float getRawY() { return y; }
    public long getDownTime() { return downTime; }
    public long getEventTime() { return eventTime; }
    public int getPointerCount() { return 1; }
    public void offsetLocation(float dx, float dy) { x += dx; y += dy; }
    public void setLocation(float nx, float ny) { x = nx; y = ny; }
}
