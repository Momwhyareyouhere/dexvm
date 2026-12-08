package android.os;

import java.util.ArrayList;
import java.util.List;

/**
 * A container of values written and read back in the same order. Views use
 * it to save their state; here it simply keeps the values as objects.
 */
public final class Parcel {
    private final ArrayList<Object> values = new ArrayList<Object>();
    private int readPos;

    public static Parcel obtain() { return new Parcel(); }
    public void recycle() { values.clear(); readPos = 0; }
    public void setDataPosition(int pos) { readPos = pos; }

    private Object next() { return values.get(readPos++); }

    public void writeInt(int v) { values.add(Integer.valueOf(v)); }
    public int readInt() { return ((Integer) next()).intValue(); }
    public void writeFloat(float v) { values.add(Float.valueOf(v)); }
    public float readFloat() { return ((Float) next()).floatValue(); }
    public void writeString(String s) { values.add(s); }
    public String readString() { return (String) next(); }
    public void writeIntArray(int[] a) { values.add(a == null ? null : a.clone()); }
    public int[] createIntArray() { return (int[]) next(); }
    public void writeFloatArray(float[] a) { values.add(a == null ? null : a.clone()); }
    public float[] createFloatArray() { return (float[]) next(); }
    public void writeParcelable(Parcelable p, int flags) { values.add(p); }
    @SuppressWarnings("unchecked")
    public <T extends Parcelable> T readParcelable(ClassLoader loader) { return (T) next(); }

    public <T extends Parcelable> void writeTypedList(List<T> list) {
        if (list == null) { writeInt(-1); return; }
        writeInt(list.size());
        for (int i = 0; i < list.size(); i++) values.add(list.get(i));
    }

    @SuppressWarnings("unchecked")
    public <T> void readTypedList(List<T> list, Parcelable.Creator<T> creator) {
        int n = readInt();
        list.clear();
        for (int i = 0; i < n; i++) list.add((T) next());
    }
}
