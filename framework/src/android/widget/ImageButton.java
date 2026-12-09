package android.widget;

import android.content.Context;
import android.util.AttributeSet;

/** An ImageView that is a button: clickable and focusable. */
public class ImageButton extends ImageView {
    public ImageButton(Context context) { this(context, null); }
    public ImageButton(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public ImageButton(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        setClickable(true);
        setFocusable(true);
    }
}
