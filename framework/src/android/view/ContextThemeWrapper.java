package android.view;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;

/** A context with its own theme on top of its base's resources. */
public class ContextThemeWrapper extends ContextWrapper {
    private int themeResource;
    private Resources.Theme theme;

    public ContextThemeWrapper() { super(null); }
    public ContextThemeWrapper(Context base, int themeResId) { super(base); themeResource = themeResId; }

    @Override public void setTheme(int resid) {
        if (themeResource != resid) {
            themeResource = resid;
            theme = null;
        }
    }

    public int getThemeResId() { return themeResource; }

    @Override public Resources.Theme getTheme() {
        if (theme == null) {
            theme = getResources().newTheme();
            Context base = getBaseContext();
            if (base != null) theme.setTo(base.getTheme());
            if (themeResource != 0) theme.applyStyle(themeResource, true);
        }
        return theme;
    }

    /** The layout inflater of this context (so views get this theme). */
    @Override public Object getSystemService(String name) {
        if (LAYOUT_INFLATER_SERVICE.equals(name)) return LayoutInflater.from(this);
        return super.getSystemService(name);
    }
}
