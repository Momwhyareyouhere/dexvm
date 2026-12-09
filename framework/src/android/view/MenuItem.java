package android.view;

/** One entry of a menu. */
public interface MenuItem {
    int SHOW_AS_ACTION_NEVER = 0, SHOW_AS_ACTION_IF_ROOM = 1, SHOW_AS_ACTION_ALWAYS = 2, SHOW_AS_ACTION_WITH_TEXT = 4;
    int getItemId();
    int getGroupId();
    int getOrder();
    CharSequence getTitle();
    MenuItem setTitle(CharSequence title);
    boolean isVisible();
    MenuItem setVisible(boolean visible);
    boolean isEnabled();
    MenuItem setEnabled(boolean enabled);
    boolean isCheckable();
    boolean isChecked();
    MenuItem setChecked(boolean checked);
    android.graphics.drawable.Drawable getIcon();
    MenuItem setIcon(android.graphics.drawable.Drawable icon);
    boolean hasSubMenu();
}
