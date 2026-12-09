package java.util;

/** A set on a HashMap's keys (in insertion order). */
public class HashSet<E> extends AbstractSet<E> {
    private final HashMap<E, Boolean> map;

    public HashSet() { map = new HashMap<E, Boolean>(); }
    public HashSet(int capacity) { map = new HashMap<E, Boolean>(capacity); }
    public HashSet(int capacity, float loadFactor) { this(capacity); }
    public HashSet(Collection<? extends E> c) { this(c.size() * 2); addAll(c); }

    public int size() { return map.size(); }
    public boolean contains(Object o) { return map.containsKey(o); }
    public boolean add(E e) { return map.put(e, Boolean.TRUE) == null; }
    public boolean remove(Object o) { return map.remove(o) != null; }
    public void clear() { map.clear(); }
    public Iterator<E> iterator() { return map.keySet().iterator(); }
}
