package java.lang;

/** A value per thread. Java code in dexvm runs on one thread, so: one value. */
public class ThreadLocal<T> {
    private T value;
    private boolean set;

    public ThreadLocal() { }

    protected T initialValue() { return null; }

    public T get() {
        if (!set) {
            value = initialValue();
            set = true;
        }
        return value;
    }

    public void set(T v) {
        value = v;
        set = true;
    }

    public void remove() {
        value = null;
        set = false;
    }
}
