package java.util;

/** A HashMap in insertion order, or in access order (for caches). */
public class LinkedHashMap<K, V> extends HashMap<K, V> {
    public LinkedHashMap() { }
    public LinkedHashMap(int capacity) { super(capacity); }
    public LinkedHashMap(int capacity, float loadFactor) { super(capacity); }
    public LinkedHashMap(int capacity, float loadFactor, boolean accessOrder) { super(capacity); this.accessOrder = accessOrder; }
    public LinkedHashMap(Map<? extends K, ? extends V> m) { super(m); }

    /** The oldest entry (Android's LruCache asks for it). */
    public Map.Entry<K, V> eldest() { return head; }
}
