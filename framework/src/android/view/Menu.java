package android.view;

/** A list of menu items (options menu, popup). */
public interface Menu {
    int NONE = 0, FIRST = 1, CATEGORY_CONTAINER = 0x10000, CATEGORY_SYSTEM = 0x20000, SUPPORTED_MODIFIERS_MASK = 0x1100f;
    MenuItem add(CharSequence title);
    MenuItem add(int groupId, int itemId, int order, CharSequence title);
    MenuItem findItem(int id);
    MenuItem getItem(int index);
    int size();
    boolean hasVisibleItems();
    void clear();
    void removeItem(int id);
    void close();
}
