package android.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.Rect;
import java.util.ArrayList;

/** One drawable per set of states (pressed, checked ...): the first that matches is shown. */
public class StateListDrawable extends Drawable {
    private final ArrayList<int[]> sets = new ArrayList<int[]>();
    private final ArrayList<Drawable> drawables = new ArrayList<Drawable>();
    private Drawable current;

    public void addState(int[] stateSet, Drawable d) {
        sets.add(stateSet);
        drawables.add(d);
        if (current == null) pick(getState());
    }

    @Override public boolean isStateful() { return true; }

    private static boolean has(int[] state, int id) {
        for (int s : state) if (s == id) return true;
        return false;
    }

    private boolean pick(int[] state) {
        Drawable chosen = null;
        for (int i = 0; i < sets.size() && chosen == null; i++) {
            boolean ok = true;
            for (int want : sets.get(i)) if (want > 0 ? !has(state, want) : has(state, -want)) { ok = false; break; }
            if (ok) chosen = drawables.get(i);
        }
        if (chosen == current) return false;
        current = chosen;
        if (current != null) current.setBounds(getBounds());
        return true;
    }

    @Override protected boolean onStateChange(int[] state) { return pick(state); }
    @Override protected void onBoundsChange(Rect bounds) { if (current != null) current.setBounds(bounds); }
    @Override public void draw(Canvas canvas) { if (current != null) current.draw(canvas); }
    public Drawable getCurrent() { return current; }
}
