package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;

/** One line of text (no wrapping yet), placed inside the view by its gravity. */
public class TextView extends View {
    protected final Paint mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String mText = "";
    private int mGravity = Gravity.TOP | Gravity.LEFT;

    public TextView(Context context) { this(context, null); }
    public TextView(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public TextView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        mTextPaint.setColor(0xde000000);              // Holo Light: primary text, dark
        mTextPaint.setTextSize(sp(defaultTextSizeSp()));
        if (attrs == null) return;
        TypedArray a = TypedArray.themed(context, attrs, new String[] {"text", "textSize", "textColor", "gravity", "fontFamily", "textAppearance", "textAllCaps"}, defStyle);
        if (a.hasValue(5)) setTextAppearance(context, a.getResourceId(5, 0));      // then the view's own values on top
        if (a.getString(4) != null) mTextPaint.setTypeface(android.graphics.Typeface.create(a.getString(4), 0));
        if (a.getString(0) != null) mText = a.getString(0);
        mTextPaint.setTextSize(a.getDimension(1, mTextPaint.getTextSize()));
        android.content.res.ColorStateList colors = a.getColorStateList(2);
        if (colors != null) setTextColor(colors);
        int g = a.getInt(3, -1);
        if (g >= 0) setGravity(g);
        if (a.hasValue(6)) mAllCaps = a.getBoolean(6, false);
    }

