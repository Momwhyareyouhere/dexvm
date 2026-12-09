package android.view;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.util.AttributeSet;
import java.util.ArrayList;

public abstract class ViewGroup extends View implements ViewParent {
    public static class LayoutParams {
        public static final int FILL_PARENT = -1;
        public static final int MATCH_PARENT = -1;
        public static final int WRAP_CONTENT = -2;
        public int width;
        public int height;

        public LayoutParams(Context c, AttributeSet attrs) {
            TypedArray a = TypedArray.android(c.getResources(), attrs, new String[] {"layout_width", "layout_height"});
            width = a.getLayoutDimension(0, WRAP_CONTENT);
            height = a.getLayoutDimension(1, WRAP_CONTENT);
        }
        public LayoutParams(int width, int height) { this.width = width; this.height = height; }
        public LayoutParams(LayoutParams source) { width = source.width; height = source.height; }
    }

    public static class MarginLayoutParams extends LayoutParams {
        public int leftMargin, topMargin, rightMargin, bottomMargin;

        public MarginLayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            TypedArray a = TypedArray.android(c.getResources(), attrs, new String[] {"layout_margin",
                "layout_marginLeft", "layout_marginTop", "layout_marginRight", "layout_marginBottom",
                "layout_marginStart", "layout_marginEnd"});
            int m = a.getDimensionPixelSize(0, -1);
            if (m >= 0) leftMargin = topMargin = rightMargin = bottomMargin = m;
            leftMargin = a.getDimensionPixelSize(1, leftMargin);
            topMargin = a.getDimensionPixelSize(2, topMargin);
            rightMargin = a.getDimensionPixelSize(3, rightMargin);
            bottomMargin = a.getDimensionPixelSize(4, bottomMargin);
            leftMargin = a.getDimensionPixelSize(5, leftMargin);
            rightMargin = a.getDimensionPixelSize(6, rightMargin);
        }
        public MarginLayoutParams(int width, int height) { super(width, height); }

