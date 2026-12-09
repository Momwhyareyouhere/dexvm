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
        TypedArray a = TypedArray.android(context.getResources(), attrs, new String[] {"text", "textSize", "textColor", "gravity", "fontFamily"});
        if (a.getString(4) != null) mTextPaint.setTypeface(android.graphics.Typeface.create(a.getString(4), 0));
        if (a.getString(0) != null) mText = a.getString(0);
        mTextPaint.setTextSize(a.getDimension(1, mTextPaint.getTextSize()));
        mTextPaint.setColor(a.getColor(2, mTextPaint.getColor()));
        int g = a.getInt(3, -1);
        if (g >= 0) setGravity(g);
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

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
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

    @Override protected void onDraw(Canvas canvas) { drawTextLines(canvas, mText, mTextPaint); }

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
}
