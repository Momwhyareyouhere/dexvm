package android.animation;

import android.os.SystemClock;
import android.view.animation.AccelerateDecelerateInterpolator;
import java.util.ArrayList;

/**
 * Animates a number over time. Running animators are moved forward once per
 * frame by doFrame(), which the framework's frame loop calls.
 */
public class ValueAnimator extends Animator {
    public interface AnimatorUpdateListener { void onAnimationUpdate(ValueAnimator animation); }

    private static final ArrayList<ValueAnimator> running = new ArrayList<ValueAnimator>();
    /** Android's "animator duration scale" developer option: 1 = normal speed */
    public static float durationScale = 1;

    private float[] values = {0, 1};
    private long duration = 300;
    private long startDelay;
    private TimeInterpolator interpolator = new AccelerateDecelerateInterpolator();
    private ArrayList<AnimatorUpdateListener> updateListeners;
    private long startTime = -1;      // -1: not on its first frame yet
    private boolean started, ended;
    private float fraction;
    private float animatedValue;

    public static ValueAnimator ofFloat(float... values) {
        ValueAnimator a = new ValueAnimator();
        a.setFloatValues(values);
        return a;
    }

    public void setFloatValues(float... v) { values = v.clone(); }
    public float[] getFloatValues() { return values; }
    public Object getAnimatedValue() { return Float.valueOf(animatedValue); }
    public float getAnimatedFraction() { return fraction; }

    @Override public ValueAnimator setDuration(long d) {
        if (d < 0) throw new IllegalArgumentException("Animators cannot have negative duration: " + d);
        duration = d;
        return this;
    }
    @Override public long getDuration() { return duration; }
    @Override public void setInterpolator(TimeInterpolator i) { interpolator = i != null ? i : new android.view.animation.LinearInterpolator(); }
    public TimeInterpolator getInterpolator() { return interpolator; }
    @Override public void setStartDelay(long d) { startDelay = d; }
    @Override public long getStartDelay() { return startDelay; }
    @Override public boolean isRunning() { return started && !ended; }

    public void addUpdateListener(AnimatorUpdateListener l) {
        if (updateListeners == null) updateListeners = new ArrayList<AnimatorUpdateListener>();
        updateListeners.add(l);
    }
    public void removeAllUpdateListeners() { if (updateListeners != null) updateListeners.clear(); }

    @Override public void start() {
        if (isRunning()) cancel();
        started = true;
        ended = false;
        startTime = -1;
        running.add(this);
        ArrayList<AnimatorListener> ls = listenersCopy();
        for (int i = 0; i < ls.size(); i++) ls.get(i).onAnimationStart(this);
        animateValue(0);
    }

    @Override public void cancel() {
        if (!isRunning()) return;
        ArrayList<AnimatorListener> ls = listenersCopy();
        for (int i = 0; i < ls.size(); i++) ls.get(i).onAnimationCancel(this);
        finish();
    }

    @Override public void end() {
        if (!isRunning()) start();
        animateValue(1);
        finish();
    }

    private void finish() {
        ended = true;
        running.remove(running.indexOf(this));
        ArrayList<AnimatorListener> ls = listenersCopy();
        for (int i = 0; i < ls.size(); i++) ls.get(i).onAnimationEnd(this);
    }

    /** Sets the value for this point of the animation (0 to 1, before the interpolator). */
    void animateValue(float timeFraction) {
        fraction = interpolator.getInterpolation(timeFraction);
        float pos = fraction * (values.length - 1);
        int i = Math.min((int) pos, values.length - 2);
        if (values.length == 1) animatedValue = values[0];
        else animatedValue = values[i] + (values[i + 1] - values[i]) * (pos - i);
        applyValue(animatedValue);
        if (updateListeners != null)
            for (int k = 0; k < updateListeners.size(); k++) updateListeners.get(k).onAnimationUpdate(this);
    }

    /** For subclasses: where the value goes (ObjectAnimator: a property). */
    void applyValue(float value) { }

    private boolean frame(long now) {
        if (startTime < 0) startTime = now;
        long elapsed = now - startTime - (long) (startDelay * durationScale);
        if (elapsed < 0) return false;
        long scaled = (long) (duration * durationScale);
        float t = scaled <= 0 ? 1 : Math.min(1f, elapsed / (float) scaled);
        animateValue(t);
        return t >= 1;
    }

    /** Moves every running animator to this time; true if any is still running. */
    public static boolean doFrame(long now) {
        ArrayList<ValueAnimator> copy = new ArrayList<ValueAnimator>();
        copy.addAll(running);
        for (int i = 0; i < copy.size(); i++) {
            ValueAnimator a = copy.get(i);
            if (a.isRunning() && a.frame(now)) a.finish();
        }
        return !running.isEmpty();
    }

    public static long currentTime() { return SystemClock.uptimeMillis(); }
}
