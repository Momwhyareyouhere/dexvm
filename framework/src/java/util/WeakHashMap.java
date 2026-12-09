package java.util;

/** dexvm has no garbage collector, so nothing is ever collected: a plain map. */
public class WeakHashMap<K, V> extends HashMap<K, V> {
    public WeakHashMap() { }
    public WeakHashMap(int capacity) { super(capacity); }
}
