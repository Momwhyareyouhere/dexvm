package android.view;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;

public class View {
    public static final int NO_ID = -1;
    public static final int VISIBLE = 0;
    public static final int INVISIBLE = 4;
    public static final int GONE = 8;
    public static final int LAYER_TYPE_NONE = 0;
    public static final int LAYER_TYPE_SOFTWARE = 1;
    public static final int LAYER_TYPE_HARDWARE = 2;

    // android.R.attr ids of the drawable states
    static final int STATE_PRESSED = 16842919;
    static final int STATE_ENABLED = 16842910;
    static final int STATE_CHECKED = 16842912;
    static final int STATE_FOCUSED = 16842908;

    public interface OnClickListener { void onClick(View v); }
    public interface OnTouchListener { boolean onTouch(View v, MotionEvent event); }

    public static class MeasureSpec {
        private static final int MODE_SHIFT = 30;
        private static final int MODE_MASK = 3 << MODE_SHIFT;
        public static final int UNSPECIFIED = 0;
        public static final int EXACTLY = 1 << MODE_SHIFT;
        public static final int AT_MOST = 2 << MODE_SHIFT;

        public static int makeMeasureSpec(int size, int mode) { return (size & ~MODE_MASK) | (mode & MODE_MASK); }
        public static int getMode(int spec) { return spec & MODE_MASK; }
        public static int getSize(int spec) { return spec & ~MODE_MASK; }
        public static String toString(int spec) {
            int mode = getMode(spec);
            String m = mode == EXACTLY ? "EXACTLY " : mode == AT_MOST ? "AT_MOST " : "UNSPECIFIED ";
            return "MeasureSpec: " + m + getSize(spec);
        }
    }

    public static class BaseSavedState extends AbsSavedState {
        public BaseSavedState(Parcel source) { super(source); }
        public BaseSavedState(Parcelable superState) { super(superState); }
    }

    protected Context mContext;
    ViewParent mParent;
    private int mId = NO_ID;
    private Object mTag;
    int mLeft, mTop, mRight, mBottom;
    private int mMeasuredWidth, mMeasuredHeight;
    private boolean mMeasuredSet;
    protected int mPaddingLeft, mPaddingTop, mPaddingRight, mPaddingBottom;
    private int mVisibility = VISIBLE;
    protected ViewGroup.LayoutParams mLayoutParams;
    private Drawable mBackground;
    private OnClickListener mOnClickListener;
    private OnTouchListener mOnTouchListener;
    private boolean mClickable, mPressed, mEnabled = true, mSelected;
    private float mScaleX = 1, mScaleY = 1, mTranslationX, mTranslationY, mRotation, mAlpha = 1;
    private float mPivotX, mPivotY;
    private boolean mPivotSet;
    private boolean mAttached;
    private int mMinWidth, mMinHeight;
    private ViewPropertyAnimator mAnimator;
    boolean mLayoutRequested = true;
    private boolean mDirty = true;

    public View(Context context) { mContext = context; }

    public View(Context context, AttributeSet attrs) { this(context, attrs, 0); }

    private static final String[] ATTRS = {"id", "background", "padding", "paddingLeft", "paddingTop", "paddingRight",
        "paddingBottom", "visibility", "tag", "minWidth", "minHeight", "alpha", "clickable"};

