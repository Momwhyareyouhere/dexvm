package android.util;

/** int keys to objects: keys kept sorted, found by binary search. */
public class SparseArray<E> implements Cloneable {
    private int[] keys;
    private Object[] values;
    private int size;

    public SparseArray() { this(10); }
    public SparseArray(int capacity) { keys = new int[Math.max(capacity, 1)]; values = new Object[Math.max(capacity, 1)]; }

    private int search(int key) {
        int lo = 0, hi = size - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (keys[mid] < key) lo = mid + 1;
            else if (keys[mid] > key) hi = mid - 1;
            else return mid;
        }
        return ~lo;
    }

    public E get(int key) { return get(key, null); }

    @SuppressWarnings("unchecked")
    public E get(int key, E def) {
        int i = search(key);
        return i >= 0 ? (E) values[i] : def;
    }

    public void put(int key, E value) {
        int i = search(key);
        if (i >= 0) { values[i] = value; return; }
        i = ~i;
        if (size == keys.length) {
            int[] k = new int[size * 2];
            Object[] v = new Object[size * 2];
            System.arraycopy(keys, 0, k, 0, size);
            System.arraycopy(values, 0, v, 0, size);
            keys = k;
            values = v;
        }
        System.arraycopy(keys, i, keys, i + 1, size - i);
        System.arraycopy(values, i, values, i + 1, size - i);
        keys[i] = key;
        values[i] = value;
        size++;
    }

    public void append(int key, E value) { put(key, value); }

    public void remove(int key) {
        int i = search(key);
        if (i >= 0) removeAt(i);
    }

    public void delete(int key) { remove(key); }

    public void removeAt(int i) {
        System.arraycopy(keys, i + 1, keys, i, size - i - 1);
        System.arraycopy(values, i + 1, values, i, size - i - 1);
        size--;
        values[size] = null;
    }

    public int size() { return size; }
    public int keyAt(int i) { return keys[i]; }
    @SuppressWarnings("unchecked") public E valueAt(int i) { return (E) values[i]; }
    public void setValueAt(int i, E value) { values[i] = value; }
    public int indexOfKey(int key) { int i = search(key); return i >= 0 ? i : -1; }
    public int indexOfValue(E value) { for (int i = 0; i < size; i++) if (values[i] == value) return i; return -1; }
    public void clear() { for (int i = 0; i < size; i++) values[i] = null; size = 0; }

    @SuppressWarnings("unchecked")
    @Override public SparseArray<E> clone() {
        SparseArray<E> c = new SparseArray<E>(keys.length);
        System.arraycopy(keys, 0, c.keys, 0, size);
        System.arraycopy(values, 0, c.values, 0, size);
        c.size = size;
        return c;
    }
}
