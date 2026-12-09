package java.util;

/** Collection helpers. Lists here are ArrayLists; "unmodifiable" ones are the list itself. */
public class Collections {
    private Collections() { }

    @SuppressWarnings("rawtypes")
    public static final List EMPTY_LIST = new ArrayList();

    public static <T> List<T> emptyList() { return new ArrayList<T>(); }
    public static <K, V> Map<K, V> emptyMap() { return new HashMap<K, V>(); }
    public static <T> Set<T> emptySet() { return new HashSet<T>(); }
    public static <T> List<T> singletonList(T o) { ArrayList<T> l = new ArrayList<T>(); l.add(o); return l; }
    public static <T> Set<T> singleton(T o) { HashSet<T> s = new HashSet<T>(); s.add(o); return s; }

    public static <T> List<T> unmodifiableList(List<? extends T> l) { return (List<T>) l; }
    public static <T> Collection<T> unmodifiableCollection(Collection<? extends T> c) { return (Collection<T>) c; }
    public static <T> Set<T> unmodifiableSet(Set<? extends T> s) { return (Set<T>) s; }
    public static <K, V> Map<K, V> unmodifiableMap(Map<? extends K, ? extends V> m) { return (Map<K, V>) m; }
    public static <T> List<T> synchronizedList(List<T> l) { return l; }
    public static <K, V> Map<K, V> synchronizedMap(Map<K, V> m) { return m; }

    @SafeVarargs
    public static <T> boolean addAll(Collection<? super T> c, T... items) {
        boolean changed = false;
        for (T t : items) changed |= c.add(t);
        return changed;
    }

    @SuppressWarnings("unchecked")
    public static <T extends Comparable<? super T>> void sort(List<T> list) { sort(list, null); }

    @SuppressWarnings("unchecked")
    public static <T> void sort(List<T> list, Comparator<? super T> c) {
        Object[] a = list.toArray();
        Arrays.sort((T[]) a, c);
        for (int i = 0; i < a.length; i++) list.set(i, (T) a[i]);
    }

    public static void reverse(List<?> list) { reverseOf(list); }
    private static <T> void reverseOf(List<T> l) {
        for (int i = 0, j = l.size() - 1; i < j; i++, j--) {
            T t = l.get(i);
            l.set(i, l.get(j));
            l.set(j, t);
        }
    }
    public static void swap(List<?> list, int i, int j) { swapOf(list, i, j); }
    private static <T> void swapOf(List<T> l, int i, int j) { T t = l.get(i); l.set(i, l.get(j)); l.set(j, t); }
}
