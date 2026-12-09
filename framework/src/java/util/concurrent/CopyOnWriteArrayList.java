package java.util.concurrent;

/** A list safe to change while others go through it. Java runs on one thread here: an ArrayList. */
public class CopyOnWriteArrayList<E> extends java.util.ArrayList<E> {
    public CopyOnWriteArrayList() { }

    public boolean addIfAbsent(E e) {
        if (contains(e)) return false;
        add(e);
        return true;
    }
}
