package android.os;

import java.util.ArrayList;

/**
 * The main thread's queue of work to run later: posted Runnables, in order of
 * their time. The framework runs it with runDue().
 */
public final class Looper {
    private static final ArrayList<Runnable> tasks = new ArrayList<Runnable>();
    private static final ArrayList<Long> times = new ArrayList<Long>();

    static void post(Runnable r, long when) {
        int i = 0;
        while (i < times.size() && times.get(i).longValue() <= when) i++;
        tasks.add(i, r);
        times.add(i, Long.valueOf(when));
    }

    static void remove(Runnable r) {
        for (int i = tasks.size() - 1; i >= 0; i--)
            if (tasks.get(i) == r) { tasks.remove(i); times.remove(i); }
    }

    /** Runs every task whose time has come (also ones they post for now). */
    public static int runDue() {
        int ran = 0;
        while (!tasks.isEmpty() && times.get(0).longValue() <= SystemClock.uptimeMillis()) {
            Runnable r = tasks.remove(0);
            times.remove(0);
            r.run();
            ran++;
        }
        return ran;
    }

    /** When the next task is due, or -1 if there is none. */
    public static long nextTime() { return tasks.isEmpty() ? -1 : times.get(0).longValue(); }
}