    public View(Context context, AttributeSet attrs, int defStyle) {
        this(context);
        if (attrs == null) return;
        TypedArray a = TypedArray.android(context.getResources(), attrs, ATTRS);
        mId = a.getResourceId(0, a.getInt(0, NO_ID));
        if (a.hasValue(1)) setBackground(a.getDrawable(1));
        int p = a.getDimensionPixelSize(2, -1);
        if (p >= 0) mPaddingLeft = mPaddingTop = mPaddingRight = mPaddingBottom = p;
        mPaddingLeft = a.getDimensionPixelSize(3, mPaddingLeft);
        mPaddingTop = a.getDimensionPixelSize(4, mPaddingTop);
        mPaddingRight = a.getDimensionPixelSize(5, mPaddingRight);
        mPaddingBottom = a.getDimensionPixelSize(6, mPaddingBottom);
        switch (a.getInt(7, 0)) { case 1: mVisibility = INVISIBLE; break; case 2: mVisibility = GONE; break; }
        mTag = a.getString(8);
        mMinWidth = a.getDimensionPixelSize(9, 0);
        mMinHeight = a.getDimensionPixelSize(10, 0);
        mAlpha = a.getFloat(11, 1);
        mClickable = a.getBoolean(12, false);
        a.recycle();
    }

    // ---- basics
    public Context getContext() { return mContext; }
    public Resources getResources() { return mContext.getResources(); }
    public boolean isInEditMode() { return false; }
    public int getId() { return mId; }
    public void setId(int id) { mId = id; }
    public Object getTag() { return mTag; }
    public void setTag(Object tag) { mTag = tag; }
    public final ViewParent getParent() { return mParent; }
    public View getRootView() {
        View v = this;
        while (v.mParent instanceof View) v = (View) v.mParent;
        return v;
    }

    public final View findViewById(int id) { return id == NO_ID ? null : findViewTraversal(id); }
    protected View findViewTraversal(int id) { return id == mId ? this : null; }

    // ---- size and position
    public final int getLeft() { return mLeft; }
    public final int getTop() { return mTop; }
    public final int getRight() { return mRight; }
    public final int getBottom() { return mBottom; }
    public final int getWidth() { return mRight - mLeft; }
    public final int getHeight() { return mBottom - mTop; }
    public final int getMeasuredWidth() { return mMeasuredWidth; }
    public final int getMeasuredHeight() { return mMeasuredHeight; }
    public float getX() { return mLeft + mTranslationX; }
    public float getY() { return mTop + mTranslationY; }
    public int getPaddingLeft() { return mPaddingLeft; }
    public int getPaddingTop() { return mPaddingTop; }
    public int getPaddingRight() { return mPaddingRight; }
    public int getPaddingBottom() { return mPaddingBottom; }
    public int getPaddingStart() { return mPaddingLeft; }
    public int getPaddingEnd() { return mPaddingRight; }
    public void setPadding(int l, int t, int r, int b) {
        mPaddingLeft = l; mPaddingTop = t; mPaddingRight = r; mPaddingBottom = b;
        requestLayout();
    }
    public void setMinimumWidth(int w) { mMinWidth = w; requestLayout(); }
    public void setMinimumHeight(int h) { mMinHeight = h; requestLayout(); }
    public int getMinimumWidth() { return mMinWidth; }
    public int getMinimumHeight() { return mMinHeight; }

    public void getLocationInWindow(int[] location) {
        float x = mLeft + mTranslationX, y = mTop + mTranslationY;
        for (ViewParent p = mParent; p instanceof View; p = ((View) p).mParent) {
            View v = (View) p;
            x += v.mLeft + v.mTranslationX;
            y += v.mTop + v.mTranslationY;
        }
        location[0] = (int) (x + 0.5f);
        location[1] = (int) (y + 0.5f);
    }
    public void getLocationOnScreen(int[] location) { getLocationInWindow(location); }
    public void getHitRect(Rect r) { r.set(mLeft, mTop, mRight, mBottom); }

    public ViewGroup.LayoutParams getLayoutParams() { return mLayoutParams; }
    public void setLayoutParams(ViewGroup.LayoutParams params) {
        if (params == null) throw new NullPointerException("Layout parameters cannot be null");
        mLayoutParams = params;
        requestLayout();
    }

