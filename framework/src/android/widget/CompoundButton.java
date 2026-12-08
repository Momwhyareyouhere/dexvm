package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;

/** A button with a checked state, which a click toggles. */
public abstract class CompoundButton extends Button {
    public interface OnCheckedChangeListener { void onCheckedChanged(CompoundButton buttonView, boolean isChecked); }

    private boolean mChecked;
    private OnCheckedChangeListener mListener;

    public CompoundButton(Context context) { this(context, null); }
    public CompoundButton(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public CompoundButton(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        if (attrs != null) mChecked = TypedArray.android(context.getResources(), attrs, new String[] {"checked"}).getBoolean(0, false);
    }

    public boolean isChecked() { return mChecked; }
    public void setChecked(boolean checked) {
        if (mChecked == checked) return;
        mChecked = checked;
        refreshDrawableState();
        invalidate();
        if (mListener != null) mListener.onCheckedChanged(this, checked);
    }
    public void toggle() { setChecked(!mChecked); }
    public void setOnCheckedChangeListener(OnCheckedChangeListener l) { mListener = l; }

    @Override public boolean performClick() {
        toggle();
        return super.performClick();
    }

    @Override protected int[] onCreateDrawableState(int extraSpace) {
        int[] s = super.onCreateDrawableState(extraSpace + 1);
        if (mChecked) s[s.length - 1 - extraSpace] = STATE_CHECKED_ID;
        return s;
    }
    static final int STATE_CHECKED_ID = 16842912;
}
