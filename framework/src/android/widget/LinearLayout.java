package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;

/**
 * Children in a row or a column. Space left over is shared by the children
 * with a layout_weight, in proportion (Android's algorithm, without baselines
 * and dividers).
 */
public class LinearLayout extends ViewGroup {
    public static final int HORIZONTAL = 0;
    public static final int VERTICAL = 1;

    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        public float weight;
        public int gravity = -1;
        public LayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            TypedArray a = TypedArray.android(c.getResources(), attrs, new String[] {"layout_weight", "layout_gravity"});
            weight = a.getFloat(0, 0);
            gravity = a.getInt(1, -1);
        }
        public LayoutParams(int width, int height) { super(width, height); }
        public LayoutParams(int width, int height, float weight) { super(width, height); this.weight = weight; }
        public LayoutParams(ViewGroup.LayoutParams source) { super(source); }
        public LayoutParams(ViewGroup.MarginLayoutParams source) { super(source); }
        public LayoutParams(LayoutParams source) { super(source); weight = source.weight; gravity = source.gravity; }
    }

    private int orientation;
    private int gravity = Gravity.LEFT | Gravity.TOP;
    private float weightSum = -1;
    private int totalLength;

    public LinearLayout(Context context) { super(context); }
    public LinearLayout(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public LinearLayout(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        TypedArray a = TypedArray.android(context.getResources(), attrs, new String[] {"orientation", "gravity", "weightSum"});
        orientation = a.getInt(0, HORIZONTAL);
        int g = a.getInt(1, -1);
        if (g >= 0) setGravity(g);
        weightSum = a.getFloat(2, -1);
    }

    public int getOrientation() { return orientation; }
    public void setOrientation(int o) { orientation = o; requestLayout(); }
    public void setGravity(int g) {
        if ((g & Gravity.HORIZONTAL_GRAVITY_MASK) == 0) g |= Gravity.LEFT;
        if ((g & Gravity.VERTICAL_GRAVITY_MASK) == 0) g |= Gravity.TOP;
        gravity = g;
        requestLayout();
    }

    @Override public ViewGroup.LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    @Override protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return orientation == HORIZONTAL ? new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
                                         : new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
    }
    @Override protected boolean checkLayoutParams(ViewGroup.LayoutParams p) { return p instanceof LayoutParams; }
    @Override protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) { return new LayoutParams(p); }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (orientation == VERTICAL) measureVertical(widthMeasureSpec, heightMeasureSpec);
        else measureHorizontal(widthMeasureSpec, heightMeasureSpec);
    }

    private void measureVertical(int widthMeasureSpec, int heightMeasureSpec) {
        totalLength = 0;
        int maxWidth = 0;
        float totalWeight = 0;
        boolean skippedMeasure = false, matchWidth = false;
        int widthMode = MeasureSpec.getMode(widthMeasureSpec), heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            totalWeight += lp.weight;
            if (heightMode == MeasureSpec.EXACTLY && lp.height == 0 && lp.weight > 0) {
                totalLength = Math.max(totalLength, totalLength + lp.topMargin + lp.bottomMargin);
                skippedMeasure = true;
            } else {
                int oldHeight = Integer.MIN_VALUE;
                if (lp.height == 0 && lp.weight > 0) { oldHeight = 0; lp.height = LayoutParams.WRAP_CONTENT; }
                measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, totalWeight == 0 ? totalLength : 0);
                if (oldHeight != Integer.MIN_VALUE) lp.height = oldHeight;
                totalLength = Math.max(totalLength, totalLength + child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
            }
            if (widthMode != MeasureSpec.EXACTLY && lp.width == LayoutParams.MATCH_PARENT) matchWidth = true;
            maxWidth = Math.max(maxWidth, child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin);
        }
        totalLength += mPaddingTop + mPaddingBottom;
        int heightSize = resolveSize(Math.max(totalLength, getSuggestedMinimumHeight()), heightMeasureSpec);
        int delta = heightSize - totalLength;
        if (skippedMeasure || (delta != 0 && totalWeight > 0)) {
            float sum = weightSum > 0 ? weightSum : totalWeight;
            totalLength = 0;
            maxWidth = 0;
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                if (lp.weight > 0) {
                    int share = (int) (lp.weight * delta / sum);
                    sum -= lp.weight;
                    delta -= share;
                    int childWidthSpec = getChildMeasureSpec(widthMeasureSpec, mPaddingLeft + mPaddingRight + lp.leftMargin + lp.rightMargin, lp.width);
                    if (lp.height != 0 || heightMode != MeasureSpec.EXACTLY) {
                        int h = Math.max(0, child.getMeasuredHeight() + share);
                        child.measure(childWidthSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
                    } else {
                        child.measure(childWidthSpec, MeasureSpec.makeMeasureSpec(share > 0 ? share : 0, MeasureSpec.EXACTLY));
                    }
                }
                maxWidth = Math.max(maxWidth, child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin);
                totalLength = Math.max(totalLength, totalLength + child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
            }
            totalLength += mPaddingTop + mPaddingBottom;
        }
        maxWidth = Math.max(maxWidth + mPaddingLeft + mPaddingRight, getSuggestedMinimumWidth());
        setMeasuredDimension(resolveSize(maxWidth, widthMeasureSpec), heightSize);
        if (matchWidth) {
            // children that match the parent's width get it now that it is known
            int uniform = MeasureSpec.makeMeasureSpec(getMeasuredWidth(), MeasureSpec.EXACTLY);
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                if (lp.width != LayoutParams.MATCH_PARENT) continue;
                int oldHeight = lp.height;
                lp.height = child.getMeasuredHeight();
                measureChildWithMargins(child, uniform, 0, heightMeasureSpec, 0);
                lp.height = oldHeight;
            }
        }
    }

    private void measureHorizontal(int widthMeasureSpec, int heightMeasureSpec) {
        totalLength = 0;
        int maxHeight = 0;
        float totalWeight = 0;
        boolean skippedMeasure = false, matchHeight = false;
        int widthMode = MeasureSpec.getMode(widthMeasureSpec), heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            totalWeight += lp.weight;
            if (widthMode == MeasureSpec.EXACTLY && lp.width == 0 && lp.weight > 0) {
                totalLength = Math.max(totalLength, totalLength + lp.leftMargin + lp.rightMargin);
                skippedMeasure = true;
            } else {
                int oldWidth = Integer.MIN_VALUE;
                if (lp.width == 0 && lp.weight > 0) { oldWidth = 0; lp.width = LayoutParams.WRAP_CONTENT; }
                measureChildWithMargins(child, widthMeasureSpec, totalWeight == 0 ? totalLength : 0, heightMeasureSpec, 0);
                if (oldWidth != Integer.MIN_VALUE) lp.width = oldWidth;
                totalLength = Math.max(totalLength, totalLength + child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin);
            }
            if (heightMode != MeasureSpec.EXACTLY && lp.height == LayoutParams.MATCH_PARENT) matchHeight = true;
            maxHeight = Math.max(maxHeight, child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
        }
        totalLength += mPaddingLeft + mPaddingRight;
        int widthSize = resolveSize(Math.max(totalLength, getSuggestedMinimumWidth()), widthMeasureSpec);
        int delta = widthSize - totalLength;
        if (skippedMeasure || (delta != 0 && totalWeight > 0)) {
            float sum = weightSum > 0 ? weightSum : totalWeight;
            totalLength = 0;
            maxHeight = 0;
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                if (lp.weight > 0) {
                    int share = (int) (lp.weight * delta / sum);
                    sum -= lp.weight;
                    delta -= share;
                    int childHeightSpec = getChildMeasureSpec(heightMeasureSpec, mPaddingTop + mPaddingBottom + lp.topMargin + lp.bottomMargin, lp.height);
                    if (lp.width != 0 || widthMode != MeasureSpec.EXACTLY) {
                        int w = Math.max(0, child.getMeasuredWidth() + share);
                        child.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), childHeightSpec);
                    } else {
                        child.measure(MeasureSpec.makeMeasureSpec(share > 0 ? share : 0, MeasureSpec.EXACTLY), childHeightSpec);
                    }
                }
                maxHeight = Math.max(maxHeight, child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
                totalLength = Math.max(totalLength, totalLength + child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin);
            }
            totalLength += mPaddingLeft + mPaddingRight;
        }
        maxHeight = Math.max(maxHeight + mPaddingTop + mPaddingBottom, getSuggestedMinimumHeight());
        setMeasuredDimension(widthSize, resolveSize(maxHeight, heightMeasureSpec));
        if (matchHeight) {
            int uniform = MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY);
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                if (lp.height != LayoutParams.MATCH_PARENT) continue;
                int oldWidth = lp.width;
                lp.width = child.getMeasuredWidth();
                measureChildWithMargins(child, widthMeasureSpec, 0, uniform, 0);
                lp.width = oldWidth;
            }
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int count = getChildCount();
        if (orientation == VERTICAL) {
            int childRight = r - l - mPaddingRight, space = childRight - mPaddingLeft;
            int top;
            switch (gravity & Gravity.VERTICAL_GRAVITY_MASK) {
                case Gravity.BOTTOM: top = mPaddingTop + b - t - totalLength; break;
                case Gravity.CENTER_VERTICAL: top = mPaddingTop + (b - t - totalLength) / 2; break;
                default: top = mPaddingTop;
            }
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                int w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
                int g = Gravity.getAbsoluteGravity(lp.gravity < 0 ? gravity : lp.gravity, 0);
                int left;
                switch (g & Gravity.HORIZONTAL_GRAVITY_MASK) {
                    case Gravity.CENTER_HORIZONTAL: left = mPaddingLeft + (space - w) / 2 + lp.leftMargin - lp.rightMargin; break;
                    case Gravity.RIGHT: left = childRight - w - lp.rightMargin; break;
                    default: left = mPaddingLeft + lp.leftMargin;
                }
                top += lp.topMargin;
                child.layout(left, top, left + w, top + h);
                top += h + lp.bottomMargin;
            }
        } else {
            int childBottom = b - t - mPaddingBottom, space = childBottom - mPaddingTop;
            int left;
            switch (Gravity.getAbsoluteGravity(gravity, 0) & Gravity.HORIZONTAL_GRAVITY_MASK) {
                case Gravity.RIGHT: left = mPaddingLeft + r - l - totalLength; break;
                case Gravity.CENTER_HORIZONTAL: left = mPaddingLeft + (r - l - totalLength) / 2; break;
                default: left = mPaddingLeft;
            }
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                int w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
                int g = lp.gravity < 0 ? gravity : lp.gravity;
                int top;
                switch (g & Gravity.VERTICAL_GRAVITY_MASK) {
                    case Gravity.CENTER_VERTICAL: top = mPaddingTop + (space - h) / 2 + lp.topMargin - lp.bottomMargin; break;
                    case Gravity.BOTTOM: top = childBottom - h - lp.bottomMargin; break;
                    default: top = mPaddingTop + lp.topMargin;
                }
                left += lp.leftMargin;
                child.layout(left, top, left + w, top + h);
                left += w + lp.rightMargin;
            }
        }
    }
}