    // ---- measuring and layout (as Android: measure() calls onMeasure(), layout() calls onLayout())
    public final void measure(int widthMeasureSpec, int heightMeasureSpec) {
        mMeasuredSet = false;
        onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (!mMeasuredSet)
            throw new IllegalStateException(getClass().getName() + "#onMeasure() did not set the measured dimension by calling setMeasuredDimension()");
    }

    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                getDefaultSize(getSuggestedMinimumHeight(), heightMeasureSpec));
    }

    protected final void setMeasuredDimension(int w, int h) {
        mMeasuredWidth = w;
        mMeasuredHeight = h;
        mMeasuredSet = true;
    }

    protected int getSuggestedMinimumWidth() { return mBackground == null ? mMinWidth : Math.max(mMinWidth, mBackground.getMinimumWidth()); }
    protected int getSuggestedMinimumHeight() { return mBackground == null ? mMinHeight : Math.max(mMinHeight, mBackground.getMinimumHeight()); }

    public static int getDefaultSize(int size, int measureSpec) {
        int mode = MeasureSpec.getMode(measureSpec);
        return mode == MeasureSpec.UNSPECIFIED ? size : MeasureSpec.getSize(measureSpec);
    }

    public static int resolveSize(int size, int measureSpec) {
        int mode = MeasureSpec.getMode(measureSpec), specSize = MeasureSpec.getSize(measureSpec);
        if (mode == MeasureSpec.AT_MOST) return Math.min(size, specSize);
        if (mode == MeasureSpec.EXACTLY) return specSize;
        return size;
    }
    public static int resolveSizeAndState(int size, int measureSpec, int childState) { return resolveSize(size, measureSpec); }

    public void layout(int l, int t, int r, int b) {
        int oldW = mRight - mLeft, oldH = mBottom - mTop;
        boolean changed = mLeft != l || mTop != t || mRight != r || mBottom != b;
        mLeft = l; mTop = t; mRight = r; mBottom = b;
        if (mBackground != null) mBackground.setBounds(0, 0, r - l, b - t);
        if (changed && (r - l != oldW || b - t != oldH)) onSizeChanged(r - l, b - t, oldW, oldH);
        onLayout(changed, l, t, r, b);
        mLayoutRequested = false;
        if (changed) invalidate();
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) { }
    protected void onSizeChanged(int w, int h, int oldw, int oldh) { }

    public void requestLayout() {
        mLayoutRequested = true;
        if (mParent != null && !isParentLayoutRequested()) mParent.requestLayout();
    }
    private boolean isParentLayoutRequested() { return mParent instanceof View && ((View) mParent).mLayoutRequested; }
    public boolean isLayoutRequested() { return mLayoutRequested; }

    // ---- drawing
    public void invalidate() {
        mDirty = true;
        if (mParent != null) mParent.invalidate();
    }
    public void postInvalidate() { invalidate(); }
    public void postInvalidateOnAnimation() { invalidate(); }
    public void setWillNotDraw(boolean willNotDraw) { }
    public void setLayerType(int layerType, android.graphics.Paint paint) { }

    public void draw(Canvas canvas) {
        mDirty = false;
        if (mBackground != null) mBackground.draw(canvas);
        onDraw(canvas);
        dispatchDraw(canvas);
    }
    protected void onDraw(Canvas canvas) { }
    protected void dispatchDraw(Canvas canvas) { }

    public Drawable getBackground() { return mBackground; }
    public void setBackground(Drawable d) { setBackgroundDrawable(d); }
    public void setBackgroundDrawable(Drawable d) {
        mBackground = d;
        if (d != null) {
            d.setBounds(0, 0, getWidth(), getHeight());
            if (d.isStateful()) d.setState(getDrawableState());
        }
        requestLayout();
        invalidate();
    }
    public void setBackgroundColor(int color) {
        if (mBackground instanceof ColorDrawable) { ((ColorDrawable) mBackground).setColor(color); invalidate(); }
        else setBackground(new ColorDrawable(color));
    }
    public void setBackgroundResource(int resid) { setBackground(resid == 0 ? null : getResources().getDrawable(resid)); }

    // ---- visibility and transformations
    public int getVisibility() { return mVisibility; }
    public void setVisibility(int visibility) {
        if (mVisibility == visibility) return;
        boolean layout = mVisibility == GONE || visibility == GONE;
        mVisibility = visibility;
        if (layout) requestLayout();
        invalidate();
    }
    public boolean isShown() {
        View v = this;
        while (true) {
            if (v.mVisibility != VISIBLE) return false;
            if (!(v.mParent instanceof View)) return v.mAttached;
            v = (View) v.mParent;
        }
    }

    public float getScaleX() { return mScaleX; }
    public void setScaleX(float s) { mScaleX = s; invalidate(); }
    public float getScaleY() { return mScaleY; }
    public void setScaleY(float s) { mScaleY = s; invalidate(); }
    public float getTranslationX() { return mTranslationX; }
    public void setTranslationX(float t) { mTranslationX = t; invalidate(); }
    public float getTranslationY() { return mTranslationY; }
    public void setTranslationY(float t) { mTranslationY = t; invalidate(); }
    public void setX(float x) { setTranslationX(x - mLeft); }
    public void setY(float y) { setTranslationY(y - mTop); }
    public float getRotation() { return mRotation; }
    public void setRotation(float r) { mRotation = r; invalidate(); }
    public float getAlpha() { return mAlpha; }
    public void setAlpha(float a) { mAlpha = a; invalidate(); }
    public float getPivotX() { return mPivotSet ? mPivotX : getWidth() / 2f; }
    public void setPivotX(float x) { mPivotX = x; if (!mPivotSet) mPivotY = getHeight() / 2f; mPivotSet = true; invalidate(); }
    public float getPivotY() { return mPivotSet ? mPivotY : getHeight() / 2f; }
    public void setPivotY(float y) { mPivotY = y; if (!mPivotSet) mPivotX = getWidth() / 2f; mPivotSet = true; invalidate(); }
    boolean hasTransform() { return mScaleX != 1 || mScaleY != 1 || mRotation != 0; }

    public ViewPropertyAnimator animate() {
        if (mAnimator == null) mAnimator = new ViewPropertyAnimator(this);
        return mAnimator;
    }

    // ---- states and clicks
    public void setOnClickListener(OnClickListener l) {
        if (!mClickable) mClickable = true;
        mOnClickListener = l;
    }
    public boolean hasOnClickListeners() { return mOnClickListener != null; }
    public void setOnTouchListener(OnTouchListener l) { mOnTouchListener = l; }

    // ---- touch (Android's rules, simplified: one finger, clicks on release)
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (mOnTouchListener != null && mEnabled && mOnTouchListener.onTouch(this, event)) return true;
        return onTouchEvent(event);
    }

    public boolean onTouchEvent(MotionEvent event) {
        if (!mClickable) return false;
        if (!mEnabled) return true;            // a disabled clickable view still takes the touch
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                setPressed(true);
                break;
            case MotionEvent.ACTION_MOVE: {
                float x = event.getX(), y = event.getY();
                if (x < 0 || y < 0 || x >= getWidth() || y >= getHeight()) setPressed(false);
                break;
            }
            case MotionEvent.ACTION_UP:
                if (mPressed) {
                    setPressed(false);
                    performClick();
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                setPressed(false);
                break;
        }
        return true;
    }
    public boolean performClick() {
        if (mOnClickListener == null) return false;
        mOnClickListener.onClick(this);
        return true;
    }
    public boolean isClickable() { return mClickable; }
    public void setClickable(boolean c) { mClickable = c; }
    public boolean isEnabled() { return mEnabled; }
    public void setEnabled(boolean e) { mEnabled = e; refreshDrawableState(); }
    public boolean isPressed() { return mPressed; }
    public void setPressed(boolean p) { mPressed = p; refreshDrawableState(); }
    public boolean isSelected() { return mSelected; }
    public void setSelected(boolean s) { mSelected = s; refreshDrawableState(); }

    protected int[] onCreateDrawableState(int extraSpace) {
        int n = 0;
        int[] s = new int[3 + extraSpace];
        if (mEnabled) s[n++] = STATE_ENABLED;
        if (mPressed) s[n++] = STATE_PRESSED;
        if (mFocused) s[n++] = STATE_FOCUSED;
        int[] out = new int[n + extraSpace];
        System.arraycopy(s, 0, out, 0, n);
        return out;
    }
    public final int[] getDrawableState() { return onCreateDrawableState(0); }
    public void refreshDrawableState() { drawableStateChanged(); }
    protected void drawableStateChanged() {
        if (mBackground != null && mBackground.isStateful() && mBackground.setState(getDrawableState())) invalidate();
    }

    // ---- focus and keys: one focused view per window gets the keyboard
    private boolean mFocusable, mFocused, mFocusPending;
    public boolean isFocusable() { return mFocusable; }
    public void setFocusable(boolean f) { mFocusable = f; }
    public void setFocusableInTouchMode(boolean f) { if (f) mFocusable = true; }
    public boolean isFocused() { return mFocused; }
    /** Gives this view the keyboard. Before it is in a window, it waits until it is (a layout's <requestFocus/>). */
    public boolean requestFocus() {
        if (!mFocusable || getVisibility() != VISIBLE) return false;
        ViewRoot root = viewRoot();
        if (root == null) mFocusPending = true;
        else root.setFocus(this);
        return true;
    }
    public void clearFocus() {
        ViewRoot root = viewRoot();
        if (mFocused && root != null) root.setFocus(null);
    }
    private ViewRoot viewRoot() {
        ViewParent p = mParent;
        while (p instanceof View) p = ((View) p).mParent;
        return p instanceof ViewRoot ? (ViewRoot) p : null;
    }
    void setFocusedInternal(boolean focused) {
        if (mFocused == focused) return;
        mFocused = focused;
        refreshDrawableState();
        onFocusChanged(focused, 0, null);
        invalidate();
    }
    protected void onFocusChanged(boolean gainFocus, int direction, Rect previouslyFocusedRect) { }
    public boolean onKeyDown(int keyCode, KeyEvent event) { return false; }
    /**
     * Typed text for the focused view (Android sends it through an
     * InputConnection; this framework calls the view directly).
     */
    public boolean onTextInput(String text) { return false; }

    // ---- window
    public boolean isAttachedToWindow() { return mAttached; }
    void dispatchAttachedToWindow() {
        mAttached = true;
        onAttachedToWindow();
        if (mFocusPending) {
            mFocusPending = false;
            requestFocus();
        }
    }
    void dispatchDetachedFromWindow() { onDetachedFromWindow(); mAttached = false; }
    protected void onAttachedToWindow() { }
    protected void onDetachedFromWindow() { }

    public boolean post(Runnable action) { return new Handler().post(action); }
    public boolean postDelayed(Runnable action, long delayMillis) { return new Handler().postDelayed(action, delayMillis); }
    public void postOnAnimation(Runnable action) { new Handler().post(action); }
    public boolean removeCallbacks(Runnable action) { new Handler().removeCallbacks(action); return true; }

    // ---- saved state (this framework never restores; the calls must still work)
    protected Parcelable onSaveInstanceState() { return BaseSavedState.EMPTY_STATE; }
    protected void onRestoreInstanceState(Parcelable state) {
        if (state != null && !(state instanceof AbsSavedState))
            throw new IllegalArgumentException("Wrong state class, expecting View State but received " + state.getClass().toString() + " instead.");
    }

    public String toString() {
        return getClass().getName() + "{" + Integer.toHexString(System.identityHashCode(this)) + "}";
    }
}
