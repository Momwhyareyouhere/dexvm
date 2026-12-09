package android.text.method;

/** Changes how a TextView's text is shown (all caps, password dots...). */
public interface TransformationMethod {
    CharSequence getTransformation(CharSequence source, android.view.View view);
    void onFocusChanged(android.view.View view, CharSequence sourceText, boolean focused, int direction, android.graphics.Rect previouslyFocusedRect);
}
