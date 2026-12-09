package java.lang.ref;

/** Where collected references would be queued: with no garbage collector, never. */
public class ReferenceQueue<T> {
    public Reference<? extends T> poll() { return null; }
}
