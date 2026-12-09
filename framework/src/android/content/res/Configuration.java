package android.content.res;

/** The device configuration: a phone in portrait, normal size, light mode. */
public final class Configuration {
    public static final int ORIENTATION_PORTRAIT = 1, ORIENTATION_LANDSCAPE = 2,
            SCREENLAYOUT_SIZE_NORMAL = 2, SCREENLAYOUT_SIZE_MASK = 15, SCREENLAYOUT_LAYOUTDIR_LTR = 0x40,
            UI_MODE_TYPE_NORMAL = 1, UI_MODE_NIGHT_NO = 0x10, UI_MODE_NIGHT_YES = 0x20, UI_MODE_NIGHT_MASK = 0x30,
            KEYBOARD_NOKEYS = 1, TOUCHSCREEN_FINGER = 3;
    public int orientation = ORIENTATION_PORTRAIT;
    public int screenLayout = SCREENLAYOUT_SIZE_NORMAL | SCREENLAYOUT_LAYOUTDIR_LTR;
    public int uiMode = UI_MODE_TYPE_NORMAL | UI_MODE_NIGHT_NO;
    public int screenWidthDp = 320, screenHeightDp = 533, smallestScreenWidthDp = 320, densityDpi = 240;
    public int keyboard = KEYBOARD_NOKEYS, touchscreen = TOUCHSCREEN_FINGER;
    public float fontScale = 1;
    public java.util.Locale locale;

    public Configuration() { }
    public Configuration(Configuration o) { setTo(o); }

    public void setTo(Configuration o) {
        orientation = o.orientation; screenLayout = o.screenLayout; uiMode = o.uiMode;
        screenWidthDp = o.screenWidthDp; screenHeightDp = o.screenHeightDp; smallestScreenWidthDp = o.smallestScreenWidthDp;
        densityDpi = o.densityDpi; keyboard = o.keyboard; touchscreen = o.touchscreen; fontScale = o.fontScale; locale = o.locale;
    }
    public int getLayoutDirection() { return 0; }

    public boolean equals(Configuration o) {
        return o != null && orientation == o.orientation && screenLayout == o.screenLayout && uiMode == o.uiMode
                && screenWidthDp == o.screenWidthDp && screenHeightDp == o.screenHeightDp
                && smallestScreenWidthDp == o.smallestScreenWidthDp && densityDpi == o.densityDpi
                && keyboard == o.keyboard && touchscreen == o.touchscreen && fontScale == o.fontScale;
    }
    @Override public boolean equals(Object o) { return o instanceof Configuration && equals((Configuration) o); }
    @Override public int hashCode() { return orientation * 31 + uiMode * 17 + screenWidthDp * 7 + screenHeightDp + densityDpi; }
    public int diff(Configuration o) { return equals(o) ? 0 : 0xffffffff; }
    public int compareTo(Configuration o) { return equals(o) ? 0 : 1; }
}
