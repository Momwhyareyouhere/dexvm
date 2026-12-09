package java.util;

/** Orders two objects: negative, zero or positive. */
public interface Comparator<T> {
    int compare(T a, T b);
}
