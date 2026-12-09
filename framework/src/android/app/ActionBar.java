package android.app;

/** The platform's action bar: this framework never shows one (getActionBar is null). */
public abstract class ActionBar {
    public static final int DISPLAY_HOME_AS_UP = 4, DISPLAY_SHOW_TITLE = 8, DISPLAY_SHOW_HOME = 2;
    public abstract void setTitle(CharSequence title);
    public abstract void show();
    public abstract void hide();
    public abstract boolean isShowing();
}
