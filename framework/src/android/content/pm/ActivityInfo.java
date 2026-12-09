package android.content.pm;

public class ActivityInfo extends PackageItemInfo {
    public static final int SCREEN_ORIENTATION_UNSPECIFIED = -1, SCREEN_ORIENTATION_LANDSCAPE = 0, SCREEN_ORIENTATION_PORTRAIT = 1;
    public int theme, screenOrientation = SCREEN_ORIENTATION_UNSPECIFIED, launchMode, flags, configChanges;
    public String parentActivityName, taskAffinity;
    public ApplicationInfo applicationInfo;

    public int getThemeResource() { return theme != 0 ? theme : applicationInfo != null ? applicationInfo.theme : 0; }
}
