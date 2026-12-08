package android.os;

/** Runs code later, on the main thread (see Looper). */
public class Handler {
    public final boolean post(Runnable r) { return postDelayed(r, 0); }
    public final boolean postDelayed(Runnable r, long delayMillis) {
        Looper.post(r, SystemClock.uptimeMillis() + Math.max(0, delayMillis));
        return true;
    }
    public final void removeCallbacks(Runnable r) { Looper.remove(r); }
}
