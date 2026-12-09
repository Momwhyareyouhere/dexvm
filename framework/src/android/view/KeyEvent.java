package android.view;

/** A key press (only what the framework sends: keys that are not text). */
public class KeyEvent {
    public static final int ACTION_DOWN = 0, ACTION_UP = 1;
    public static final int KEYCODE_ENTER = 66, KEYCODE_DEL = 67;

    private final int action, keyCode;

    public KeyEvent(int action, int code) {
        this.action = action;
        this.keyCode = code;
    }
    public final int getAction() { return action; }
    public final int getKeyCode() { return keyCode; }
}
