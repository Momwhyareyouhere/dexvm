package android.animation;

import java.util.ArrayList;

public abstract class Animator implements Cloneable {
    public interface AnimatorListener {
        void onAnimationStart(Animator animation);
        void onAnimationEnd(Animator animation);
        void onAnimationCancel(Animator animation);
        void onAnimationRepeat(Animator animation);
    }

    protected ArrayList<AnimatorListener> mListeners;

    public abstract void start();
    public abstract void cancel();
    public abstract void end();
    public abstract Animator setDuration(long duration);
    public abstract long getDuration();
    public abstract void setInterpolator(TimeInterpolator value);
    public abstract void setStartDelay(long startDelay);
    public abstract long getStartDelay();
    public abstract boolean isRunning();
    public boolean isStarted() { return isRunning(); }

    public void addListener(AnimatorListener listener) {
        if (mListeners == null) mListeners = new ArrayList<AnimatorListener>();
        mListeners.add(listener);
    }
    public void removeListener(AnimatorListener listener) {
        if (mListeners == null) return;
        for (int i = mListeners.size() - 1; i >= 0; i--) if (mListeners.get(i) == listener) mListeners.remove(i);
    }
    public void removeAllListeners() { if (mListeners != null) mListeners.clear(); }
    public ArrayList<AnimatorListener> getListeners() { return mListeners; }

    /** Listeners copied first: they may remove themselves while being called. */
    @SuppressWarnings("unchecked")
    ArrayList<AnimatorListener> listenersCopy() {
        ArrayList<AnimatorListener> copy = new ArrayList<AnimatorListener>();
        if (mListeners != null) copy.addAll(mListeners);
        return copy;
    }
}
