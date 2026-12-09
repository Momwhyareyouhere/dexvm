package android.util;

/** int keys to long values: keys kept sorted, found by binary search. */
public class SparseLongArray implements Cloneable {
    private int[] keys;
    private long[] values;
    private int size;

    public SparseLongArray() { this(10); }
    public SparseLongArray(int capacity) { keys = new int[Math.max(capacity, 1)]; values = new long[Math.max(capacity, 1)]; }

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

    public long get(int key) { return get(key, 0); }
    public long get(int key, long def) {
        int i = search(key);
        return i >= 0 ? values[i] : def;
    }

    public void put(int key, long value) {
        int i = search(key);
        if (i >= 0) { values[i] = value; return; }
        i = ~i;
        if (size == keys.length) {
            int[] nk = new int[size * 2];
            long[] nv = new long[size * 2];
            System.arraycopy(keys, 0, nk, 0, size);
            System.arraycopy(values, 0, nv, 0, size);
            keys = nk;
            values = nv;
        }
        System.arraycopy(keys, i, keys, i + 1, size - i);
        System.arraycopy(values, i, values, i + 1, size - i);
        keys[i] = key;
        values[i] = value;
        size++;
    }

    public void delete(int key) {
        int i = search(key);
        if (i >= 0) removeAt(i);
    }

    public void removeAt(int i) {
        System.arraycopy(keys, i + 1, keys, i, size - i - 1);
        System.arraycopy(values, i + 1, values, i, size - i - 1);
        size--;
    }

    public void append(int key, long value) { put(key, value); }
    public int size() { return size; }
    public int keyAt(int i) { return keys[i]; }
    public long valueAt(int i) { return values[i]; }
    public void setValueAt(int i, long v) { values[i] = v; }
    public int indexOfKey(int key) { return search(key); }
    public int indexOfValue(long v) {
        for (int i = 0; i < size; i++) if (values[i] == v) return i;
        return -1;
    }
    public void clear() { size = 0; }

    @Override public SparseLongArray clone() {
        SparseLongArray c = new SparseLongArray(Math.max(size, 1));
        System.arraycopy(keys, 0, c.keys, 0, size);
        System.arraycopy(values, 0, c.values, 0, size);
        c.size = size;
        return c;
    }

    @Override public String toString() {
        StringBuilder b = new StringBuilder("{");
        for (int i = 0; i < size; i++) {
            if (i > 0) b.append(", ");
            b.append(keys[i]).append('=').append(values[i]);
        }
        return b.append('}').toString();
    }
}
