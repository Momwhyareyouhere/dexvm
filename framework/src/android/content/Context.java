package android.content;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.util.AttributeSet;

public abstract class Context {
    public abstract Resources getResources();

    private int themeResource;
    private Resources.Theme theme;

    public Context getApplicationContext() { return this; }

    // The running app: set once by ActivityThread from the manifest
    private static String packageName = "";
    private static android.content.pm.ApplicationInfo appInfo;
    private static android.content.pm.PackageManager packageManager;

    public static void setPackage(String name) {
        packageName = name;
        appInfo = new android.content.pm.ApplicationInfo();
        appInfo.packageName = appInfo.name = name;
        packageManager = new android.content.pm.PackageManager(appInfo);
    }

    public static final String LAYOUT_INFLATER_SERVICE = "layout_inflater", WINDOW_SERVICE = "window",
            INPUT_METHOD_SERVICE = "input_method", ACCESSIBILITY_SERVICE = "accessibility", AUDIO_SERVICE = "audio",
            UI_MODE_SERVICE = "uimode", CONNECTIVITY_SERVICE = "connectivity", POWER_SERVICE = "power";

    /** A system service by name: the layout inflater; others are not there (null). */
    public Object getSystemService(String name) {
        if (LAYOUT_INFLATER_SERVICE.equals(name)) return android.view.LayoutInflater.from(this);
        return null;
    }

    public String getPackageName() { return packageName; }
    public android.content.pm.ApplicationInfo getApplicationInfo() { return appInfo; }
    public android.content.pm.PackageManager getPackageManager() { return packageManager; }

    public final String getString(int resId) { return getResources().getString(resId); }
    public final CharSequence getText(int resId) { return getResources().getText(resId); }

    /** The theme: a style (and its parents) applied to the context's resources. */
    public void setTheme(int resid) {
        themeResource = resid;
        theme = null;
    }

    public Resources.Theme getTheme() {
        if (theme == null) {
            theme = getResources().newTheme();
            if (themeResource != 0) theme.applyStyle(themeResource, true);
        }
        return theme;
    }

    public final TypedArray obtainStyledAttributes(int[] attrs) {
        return getTheme().obtainStyledAttributes(attrs);
    }

    public final TypedArray obtainStyledAttributes(int resid, int[] attrs) {
        return getTheme().obtainStyledAttributes(resid, attrs);
    }

    public final TypedArray obtainStyledAttributes(AttributeSet set, int[] attrs) {
        return getTheme().obtainStyledAttributes(set, attrs, 0, 0);
    }

    public final TypedArray obtainStyledAttributes(AttributeSet set, int[] attrs, int defStyleAttr, int defStyleRes) {
        return getTheme().obtainStyledAttributes(set, attrs, defStyleAttr, defStyleRes);
    }
}
