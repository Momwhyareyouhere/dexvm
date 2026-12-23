package android.view;

/** A key press (only what the framework sends: keys that are not text). */
public class KeyEvent {
    public static final int ACTION_DOWN = 0, ACTION_UP = 1;
    public static final int KEYCODE_ENTER = 66, KEYCODE_DEL = 67;
    public static final int KEYCODE_BACK = 4, KEYCODE_MENU = 82, KEYCODE_HOME = 3, KEYCODE_SPACE = 62, KEYCODE_TAB = 61,
            KEYCODE_DPAD_UP = 19, KEYCODE_DPAD_DOWN = 20, KEYCODE_DPAD_LEFT = 21, KEYCODE_DPAD_RIGHT = 22, KEYCODE_ESCAPE = 111,
            KEYCODE_DPAD_CENTER = 23, KEYCODE_NUMPAD_ENTER = 160, KEYCODE_BUTTON_A = 96;

    private final int action, keyCode;

    public KeyEvent(int action, int code) {
        this.action = action;
        this.keyCode = code;
    }
    public final int getAction() { return action; }
    public final int getKeyCode() { return keyCode; }
}
