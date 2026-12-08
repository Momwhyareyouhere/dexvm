package android.content.res;

/** Files inside the APK. */
public final class AssetManager {
    /** The bytes of a file in the APK ("res/layout/main.xml"), or null. */
    public static native byte[] readFile(String name);
}
