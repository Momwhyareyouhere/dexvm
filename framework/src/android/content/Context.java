package android.content;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.util.AttributeSet;

public abstract class Context {
    public abstract Resources getResources();

    public Context getApplicationContext() { return this; }

    public final String getString(int resId) { return getResources().getString(resId); }

    public final TypedArray obtainStyledAttributes(AttributeSet set, int[] attrs) {
        return new TypedArray(getResources(), set, attrs);
    }

    public final TypedArray obtainStyledAttributes(AttributeSet set, int[] attrs, int defStyleAttr, int defStyleRes) {
        return new TypedArray(getResources(), set, attrs);
    }
}
