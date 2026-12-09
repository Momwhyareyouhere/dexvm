package java.lang.ref;

/** A reference to an object. dexvm has no garbage collector: it stays until clear(). */
public abstract class Reference<T> {
    private T referent;

    Reference(T referent) { this.referent = referent; }

    public T get() { return referent; }
    public void clear() { referent = null; }
    public boolean isEnqueued() { return false; }
    public boolean enqueue() { return false; }
}
