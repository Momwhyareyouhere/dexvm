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

public class View implements android.graphics.drawable.Drawable.Callback {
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
        TypedArray a = TypedArray.themed(context, attrs, ATTRS, defStyle);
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
    /** Called by LayoutInflater once this view's children from the XML are in. */
    protected void onFinishInflate() { }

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
            // as in Android: a background with padding (a shape's <padding>, an inset) pads the view
            Rect p = new Rect();
            if (d.getPadding(p)) setPadding(p.left, p.top, p.right, p.bottom);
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
    /** The focused view in this view's subtree, or null. */
    public View findFocus() { return mFocused ? this : null; }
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
        if (mOnFocusChangeListener != null) mOnFocusChangeListener.onFocusChange(this, focused);
        invalidate();
    }
    protected void onFocusChanged(boolean gainFocus, int direction, Rect previouslyFocusedRect) { }
    /** As Android: the confirm keys (Enter, D-pad centre) click a clickable view. */
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        boolean confirm = keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER;
        if (confirm && isEnabled() && isClickable()) { performClick(); return true; }
        return false;
    }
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

    // ---- the rest of View's everyday API: most of these keep a value for the
    // app to read back; the drawing does not use them (yet)
    public static final int MEASURED_STATE_MASK = 0xff000000, MEASURED_STATE_TOO_SMALL = 0x01000000,
            MEASURED_SIZE_MASK = 0x00ffffff, MEASURED_HEIGHT_STATE_SHIFT = 16;
    public static final int LAYOUT_DIRECTION_LTR = 0, LAYOUT_DIRECTION_RTL = 1, LAYOUT_DIRECTION_INHERIT = 2, LAYOUT_DIRECTION_LOCALE = 3;
    public static final int IMPORTANT_FOR_ACCESSIBILITY_AUTO = 0, IMPORTANT_FOR_ACCESSIBILITY_YES = 1,
            IMPORTANT_FOR_ACCESSIBILITY_NO = 2, IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS = 4;
    public static final int OVER_SCROLL_ALWAYS = 0, OVER_SCROLL_IF_CONTENT_SCROLLS = 1, OVER_SCROLL_NEVER = 2;
    public static final int SCROLLBARS_INSIDE_OVERLAY = 0, SCROLLBARS_OUTSIDE_OVERLAY = 0x02000000;
    public static final int SYSTEM_UI_FLAG_VISIBLE = 0, SYSTEM_UI_FLAG_LOW_PROFILE = 1, SYSTEM_UI_FLAG_HIDE_NAVIGATION = 2,
            SYSTEM_UI_FLAG_FULLSCREEN = 4, SYSTEM_UI_FLAG_LAYOUT_STABLE = 0x100, SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION = 0x200,
            SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN = 0x400, SYSTEM_UI_FLAG_IMMERSIVE = 0x800, SYSTEM_UI_FLAG_IMMERSIVE_STICKY = 0x1000;
    public static final int TEXT_ALIGNMENT_INHERIT = 0, TEXT_ALIGNMENT_GRAVITY = 1, TEXT_DIRECTION_INHERIT = 0,
            HAPTIC_FEEDBACK_ENABLED = 0x10000000, SOUND_EFFECTS_ENABLED = 0x08000000;

    public interface OnLongClickListener { boolean onLongClick(View v); }
    public interface OnHoverListener { boolean onHover(View v, MotionEvent event); }
    public interface OnGenericMotionListener { boolean onGenericMotion(View v, MotionEvent event); }
    public interface OnDragListener { boolean onDrag(View v, Object event); }
    public interface OnCreateContextMenuListener { void onCreateContextMenu(Object menu, View v, Object menuInfo); }
    public interface OnSystemUiVisibilityChangeListener { void onSystemUiVisibilityChange(int visibility); }

    // listeners for things this framework does not produce (hover, drag, context menus): kept, never called
    public void setOnHoverListener(OnHoverListener l) { }
    public void setOnGenericMotionListener(OnGenericMotionListener l) { }
    public void setOnDragListener(OnDragListener l) { }
    public void setOnCreateContextMenuListener(OnCreateContextMenuListener l) { }
    public void setOnSystemUiVisibilityChangeListener(OnSystemUiVisibilityChangeListener l) { }
    public void setTooltipText(CharSequence text) { }
    public boolean onHoverEvent(MotionEvent event) { return false; }
    public boolean onGenericMotionEvent(MotionEvent event) { return false; }
    public interface OnFocusChangeListener { void onFocusChange(View v, boolean hasFocus); }
    public interface OnKeyListener { boolean onKey(View v, int keyCode, KeyEvent event); }
    public interface OnLayoutChangeListener {
        void onLayoutChange(View v, int l, int t, int r, int b, int oldL, int oldT, int oldR, int oldB);
    }
    public interface OnAttachStateChangeListener {
        void onViewAttachedToWindow(View v);
        void onViewDetachedFromWindow(View v);
    }

    private CharSequence mContentDescription;
    private android.util.SparseArray<Object> mKeyedTags;
    private OnLongClickListener mOnLongClickListener;
    private OnFocusChangeListener mOnFocusChangeListener;
    private OnKeyListener mOnKeyListener;
    private boolean mLongClickable, mActivated, mSaveEnabled = true, mFitsSystemWindows, mHapticFeedback = true,
            mSoundEffects = true, mKeepScreenOn, mDuplicateParentState, mVerticalScrollBar, mHorizontalScrollBar, mScrollContainer;
    private float mElevation, mTranslationZ;
    private int mLayoutDirection = LAYOUT_DIRECTION_LTR, mImportantForAccessibility, mOverScrollMode = OVER_SCROLL_IF_CONTENT_SCROLLS,
            mSystemUiVisibility, mScrollX, mScrollY, mScrollBarStyle, mTextAlignment, mTextDirection, mAccessibilityLiveRegion;
    private android.graphics.drawable.Drawable mForeground;
    private ViewTreeObserver mTreeObserver;

    public CharSequence getContentDescription() { return mContentDescription; }
    public void setContentDescription(CharSequence d) { mContentDescription = d; }

    public Object getTag(int key) { return mKeyedTags == null ? null : mKeyedTags.get(key); }
    public void setTag(int key, Object tag) {
        if (mKeyedTags == null) mKeyedTags = new android.util.SparseArray<Object>(2);
        mKeyedTags.put(key, tag);
    }

    public void setOnLongClickListener(OnLongClickListener l) {
        if (!mLongClickable) mLongClickable = true;
        mOnLongClickListener = l;
    }
    public boolean performLongClick() { return mOnLongClickListener != null && mOnLongClickListener.onLongClick(this); }
    public void setLongClickable(boolean b) { mLongClickable = b; }
    public boolean isLongClickable() { return mLongClickable; }
    public void setOnFocusChangeListener(OnFocusChangeListener l) { mOnFocusChangeListener = l; }
    public OnFocusChangeListener getOnFocusChangeListener() { return mOnFocusChangeListener; }
    public void setOnKeyListener(OnKeyListener l) { mOnKeyListener = l; }
    public void addOnLayoutChangeListener(OnLayoutChangeListener l) { }
    public void removeOnLayoutChangeListener(OnLayoutChangeListener l) { }
    public void addOnAttachStateChangeListener(OnAttachStateChangeListener l) { }
    public void removeOnAttachStateChangeListener(OnAttachStateChangeListener l) { }

    public void setActivated(boolean a) { if (mActivated != a) { mActivated = a; refreshDrawableState(); invalidate(); } }
    public boolean isActivated() { return mActivated; }
    public boolean hasFocus() { return findFocus() != null; }
    public boolean hasFocusable() { return isFocusable() && getVisibility() == VISIBLE; }
    public boolean isInTouchMode() { return true; }
    public boolean isOpaque() { return false; }
    public boolean isHardwareAccelerated() { return false; }
    public boolean isLaidOut() { return mRight > mLeft || mBottom > mTop; }
    public int getBaseline() { return -1; }

    public void setElevation(float e) { mElevation = e; }
    public float getElevation() { return mElevation; }
    public void setTranslationZ(float z) { mTranslationZ = z; }
    public float getTranslationZ() { return mTranslationZ; }
    public float getZ() { return mElevation + mTranslationZ; }

    public void setLayoutDirection(int d) { mLayoutDirection = d == LAYOUT_DIRECTION_RTL ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR; }
    public int getLayoutDirection() { return mLayoutDirection; }
    public void setTextAlignment(int a) { mTextAlignment = a; }
    public int getTextAlignment() { return mTextAlignment; }
    public void setTextDirection(int d) { mTextDirection = d; }
    public int getTextDirection() { return mTextDirection; }
    public void setPaddingRelative(int start, int top, int end, int bottom) { setPadding(start, top, end, bottom); }
    public boolean isPaddingRelative() { return false; }

    public void setFitsSystemWindows(boolean f) { mFitsSystemWindows = f; }
    public boolean getFitsSystemWindows() { return mFitsSystemWindows; }
    public void requestApplyInsets() { }
    public void requestFitSystemWindows() { }
    public void setSystemUiVisibility(int v) { mSystemUiVisibility = v; }
    public int getSystemUiVisibility() { return mSystemUiVisibility; }
    public int getWindowSystemUiVisibility() { return mSystemUiVisibility; }
    public void getWindowVisibleDisplayFrame(Rect out) {
        View root = getRootView();
        out.set(0, 0, root.getWidth(), root.getHeight());
    }

    public void setImportantForAccessibility(int mode) { mImportantForAccessibility = mode; }
    public int getImportantForAccessibility() { return mImportantForAccessibility; }
    public void setAccessibilityLiveRegion(int mode) { mAccessibilityLiveRegion = mode; }
    public int getAccessibilityLiveRegion() { return mAccessibilityLiveRegion; }
    public void setAccessibilityDelegate(Object delegate) { }
    public void sendAccessibilityEvent(int eventType) { }
    public void announceForAccessibility(CharSequence text) { }

    public void setSaveEnabled(boolean e) { mSaveEnabled = e; }
    public boolean isSaveEnabled() { return mSaveEnabled; }
    public void setSaveFromParentEnabled(boolean e) { }
    public void setHapticFeedbackEnabled(boolean e) { mHapticFeedback = e; }
    public boolean isHapticFeedbackEnabled() { return mHapticFeedback; }
    public boolean performHapticFeedback(int constant) { return false; }
    public void setSoundEffectsEnabled(boolean e) { mSoundEffects = e; }
    public boolean isSoundEffectsEnabled() { return mSoundEffects; }
    public void playSoundEffect(int soundConstant) { }
    public void setKeepScreenOn(boolean k) { mKeepScreenOn = k; }
    public boolean getKeepScreenOn() { return mKeepScreenOn; }
    public void setDuplicateParentStateEnabled(boolean e) { mDuplicateParentState = e; }

    // scrolling: kept, but not applied when drawing yet
    public void setVerticalScrollBarEnabled(boolean e) { mVerticalScrollBar = e; }
    public boolean isVerticalScrollBarEnabled() { return mVerticalScrollBar; }
    public void setHorizontalScrollBarEnabled(boolean e) { mHorizontalScrollBar = e; }
    public boolean isHorizontalScrollBarEnabled() { return mHorizontalScrollBar; }
    public void setScrollBarStyle(int style) { mScrollBarStyle = style; }
    public void setScrollContainer(boolean c) { mScrollContainer = c; }
    public void setOverScrollMode(int mode) { mOverScrollMode = mode; }
    public int getOverScrollMode() { return mOverScrollMode; }
    public final int getScrollX() { return mScrollX; }
    public final int getScrollY() { return mScrollY; }
    public void scrollTo(int x, int y) {
        if (x == mScrollX && y == mScrollY) return;
        int ox = mScrollX, oy = mScrollY;
        mScrollX = x;
        mScrollY = y;
        onScrollChanged(x, y, ox, oy);
        invalidate();
    }
    public void scrollBy(int dx, int dy) { scrollTo(mScrollX + dx, mScrollY + dy); }
    protected void onScrollChanged(int l, int t, int oldl, int oldt) { }
    public boolean canScrollVertically(int direction) { return false; }
    public boolean canScrollHorizontally(int direction) { return false; }
    public void computeScroll() { }

    public void setForeground(android.graphics.drawable.Drawable d) { mForeground = d; invalidate(); }
    public android.graphics.drawable.Drawable getForeground() { return mForeground; }
    public void setNextFocusDownId(int id) { }
    public void setNextFocusUpId(int id) { }
    public void setNextFocusLeftId(int id) { }
    public void setNextFocusRightId(int id) { }
    public void setNextFocusForwardId(int id) { }

    public void offsetTopAndBottom(int d) { mTop += d; mBottom += d; invalidate(); }
    public void offsetLeftAndRight(int d) { mLeft += d; mRight += d; invalidate(); }
    public void getDrawingRect(Rect out) { out.set(mScrollX, mScrollY, mScrollX + getWidth(), mScrollY + getHeight()); }
    public boolean getGlobalVisibleRect(Rect r) {
        int[] loc = new int[2];
        getLocationInWindow(loc);
        r.set(loc[0], loc[1], loc[0] + getWidth(), loc[1] + getHeight());
        return getWidth() > 0 && getHeight() > 0;
    }
    public boolean getLocalVisibleRect(Rect r) {
        r.set(0, 0, getWidth(), getHeight());
        return getWidth() > 0 && getHeight() > 0;
    }
    public boolean requestRectangleOnScreen(Rect r) { return false; }

    public final int getMeasuredWidthAndState() { return getMeasuredWidth(); }
    public final int getMeasuredHeightAndState() { return getMeasuredHeight(); }
    public final int getMeasuredState() { return 0; }
    public static int combineMeasuredStates(int a, int b) { return a | b; }

    public ViewTreeObserver getViewTreeObserver() {
        View root = getRootView();
        if (root != this) return root.getViewTreeObserver();
        if (mTreeObserver == null) mTreeObserver = new ViewTreeObserver();
        return mTreeObserver;
    }
    public Handler getHandler() { return new Handler(); }
    public android.os.IBinder getWindowToken() { return isAttachedToWindow() ? WINDOW_TOKEN : null; }
    public android.os.IBinder getApplicationWindowToken() { return getWindowToken(); }
    private static final android.os.IBinder WINDOW_TOKEN = new android.os.IBinder() { };

    // Drawable.Callback: a drawable that changes redraws its view
    public void invalidateDrawable(android.graphics.drawable.Drawable who) { invalidate(); }
    public void scheduleDrawable(android.graphics.drawable.Drawable who, Runnable what, long when) {
        postDelayed(what, Math.max(0, when - android.os.SystemClock.uptimeMillis()));
    }
    public void unscheduleDrawable(android.graphics.drawable.Drawable who, Runnable what) { }
    protected boolean verifyDrawable(android.graphics.drawable.Drawable who) { return who == mBackground; }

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
