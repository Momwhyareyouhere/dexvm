package android.app;

import android.content.ContextWrapper;

/** The app as a whole: one per process. */
public class Application extends ContextWrapper {
    public Application() { super(null); }
    public void onCreate() { }
    public void onTerminate() { }
    public void onLowMemory() { }

    void attach(android.content.Context base) { attachBaseContext(base); }
}