    /** Holo's text sizes: TextView 14sp (Button 18sp, CheckBox 16sp) */
    protected float defaultTextSizeSp() { return 14; }
    protected final float sp(float v) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics()); }
    protected final int dp(float v) { return (int) (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()) + 0.5f); }

    public CharSequence getText() { return mText; }
    public void setText(CharSequence text) {
        mText = text == null ? "" : text.toString();
        requestLayout();
        invalidate();
    }
    public void setText(int resid) { setText(getResources().getText(resid)); }
    public void setTextColor(int color) { mTextPaint.setColor(color); invalidate(); }
    public int getCurrentTextColor() { return mTextPaint.getColor(); }
    public float getTextSize() { return mTextPaint.getTextSize(); }
    public void setTextSize(float sp) { setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); }
    public void setTextSize(int unit, float size) {
        mTextPaint.setTextSize(TypedValue.applyDimension(unit, size, getResources().getDisplayMetrics()));
        requestLayout();
        invalidate();
    }
    public int getGravity() { return mGravity; }
    public void setGravity(int g) {
        if ((g & Gravity.HORIZONTAL_GRAVITY_MASK) == 0) g |= Gravity.LEFT;
        if ((g & Gravity.VERTICAL_GRAVITY_MASK) == 0) g |= Gravity.TOP;
        mGravity = g;
        invalidate();
    }
    public Paint getPaint() { return mTextPaint; }

    /** Extra space on the left for a compound button's box (CheckBox). */
    protected int getCompoundPaddingLeft() { return mPaddingLeft; }

    private int lineHeight() { return (int) Math.ceil(mTextPaint.descent() - mTextPaint.ascent()); }

    /** The text in lines no wider than maxWidth: broken at spaces (and at "\n"); a word too long keeps a line to itself. */
    private java.util.ArrayList<String> breakLines(float maxWidth) {
        java.util.ArrayList<String> lines = new java.util.ArrayList<String>();
        int start = 0;
        while (start <= mText.length()) {
            int nl = mText.indexOf('\n', start);
            String para = nl < 0 ? mText.substring(start) : mText.substring(start, nl);
            StringBuilder line = new StringBuilder();
            int i = 0;
            while (i <= para.length()) {
                int sp = para.indexOf(' ', i);
                String word = sp < 0 ? para.substring(i) : para.substring(i, sp);
                String tryLine = line.length() == 0 ? word : line.toString() + " " + word;
                if (line.length() > 0 && mTextPaint.measureText(tryLine) > maxWidth) {
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                } else {
                    line.setLength(0);
                    line.append(tryLine);
                }
                if (sp < 0) break;
                i = sp + 1;
            }
            lines.add(line.toString());
            if (nl < 0) break;
            start = nl + 1;
        }
        return lines;
    }

    /** The text as shown: after the transformation method (AppCompat's all caps) or textAllCaps. */
    protected final String shownText() {
        if (mTransformation != null) {
            CharSequence t = mTransformation.getTransformation(mText, this);
            return t == null ? mText : t.toString();
        }
        return mAllCaps ? mText.toUpperCase() : mText;
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        String saved = mText;
        mText = shownText();                         // breakLines works on mText
        try { measureText(widthMeasureSpec, heightMeasureSpec); } finally { mText = saved; }
    }

    private void measureText(int widthMeasureSpec, int heightMeasureSpec) {
        int pads = getCompoundPaddingLeft() + mPaddingRight;
        int widthMode = MeasureSpec.getMode(widthMeasureSpec), widthSize = MeasureSpec.getSize(widthMeasureSpec);
        float widest = 0;
        java.util.ArrayList<String> all = breakLines(Float.MAX_VALUE);
        for (int i = 0; i < all.size(); i++) widest = Math.max(widest, mTextPaint.measureText(all.get(i)));
        int w = Math.max((int) Math.ceil(widest) + pads, getSuggestedMinimumWidth());
        if (widthMode == MeasureSpec.EXACTLY) w = widthSize;
        else if (widthMode == MeasureSpec.AT_MOST) w = Math.min(w, widthSize);
        int lineCount = breakLines(w - pads).size();
        int h = Math.max(lineCount * lineHeight() + mPaddingTop + mPaddingBottom, getSuggestedMinimumHeight());
        setMeasuredDimension(w, resolveSize(h, heightMeasureSpec));
    }

    @Override protected void onDraw(Canvas canvas) { drawTextLines(canvas, shownText(), mTextPaint); }

    /** Where the last drawTextLines ended: after the last character, and its line's top and bottom (EditText's cursor). */
    protected float mEndX, mEndTop, mEndBottom;

    /** Draws text the way this view places its own: broken into lines, placed by the gravity. */
    protected final void drawTextLines(Canvas canvas, String text, Paint paint) {
        String saved = mText;
        mText = text;                                // breakLines works on mText
        int left = getCompoundPaddingLeft(), right = getWidth() - mPaddingRight;
        int top = mPaddingTop, bottom = getHeight() - mPaddingBottom;
        java.util.ArrayList<String> lines = breakLines(right - left);
        mText = saved;
        int textH = lines.size() * lineHeight();
        float y;
        switch (mGravity & Gravity.VERTICAL_GRAVITY_MASK) {
            case Gravity.CENTER_VERTICAL: y = top + (bottom - top - textH) / 2f; break;
            case Gravity.BOTTOM: y = bottom - textH; break;
            default: y = top;
        }
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            float textW = paint.measureText(line);
            float x;
            switch (mGravity & Gravity.HORIZONTAL_GRAVITY_MASK) {
                case Gravity.CENTER_HORIZONTAL: x = left + (right - left - textW) / 2; break;
                case Gravity.RIGHT: x = right - textW; break;
                default: x = left;
            }
            canvas.drawText(line, x, y + i * lineHeight() - paint.ascent(), paint);
            mEndX = x + textW;
            mEndTop = y + i * lineHeight();
            mEndBottom = mEndTop + lineHeight();
        }
    }

    // ---- more of TextView's API: values the app sets and reads back
    private android.text.method.TransformationMethod mTransformation;
    private android.text.method.MovementMethod mMovement;
    private android.content.res.ColorStateList mTextColors, mHintColors;
    private android.graphics.drawable.Drawable[] mCompound = new android.graphics.drawable.Drawable[4];
    private int mMaxLines = Integer.MAX_VALUE, mMinLines;
    private boolean mSingleLine, mLinksClickable = true, mAllCaps;
    private android.text.TextUtils.TruncateAt mEllipsize;

    public android.text.method.TransformationMethod getTransformationMethod() { return mTransformation; }
    public void setTransformationMethod(android.text.method.TransformationMethod m) { mTransformation = m; requestLayout(); invalidate(); }
    public android.text.method.MovementMethod getMovementMethod() { return mMovement; }
    public void setMovementMethod(android.text.method.MovementMethod m) { mMovement = m; }
    public boolean getLinksClickable() { return mLinksClickable; }
    public void setLinksClickable(boolean b) { mLinksClickable = b; }
    public void setAllCaps(boolean caps) { mAllCaps = caps; requestLayout(); invalidate(); }
    public boolean isAllCaps() { return mAllCaps; }
    public android.text.Layout getLayout() { return null; }

    public void setTextColor(android.content.res.ColorStateList colors) {
        if (colors == null) return;
        mTextColors = colors;
        setTextColor(colors.getColorForState(getDrawableState(), colors.getDefaultColor()));
    }
    public final android.content.res.ColorStateList getTextColors() {
        return mTextColors != null ? mTextColors : android.content.res.ColorStateList.valueOf(getCurrentTextColor());
    }
    public void setHintTextColor(android.content.res.ColorStateList colors) { mHintColors = colors; }
    public void setHintTextColor(int color) { mHintColors = android.content.res.ColorStateList.valueOf(color); }
    public final android.content.res.ColorStateList getHintTextColors() { return mHintColors; }
    public void setLinkTextColor(int color) { }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (mTextColors != null && mTextColors.isStateful()) {
            int c = mTextColors.getColorForState(getDrawableState(), mTextColors.getDefaultColor());
            if (c != getCurrentTextColor()) setTextColor(c);
        }
    }

    /** A TextAppearance style: its text size, color and typeface. */
    public void setTextAppearance(Context context, int resId) {
        android.content.res.TypedArray a = context.obtainStyledAttributes(resId,
                new int[] {0x01010095 /* textSize */, 0x01010098 /* textColor */, 0x010103ac /* fontFamily */});
        if (a.hasValue(0)) mTextPaint.setTextSize(a.getDimensionPixelSize(0, (int) mTextPaint.getTextSize()));
        if (a.hasValue(1)) {
            android.content.res.ColorStateList c = a.getColorStateList(1);
            if (c != null) setTextColor(c);
        }
        if (a.getString(2) != null) mTextPaint.setTypeface(android.graphics.Typeface.create(a.getString(2), 0));
        a.recycle();
        requestLayout();
        invalidate();
    }
    public void setTextAppearance(int resId) { setTextAppearance(getContext(), resId); }

    public void setMaxLines(int n) { mMaxLines = n; requestLayout(); }
    public int getMaxLines() { return mMaxLines; }
    public void setMinLines(int n) { mMinLines = n; requestLayout(); }
    public int getMinLines() { return mMinLines; }
    public void setLines(int n) { mMinLines = mMaxLines = n; requestLayout(); }
    public void setSingleLine() { setSingleLine(true); }
    public void setSingleLine(boolean single) { mSingleLine = single; if (single) mMaxLines = 1; requestLayout(); }
    public void setEllipsize(android.text.TextUtils.TruncateAt where) { mEllipsize = where; invalidate(); }
    public android.text.TextUtils.TruncateAt getEllipsize() { return mEllipsize; }
    public void setHorizontallyScrolling(boolean b) { }
    public void setIncludeFontPadding(boolean b) { }
    public void setLineSpacing(float add, float mult) { }
    public void setMaxWidth(int px) { }
    public void setMinWidth(int px) { setMinimumWidth(px); }
    public void setMaxEms(int ems) { }
    public void setTypeface(android.graphics.Typeface tf) { mTextPaint.setTypeface(tf); requestLayout(); invalidate(); }
    public void setTypeface(android.graphics.Typeface tf, int style) { setTypeface(style > 0 ? android.graphics.Typeface.create(tf, style) : tf); }
    public void setShadowLayer(float radius, float dx, float dy, int color) {
        mTextPaint.setShadowLayer(radius, dx, dy, color);
        invalidate();
    }
    public float getShadowRadius() { return mTextPaint.getShadowLayerRadius(); }
    public float getShadowDx() { return mTextPaint.getShadowLayerDx(); }
    public float getShadowDy() { return mTextPaint.getShadowLayerDy(); }
    public int getShadowColor() { return mTextPaint.getShadowLayerColor(); }
    public android.graphics.Typeface getTypeface() { return mTextPaint.getTypeface(); }
    public int getLineHeight() { return lineHeight(); }
    public void setHint(CharSequence hint) { }

    // compound drawables (icons beside the text): kept, not drawn yet
    public void setCompoundDrawables(android.graphics.drawable.Drawable l, android.graphics.drawable.Drawable t,
                                     android.graphics.drawable.Drawable r, android.graphics.drawable.Drawable b) {
        mCompound = new android.graphics.drawable.Drawable[] {l, t, r, b};
        requestLayout();
        invalidate();
    }
    public void setCompoundDrawablesWithIntrinsicBounds(android.graphics.drawable.Drawable l, android.graphics.drawable.Drawable t,
                                                        android.graphics.drawable.Drawable r, android.graphics.drawable.Drawable b) {
        for (android.graphics.drawable.Drawable d : new android.graphics.drawable.Drawable[] {l, t, r, b})
            if (d != null) d.setBounds(0, 0, d.getIntrinsicWidth(), d.getIntrinsicHeight());
        setCompoundDrawables(l, t, r, b);
    }
    public void setCompoundDrawablesWithIntrinsicBounds(int l, int t, int r, int b) {
        setCompoundDrawablesWithIntrinsicBounds(drawableOrNull(l), drawableOrNull(t), drawableOrNull(r), drawableOrNull(b));
    }
    private android.graphics.drawable.Drawable drawableOrNull(int id) { return id == 0 ? null : getResources().getDrawable(id); }
    public void setCompoundDrawablesRelative(android.graphics.drawable.Drawable s, android.graphics.drawable.Drawable t,
                                             android.graphics.drawable.Drawable e, android.graphics.drawable.Drawable b) { setCompoundDrawables(s, t, e, b); }
    public void setCompoundDrawablesRelativeWithIntrinsicBounds(android.graphics.drawable.Drawable s, android.graphics.drawable.Drawable t,
                                                                android.graphics.drawable.Drawable e, android.graphics.drawable.Drawable b) { setCompoundDrawablesWithIntrinsicBounds(s, t, e, b); }
    public void setCompoundDrawablesRelativeWithIntrinsicBounds(int s, int t, int e, int b) { setCompoundDrawablesWithIntrinsicBounds(s, t, e, b); }
    public android.graphics.drawable.Drawable[] getCompoundDrawables() { return mCompound.clone(); }
    public android.graphics.drawable.Drawable[] getCompoundDrawablesRelative() { return mCompound.clone(); }
    public void setCompoundDrawablePadding(int pad) { }
}
