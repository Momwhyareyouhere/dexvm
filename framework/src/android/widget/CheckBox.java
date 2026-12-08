package android.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.Gravity;

/** A box (drawn as Holo's: a square, with a check mark when checked) and the text right of it. */
public class CheckBox extends CompoundButton {
    private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public CheckBox(Context context) { this(context, null); }
    public CheckBox(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public CheckBox(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        setMinimumWidth(0);
        setMinimumHeight(dp(32));
        setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
    }
    @Override protected float defaultTextSizeSp() { return 16; }

    /** The box is 32dp wide; the text starts after it. */
    @Override protected int getCompoundPaddingLeft() { return mPaddingLeft + dp(32); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int size = dp(16);
        float left = mPaddingLeft + dp(8), top = (getHeight() - size) / 2f;
        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setStrokeWidth(dp(2));
        boxPaint.setColor(0xff888888);
        canvas.drawRect(left, top, left + size, top + size, boxPaint);
        if (isChecked()) {
            boxPaint.setColor(0xff33b5e5);                 // Holo blue
            boxPaint.setStrokeWidth(dp(3));
            canvas.drawLine(left + size * 0.2f, top + size * 0.5f, left + size * 0.45f, top + size * 0.8f, boxPaint);
            canvas.drawLine(left + size * 0.45f, top + size * 0.8f, left + size * 1.0f, top - size * 0.1f, boxPaint);
        }
    }
}
