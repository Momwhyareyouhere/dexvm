package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

/** Starts slow and speeds up: t^(2 * factor). */
public class AccelerateInterpolator extends BaseInterpolator {
    private final float mFactor;

    public AccelerateInterpolator() { this(1.0f); }
    public AccelerateInterpolator(float factor) { mFactor = factor; }
    public AccelerateInterpolator(Context context, AttributeSet attrs) { this(1.0f); }

    public float getInterpolation(float input) {
        if (mFactor == 1.0f) return input * input;
        return (float) Math.pow(input, 2 * mFactor);
    }
}
