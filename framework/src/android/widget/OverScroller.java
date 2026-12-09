package android.widget;

import android.content.Context;
import android.os.SystemClock;
import android.view.animation.Interpolator;

/**
 * Works out a scroll over time: startScroll moves to a target (easing out),
 * fling slows a throw down at a constant rate. computeScrollOffset advances
 * it to now.
 */
public class OverScroller {
    private static final float FLING_DECELERATION = 2000;   // pixels per second per second

    private int startX, startY, finalX, finalY, currX, currY;
    private long startTime;
    private int duration;
    private boolean finished = true, fling;
    private float velX, velY;
    private final Interpolator interpolator;

    public OverScroller(Context context) { this(context, null); }
    public OverScroller(Context context, Interpolator interpolator) { this.interpolator = interpolator; }

    public final boolean isFinished() { return finished; }
    public final void forceFinished(boolean f) { finished = f; }
    public final int getCurrX() { return currX; }
    public final int getCurrY() { return currY; }
    public final int getStartX() { return startX; }
    public final int getStartY() { return startY; }
    public final int getFinalX() { return finalX; }
    public final int getFinalY() { return finalY; }
    public float getCurrVelocity() { return finished ? 0 : (float) Math.sqrt(velX * velX + velY * velY); }

    public void startScroll(int x, int y, int dx, int dy) { startScroll(x, y, dx, dy, 250); }

    public void startScroll(int x, int y, int dx, int dy, int duration) {
        startX = currX = x; startY = currY = y;
        finalX = x + dx; finalY = y + dy;
        this.duration = Math.max(duration, 1);
        startTime = SystemClock.uptimeMillis();
        finished = false;
        fling = false;
    }

    public void fling(int x, int y, int vx, int vy, int minX, int maxX, int minY, int maxY) {
        startX = currX = x; startY = currY = y;
        velX = vx; velY = vy;
        float speed = (float) Math.sqrt((double) vx * vx + (double) vy * vy);
        float seconds = speed / FLING_DECELERATION;
        duration = Math.max(1, (int) (seconds * 1000));
        // distance under constant deceleration: v * t / 2
        finalX = Math.max(minX, Math.min(maxX, x + (int) (vx * seconds / 2)));
        finalY = Math.max(minY, Math.min(maxY, y + (int) (vy * seconds / 2)));
        startTime = SystemClock.uptimeMillis();
        finished = false;
        fling = true;
    }

    public void fling(int x, int y, int vx, int vy, int minX, int maxX, int minY, int maxY, int overX, int overY) {
        fling(x, y, vx, vy, minX, maxX, minY, maxY);
    }

    public boolean springBack(int x, int y, int minX, int maxX, int minY, int maxY) {
        int tx = Math.max(minX, Math.min(maxX, x)), ty = Math.max(minY, Math.min(maxY, y));
        if (tx == x && ty == y) return false;
        startScroll(x, y, tx - x, ty - y, 200);
        return true;
    }

    /** Advances to now; false once the scroll is over. */
    public boolean computeScrollOffset() {
        if (finished) return false;
        long t = SystemClock.uptimeMillis() - startTime;
        if (t >= duration) {
            currX = finalX;
            currY = finalY;
            finished = true;
            return true;
        }
        float f = t / (float) duration;
        if (fling) f = f * (2 - f);                              // constant deceleration
        else f = interpolator != null ? interpolator.getInterpolation(f) : 1 - (1 - f) * (1 - f);
        currX = startX + Math.round((finalX - startX) * f);
        currY = startY + Math.round((finalY - startY) * f);
        return true;
    }

    public void abortAnimation() {
        currX = finalX;
        currY = finalY;
        finished = true;
    }

    public boolean isOverScrolled() { return false; }
    public void notifyHorizontalEdgeReached(int startX, int finalX, int overX) { }
    public void notifyVerticalEdgeReached(int startY, int finalY, int overY) { }
    public void setFriction(float friction) { }
}
