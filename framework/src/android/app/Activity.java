package android.app;

import android.content.Context;
import android.content.res.Resources;
import android.os.Bundle;
import android.os.Handler;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

public class Activity extends Context {
    private Resources resources;
    private ViewGroup content;           // where setContentView puts the layout
    private boolean finished;

    final void attach(Resources resources, ViewGroup content) {
        this.resources = resources;
        this.content = content;
    }

    @Override public Resources getResources() { return resources; }

    protected void onCreate(Bundle savedInstanceState) { }
    protected void onStart() { }
    protected void onResume() { }
    protected void onPause() { }
    protected void onStop() { }
    protected void onDestroy() { }

    public void setContentView(int layoutResID) {
        content.removeAllViews();
        getLayoutInflater().inflate(layoutResID, content);
    }

    public void setContentView(View view) {
        content.removeAllViews();
        content.addView(view);
    }

    public View findViewById(int id) { return content.findViewById(id); }
    public LayoutInflater getLayoutInflater() { return LayoutInflater.from(this); }
    public void setTitle(CharSequence title) { }
    public void finish() { finished = true; }
    public boolean isFinishing() { return finished; }
    public final void runOnUiThread(Runnable action) { new Handler().post(action); }
}
