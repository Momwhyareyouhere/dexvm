package android.view;

import android.animation.Animator;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import java.util.ArrayList;

/**
 * view.animate().scaleX(2).setDuration(300): animates some properties of a
 * view together. It starts by itself on the next frame (or with start()).
 */
public class ViewPropertyAnimator {
    private static final int SCALE_X = 0, SCALE_Y = 1, TRANSLATION_X = 2, TRANSLATION_Y = 3, ALPHA = 4, ROTATION = 5;

    private final View view;
    private long duration = -1;
    private long startDelay;
    private TimeInterpolator interpolator;
    private Animator.AnimatorListener listener;
    private Runnable endAction;
    // pending properties: which, and their end values
    private final ArrayList<Integer> props = new ArrayList<Integer>();
    private final ArrayList<Float> ends = new ArrayList<Float>();
    private final ArrayList<Boolean> relative = new ArrayList<Boolean>();   // ...By(): the end is the start plus the value
    private ValueAnimator current;
    private final Runnable starter = new Runnable() { public void run() { startAnimation(); } };

    ViewPropertyAnimator(View view) { this.view = view; }

    public ViewPropertyAnimator setDuration(long d) {
        if (d < 0) throw new IllegalArgumentException("Animators cannot have negative duration: " + d);
        duration = d;
        return this;
    }
    public long getDuration() { return duration >= 0 ? duration : 300; }
    public ViewPropertyAnimator setStartDelay(long d) { startDelay = d; return this; }
    public ViewPropertyAnimator setInterpolator(TimeInterpolator i) { interpolator = i; return this; }
    public ViewPropertyAnimator setListener(Animator.AnimatorListener l) { listener = l; return this; }
    public ViewPropertyAnimator withLayer() { return this; }
    public ViewPropertyAnimator withEndAction(Runnable r) { endAction = r; return this; }

    public ViewPropertyAnimator scaleX(float v) { return animate(SCALE_X, v); }
    public ViewPropertyAnimator scaleY(float v) { return animate(SCALE_Y, v); }
    public ViewPropertyAnimator translationX(float v) { return animate(TRANSLATION_X, v); }
    public ViewPropertyAnimator translationY(float v) { return animate(TRANSLATION_Y, v); }
    public ViewPropertyAnimator alpha(float v) { return animate(ALPHA, v); }
    public ViewPropertyAnimator rotation(float v) { return animate(ROTATION, v); }
    public ViewPropertyAnimator scaleXBy(float v) { return animate(SCALE_X, v, true); }
    public ViewPropertyAnimator scaleYBy(float v) { return animate(SCALE_Y, v, true); }
    public ViewPropertyAnimator translationXBy(float v) { return animate(TRANSLATION_X, v, true); }
    public ViewPropertyAnimator translationYBy(float v) { return animate(TRANSLATION_Y, v, true); }
    public ViewPropertyAnimator alphaBy(float v) { return animate(ALPHA, v, true); }
    public ViewPropertyAnimator rotationBy(float v) { return animate(ROTATION, v, true); }

    private ViewPropertyAnimator animate(int prop, float end) { return animate(prop, end, false); }
    private ViewPropertyAnimator animate(int prop, float end, boolean by) {
        for (int i = 0; i < props.size(); i++)
            if (props.get(i).intValue() == prop) { ends.set(i, Float.valueOf(end)); relative.set(i, Boolean.valueOf(by)); return this; }
        props.add(Integer.valueOf(prop));
        ends.add(Float.valueOf(end));
        relative.add(Boolean.valueOf(by));
        view.removeCallbacks(starter);
        view.postOnAnimation(starter);
        return this;
    }

    public void start() {
        view.removeCallbacks(starter);
        startAnimation();
    }

    /** Stops the running animation where it is (listeners hear cancel, then end) and drops pending ones. */
    public void cancel() {
        view.removeCallbacks(starter);
        props.clear();
        ends.clear();
        relative.clear();
        if (current != null) current.cancel();
    }

    private float get(int prop) {
        switch (prop) {
            case SCALE_X: return view.getScaleX();
            case SCALE_Y: return view.getScaleY();
            case TRANSLATION_X: return view.getTranslationX();
            case TRANSLATION_Y: return view.getTranslationY();
            case ALPHA: return view.getAlpha();
            default: return view.getRotation();
        }
    }

    private void set(int prop, float v) {
        switch (prop) {
            case SCALE_X: view.setScaleX(v); break;
            case SCALE_Y: view.setScaleY(v); break;
            case TRANSLATION_X: view.setTranslationX(v); break;
            case TRANSLATION_Y: view.setTranslationY(v); break;
            case ALPHA: view.setAlpha(v); break;
            default: view.setRotation(v); break;
        }
    }

    private void startAnimation() {
        if (props.isEmpty()) return;
        if (current != null) current.cancel();
        final int n = props.size();
        final int[] which = new int[n];
        final float[] from = new float[n], to = new float[n];
        for (int i = 0; i < n; i++) {
            which[i] = props.get(i).intValue();
            from[i] = get(which[i]);
            to[i] = ends.get(i).floatValue() + (relative.get(i).booleanValue() ? from[i] : 0);
        }
        props.clear();
        ends.clear();
        relative.clear();
        final ValueAnimator a = ValueAnimator.ofFloat(0, 1);
        a.setDuration(getDuration());
        a.setStartDelay(startDelay);
        if (interpolator != null) a.setInterpolator(interpolator);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator anim) {
                float f = anim.getAnimatedFraction();
                for (int i = 0; i < n; i++) set(which[i], from[i] + (to[i] - from[i]) * f);
            }
        });
        final Animator.AnimatorListener l = listener;
        final Runnable end = endAction;
        endAction = null;
        a.addListener(new Animator.AnimatorListener() {
            private boolean canceled;
            public void onAnimationStart(Animator anim) { if (l != null) l.onAnimationStart(anim); }
            public void onAnimationCancel(Animator anim) { canceled = true; if (l != null) l.onAnimationCancel(anim); }
            public void onAnimationRepeat(Animator anim) { if (l != null) l.onAnimationRepeat(anim); }
            public void onAnimationEnd(Animator anim) {
                if (current == a) current = null;
                if (l != null) l.onAnimationEnd(anim);
                if (end != null && !canceled) end.run();
            }
        });
        current = a;
        a.start();
    }
}
