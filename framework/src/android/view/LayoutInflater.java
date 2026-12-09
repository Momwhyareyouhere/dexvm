package android.view;

import android.content.Context;
import android.content.res.BinaryXml;
import android.util.AttributeSet;

/** Builds views from a layout file: each element becomes a view, made with its (Context, AttributeSet) constructor. */
public class LayoutInflater {
    private final Context context;

    private LayoutInflater(Context context) { this.context = context; }
    public static LayoutInflater from(Context context) { return new LayoutInflater(context); }

    /** Made in C: the named class's (Context, AttributeSet) constructor; null if there is none. */
    private static native View createView(String className, Context context, AttributeSet attrs);

    public View inflate(int resource, ViewGroup root) { return inflate(resource, root, root != null); }

    public View inflate(int resource, ViewGroup root, boolean attachToRoot) {
        BinaryXml x = context.getResources().getLayout(resource);
        int t;
        while ((t = x.next()) != BinaryXml.START_TAG && t != BinaryXml.END_DOCUMENT) { }
        if (t != BinaryXml.START_TAG) throw new InflateException("No start tag found in the layout");
        View view = createViewFromTag(x.getName(), x);
        ViewGroup.LayoutParams params = null;
        if (root != null) {
            params = root.generateLayoutParams(x);
            if (!attachToRoot) view.setLayoutParams(params);
        }
        inflateChildren(x, view);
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
            if (t == BinaryXml.END_TAG && x.getDepth() < depth) return;
            if (t != BinaryXml.START_TAG) continue;
            if (x.getName().equals("requestFocus")) {     // <requestFocus/>: the parent gets the keyboard
                parent.requestFocus();
                skipTag(x);
                continue;
            }
            if (!(parent instanceof ViewGroup)) throw new InflateException(parent.getClass().getName() + " cannot have children");
            ViewGroup group = (ViewGroup) parent;
            View child = createViewFromTag(x.getName(), x);
            ViewGroup.LayoutParams params = group.generateLayoutParams(x);
            inflateChildren(x, child);
            group.addView(child, params);
        }
    }

    private static void skipTag(BinaryXml x) {
        int depth = x.getDepth();
        int t;
        while ((t = x.next()) != BinaryXml.END_DOCUMENT)
            if (t == BinaryXml.END_TAG && x.getDepth() < depth) return;
    }

    private View createViewFromTag(String name, AttributeSet attrs) {
        String className = name;
        if (name.indexOf('.') < 0)
            className = (name.equals("View") || name.equals("ViewGroup") ? "android.view." : "android.widget.") + name;
        View v = createView(className, context, attrs);
        if (v == null) throw new InflateException("Binary XML: Error inflating class " + name);
        return v;
    }
}
