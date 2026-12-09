package android.content;

import android.os.Bundle;

/** A request to start something: an action, a component and extras. */
public class Intent {
    public static final String ACTION_MAIN = "android.intent.action.MAIN", ACTION_VIEW = "android.intent.action.VIEW",
            CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER";
    public static final int FLAG_ACTIVITY_NEW_TASK = 0x10000000, FLAG_ACTIVITY_CLEAR_TOP = 0x04000000;

    private String action;
    private ComponentName component;
    private Bundle extras;
    private int flags;

    public Intent() { }
    public Intent(String action) { this.action = action; }
    public Intent(Context context, Class<?> cls) { component = new ComponentName(context, cls); }
    public Intent(Intent o) { action = o.action; component = o.component; flags = o.flags; if (o.extras != null) extras = new Bundle(o.extras); }

    public String getAction() { return action; }
    public Intent setAction(String a) { action = a; return this; }
    public ComponentName getComponent() { return component; }
    public Intent setComponent(ComponentName c) { component = c; return this; }
    public Intent setClassName(String pkg, String cls) { component = new ComponentName(pkg, cls); return this; }
    public int getFlags() { return flags; }
    public Intent setFlags(int f) { flags = f; return this; }
    public Intent addFlags(int f) { flags |= f; return this; }
    public Intent addCategory(String c) { return this; }
    public Bundle getExtras() { return extras == null ? null : new Bundle(extras); }
    public boolean hasExtra(String k) { return extras != null && extras.containsKey(k); }

    private Bundle extras() { if (extras == null) extras = new Bundle(); return extras; }
    public Intent putExtra(String k, String v) { extras().putString(k, v); return this; }
    public Intent putExtra(String k, int v) { extras().putInt(k, v); return this; }
    public Intent putExtra(String k, long v) { extras().putLong(k, v); return this; }
    public Intent putExtra(String k, boolean v) { extras().putBoolean(k, v); return this; }
    public Intent putExtra(String k, Bundle v) { extras().putBundle(k, v); return this; }
    public Intent putExtras(Bundle b) { extras().putAll(b); return this; }

    public String getStringExtra(String k) { return extras == null ? null : extras.getString(k); }
    public int getIntExtra(String k, int def) { return extras == null ? def : extras.getInt(k, def); }
    public long getLongExtra(String k, long def) { return extras == null ? def : extras.getLong(k, def); }
    public boolean getBooleanExtra(String k, boolean def) { return extras == null ? def : extras.getBoolean(k, def); }
    public Bundle getBundleExtra(String k) { return extras == null ? null : extras.getBundle(k); }
}
