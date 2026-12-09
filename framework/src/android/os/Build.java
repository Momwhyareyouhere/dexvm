package android.os;

/** The pretend device: a dexvm phone running Android 4.4. */
public class Build {
    public static final String MODEL = "dexvm", MANUFACTURER = "dexvm", BRAND = "dexvm", DEVICE = "dexvm",
            PRODUCT = "dexvm", BOARD = "dexvm", HARDWARE = "dexvm", ID = "KTU84P", TYPE = "user", TAGS = "release-keys",
            DISPLAY = "dexvm", HOST = "dexvm", USER = "dexvm", BOOTLOADER = "unknown", SERIAL = "unknown",
            FINGERPRINT = "dexvm/dexvm/dexvm:4.4/KTU84P/1:user/release-keys", CPU_ABI = "arm64-v8a", CPU_ABI2 = "";
    public static final long TIME = 0;
    public static final String[] SUPPORTED_ABIS = {"arm64-v8a"};

    public static class VERSION {
        /** Android 4.4 KitKat: what this framework imitates. */
        public static final int SDK_INT = 19;
        public static final String RELEASE = "4.4", CODENAME = "REL", INCREMENTAL = "1", SDK = "19";
        public static final int PREVIEW_SDK_INT = 0;
    }

    public static class VERSION_CODES {
        public static final int BASE = 1, DONUT = 4, ECLAIR = 5, FROYO = 8, GINGERBREAD = 9, HONEYCOMB = 11,
                HONEYCOMB_MR1 = 12, HONEYCOMB_MR2 = 13, ICE_CREAM_SANDWICH = 14, ICE_CREAM_SANDWICH_MR1 = 15,
                JELLY_BEAN = 16, JELLY_BEAN_MR1 = 17, JELLY_BEAN_MR2 = 18, KITKAT = 19, KITKAT_WATCH = 20,
                LOLLIPOP = 21, LOLLIPOP_MR1 = 22, M = 23, N = 24, N_MR1 = 25, O = 26, O_MR1 = 27, P = 28, Q = 29;
    }
}
