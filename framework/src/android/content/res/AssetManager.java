package android.content.res;

/** Files inside the APK, and the app's parsed resource table. */
public final class AssetManager {
    /** The bytes of a file in the APK ("res/layout/main.xml"), or null. */
    public static native byte[] readFile(String name);
    /** A file of Android's own resources (framework-res: from the Android SDK's android.jar), or null. */
    public static native byte[] readSystemFile(String name);

    final ResourceTable table;

    AssetManager(ResourceTable table) { this.table = table; }

    /** A file of the APK's assets/ folder. */
    public java.io.InputStream open(String name) throws java.io.IOException {
        byte[] b = readFile("assets/" + name);
        if (b == null) throw new java.io.FileNotFoundException(name);
        return new java.io.ByteArrayInputStream(b);
    }

    public void close() { }
}