        // start/end are left/right: this framework lays out left to right only
        public int getMarginStart() { return leftMargin; }
        public int getMarginEnd() { return rightMargin; }
        public void setMarginStart(int m) { leftMargin = m; }
        public void setMarginEnd(int m) { rightMargin = m; }
        public boolean isMarginRelative() { return false; }
        public int getLayoutDirection() { return 0; }
        public void setLayoutDirection(int d) { }
        public void resolveLayoutDirection(int d) { }
        public MarginLayoutParams(LayoutParams source) { super(source); }
        public MarginLayoutParams(MarginLayoutParams source) {
            super(source);
            leftMargin = source.leftMargin; topMargin = source.topMargin;
            rightMargin = source.rightMargin; bottomMargin = source.bottomMargin;
        }
        public void setMargins(int l, int t, int r, int b) { leftMargin = l; topMargin = t; rightMargin = r; bottomMargin = b; }
    }

    private final ArrayList<View> children = new ArrayList<View>();

    public ViewGroup(Context context) { super(context); }
    public ViewGroup(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public ViewGroup(Context context, AttributeSet attrs, int defStyle) { super(context, attrs, defStyle); }

    // ---- children
    public int getChildCount() { return children.size(); }
    public View getChildAt(int index) { return index < 0 || index >= children.size() ? null : children.get(index); }
    public int indexOfChild(View child) {
        for (int i = 0; i < children.size(); i++) if (children.get(i) == child) return i;
        return -1;
    }

    public void addView(View child) { addView(child, -1); }
    public void addView(View child, int index) {
        LayoutParams p = child.getLayoutParams();
        if (p == null) p = generateDefaultLayoutParams();
        addView(child, index, p);
    }
    public void addView(View child, int width, int height) {
        LayoutParams p = generateDefaultLayoutParams();
        p.width = width;
        p.height = height;
        addView(child, -1, p);
    }
    public void addView(View child, LayoutParams params) { addView(child, -1, params); }
    public void addView(View child, int index, LayoutParams params) {
        if (child.mParent != null)
            throw new IllegalStateException("The specified child already has a parent. You must call removeView() on the child's parent first.");
        if (!checkLayoutParams(params)) params = generateLayoutParams(params);
        child.mLayoutParams = params;
        child.mParent = this;
        if (index < 0) children.add(child); else children.add(index, child);
        if (isAttachedToWindow()) child.dispatchAttachedToWindow();
        requestLayout();
        invalidate();
    }

    public void removeView(View child) { removeViewAt(indexOfChild(child)); }
    public void removeViewAt(int index) {
        if (index < 0) return;
        View child = children.remove(index);
        if (child.isAttachedToWindow()) child.dispatchDetachedFromWindow();
        child.mParent = null;
        requestLayout();
        invalidate();
    }
    public void removeAllViews() { while (!children.isEmpty()) removeViewAt(children.size() - 1); }

    @Override protected View findViewTraversal(int id) {
        if (id == getId()) return this;
        for (int i = 0; i < children.size(); i++) {
            View v = children.get(i).findViewTraversal(id);
            if (v != null) return v;
        }
        return null;
    }

    // ---- layout params
    public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    protected LayoutParams generateLayoutParams(LayoutParams p) { return p; }
    protected LayoutParams generateDefaultLayoutParams() { return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT); }
    protected boolean checkLayoutParams(LayoutParams p) { return p != null; }

    // ---- measuring (Android's rules for a child's MeasureSpec)
    protected void measureChildren(int widthMeasureSpec, int heightMeasureSpec) {
        for (int i = 0; i < children.size(); i++) {
            View child = children.get(i);
            if (child.getVisibility() != GONE) measureChild(child, widthMeasureSpec, heightMeasureSpec);
        }
    }

    protected void measureChild(View child, int parentWidthMeasureSpec, int parentHeightMeasureSpec) {
        LayoutParams lp = child.getLayoutParams();
        child.measure(getChildMeasureSpec(parentWidthMeasureSpec, mPaddingLeft + mPaddingRight, lp.width),
                getChildMeasureSpec(parentHeightMeasureSpec, mPaddingTop + mPaddingBottom, lp.height));
    }

    protected void measureChildWithMargins(View child, int parentWidthMeasureSpec, int widthUsed,
                                           int parentHeightMeasureSpec, int heightUsed) {
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        child.measure(
                getChildMeasureSpec(parentWidthMeasureSpec, mPaddingLeft + mPaddingRight + lp.leftMargin + lp.rightMargin + widthUsed, lp.width),
                getChildMeasureSpec(parentHeightMeasureSpec, mPaddingTop + mPaddingBottom + lp.topMargin + lp.bottomMargin + heightUsed, lp.height));
    }

    public static int getChildMeasureSpec(int spec, int padding, int childDimension) {
        int specMode = MeasureSpec.getMode(spec);
        int size = Math.max(0, MeasureSpec.getSize(spec) - padding);
        int resultSize = 0, resultMode = 0;
        switch (specMode) {
            case MeasureSpec.EXACTLY:
                if (childDimension >= 0) { resultSize = childDimension; resultMode = MeasureSpec.EXACTLY; }
                else if (childDimension == LayoutParams.MATCH_PARENT) { resultSize = size; resultMode = MeasureSpec.EXACTLY; }
                else if (childDimension == LayoutParams.WRAP_CONTENT) { resultSize = size; resultMode = MeasureSpec.AT_MOST; }
                break;
            case MeasureSpec.AT_MOST:
                if (childDimension >= 0) { resultSize = childDimension; resultMode = MeasureSpec.EXACTLY; }
                else if (childDimension == LayoutParams.MATCH_PARENT) { resultSize = size; resultMode = MeasureSpec.AT_MOST; }
                else if (childDimension == LayoutParams.WRAP_CONTENT) { resultSize = size; resultMode = MeasureSpec.AT_MOST; }
                break;
            case MeasureSpec.UNSPECIFIED:
                if (childDimension >= 0) { resultSize = childDimension; resultMode = MeasureSpec.EXACTLY; }
                else { resultSize = 0; resultMode = MeasureSpec.UNSPECIFIED; }
                break;
        }
        return MeasureSpec.makeMeasureSpec(resultSize, resultMode);
    }

    @Override protected abstract void onLayout(boolean changed, int l, int t, int r, int b);

    // ---- drawing: each visible child, moved to its place and transformed
    @Override protected void dispatchDraw(Canvas canvas) {
        for (int i = 0; i < children.size(); i++) {
            View child = children.get(i);
            if (child.getVisibility() == VISIBLE) drawChild(canvas, child, 0);
        }
    }

    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        int count = canvas.save();
        canvas.translate(child.mLeft + child.getTranslationX(), child.mTop + child.getTranslationY());
        if (child.hasTransform()) {
            float px = child.getPivotX(), py = child.getPivotY();
            canvas.translate(px, py);
            canvas.rotate(child.getRotation());
            canvas.scale(child.getScaleX(), child.getScaleY());
            canvas.translate(-px, -py);
        }
        canvas.clipRect(0, 0, child.getWidth(), child.getHeight());     // clipChildren: each child stays in its bounds
        if (child.getAlpha() < 1)
            canvas.saveLayerAlpha(0, 0, child.getWidth(), child.getHeight(), (int) (child.getAlpha() * 255), 0);
        child.draw(canvas);
        canvas.restoreToCount(count);
        return false;
    }

    // ---- touch: the child under a press gets it and everything until the release
    private View mTouchTarget;

    public boolean onInterceptTouchEvent(MotionEvent ev) { return false; }

    @Override public boolean dispatchTouchEvent(MotionEvent ev) {
        int action = ev.getAction();
        if (action == MotionEvent.ACTION_DOWN) {
            mTouchTarget = null;
            if (!onInterceptTouchEvent(ev)) {
                for (int i = children.size() - 1; i >= 0; i--) {     // the top-most child first
                    View child = children.get(i);
                    if (child.getVisibility() != VISIBLE) continue;
                    float x = ev.getX() - child.mLeft - child.getTranslationX();
                    float y = ev.getY() - child.mTop - child.getTranslationY();
                    if (x < 0 || y < 0 || x >= child.getWidth() || y >= child.getHeight()) continue;
                    if (dispatchToChild(child, ev)) { mTouchTarget = child; break; }
                }
            }
        }
        boolean handled;
        if (mTouchTarget != null && action != MotionEvent.ACTION_DOWN) handled = dispatchToChild(mTouchTarget, ev);
        else if (mTouchTarget != null) handled = true;
        else handled = super.dispatchTouchEvent(ev);
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) mTouchTarget = null;
        return handled;
    }

    private boolean dispatchToChild(View child, MotionEvent ev) {
        float dx = child.mLeft + child.getTranslationX(), dy = child.mTop + child.getTranslationY();
        ev.offsetLocation(-dx, -dy);
        boolean handled = child.dispatchTouchEvent(ev);
        ev.offsetLocation(dx, dy);
        return handled;
    }

    // ---- window
    @Override void dispatchAttachedToWindow() {
        super.dispatchAttachedToWindow();
        for (int i = 0; i < children.size(); i++) children.get(i).dispatchAttachedToWindow();
    }
    @Override void dispatchDetachedFromWindow() {
        for (int i = 0; i < children.size(); i++) children.get(i).dispatchDetachedFromWindow();
        super.dispatchDetachedFromWindow();
    }

    @Override public View findFocus() {
        if (isFocused()) return this;
        for (int i = 0; i < getChildCount(); i++) {
            View f = getChildAt(i).findFocus();
            if (f != null) return f;
        }
        return null;
    }
}
