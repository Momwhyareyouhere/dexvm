package android.view;

import android.content.Context;
import android.content.res.BinaryXml;
import android.util.AttributeSet;
import android.util.TypedValue;
import java.util.HashMap;
import org.xmlpull.v1.XmlPullParser;

/**
 * Builds views from a layout file: each element becomes a view, made with its
 * (Context, AttributeSet) constructor, unless a factory (AppCompat installs
 * one) makes it first. <include> and <merge> are supported.
 */
public class LayoutInflater {
    /** Makes a view for a tag, or returns null to leave it to the inflater. */
    public interface Factory {
        View onCreateView(String name, Context context, AttributeSet attrs);
    }

    /** A factory that is also told the parent view. */
    public interface Factory2 extends Factory {
        View onCreateView(View parent, String name, Context context, AttributeSet attrs);
    }

    private static final HashMap<Context, LayoutInflater> perContext = new HashMap<Context, LayoutInflater>();

    private final Context context;
    private Factory factory;
    private Factory2 factory2;

    protected LayoutInflater(Context context) { this.context = context; }

    protected LayoutInflater(LayoutInflater original, Context newContext) {
        this.context = newContext;
        factory = original.factory;
        factory2 = original.factory2;
    }

    /** The context's inflater: the same one every time, so a factory set on it stays. */
    public static LayoutInflater from(Context context) {
        LayoutInflater i = perContext.get(context);
        if (i == null) {
            i = new LayoutInflater(context);
            perContext.put(context, i);
        }
        return i;
    }

    public LayoutInflater cloneInContext(Context newContext) { return new LayoutInflater(this, newContext); }
    public Context getContext() { return context; }

    public final Factory getFactory() { return factory; }
    public final Factory2 getFactory2() { return factory2; }

    public void setFactory(Factory f) {
        if (factory != null) throw new IllegalStateException("A factory has already been set on this LayoutInflater");
        if (f == null) throw new NullPointerException("Given factory can not be null");
        factory = f;
    }

    public void setFactory2(Factory2 f) {
        if (factory != null) throw new IllegalStateException("A factory has already been set on this LayoutInflater");
        if (f == null) throw new NullPointerException("Given factory can not be null");
        factory = factory2 = f;
    }

    /** Made in C: the named class's (Context, AttributeSet) constructor; null if there is none. */
    private static native View createView(String className, Context context, AttributeSet attrs);

    public View inflate(int resource, ViewGroup root) { return inflate(resource, root, root != null); }

    public View inflate(int resource, ViewGroup root, boolean attachToRoot) {
        return inflate((XmlPullParser) context.getResources().getLayout(resource), root, attachToRoot);
    }

    public View inflate(XmlPullParser parser, ViewGroup root) { return inflate(parser, root, root != null); }

    public View inflate(XmlPullParser parser, ViewGroup root, boolean attachToRoot) {
        BinaryXml x = (BinaryXml) parser;
        int t;
        while ((t = x.next()) != BinaryXml.START_TAG && t != BinaryXml.END_DOCUMENT) { }
        if (t != BinaryXml.START_TAG) throw new InflateException("No start tag found in the layout");
        if (x.getName().equals("merge")) {
            if (root == null || !attachToRoot) throw new InflateException("<merge /> can be used only with a valid ViewGroup root and attachToRoot=true");
            inflateChildren(x, root);
            return root;
        }
        View view = createViewFromTag(root, x.getName(), x);
        ViewGroup.LayoutParams params = null;
        if (root != null) {
            params = root.generateLayoutParams(x);
            if (!attachToRoot) view.setLayoutParams(params);
        }
        inflateChildren(x, view);
        view.onFinishInflate();
        if (root != null && attachToRoot) {
            root.addView(view, params);
            return root;
        }
        return view;
    }

