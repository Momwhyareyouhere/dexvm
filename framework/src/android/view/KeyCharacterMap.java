package android.view;

/** What a keyboard's keys type. The window's keyboard is a full (alphabetic) one. */
public class KeyCharacterMap {
    public static final int VIRTUAL_KEYBOARD = -1, BUILT_IN_KEYBOARD = 0,
            NUMERIC = 1, PREDICTIVE = 2, ALPHA = 3, FULL = 4, SPECIAL_FUNCTION = 5;

    private final int deviceId;

    private KeyCharacterMap(int deviceId) { this.deviceId = deviceId; }

    public static KeyCharacterMap load(int deviceId) { return new KeyCharacterMap(deviceId); }

    public int getKeyboardType() { return FULL; }
    public static boolean deviceHasKey(int keyCode) { return true; }
    public boolean isPrintingKey(int keyCode) { return keyCode >= 7 && keyCode <= 56 || keyCode == KeyEvent.KEYCODE_SPACE; }
}
