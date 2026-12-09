package android.app;

import android.content.res.AssetManager;
import android.content.res.BinaryXml;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.util.DisplayMetrics;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.ViewRoot;
import android.view.WindowSurface;
import android.widget.FrameLayout;

/** Starts the app: reads its manifest, creates its launcher activity, and runs frames. */
public final class ActivityThread {
    // The pretend device: a 480x800 phone at 240 dpi (Android's "hdpi", 1.5 pixels per dp)
    static final int WIDTH = 480, HEIGHT = 800;
    static final float DENSITY = 1.5f;

    /** In C: an object of the named class, made with its constructor without arguments. */
    private static native Object newInstance(String className);

    public static void main(String[] args) throws InterruptedException {
        byte[] manifest = AssetManager.readFile("AndroidManifest.xml");
        if (manifest == null) throw new IllegalStateException("The APK has no AndroidManifest.xml");
        String launcher = findLauncher(new BinaryXml(manifest));
        if (launcher == null) throw new IllegalStateException("The manifest names no launcher activity");
        System.out.println("starting " + launcher);

        DisplayMetrics metrics = new DisplayMetrics();
        metrics.widthPixels = WIDTH;
        metrics.heightPixels = HEIGHT;
        metrics.density = metrics.scaledDensity = DENSITY;
        metrics.densityDpi = (int) (DENSITY * DisplayMetrics.DENSITY_DEFAULT);
        metrics.xdpi = metrics.ydpi = metrics.densityDpi;
        Resources resources = new Resources(AssetManager.readFile("resources.arsc"), metrics);

        Object o = newInstance(launcher);
        if (!(o instanceof Activity)) throw new IllegalStateException(launcher + " is not an Activity this framework can start");
        Activity activity = (Activity) o;
        FrameLayout content = new FrameLayout(activity);
        content.setId(0x01020002);                 // android.R.id.content
        content.setBackgroundColor(0xfff3f3f3);    // Holo Light's window background
        activity.attach(resources, content);
        ViewRoot root = new ViewRoot(content, WIDTH, HEIGHT);

        activity.onCreate(null);
        activity.onStart();
        activity.onResume();

        Canvas canvas = new Canvas(WIDTH, HEIGHT);
        root.doFrame(canvas);

        if (args.length == 0) {          // no test steps: show the app in a window
            if (!WindowSurface.open(WIDTH, HEIGHT, appLabel(resources))) throw new IllegalStateException("Cannot open a window");
            WindowSurface.present(canvas);
            runWindow(root, canvas);
            return;
        }
        System.out.print(ViewRoot.describe(root.getView()));
        runFrames(root, canvas, 1000);

        // test steps given on the command line: "click:btn_1" clicks the view with that id,
        // "wait:300" runs 300 ms of frames, "tree" prints the view tree, "type:hello" types
        // into the focused view, "key:del" and "key:enter" press those keys
        for (int i = 0; i < args.length; i++) {
            String step = args[i];
            if (step.startsWith("click:")) {
                android.view.View v = findByIdName(root.getView(), step.substring(6));
                if (v == null) throw new IllegalArgumentException("no view with id " + step.substring(6));
                System.out.println("click " + step.substring(6) + ": " + v.performClick());
            } else if (step.startsWith("wait:")) {
                runFrames(root, canvas, Integer.parseInt(step.substring(5)));
            } else if (step.startsWith("tap:")) {          // tap:x,y in window pixels
                int comma = step.indexOf(',');
                float x = Integer.parseInt(step.substring(4, comma)), y = Integer.parseInt(step.substring(comma + 1));
                root.dispatchTouch(MotionEvent.ACTION_DOWN, x, y);
                root.dispatchTouch(MotionEvent.ACTION_UP, x, y);
                System.out.println("tap " + step.substring(4));
            } else if (step.startsWith("press:")) {        // press:x,y: down only (shows the pressed look)
                int comma = step.indexOf(',');
                root.dispatchTouch(MotionEvent.ACTION_DOWN, Integer.parseInt(step.substring(6, comma)), Integer.parseInt(step.substring(comma + 1)));
            } else if (step.startsWith("png:")) {         // draws what changed since the last frame first
                root.doFrame(canvas);
                System.out.println("png " + step.substring(4) + ": " + canvas.writePng(step.substring(4)));
            } else if (step.startsWith("type:")) {        // type:text goes to the focused view
                root.dispatchText(step.substring(5));
                System.out.println("type " + step.substring(5));
            } else if (step.equals("key:del") || step.equals("key:enter")) {
                root.dispatchKey(step.equals("key:del") ? android.view.KeyEvent.KEYCODE_DEL : android.view.KeyEvent.KEYCODE_ENTER);
                System.out.println(step);
            } else if (step.equals("tree")) {
                System.out.print(ViewRoot.describe(root.getView()));
            } else throw new IllegalArgumentException("unknown step " + step);
        }
    }

