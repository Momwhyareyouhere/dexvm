package android.view;

import android.content.Context;

/**
 * Builds menus from menu XML. This framework has no menus of its own (no
 * options menu, no action bar), so the platform inflater adds nothing;
 * AppCompat brings its own inflater for its toolbar.
 */
public class MenuInflater {
    private final Context context;

    public MenuInflater(Context context) { this.context = context; }

    public void inflate(int menuRes, Menu menu) { }
}
