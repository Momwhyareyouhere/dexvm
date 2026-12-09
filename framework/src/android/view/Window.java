package android.view;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.widget.FrameLayout;

/**
 * An activity's window: a decor view (the root of everything drawn) holding
 * the content frame (android.R.id.content) that setContentView fills.
 */
public class Window {
    public static final int FEATURE_OPTIONS_PANEL = 0, FEATURE_NO_TITLE = 1, FEATURE_ACTION_BAR = 8,
            FEATURE_ACTION_BAR_OVERLAY = 9, FEATURE_ACTION_MODE_OVERLAY = 10, FEATURE_CONTENT_TRANSITIONS = 12;
    public static final int ID_ANDROID_CONTENT = 0x01020002;

    /** What the window tells its activity about: keys, touches, menus, focus. */
    public interface Callback {
        boolean dispatchKeyEvent(KeyEvent event);
        boolean dispatchTouchEvent(MotionEvent event);
        View onCreatePanelView(int featureId);
        void onContentChanged();
        void onWindowFocusChanged(boolean hasFocus);
        void onAttachedToWindow();
        void onDetachedFromWindow();
    }

    private final Context context;
    private final FrameLayout decor;
    private final FrameLayout content;
    private Callback callback;
    private final WindowManager.LayoutParams attributes = new WindowManager.LayoutParams();
    private int features;

    public Window(Context context) {
        this.context = context;
        decor = new FrameLayout(context);
        content = new FrameLayout(context);
        content.setId(ID_ANDROID_CONTENT);
        decor.addView(content, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public final Context getContext() { return context; }
    public View getDecorView() { return decor; }
    public View peekDecorView() { return decor; }
    public View getCurrentFocus() { return decor.findFocus(); }
    public <T extends View> T findViewById(int id) { return (T) decor.findViewById(id); }
    public LayoutInflater getLayoutInflater() { return LayoutInflater.from(context); }

    public void setCallback(Callback callback) { this.callback = callback; }
    public final Callback getCallback() { return callback; }

    public void setContentView(int layoutResID) {
        content.removeAllViews();
        getLayoutInflater().inflate(layoutResID, content);
        contentChanged();
    }

    public void setContentView(View view) {
        setContentView(view, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public void setContentView(View view, ViewGroup.LayoutParams params) {
        content.removeAllViews();
        content.addView(view, params);
        contentChanged();
    }

    public void addContentView(View view, ViewGroup.LayoutParams params) {
        content.addView(view, params);
        contentChanged();
    }

    private void contentChanged() { if (callback != null) callback.onContentChanged(); }

    public boolean requestFeature(int featureId) { features |= 1 << featureId; return true; }
    public boolean hasFeature(int featureId) { return (features & (1 << featureId)) != 0; }
    public final WindowManager.LayoutParams getAttributes() { return attributes; }
    public void setAttributes(WindowManager.LayoutParams a) { }
    public void setBackgroundDrawable(Drawable d) { decor.setBackground(d); }
    public void setBackgroundDrawableResource(int id) { decor.setBackground(context.getResources().getDrawable(id)); }
    public void setFlags(int flags, int mask) { attributes.flags = (attributes.flags & ~mask) | (flags & mask); }
    public void addFlags(int flags) { setFlags(flags, flags); }
    public void clearFlags(int flags) { setFlags(0, flags); }
    public void setSoftInputMode(int mode) { }
    public void setStatusBarColor(int color) { }
    public void setNavigationBarColor(int color) { }
    public int getStatusBarColor() { return 0xff000000; }
    public void setLayout(int width, int height) { }
    public void setGravity(int gravity) { }
    public void setTitle(CharSequence title) { }
    public void setWindowAnimations(int resId) { }
    public boolean isFloating() { return false; }
    public void setDimAmount(float amount) { }
    public void setElevation(float elevation) { }
    public android.content.res.TypedArray getWindowStyle() { return context.obtainStyledAttributes(new int[0]); }
}
