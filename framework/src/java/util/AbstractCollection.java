package java.util;

/** A collection built on size() and iterator(); changing it is optional. */
public abstract class AbstractCollection<E> implements Collection<E> {
    public abstract Iterator<E> iterator();
    public abstract int size();

    public boolean isEmpty() { return size() == 0; }

    public boolean contains(Object o) {
        for (Iterator<E> i = iterator(); i.hasNext(); ) {
            E e = i.next();
            if (o == null ? e == null : o.equals(e)) return true;
        }
        return false;
    }

    public Object[] toArray() {
        Object[] a = new Object[size()];
        int n = 0;
        for (Iterator<E> i = iterator(); i.hasNext(); ) a[n++] = i.next();
        return a;
    }

    @SuppressWarnings("unchecked")
    public <T> T[] toArray(T[] a) {
        int size = size();
        if (a.length < size) a = (T[]) java.lang.reflect.Array.newInstance(a.getClass().getComponentType(), size);
        int n = 0;
        for (Iterator<E> i = iterator(); i.hasNext(); ) a[n++] = (T) i.next();
        if (a.length > size) a[size] = null;
        return a;
    }

    public boolean add(E e) { throw new UnsupportedOperationException(); }

    public boolean remove(Object o) {
        for (Iterator<E> i = iterator(); i.hasNext(); ) {
            E e = i.next();
            if (o == null ? e == null : o.equals(e)) { i.remove(); return true; }
        }
        return false;
    }

    public boolean containsAll(Collection<?> c) {
        for (Object o : c) if (!contains(o)) return false;
        return true;
    }

    public boolean addAll(Collection<? extends E> c) {
        boolean changed = false;
        for (E e : c) changed |= add(e);
        return changed;
    }

    public boolean removeAll(Collection<?> c) {
        boolean changed = false;
        for (Iterator<E> i = iterator(); i.hasNext(); ) if (c.contains(i.next())) { i.remove(); changed = true; }
        return changed;
    }

    public boolean retainAll(Collection<?> c) {
        boolean changed = false;
        for (Iterator<E> i = iterator(); i.hasNext(); ) if (!c.contains(i.next())) { i.remove(); changed = true; }
        return changed;
    }

    public void clear() {
        for (Iterator<E> i = iterator(); i.hasNext(); ) { i.next(); i.remove(); }
    }

    public String toString() {
        StringBuilder b = new StringBuilder("[");
        for (Iterator<E> i = iterator(); i.hasNext(); ) {
            b.append(String.valueOf(i.next()));
            if (i.hasNext()) b.append(", ");
        }
        return b.append(']').toString();
    }
}
