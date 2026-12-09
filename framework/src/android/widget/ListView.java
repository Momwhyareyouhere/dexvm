package android.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.ViewGroup;

/** A list. For now only its place in the layout: it shows no items (there are no adapters yet). */
public class ListView extends ViewGroup {
    public ListView(Context context) { this(context, null); }
    public ListView(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public ListView(Context context, AttributeSet attrs, int defStyle) { super(context, attrs, defStyle); }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) { }
}
