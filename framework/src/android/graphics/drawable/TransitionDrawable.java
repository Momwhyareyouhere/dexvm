package android.graphics.drawable;

import android.graphics.Canvas;

/**
 * Two layers that cross-fade: at rest only the first shows. startTransition
 * fades to the second (here: switches at once), reverseTransition back.
 */
public class TransitionDrawable extends LayerDrawable {
    private boolean second;

    public TransitionDrawable(Drawable[] layers) { super(layers); }

    public void startTransition(int durationMillis) { second = true; invalidateSelf(); }
    public void reverseTransition(int durationMillis) { second = !second; invalidateSelf(); }
    public void resetTransition() { second = false; invalidateSelf(); }
    public void setCrossFadeEnabled(boolean enabled) { }

    @Override public void draw(Canvas canvas) {
        int i = second && getNumberOfLayers() > 1 ? 1 : 0;
        if (getNumberOfLayers() > 0 && getDrawable(i) != null) getDrawable(i).draw(canvas);
    }
}
