package android.animation;

/** Animates a property of an object: ofFloat(view, "scaleX", 0, 1) calls view.setScaleX(...). */
public final class ObjectAnimator extends ValueAnimator {
    private Object target;
    private String setter;

    /** In C: target.setterName(value) */
    private static native void setProperty(Object target, String setterName, float value);

    public static ObjectAnimator ofFloat(Object target, String propertyName, float... values) {
        ObjectAnimator a = new ObjectAnimator();
        a.target = target;
        a.setPropertyName(propertyName);
        a.setFloatValues(values);
        return a;
    }

    public void setPropertyName(String name) {
        setter = "set" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
    public void setTarget(Object t) { target = t; }
    public Object getTarget() { return target; }

    @Override public ObjectAnimator setDuration(long d) { super.setDuration(d); return this; }

    @Override void applyValue(float value) { if (target != null) setProperty(target, setter, value); }
}
