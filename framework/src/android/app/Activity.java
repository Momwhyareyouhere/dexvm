package android.app;

import android.content.ComponentName;
import android.content.Intent;
import android.content.res.Resources;
import android.os.Bundle;
import android.os.Handler;
import android.view.ContextThemeWrapper;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

/**
 * One screen of an app. ActivityThread attaches it (resources, theme, a new
 * window) and runs its lifecycle: onCreate, onStart, onPostCreate, onResume,
 * onPostResume.
 */
public class Activity extends ContextThemeWrapper implements Window.Callback, android.view.ViewRoot.KeyTarget {
    private Resources resources;
    private Window window;
    private boolean finished, destroyed;
    private CharSequence title;
    private Intent intent = new Intent(Intent.ACTION_MAIN);
    private static Application application;

    /** Called before onCreate: the app's resources and theme, and a new window. */
    final void attach(Resources resources, int theme) {
        this.resources = resources;
        if (theme != 0) setTheme(theme);
        window = new Window(this);
        window.setCallback(this);
        if (application == null) {
            application = new Application();
            application.attach(this);
        }
    }

    @Override public Resources getResources() { return resources; }
    @Override public android.content.Context getApplicationContext() { return application != null ? application : this; }
    @Override public Object getSystemService(String name) {
        if (LAYOUT_INFLATER_SERVICE.equals(name)) return LayoutInflater.from(this);
        return null;
    }

    public final Application getApplication() { return application; }
    public Intent getIntent() { return intent; }
    public void setIntent(Intent i) { intent = i; }
    public ComponentName getComponentName() { return new ComponentName(getPackageName(), getClass().getName()); }
    public String getLocalClassName() { return getClass().getName(); }
    public Window getWindow() { return window; }

    // Window.Callback: the window tells its activity about these
    public boolean dispatchKeyEvent(KeyEvent event) { return false; }
    public boolean dispatchTouchEvent(MotionEvent event) { return false; }
    public View onCreatePanelView(int featureId) { return null; }
    public void onContentChanged() { }
    public void onWindowFocusChanged(boolean hasFocus) { }
    public void onAttachedToWindow() { }
    public void onDetachedFromWindow() { }

    // the lifecycle
    protected void onCreate(Bundle savedInstanceState) { }
    protected void onPostCreate(Bundle savedInstanceState) { }
    protected void onStart() { }
    protected void onRestart() { }
    protected void onResume() { }
    protected void onPostResume() { }
    protected void onPause() { }
    protected void onStop() { }
    protected void onDestroy() { destroyed = true; }
    protected void onSaveInstanceState(Bundle outState) { }
    protected void onRestoreInstanceState(Bundle savedInstanceState) { }
    protected void onTitleChanged(CharSequence title, int color) { }
    protected void onNewIntent(Intent intent) { }
    protected void onUserLeaveHint() { }
    public void onUserInteraction() { }
    public void onLowMemory() { }
    public void onTrimMemory(int level) { }
    public void onConfigurationChanged(android.content.res.Configuration c) { }
    public void onBackPressed() { finish(); }

    /** No configuration changes happen here, so nothing is kept across one. */
    public Object getLastNonConfigurationInstance() { return null; }
    public Object onRetainNonConfigurationInstance() { return null; }
    public boolean isChangingConfigurations() { return false; }

    // menus: there is no options menu or action bar of the platform's own
    public boolean onCreateOptionsMenu(Menu menu) { return true; }
    public boolean onPrepareOptionsMenu(Menu menu) { return true; }
    public boolean onOptionsItemSelected(MenuItem item) { return false; }
    public boolean onCreatePanelMenu(int featureId, Menu menu) { return featureId == Window.FEATURE_OPTIONS_PANEL && onCreateOptionsMenu(menu); }
    public boolean onPreparePanel(int featureId, View view, Menu menu) { return featureId == Window.FEATURE_OPTIONS_PANEL && onPrepareOptionsMenu(menu); }
    public boolean onMenuItemSelected(int featureId, MenuItem item) { return featureId == Window.FEATURE_OPTIONS_PANEL && onOptionsItemSelected(item); }
    public boolean onMenuOpened(int featureId, Menu menu) { return true; }
    public void onPanelClosed(int featureId, Menu menu) { }
    public void invalidateOptionsMenu() { }
    public ActionBar getActionBar() { return null; }

    public boolean onKeyDown(int keyCode, KeyEvent event) { return false; }
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) { onBackPressed(); return true; }
        return false;
    }
    public boolean onTouchEvent(MotionEvent event) { return false; }

    public void setContentView(int layoutResID) { window.setContentView(layoutResID); }
    public void setContentView(View view) { window.setContentView(view); }
    public void setContentView(View view, ViewGroup.LayoutParams params) { window.setContentView(view, params); }
    public void addContentView(View view, ViewGroup.LayoutParams params) { window.addContentView(view, params); }

    public <T extends View> T findViewById(int id) { return window.findViewById(id); }
    public View getCurrentFocus() { return window.getCurrentFocus(); }
    public LayoutInflater getLayoutInflater() { return LayoutInflater.from(this); }
    public android.view.MenuInflater getMenuInflater() { return new android.view.MenuInflater(this); }

    public void setTitle(CharSequence title) {
        this.title = title;
        onTitleChanged(title, 0);
    }
    public void setTitle(int titleId) { setTitle(getText(titleId)); }
    public final CharSequence getTitle() { return title; }
    public final int getTitleColor() { return 0; }

    public void finish() { finished = true; }
    public boolean isFinishing() { return finished; }
    public boolean isDestroyed() { return destroyed; }
    public boolean isTaskRoot() { return true; }
    public void setRequestedOrientation(int orientation) { }
    public int getRequestedOrientation() { return -1; }
    public final void runOnUiThread(Runnable action) { new Handler().post(action); }
    public void startActivity(Intent intent) { throw new UnsupportedOperationException("starting another activity is not supported yet: " + intent.getComponent()); }
    public void startActivityForResult(Intent intent, int requestCode) { startActivity(intent); }
    public final void setResult(int resultCode) { }
    public final void setResult(int resultCode, Intent data) { }
}
