package android.text;

/** Text broken into lines. TextView here lays out text itself, so getLayout() is null. */
public abstract class Layout {
    public enum Alignment { ALIGN_NORMAL, ALIGN_OPPOSITE, ALIGN_CENTER }
    public abstract int getLineCount();
}
