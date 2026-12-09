package java.util;

/** Last in, first out. */
public class Stack<E> extends AbstractCollection<E> {
    private Object[] items = new Object[10];
    private int size;

    public Stack() { }

    public E push(E item) {
        if (size == items.length) {
            Object[] a = new Object[size * 2];
            System.arraycopy(items, 0, a, 0, size);
            items = a;
        }
        items[size++] = item;
        return item;
    }

    @SuppressWarnings("unchecked")
    public E peek() {
        if (size == 0) throw new EmptyStackException();
        return (E) items[size - 1];
    }

    public E pop() {
        E e = peek();
        items[--size] = null;
        return e;
    }

    public boolean empty() { return size == 0; }
    public int size() { return size; }
    @SuppressWarnings("unchecked") public E get(int i) { if (i < 0 || i >= size) throw new ArrayIndexOutOfBoundsException(i); return (E) items[i]; }
    public boolean add(E e) { push(e); return true; }
    public void clear() { for (int i = 0; i < size; i++) items[i] = null; size = 0; }

    public int search(Object o) {
        for (int i = size - 1; i >= 0; i--) if (o == null ? items[i] == null : o.equals(items[i])) return size - i;
        return -1;
    }

    public Iterator<E> iterator() {
        return new Iterator<E>() {
            int next, last = -1;
            public boolean hasNext() { return next < size; }
            @SuppressWarnings("unchecked") public E next() {
                if (next >= size) throw new NoSuchElementException();
                last = next;
                return (E) items[next++];
            }
            public void remove() {
                if (last < 0) throw new IllegalStateException();
                System.arraycopy(items, last + 1, items, last, size - last - 1);
                items[--size] = null;
                next = last;
                last = -1;
            }
        };
    }
}
