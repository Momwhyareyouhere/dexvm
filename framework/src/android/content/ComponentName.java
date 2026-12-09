package android.content;

/** An app component: its package and its class. */
public final class ComponentName {
    private final String pkg, cls;

    public ComponentName(String pkg, String cls) { this.pkg = pkg; this.cls = cls; }
    public ComponentName(Context context, String cls) { this(context.getPackageName(), cls); }
    public ComponentName(Context context, Class<?> cls) { this(context.getPackageName(), cls.getName()); }

    public String getPackageName() { return pkg; }
    public String getClassName() { return cls; }
    public String getShortClassName() { return cls.startsWith(pkg + ".") ? cls.substring(pkg.length()) : cls; }
    public String flattenToString() { return pkg + "/" + cls; }
    public String flattenToShortString() { return pkg + "/" + getShortClassName(); }

    @Override public boolean equals(Object o) {
        if (!(o instanceof ComponentName)) return false;
        ComponentName c = (ComponentName) o;
        return pkg.equals(c.pkg) && cls.equals(c.cls);
    }
    @Override public int hashCode() { return pkg.hashCode() * 31 + cls.hashCode(); }
    @Override public String toString() { return "ComponentInfo{" + flattenToShortString() + "}"; }
}
