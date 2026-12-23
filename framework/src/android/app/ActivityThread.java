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
    // The pretend device: a 480x800 phone at 240 dpi (Android's "hdpi", 1.5 pixels
    // per dp), turned sideways for a landscape activity. A TV app (one the TV
    // launcher lists, LEANBACK_LAUNCHER) gets a 1080p TV at 320 dpi, as Android TV.
    static int WIDTH = 480, HEIGHT = 800;
    static float DENSITY = 1.5f;

    /** In C: an object of the named class, made with its constructor without arguments. */
    private static native Object newInstance(String className);

    public static void main(String[] args) throws InterruptedException {
        byte[] manifest = AssetManager.readFile("AndroidManifest.xml");
        if (manifest == null) throw new IllegalStateException("The APK has no AndroidManifest.xml");
        String launcher = findLauncher(new BinaryXml(manifest));
        if (launcher == null) throw new IllegalStateException("The manifest names no launcher activity");
        System.out.println("starting " + launcher);
        pickScreen(new BinaryXml(manifest), launcher);
        android.content.Context.setPackage(packageOf(new BinaryXml(manifest)));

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
        activity.attach(resources, findTheme(launcher));
        activity.setTitle(activityLabel(resources, launcher));
        android.view.View decor = activity.getWindow().getDecorView();
        decor.setBackground(windowBackground(activity));
        ViewRoot root = new ViewRoot(decor, WIDTH, HEIGHT);
        root.setKeyTarget(activity);

        activity.onCreate(null);
        activity.onStart();
        activity.onPostCreate(null);
        activity.onResume();
        activity.onPostResume();

        Canvas canvas = new Canvas(WIDTH, HEIGHT);
        root.doFrame(canvas);

        if (args.length == 0) {          // no test steps: show the app in a window
            if (!WindowSurface.open(WIDTH, HEIGHT, appLabel(resources))) throw new IllegalStateException("Cannot open a window");
            WindowSurface.present(canvas);
            runWindow(root, canvas, activity);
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
            } else if (step.startsWith("key:")) {         // key:enter, del, left, right, up, down, back, or a key code
                root.dispatchKey(keyCode(step.substring(4)));
                System.out.println(step + (activity.isFinishing() ? " (the activity finished)" : ""));
            } else if (step.equals("tree")) {
                System.out.print(ViewRoot.describe(root.getView()));
            } else throw new IllegalArgumentException("unknown step " + step);
        }
    }

    private static int keyCode(String name) {
        switch (name) {
            case "del": return android.view.KeyEvent.KEYCODE_DEL;
            case "enter": return android.view.KeyEvent.KEYCODE_ENTER;
            case "left": return android.view.KeyEvent.KEYCODE_DPAD_LEFT;
            case "right": return android.view.KeyEvent.KEYCODE_DPAD_RIGHT;
            case "up": return android.view.KeyEvent.KEYCODE_DPAD_UP;
            case "down": return android.view.KeyEvent.KEYCODE_DPAD_DOWN;
            case "back": return android.view.KeyEvent.KEYCODE_BACK;
            default: return Integer.parseInt(name);
        }
    }

    /** Frames until the window is closed: about 60 a second, each drawn only if something changed. */
    private static void runWindow(ViewRoot root, Canvas canvas, Activity activity) throws InterruptedException {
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
            if (activity.isFinishing()) return;                  // finish(): the app is done
            if (root.doFrame(canvas)) WindowSurface.present(canvas);
            next += 16;
            long wait = next - SystemClock.uptimeMillis();
            if (wait > 0) Thread.sleep(wait);
            else next = SystemClock.uptimeMillis();       // too slow: do not try to catch up
        }
    }

    /** The app's name from the manifest (application android:label). */
    /** The launcher activity's android:label, else the application's (Android's title rule). */
    private static String activityLabel(Resources res, String launcher) {
        BinaryXml x = new BinaryXml(AssetManager.readFile("AndroidManifest.xml"));
        String pkg = "";
        int t;
        while ((t = x.next()) != BinaryXml.END_DOCUMENT) {
            if (t != BinaryXml.START_TAG) continue;
            if (x.getName().equals("manifest")) pkg = x.getAttributeValue(null, "package");
            if (!x.getName().equals("activity")) continue;
            String name = x.getAttributeValue(BinaryXml.ANDROID, "name");
            if (name.startsWith(".")) name = pkg + name;
            else if (name.indexOf('.') < 0) name = pkg + "." + name;
            if (!name.equals(launcher)) continue;
            int a = x.indexOf(BinaryXml.ANDROID, "label");
            if (a < 0) break;
            if (x.getAttributeType(a) == android.util.TypedValue.TYPE_REFERENCE) return res.getString(x.getAttributeData(a));
            return x.getAttributeValue(a);
        }
        return appLabel(res);
    }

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

    /** The theme's android:windowBackground, else Holo Light's light gray. */
    private static android.graphics.drawable.Drawable windowBackground(Activity a) {
        android.content.res.TypedArray t = a.obtainStyledAttributes(new int[] {0x01010054});   // android:windowBackground
        android.graphics.drawable.Drawable d = null;
        try { d = t.getDrawable(0); } catch (RuntimeException e) { }
        t.recycle();
        return d != null ? d : new android.graphics.drawable.ColorDrawable(0xfff3f3f3);
    }

    /** The launcher activity's android:theme, else the application's (0: none). */
    private static int findTheme(String launcher) {
        BinaryXml x = new BinaryXml(AssetManager.readFile("AndroidManifest.xml"));
        String pkg = "";
        int appTheme = 0, t;
        while ((t = x.next()) != BinaryXml.END_DOCUMENT) {
            if (t != BinaryXml.START_TAG) continue;
            String tag = x.getName();
            int a = x.indexOf(BinaryXml.ANDROID, "theme");
            int theme = a >= 0 && x.getAttributeType(a) == android.util.TypedValue.TYPE_REFERENCE ? x.getAttributeData(a) : 0;
            if (tag.equals("manifest")) pkg = x.getAttributeValue(null, "package");
            else if (tag.equals("application")) appTheme = theme;
            else if (tag.equals("activity") && theme != 0) {
                String name = x.getAttributeValue(BinaryXml.ANDROID, "name");
                if (name.startsWith(".")) name = pkg + name;
                else if (name.indexOf('.') < 0) name = pkg + "." + name;
                if (name.equals(launcher)) return theme;
            }
        }
        return appTheme;
    }

    private static String packageOf(BinaryXml x) {
        int t;
        while ((t = x.next()) != BinaryXml.END_DOCUMENT)
            if (t == BinaryXml.START_TAG && x.getName().equals("manifest")) return x.getAttributeValue(null, "package");
        return "";
    }

    /** The activity whose intent filter has the MAIN action. */
    /** The screen for the launcher activity: a TV, a phone on its side (screenOrientation landscape), or upright. */
    private static void pickScreen(BinaryXml x, String launcher) {
        String pkg = "";
        boolean inLauncher = false, tv = false, landscape = false;
        int t;
        while ((t = x.next()) != BinaryXml.END_DOCUMENT) {
            if (t == BinaryXml.END_TAG && x.getName().equals("activity")) inLauncher = false;
            if (t != BinaryXml.START_TAG) continue;
            String tag = x.getName();
            if (tag.equals("manifest")) pkg = x.getAttributeValue(null, "package");
            else if (tag.equals("activity")) {
                String name = x.getAttributeValue(BinaryXml.ANDROID, "name");
                if (name.startsWith(".")) name = pkg + name;
                else if (name.indexOf('.') < 0) name = pkg + "." + name;
                inLauncher = name.equals(launcher);
                if (inLauncher) {
                    // landscape 0, sensorLandscape 6, reverseLandscape 8, userLandscape 11
                    int o = x.getAttributeIntValue(BinaryXml.ANDROID, "screenOrientation", -1);
                    landscape = o == 0 || o == 6 || o == 8 || o == 11;
                }
            } else if (inLauncher && tag.equals("category")
                    && "android.intent.category.LEANBACK_LAUNCHER".equals(x.getAttributeValue(BinaryXml.ANDROID, "name"))) {
                tv = true;
            }
        }
        if (tv) { WIDTH = 1920; HEIGHT = 1080; DENSITY = 2f; }
        else if (landscape) { WIDTH = 800; HEIGHT = 480; }
    }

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