    private void inflateChildren(BinaryXml x, View parent) {
        int depth = x.getDepth();
        int t;
        while ((t = x.next()) != BinaryXml.END_DOCUMENT) {
            if (t == BinaryXml.END_TAG && x.getDepth() <= depth) return;
            if (t != BinaryXml.START_TAG) continue;
            String name = x.getName();
            if (name.equals("requestFocus")) {     // <requestFocus/>: the parent gets the keyboard
                parent.requestFocus();
                skipTag(x);
                continue;
            }
            if (!(parent instanceof ViewGroup)) throw new InflateException(parent.getClass().getName() + " cannot have children");
            ViewGroup group = (ViewGroup) parent;
            if (name.equals("include")) {
                include(x, group);
                skipTag(x);
                continue;
            }
            View child = createViewFromTag(group, name, x);
            ViewGroup.LayoutParams params = group.generateLayoutParams(x);
            inflateChildren(x, child);
            child.onFinishInflate();
            group.addView(child, params);
        }
    }

    /**
     * <include layout="@layout/x"/>: x's views go into parent. The include's
     * id, visibility and layout size (if it sets them) replace those of x's root.
     */
    private void include(BinaryXml inc, ViewGroup parent) {
        int a = inc.indexOf(null, "layout");
        if (a < 0 || inc.getAttributeType(a) != TypedValue.TYPE_REFERENCE)
            throw new InflateException("You must specify a valid layout reference in <include />");
        BinaryXml x = (BinaryXml) context.getResources().getLayout(inc.getAttributeData(a));
        int t;
        while ((t = x.next()) != BinaryXml.START_TAG && t != BinaryXml.END_DOCUMENT) { }
        if (t != BinaryXml.START_TAG) return;
        if (x.getName().equals("merge")) {
            inflateChildren(x, parent);
            return;
        }
        View view = createViewFromTag(parent, x.getName(), x);
        ViewGroup.LayoutParams params;
        if (inc.indexOf(BinaryXml.ANDROID, "layout_width") >= 0 && inc.indexOf(BinaryXml.ANDROID, "layout_height") >= 0)
            params = parent.generateLayoutParams(inc);
        else params = parent.generateLayoutParams(x);
        inflateChildren(x, view);
        view.onFinishInflate();
        int id = inc.getAttributeResourceValue(BinaryXml.ANDROID, "id", View.NO_ID);
        if (id != View.NO_ID) view.setId(id);
        int vis = inc.indexOf(BinaryXml.ANDROID, "visibility");
        if (vis >= 0) {
            int v = inc.getAttributeData(vis);
            view.setVisibility(v == 1 ? View.INVISIBLE : v == 2 ? View.GONE : View.VISIBLE);
        }
        parent.addView(view, params);
    }

    private static void skipTag(BinaryXml x) {
        int depth = x.getDepth();
        int t;
        while ((t = x.next()) != BinaryXml.END_DOCUMENT)
            if (t == BinaryXml.END_TAG && x.getDepth() <= depth) return;
    }

    /** Lets subclasses (and the C side) make a view for a tag with no package. */
    protected View onCreateView(String name, AttributeSet attrs) {
        String className = (name.equals("View") || name.equals("ViewGroup") || name.equals("ViewStub") || name.equals("SurfaceView")
                || name.equals("TextureView") ? "android.view." : name.equals("WebView") ? "android.webkit." : "android.widget.") + name;
        return createView(className, (String) null, attrs);
    }

    public final View createView(String className, String prefix, AttributeSet attrs) {
        View v = createView(prefix != null ? prefix + className : className, context, attrs);
        if (v == null) throw new InflateException("Binary XML: Error inflating class " + className);
        return v;
    }

    private View createViewFromTag(View parent, String name, AttributeSet attrs) {
        if (name.equals("view")) name = attrs.getAttributeValue(null, "class");
        View v = null;
        if (factory2 != null) v = factory2.onCreateView(parent, name, context, attrs);
        else if (factory != null) v = factory.onCreateView(name, context, attrs);
        if (v != null) return v;
        if (name.indexOf('.') < 0) return onCreateView(name, attrs);
        return createView(name, (String) null, attrs);
    }
}
