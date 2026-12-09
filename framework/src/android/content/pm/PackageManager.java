package android.content.pm;

import android.content.ComponentName;

/** What the system knows about apps: here, only the running app itself. */
public class PackageManager {
    public static final int GET_META_DATA = 0x80, GET_ACTIVITIES = 1, PERMISSION_GRANTED = 0, PERMISSION_DENIED = -1;

    public static class NameNotFoundException extends Exception {
        public NameNotFoundException() { }
        public NameNotFoundException(String name) { super(name); }
    }

    private final ApplicationInfo app;

    public PackageManager(ApplicationInfo app) { this.app = app; }

    /** One of the app's own activities: no parent activity, no meta-data. */
    public ActivityInfo getActivityInfo(ComponentName component, int flags) throws NameNotFoundException {
        if (!component.getPackageName().equals(app.packageName)) throw new NameNotFoundException(component.flattenToString());
        ActivityInfo a = new ActivityInfo();
        a.name = component.getClassName();
        a.packageName = app.packageName;
        a.applicationInfo = app;
        return a;
    }

    public ApplicationInfo getApplicationInfo(String pkg, int flags) throws NameNotFoundException {
        if (!pkg.equals(app.packageName)) throw new NameNotFoundException(pkg);
        return app;
    }

    public int checkPermission(String permission, String pkg) { return PERMISSION_GRANTED; }
    public boolean hasSystemFeature(String name) { return false; }
}
