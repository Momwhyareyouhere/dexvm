package android.view.animation;

/** Goes back a little first, then forward. */
public class AnticipateInterpolator extends BaseInterpolator {
    private final float mTension;

    public AnticipateInterpolator() { this(2.0f); }
    public AnticipateInterpolator(float tension) { mTension = tension; }

    public float getInterpolation(float t) { return t * t * ((mTension + 1) * t - mTension); }
}
