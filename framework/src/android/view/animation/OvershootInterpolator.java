package android.view.animation;

/** Goes past the end and comes back. */
public class OvershootInterpolator extends BaseInterpolator {
    private final float mTension;

    public OvershootInterpolator() { this(2.0f); }
    public OvershootInterpolator(float tension) { mTension = tension; }

    public float getInterpolation(float t) {
        t -= 1.0f;
        return t * t * ((mTension + 1) * t + mTension) + 1.0f;
    }
}
