package android.view;

/** The window manager's constants and a window's layout parameters. */
public interface WindowManager {
    class LayoutParams extends ViewGroup.LayoutParams {
        public static final int FLAG_FULLSCREEN = 0x400, FLAG_KEEP_SCREEN_ON = 0x80,
                FLAG_TRANSLUCENT_STATUS = 0x04000000, FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS = 0x80000000;
        public int flags, softInputMode, type, gravity, windowAnimations;
        public float dimAmount, alpha = 1;
        public LayoutParams() { super(MATCH_PARENT, MATCH_PARENT); }
    }
}
