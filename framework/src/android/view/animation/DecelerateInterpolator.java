package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

/** Starts fast and slows down: 1 - (1 - t)^(2 * factor). */
public class DecelerateInterpolator extends BaseInterpolator {
    private final float mFactor;

    public DecelerateInterpolator() { this(1.0f); }
    public DecelerateInterpolator(float factor) { mFactor = factor; }
    public DecelerateInterpolator(Context context, AttributeSet attrs) { this(1.0f); }

    public float getInterpolation(float input) {
        if (mFactor == 1.0f) return 1.0f - (1.0f - input) * (1.0f - input);
        return (float) (1.0f - Math.pow((1.0f - input), 2 * mFactor));
    }
}
