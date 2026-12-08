package android.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;

public class Button extends TextView {
    public Button(Context context) { this(context, null); }
    public Button(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public Button(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        // Holo's button style, where the layout does not say otherwise
        setClickable(true);
        if (getMinimumHeight() == 0) setMinimumHeight(dp(48));
        if (getMinimumWidth() == 0) setMinimumWidth(dp(64));
        if (getGravity() == (Gravity.TOP | Gravity.LEFT)) setGravity(Gravity.CENTER);
        if (getBackground() == null && getClass() == Button.class) {
            setBackground(new HoloBackground(dp(4), dp(6), dp(1)));
            // Holo's 9-patch image brings this padding with it
            if (getPaddingLeft() == 0 && getPaddingTop() == 0 && getPaddingRight() == 0 && getPaddingBottom() == 0)
                setPadding(dp(12), dp(6), dp(12), dp(6));
        }
    }
    @Override protected float defaultTextSizeSp() { return 18; }

    /**
     * Holo Light's button (btn_default_holo_light): a light gray face with a
     * darker bottom edge, light blue while pressed. Android draws it from
     * 9-patch images with see-through margins; this draws the same shape.
     */
    static class HoloBackground extends Drawable {
        private final int insetX, insetY, edge;
        private final Paint face = new Paint(), shade = new Paint();
        private boolean pressed;

        HoloBackground(int insetX, int insetY, int edge) {
            this.insetX = insetX;
            this.insetY = insetY;
            this.edge = edge;
        }
        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] state) {
            boolean p = false;
            for (int s : state) if (s == 16842919) p = true;   // android.R.attr.state_pressed
            if (p == pressed) return false;
            pressed = p;
            return true;
        }
        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            float l = b.left + insetX, t = b.top + insetY, r = b.right - insetX, bottom = b.bottom - insetY;
            face.setColor(pressed ? 0xff8ed0ee : 0xffd6d7d7);
            shade.setColor(pressed ? 0xff33b5e5 : 0xffb2b3b3);
            canvas.drawRect(l, t, r, bottom, face);
            canvas.drawRect(l, bottom - edge, r, bottom, shade);
        }
    }
}
