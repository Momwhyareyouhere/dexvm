package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;

/** Shows a drawable, scaled into the view by its scale type. */
public class ImageView extends android.view.View {
    public enum ScaleType { MATRIX, FIT_XY, FIT_START, FIT_CENTER, FIT_END, CENTER, CENTER_CROP, CENTER_INSIDE }
    private static final ScaleType[] XML_SCALE_TYPES = ScaleType.values();   // android:scaleType's order

    private Drawable drawable;
    private ScaleType scaleType = ScaleType.FIT_CENTER;
    private boolean adjustViewBounds;
    private int maxWidth = Integer.MAX_VALUE, maxHeight = Integer.MAX_VALUE;

    public ImageView(Context context) { this(context, null); }
    public ImageView(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public ImageView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        if (attrs == null) return;
        TypedArray a = TypedArray.android(context.getResources(), attrs, new String[] {"src", "scaleType", "adjustViewBounds"});
        Drawable d = a.getDrawable(0);
        if (d != null) setImageDrawable(d);
        int st = a.getInt(1, -1);
        if (st >= 0 && st < XML_SCALE_TYPES.length) scaleType = XML_SCALE_TYPES[st];
        adjustViewBounds = a.getBoolean(2, false);
        a.recycle();
    }

    public Drawable getDrawable() { return drawable; }

    public void setImageDrawable(Drawable d) {
        if (d == drawable) return;
        if (drawable != null) drawable.setCallback(null);
        drawable = d;
        if (d != null) {
            d.setCallback(this);
            if (d.isStateful()) d.setState(getDrawableState());
        }
        requestLayout();
        invalidate();
    }

    public void setImageBitmap(android.graphics.Bitmap bm) {
        setImageDrawable(bm == null ? null : new android.graphics.drawable.BitmapDrawable(getContext().getResources(), bm));
    }
    public void setImageResource(int resId) { setImageDrawable(resId == 0 ? null : getContext().getResources().getDrawable(resId)); }
    public void setImageLevel(int level) { if (drawable != null && drawable.setLevel(level)) invalidate(); }
    public void setImageState(int[] state, boolean merge) { if (drawable != null) drawable.setState(state); }
    public void setImageTintList(ColorStateList tint) { if (drawable != null) drawable.setTintList(tint); }
    public void setColorFilter(int color) { if (drawable != null) drawable.setColorFilter(color, android.graphics.PorterDuff.Mode.SRC_ATOP); }
    public void clearColorFilter() { if (drawable != null) drawable.clearColorFilter(); }
    public void setImageAlpha(int alpha) { if (drawable != null) drawable.setAlpha(alpha); }

    public ScaleType getScaleType() { return scaleType; }
    public void setScaleType(ScaleType t) { if (t != null && t != scaleType) { scaleType = t; invalidate(); } }
    public void setAdjustViewBounds(boolean a) { adjustViewBounds = a; requestLayout(); }
    public boolean getAdjustViewBounds() { return adjustViewBounds; }
    public void setMaxWidth(int w) { maxWidth = w; }
    public void setMaxHeight(int h) { maxHeight = h; }

    @Override protected boolean verifyDrawable(Drawable who) { return who == drawable || super.verifyDrawable(who); }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (drawable != null && drawable.isStateful() && drawable.setState(getDrawableState())) invalidate();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int dw = drawable != null ? Math.max(0, drawable.getIntrinsicWidth()) : 0;
        int dh = drawable != null ? Math.max(0, drawable.getIntrinsicHeight()) : 0;
        int w = Math.min(dw, maxWidth) + getPaddingLeft() + getPaddingRight();
        int h = Math.min(dh, maxHeight) + getPaddingTop() + getPaddingBottom();
        w = Math.max(w, getSuggestedMinimumWidth());
        h = Math.max(h, getSuggestedMinimumHeight());
        setMeasuredDimension(resolveSize(w, widthSpec), resolveSize(h, heightSpec));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (drawable == null) return;
        int left = getPaddingLeft(), top = getPaddingTop();
        int vw = getWidth() - left - getPaddingRight(), vh = getHeight() - top - getPaddingBottom();
        if (vw <= 0 || vh <= 0) return;
        int dw = drawable.getIntrinsicWidth(), dh = drawable.getIntrinsicHeight();
        if (dw <= 0 || dh <= 0 || scaleType == ScaleType.FIT_XY) {       // no size of its own: fill the view
            drawable.setBounds(left, top, left + vw, top + vh);
            drawable.draw(canvas);
            return;
        }
        float scale;
        switch (scaleType) {
            case CENTER: case MATRIX: scale = 1; break;
            case CENTER_CROP: scale = Math.max(vw / (float) dw, vh / (float) dh); break;
            case CENTER_INSIDE: scale = Math.min(1, Math.min(vw / (float) dw, vh / (float) dh)); break;
            default: scale = Math.min(vw / (float) dw, vh / (float) dh); break;   // the FIT_ types
        }
        int sw = Math.round(dw * scale), sh = Math.round(dh * scale);
        int x = left + (vw - sw) / 2, y = top + (vh - sh) / 2;
        if (scaleType == ScaleType.FIT_START || scaleType == ScaleType.MATRIX) { x = left; y = top; }
        if (scaleType == ScaleType.FIT_END) { x = left + vw - sw; y = top + vh - sh; }
        canvas.save();
        canvas.clipRect(left, top, left + vw, top + vh);
        drawable.setBounds(x, y, x + sw, y + sh);
        drawable.draw(canvas);
        canvas.restore();
    }
}
