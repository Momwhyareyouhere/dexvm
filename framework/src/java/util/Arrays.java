package java.util;

/** Array helpers. */
public class Arrays {
    private Arrays() { }

    @SuppressWarnings("unchecked")
    public static <T> List<T> asList(T... items) {
        ArrayList<T> l = new ArrayList<T>();
        for (T t : items) l.add(t);
        return l;
    }

    public static int[] copyOf(int[] a, int n) { int[] r = new int[n]; System.arraycopy(a, 0, r, 0, Math.min(n, a.length)); return r; }
    public static long[] copyOf(long[] a, int n) { long[] r = new long[n]; System.arraycopy(a, 0, r, 0, Math.min(n, a.length)); return r; }
    public static float[] copyOf(float[] a, int n) { float[] r = new float[n]; System.arraycopy(a, 0, r, 0, Math.min(n, a.length)); return r; }
    public static double[] copyOf(double[] a, int n) { double[] r = new double[n]; System.arraycopy(a, 0, r, 0, Math.min(n, a.length)); return r; }
    public static boolean[] copyOf(boolean[] a, int n) { boolean[] r = new boolean[n]; System.arraycopy(a, 0, r, 0, Math.min(n, a.length)); return r; }
    public static char[] copyOf(char[] a, int n) { char[] r = new char[n]; System.arraycopy(a, 0, r, 0, Math.min(n, a.length)); return r; }
    public static byte[] copyOf(byte[] a, int n) { byte[] r = new byte[n]; System.arraycopy(a, 0, r, 0, Math.min(n, a.length)); return r; }

    @SuppressWarnings("unchecked")
    public static <T> T[] copyOf(T[] a, int n) { return (T[]) copyOf(a, n, a.getClass()); }

    @SuppressWarnings("unchecked")
    public static <T, U> T[] copyOf(U[] a, int n, Class<? extends T[]> type) {
        T[] r = (T[]) java.lang.reflect.Array.newInstance(type.getComponentType(), n);
        System.arraycopy(a, 0, r, 0, Math.min(n, a.length));
        return r;
    }

    public static int[] copyOfRange(int[] a, int from, int to) { int[] r = new int[to - from]; System.arraycopy(a, from, r, 0, Math.min(to, a.length) - from); return r; }
    public static char[] copyOfRange(char[] a, int from, int to) { char[] r = new char[to - from]; System.arraycopy(a, from, r, 0, Math.min(to, a.length) - from); return r; }

    public static void fill(int[] a, int v) { for (int i = 0; i < a.length; i++) a[i] = v; }
    public static void fill(int[] a, int from, int to, int v) { for (int i = from; i < to; i++) a[i] = v; }
    public static void fill(long[] a, long v) { for (int i = 0; i < a.length; i++) a[i] = v; }
    public static void fill(float[] a, float v) { for (int i = 0; i < a.length; i++) a[i] = v; }
    public static void fill(double[] a, double v) { for (int i = 0; i < a.length; i++) a[i] = v; }
    public static void fill(boolean[] a, boolean v) { for (int i = 0; i < a.length; i++) a[i] = v; }
    public static void fill(char[] a, char v) { for (int i = 0; i < a.length; i++) a[i] = v; }
    public static void fill(byte[] a, byte v) { for (int i = 0; i < a.length; i++) a[i] = v; }
    public static void fill(Object[] a, Object v) { for (int i = 0; i < a.length; i++) a[i] = v; }
    public static void fill(Object[] a, int from, int to, Object v) { for (int i = from; i < to; i++) a[i] = v; }

    public static boolean equals(int[] a, int[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return false;
        return true;
    }
    public static boolean equals(Object[] a, Object[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (a[i] == null ? b[i] != null : !a[i].equals(b[i])) return false;
        return true;
    }
    public static int hashCode(int[] a) { if (a == null) return 0; int h = 1; for (int v : a) h = 31 * h + v; return h; }
    public static int hashCode(Object[] a) { if (a == null) return 0; int h = 1; for (Object o : a) h = 31 * h + (o == null ? 0 : o.hashCode()); return h; }

    public static String toString(Object[] a) {
        if (a == null) return "null";
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < a.length; i++) { if (i > 0) b.append(", "); b.append(String.valueOf(a[i])); }
        return b.append(']').toString();
    }
    public static String toString(int[] a) {
        if (a == null) return "null";
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < a.length; i++) { if (i > 0) b.append(", "); b.append(a[i]); }
        return b.append(']').toString();
    }

    public static void sort(int[] a) { sort(a, 0, a.length); }
    public static void sort(int[] a, int from, int to) {           // insertion sort: arrays here are small
        for (int i = from + 1; i < to; i++) {
            int v = a[i], j = i - 1;
            while (j >= from && a[j] > v) { a[j + 1] = a[j]; j--; }
            a[j + 1] = v;
        }
    }
    public static void sort(float[] a) {
        for (int i = 1; i < a.length; i++) {
            float v = a[i]; int j = i - 1;
            while (j >= 0 && a[j] > v) { a[j + 1] = a[j]; j--; }
            a[j + 1] = v;
        }
    }

    public static void sort(Object[] a) { sort(a, null); }

    /** Stable merge sort, like Java's; c == null means natural order (Comparable). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <T> void sort(T[] a, Comparator<? super T> c) {
        Object[] tmp = new Object[a.length];
        mergeSort(a, tmp, 0, a.length, (Comparator) c);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void mergeSort(Object[] a, Object[] tmp, int lo, int hi, Comparator c) {
        if (hi - lo < 2) return;
        int mid = (lo + hi) >>> 1;
        mergeSort(a, tmp, lo, mid, c);
        mergeSort(a, tmp, mid, hi, c);
        int i = lo, j = mid, k = lo;
        while (i < mid && j < hi) {
            int cmp = c != null ? c.compare(a[j], a[i]) : ((Comparable) a[j]).compareTo(a[i]);
            tmp[k++] = cmp < 0 ? a[j++] : a[i++];
        }
        while (i < mid) tmp[k++] = a[i++];
        while (j < hi) tmp[k++] = a[j++];
        System.arraycopy(tmp, lo, a, lo, hi - lo);
    }

    public static int binarySearch(int[] a, int key) { return binarySearch(a, 0, a.length, key); }
    public static int binarySearch(int[] a, int from, int to, int key) {
        int lo = from, hi = to - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (a[mid] < key) lo = mid + 1;
            else if (a[mid] > key) hi = mid - 1;
            else return mid;
        }
        return ~lo;
    }
}
