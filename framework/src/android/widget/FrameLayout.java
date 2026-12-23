package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;

/** Children stacked on top of each other, each placed by its layout_gravity. */
public class FrameLayout extends ViewGroup {
    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        public int gravity = -1;
        public LayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            gravity = TypedArray.android(c.getResources(), attrs, new String[] {"layout_gravity"}).getInt(0, -1);
        }
        public LayoutParams(int width, int height) { super(width, height); }
        public LayoutParams(int width, int height, int gravity) { super(width, height); this.gravity = gravity; }
        public LayoutParams(ViewGroup.LayoutParams source) { super(source); }
        public LayoutParams(ViewGroup.MarginLayoutParams source) { super(source); }
        public LayoutParams(LayoutParams source) { super(source); gravity = source.gravity; }
    }

    public FrameLayout(Context context) { super(context); }
    public FrameLayout(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public FrameLayout(Context context, AttributeSet attrs, int defStyle) { super(context, attrs, defStyle); }

    @Override public ViewGroup.LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
    @Override protected ViewGroup.LayoutParams generateDefaultLayoutParams() { return new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT); }
    @Override protected boolean checkLayoutParams(ViewGroup.LayoutParams p) { return p instanceof LayoutParams; }
    @Override protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) { return new LayoutParams(p); }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int count = getChildCount();
        boolean measureMatchParent = MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.EXACTLY
                || MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.EXACTLY;
        ArrayList<View> matchParent = new ArrayList<View>();
        int maxW = 0, maxH = 0;
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            maxW = Math.max(maxW, child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin);
            maxH = Math.max(maxH, child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
            if (measureMatchParent && (lp.width == LayoutParams.MATCH_PARENT || lp.height == LayoutParams.MATCH_PARENT)) matchParent.add(child);
        }
        maxW = Math.max(maxW + mPaddingLeft + mPaddingRight, getSuggestedMinimumWidth());
        maxH = Math.max(maxH + mPaddingTop + mPaddingBottom, getSuggestedMinimumHeight());
        setMeasuredDimension(resolveSize(maxW, widthMeasureSpec), resolveSize(maxH, heightMeasureSpec));
        if (matchParent.size() > 1) {
            for (int i = 0; i < matchParent.size(); i++) {
                View child = matchParent.get(i);
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                int ws = lp.width == LayoutParams.MATCH_PARENT
                        ? MeasureSpec.makeMeasureSpec(Math.max(0, getMeasuredWidth() - mPaddingLeft - mPaddingRight - lp.leftMargin - lp.rightMargin), MeasureSpec.EXACTLY)
                        : getChildMeasureSpec(widthMeasureSpec, mPaddingLeft + mPaddingRight + lp.leftMargin + lp.rightMargin, lp.width);
                int hs = lp.height == LayoutParams.MATCH_PARENT
                        ? MeasureSpec.makeMeasureSpec(Math.max(0, getMeasuredHeight() - mPaddingTop - mPaddingBottom - lp.topMargin - lp.bottomMargin), MeasureSpec.EXACTLY)
                        : getChildMeasureSpec(heightMeasureSpec, mPaddingTop + mPaddingBottom + lp.topMargin + lp.bottomMargin, lp.height);
                child.measure(ws, hs);
            }
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int parentLeft = mPaddingLeft, parentRight = r - l - mPaddingRight;
        int parentTop = mPaddingTop, parentBottom = b - t - mPaddingBottom;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
            int gravity = lp.gravity == -1 ? Gravity.TOP | Gravity.LEFT : Gravity.getAbsoluteGravity(lp.gravity, 0);
            int left, top;
            switch (gravity & Gravity.HORIZONTAL_GRAVITY_MASK) {
                case Gravity.CENTER_HORIZONTAL: left = parentLeft + (parentRight - parentLeft - w) / 2 + lp.leftMargin - lp.rightMargin; break;
                case Gravity.RIGHT: left = parentRight - w - lp.rightMargin; break;
                default: left = parentLeft + lp.leftMargin;
            }
            switch (gravity & Gravity.VERTICAL_GRAVITY_MASK) {
                case Gravity.CENTER_VERTICAL: top = parentTop + (parentBottom - parentTop - h) / 2 + lp.topMargin - lp.bottomMargin; break;
                case Gravity.BOTTOM: top = parentBottom - h - lp.bottomMargin; break;
                default: top = parentTop + lp.topMargin;
            }
            child.layout(left, top, left + w, top + h);
        }
    }
}
