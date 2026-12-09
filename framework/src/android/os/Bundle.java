package android.os;

import java.util.HashMap;
import java.util.Set;

/** Keys to values (saved state, intent extras). */
public final class Bundle {
    public static final Bundle EMPTY = new Bundle();
    private final HashMap<String, Object> map = new HashMap<String, Object>();

    public Bundle() { }
    public Bundle(Bundle b) { if (b != null) map.putAll(b.map); }
    public Bundle(int capacity) { }
    public Bundle(ClassLoader loader) { }

    public int size() { return map.size(); }
    public boolean isEmpty() { return map.isEmpty(); }
    public boolean containsKey(String key) { return map.containsKey(key); }
    public Object get(String key) { return map.get(key); }
    public void remove(String key) { map.remove(key); }
    public void clear() { map.clear(); }
    public Set<String> keySet() { return map.keySet(); }
    public void putAll(Bundle b) { map.putAll(b.map); }
    public void setClassLoader(ClassLoader loader) { }

    public void putString(String k, String v) { map.put(k, v); }
    public void putCharSequence(String k, CharSequence v) { map.put(k, v); }
    public void putInt(String k, int v) { map.put(k, v); }
    public void putLong(String k, long v) { map.put(k, v); }
    public void putFloat(String k, float v) { map.put(k, v); }
    public void putDouble(String k, double v) { map.put(k, v); }
    public void putBoolean(String k, boolean v) { map.put(k, v); }
    public void putBundle(String k, Bundle v) { map.put(k, v); }
    public void putParcelable(String k, Parcelable v) { map.put(k, v); }
    public void putIntArray(String k, int[] v) { map.put(k, v); }
    public void putStringArray(String k, String[] v) { map.put(k, v); }
    public void putSerializable(String k, java.io.Serializable v) { map.put(k, v); }

    public String getString(String k) { Object o = map.get(k); return o instanceof String ? (String) o : null; }
    public String getString(String k, String def) { String s = getString(k); return s != null ? s : def; }
    public CharSequence getCharSequence(String k) { Object o = map.get(k); return o instanceof CharSequence ? (CharSequence) o : null; }
    public int getInt(String k) { return getInt(k, 0); }
    public int getInt(String k, int def) { Object o = map.get(k); return o instanceof Integer ? (Integer) o : def; }
    public long getLong(String k) { return getLong(k, 0); }
    public long getLong(String k, long def) { Object o = map.get(k); return o instanceof Long ? (Long) o : def; }
    public float getFloat(String k) { return getFloat(k, 0); }
    public float getFloat(String k, float def) { Object o = map.get(k); return o instanceof Float ? (Float) o : def; }
    public double getDouble(String k) { return getDouble(k, 0); }
    public double getDouble(String k, double def) { Object o = map.get(k); return o instanceof Double ? (Double) o : def; }
    public boolean getBoolean(String k) { return getBoolean(k, false); }
    public boolean getBoolean(String k, boolean def) { Object o = map.get(k); return o instanceof Boolean ? (Boolean) o : def; }
    public Bundle getBundle(String k) { Object o = map.get(k); return o instanceof Bundle ? (Bundle) o : null; }
    @SuppressWarnings("unchecked")
    public <T extends Parcelable> T getParcelable(String k) { Object o = map.get(k); return o instanceof Parcelable ? (T) o : null; }
    public int[] getIntArray(String k) { Object o = map.get(k); return o instanceof int[] ? (int[]) o : null; }
    public String[] getStringArray(String k) { Object o = map.get(k); return o instanceof String[] ? (String[]) o : null; }
    public java.io.Serializable getSerializable(String k) { Object o = map.get(k); return o instanceof java.io.Serializable ? (java.io.Serializable) o : null; }

    @Override public String toString() { return "Bundle" + map; }
}
