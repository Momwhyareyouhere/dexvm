package android.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;

public class Button extends TextView {
    public Button(Context context) { this(context, null); }
    public Button(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public Button(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        // Holo's button style, where the layout does not say otherwise
        setClickable(true);
        if (getMinimumHeight() == 0) setMinimumHeight(dp(48));
        if (getMinimumWidth() == 0) setMinimumWidth(dp(64));
        if (getGravity() == (Gravity.TOP | Gravity.LEFT)) setGravity(Gravity.CENTER);
    }
    @Override protected float defaultTextSizeSp() { return 18; }
}
