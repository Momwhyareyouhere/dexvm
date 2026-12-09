package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;

/**
 * A text field: a tap gives it the keyboard; typed text goes at the end
 * (there is no moving the cursor yet), Backspace takes the last character
 * away. Shows its hint while empty, and a blinking cursor while focused.
 */
public class EditText extends TextView {
    private final Paint mHintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mCursorPaint = new Paint();
    private String mHint;
    private boolean mCursorOn;
    private final Runnable mBlink = new Runnable() {
        public void run() {
            mCursorOn = !mCursorOn;
            invalidate();
            if (isFocused()) postDelayed(this, 500);
        }
    };

    public EditText(Context context) { this(context, null); }
    public EditText(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public EditText(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        // Holo Light's text field, where the layout does not say otherwise
        setFocusable(true);
        setClickable(true);
        if (getMinimumHeight() == 0) setMinimumHeight(dp(48));
        if (getGravity() == (Gravity.TOP | Gravity.LEFT)) setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        if (getBackground() == null) {
            setBackground(new FieldBackground(dp(4), dp(8), dp(1), dp(2)));
            if (getPaddingLeft() == 0 && getPaddingTop() == 0 && getPaddingRight() == 0 && getPaddingBottom() == 0)
                setPadding(dp(8), dp(8), dp(8), dp(10));
        }
        mHintPaint.setColor(0xff808080);              // Holo Light: hint text, gray
        mCursorPaint.setColor(0xff33b5e5);            // Holo blue
        if (attrs == null) return;
        TypedArray a = TypedArray.android(context.getResources(), attrs, new String[] {"hint", "textColorHint"});
        mHint = a.getString(0);
        mHintPaint.setColor(a.getColor(1, mHintPaint.getColor()));
    }

    @Override protected float defaultTextSizeSp() { return 18; }

    public CharSequence getHint() { return mHint; }
    public void setHint(CharSequence hint) {
        mHint = hint == null ? null : hint.toString();
        invalidate();
    }
    public void setHint(int resid) { setHint(getResources().getText(resid)); }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return true;
        if (event.getAction() == MotionEvent.ACTION_UP) {
            float x = event.getX(), y = event.getY();
            if (x >= 0 && y >= 0 && x < getWidth() && y < getHeight()) {
                requestFocus();
                performClick();
            }
        }
        return true;
    }

    @Override protected void onFocusChanged(boolean gainFocus, int direction, Rect previouslyFocusedRect) {
        removeCallbacks(mBlink);
        mCursorOn = gainFocus;
        if (gainFocus) postDelayed(mBlink, 500);
    }

    /** Typing shows the cursor at once and starts its blinking over. */
    private void showCursor() {
        removeCallbacks(mBlink);
        mCursorOn = true;
        postDelayed(mBlink, 500);
    }

    @Override public boolean onTextInput(String text) {
        if (!isEnabled()) return false;
        setText(getText().toString() + text);
        showCursor();
        return true;
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (!isEnabled()) return false;
        String t = getText().toString();
        if (keyCode == KeyEvent.KEYCODE_DEL) {
            if (t.length() > 0) {
                int cut = t.length() - 1;                 // a surrogate pair is one character: remove both halves
                if (cut > 0 && Character.isLowSurrogate(t.charAt(cut)) && Character.isHighSurrogate(t.charAt(cut - 1))) cut--;
                setText(t.substring(0, cut));
            }
        } else if (keyCode == KeyEvent.KEYCODE_ENTER) {
            setText(t + "\n");
        } else return false;
        showCursor();
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (getText().length() == 0 && mHint != null) {
            mHintPaint.setTextSize(getTextSize());
            mHintPaint.setTypeface(getPaint().getTypeface());
            drawTextLines(canvas, mHint, mHintPaint);
            drawTextLines(canvas, "", getPaint());        // the cursor goes where the text would start
        } else {
            super.onDraw(canvas);
        }
        if (isFocused() && mCursorOn) {
            float w = Math.max(2, dp(1.5f));
            canvas.drawRect(mEndX, mEndTop, mEndX + w, mEndBottom, mCursorPaint);
        }
    }

    /**
     * Holo Light's text field (textfield_default_holo_light): a gray line
     * with short ends at the bottom; a thicker blue one while focused.
     * Android draws it from 9-patch images; this draws the same shape.
     */
    static class FieldBackground extends Drawable {
        private final int insetX, insetBottom, thin, thick;
        private final Paint paint = new Paint();
        private boolean focused;

        FieldBackground(int insetX, int insetBottom, int thin, int thick) {
            this.insetX = insetX;
            this.insetBottom = insetBottom;
            this.thin = thin;
            this.thick = thick;
        }
        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] state) {
            boolean f = false;
            for (int s : state) if (s == 16842908) f = true;   // android.R.attr.state_focused
            if (f == focused) return false;
            focused = f;
            return true;
        }
        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            float l = b.left + insetX, r = b.right - insetX, bottom = b.bottom - insetBottom;
            float line = focused ? thick : thin, tick = insetBottom / 2f;
            paint.setColor(focused ? 0xff33b5e5 : 0xffbababa);
            canvas.drawRect(l, bottom - line, r, bottom, paint);
            canvas.drawRect(l, bottom - tick, l + line, bottom, paint);      // the short ends
            canvas.drawRect(r - line, bottom - tick, r, bottom, paint);
        }
    }
}