    /** Frames until the window is closed: about 60 a second, each drawn only if something changed. */
    private static void runWindow(ViewRoot root, Canvas canvas) throws InterruptedException {
        long next = SystemClock.uptimeMillis();
        while (true) {
            for (long e = WindowSurface.poll(); e >= 0; e = WindowSurface.poll()) {
                int type = (int) (e >> 40);
                float x = (int) ((e >> 20) & 0xfffff), y = (int) (e & 0xfffff);
                if (type == WindowSurface.QUIT) return;
                if (type == WindowSurface.TEXT) {
                    char unit = (char) (e & 0xffff);
                    if (Character.isHighSurrogate(unit)) {      // the second half follows at once
                        long e2 = WindowSurface.poll();
                        root.dispatchText(String.valueOf(unit) + String.valueOf((char) (e2 & 0xffff)));
                    } else root.dispatchText(String.valueOf(unit));
                    continue;
                }
                if (type == WindowSurface.KEY) { root.dispatchKey((int) (e & 0xffff)); continue; }
                if (type == WindowSurface.PRESS) root.dispatchTouch(MotionEvent.ACTION_DOWN, x, y);
                else if (type == WindowSurface.MOVE) root.dispatchTouch(MotionEvent.ACTION_MOVE, x, y);
                else if (type == WindowSurface.RELEASE) root.dispatchTouch(MotionEvent.ACTION_UP, x, y);
            }
            if (root.doFrame(canvas)) WindowSurface.present(canvas);
            next += 16;
            long wait = next - SystemClock.uptimeMillis();
            if (wait > 0) Thread.sleep(wait);
            else next = SystemClock.uptimeMillis();       // too slow: do not try to catch up
        }
    }

    /** The app's name from the manifest (application android:label). */
    private static String appLabel(Resources res) {
        BinaryXml x = new BinaryXml(AssetManager.readFile("AndroidManifest.xml"));
        int t;
        while ((t = x.next()) != BinaryXml.END_DOCUMENT) {
            if (t != BinaryXml.START_TAG || !x.getName().equals("application")) continue;
            int a = x.indexOf(BinaryXml.ANDROID, "label");
            if (a < 0) break;
            if (x.getAttributeType(a) == android.util.TypedValue.TYPE_REFERENCE) return res.getString(x.getAttributeData(a));
            return x.getAttributeValue(a);
        }
        return "dexvm";
    }

    private static void runFrames(ViewRoot root, Canvas canvas, int millis) throws InterruptedException {
        int frames = 0, calls = canvas.drawCalls;
        for (int t = 0; t < millis; t += 16) {
            Thread.sleep(16);
            if (root.doFrame(canvas)) frames++;
        }
        System.out.println(frames + " frames drawn in " + millis + " ms, " + (canvas.drawCalls - calls) + " draw calls");
    }

    private static android.view.View findByIdName(android.view.View v, String name) {
        if (v.getId() != android.view.View.NO_ID && v.getResources().getResourceName(v.getId()).equals("id/" + name)) return v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                android.view.View found = findByIdName(g.getChildAt(i), name);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** The activity whose intent filter has the MAIN action. */
    private static String findLauncher(BinaryXml x) {
        String pkg = "", activity = null;
        int t;
        while ((t = x.next()) != BinaryXml.END_DOCUMENT) {
            if (t != BinaryXml.START_TAG) continue;
            String tag = x.getName();
            if (tag.equals("manifest")) pkg = x.getAttributeValue(null, "package");
            else if (tag.equals("activity")) {
                activity = x.getAttributeValue(BinaryXml.ANDROID, "name");
                if (activity.startsWith(".")) activity = pkg + activity;
                else if (activity.indexOf('.') < 0) activity = pkg + "." + activity;
            } else if (tag.equals("action") && activity != null
                    && "android.intent.action.MAIN".equals(x.getAttributeValue(BinaryXml.ANDROID, "name"))) {
                return activity;
            }
        }
        return null;
    }
}
