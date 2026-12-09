package java.util;

/**
 * A hash table with chained buckets. Entries also form a list in insertion
 * order (or access order, for LinkedHashMap), so iteration is predictable.
 */
public class HashMap<K, V> implements Map<K, V> {
    static final class Node<K, V> implements Map.Entry<K, V> {
        final int hash;
        final K key;
        V value;
        Node<K, V> nextInBucket, before, after;

        Node(int hash, K key, V value) { this.hash = hash; this.key = key; this.value = value; }

        public K getKey() { return key; }
        public V getValue() { return value; }
        public V setValue(V v) { V old = value; value = v; return old; }
        public boolean equals(Object o) {
            if (!(o instanceof Map.Entry)) return false;
            Map.Entry<?, ?> e = (Map.Entry<?, ?>) o;
            return eq(key, e.getKey()) && eq(value, e.getValue());
        }
        public int hashCode() { return (key == null ? 0 : key.hashCode()) ^ (value == null ? 0 : value.hashCode()); }
        public String toString() { return key + "=" + value; }
    }

    private Node<K, V>[] buckets;
    private int size;
    Node<K, V> head, tail;          // the order of iteration
    boolean accessOrder;            // LinkedHashMap: a get moves the entry to the end

    public HashMap() { this(16); }
    public HashMap(int capacity) { buckets = newBuckets(Math.max(4, Integer.highestOneBit(Math.max(capacity, 1) * 2 - 1))); }
    public HashMap(int capacity, float loadFactor) { this(capacity); }
    public HashMap(Map<? extends K, ? extends V> m) { this(m.size() * 2); putAll(m); }

    @SuppressWarnings("unchecked")
    private static <K, V> Node<K, V>[] newBuckets(int n) { return (Node<K, V>[]) new Node[n]; }

    static boolean eq(Object a, Object b) { return a == null ? b == null : a.equals(b); }

    private static int hash(Object key) {
        int h = key == null ? 0 : key.hashCode();
        return h ^ (h >>> 16);
    }

    private Node<K, V> find(Object key) {
        int h = hash(key);
        for (Node<K, V> n = buckets[h & (buckets.length - 1)]; n != null; n = n.nextInBucket)
            if (n.hash == h && eq(n.key, key)) return n;
        return null;
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }
    public boolean containsKey(Object key) { return find(key) != null; }

    public boolean containsValue(Object value) {
        for (Node<K, V> n = head; n != null; n = n.after) if (eq(n.value, value)) return true;
        return false;
    }

    public V get(Object key) {
        Node<K, V> n = find(key);
        if (n == null) return null;
        if (accessOrder) moveToEnd(n);
        return n.value;
    }

    public V getOrDefault(Object key, V def) {
        Node<K, V> n = find(key);
        return n == null ? def : n.value;
    }

    public V put(K key, V value) {
        Node<K, V> n = find(key);
        if (n != null) {
            V old = n.value;
            n.value = value;
            if (accessOrder) moveToEnd(n);
            return old;
        }
        if (size >= buckets.length * 3 / 4) resize();
        int h = hash(key);
        n = new Node<K, V>(h, key, value);
        int i = h & (buckets.length - 1);
        n.nextInBucket = buckets[i];
        buckets[i] = n;
        link(n);
        size++;
        if (head != null && removeEldestEntry(head)) remove(head.key);
        return null;
    }

    public V putIfAbsent(K key, V value) {
        V v = get(key);
        return v == null ? put(key, value) : v;
    }

    /** LinkedHashMap's hook: true removes the oldest entry after a put. */
    protected boolean removeEldestEntry(Map.Entry<K, V> eldest) { return false; }

    private void resize() {
        Node<K, V>[] b = newBuckets(buckets.length * 2);
        for (Node<K, V> n = head; n != null; n = n.after) {
            int i = n.hash & (b.length - 1);
            n.nextInBucket = b[i];
            b[i] = n;
        }
        buckets = b;
    }

    private void link(Node<K, V> n) {
        n.before = tail;
        n.after = null;
        if (tail == null) head = n; else tail.after = n;
        tail = n;
    }

    private void unlink(Node<K, V> n) {
        if (n.before == null) head = n.after; else n.before.after = n.after;
        if (n.after == null) tail = n.before; else n.after.before = n.before;
        n.before = n.after = null;
    }

    private void moveToEnd(Node<K, V> n) {
        if (tail == n) return;
        unlink(n);
        link(n);
    }

    public V remove(Object key) {
        int h = hash(key), i = h & (buckets.length - 1);
        Node<K, V> prev = null;
        for (Node<K, V> n = buckets[i]; n != null; prev = n, n = n.nextInBucket) {
            if (n.hash == h && eq(n.key, key)) {
                if (prev == null) buckets[i] = n.nextInBucket; else prev.nextInBucket = n.nextInBucket;
                unlink(n);
                size--;
                return n.value;
            }
        }
        return null;
    }

    public void putAll(Map<? extends K, ? extends V> m) {
        for (Map.Entry<? extends K, ? extends V> e : m.entrySet()) put(e.getKey(), e.getValue());
    }

    public void clear() {
        for (int i = 0; i < buckets.length; i++) buckets[i] = null;
        head = tail = null;
        size = 0;
    }

    /** Iterates the entries in order; remove() works. */
    private abstract class Walker<T> implements Iterator<T> {
        Node<K, V> next = head, last;
        public boolean hasNext() { return next != null; }
        Node<K, V> nextNode() {
            if (next == null) throw new NoSuchElementException();
            last = next;
            next = next.after;
            return last;
        }
        public void remove() {
            if (last == null) throw new IllegalStateException();
            HashMap.this.remove(last.key);
            last = null;
        }
    }

    public Set<K> keySet() {
        return new AbstractSet<K>() {
            public int size() { return size; }
            public boolean contains(Object o) { return containsKey(o); }
            public boolean remove(Object o) { boolean had = containsKey(o); HashMap.this.remove(o); return had; }
            public void clear() { HashMap.this.clear(); }
            public Iterator<K> iterator() { return new Walker<K>() { public K next() { return nextNode().key; } }; }
        };
    }

    public Collection<V> values() {
        return new AbstractCollection<V>() {
            public int size() { return size; }
            public void clear() { HashMap.this.clear(); }
            public Iterator<V> iterator() { return new Walker<V>() { public V next() { return nextNode().value; } }; }
        };
    }

    public Set<Map.Entry<K, V>> entrySet() {
        return new AbstractSet<Map.Entry<K, V>>() {
            public int size() { return size; }
            public void clear() { HashMap.this.clear(); }
            public Iterator<Map.Entry<K, V>> iterator() {
                return new Walker<Map.Entry<K, V>>() { public Map.Entry<K, V> next() { return nextNode(); } };
            }
        };
    }

    public boolean equals(Object o) {
        if (o == this) return true;
        if (!(o instanceof Map)) return false;
        Map<?, ?> m = (Map<?, ?>) o;
        if (m.size() != size) return false;
        for (Node<K, V> n = head; n != null; n = n.after)
            if (!eq(n.value, m.get(n.key)) || (n.value == null && !m.containsKey(n.key))) return false;
        return true;
    }

    public int hashCode() {
        int h = 0;
        for (Node<K, V> n = head; n != null; n = n.after) h += n.hashCode();
        return h;
    }

    public String toString() {
        StringBuilder b = new StringBuilder("{");
        for (Node<K, V> n = head; n != null; n = n.after) {
            b.append(n.key).append('=').append(n.value);
            if (n.after != null) b.append(", ");
        }
        return b.append('}').toString();
    }
}
