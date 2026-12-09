package android.content;

import android.content.res.Resources;

/** A context that hands everything to another one (its base). */
public class ContextWrapper extends Context {
    private Context base;

    public ContextWrapper(Context base) { this.base = base; }

    protected void attachBaseContext(Context base) {
        if (this.base != null) throw new IllegalStateException("Base context already set");
        this.base = base;
    }

    public Context getBaseContext() { return base; }

    @Override public Resources getResources() { return base.getResources(); }
    @Override public Resources.Theme getTheme() { return base != null ? base.getTheme() : super.getTheme(); }
    @Override public void setTheme(int resid) { if (base != null) base.setTheme(resid); else super.setTheme(resid); }
    @Override public Context getApplicationContext() { return base != null ? base.getApplicationContext() : this; }
    @Override public Object getSystemService(String name) { return base != null ? base.getSystemService(name) : super.getSystemService(name); }
}
