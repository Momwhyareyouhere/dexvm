package android.os;

import java.util.ArrayList;

/**
 * The main thread's queue of messages to deliver later, in order of their
 * time. There is one looper; the framework runs it with runDue().
 */
public final class Looper {
    private static final Looper MAIN = new Looper();
    private static final ArrayList<Message> queue = new ArrayList<Message>();

    private Looper() { }

    public static Looper getMainLooper() { return MAIN; }
    public static Looper myLooper() { return MAIN; }
    public static void prepare() { }
    public static void prepareMainLooper() { }
    public static void loop() { throw new UnsupportedOperationException("the framework runs the main looper itself"); }
    public static MessageQueue myQueue() { return MessageQueue.MAIN; }
    public MessageQueue getQueue() { return MessageQueue.MAIN; }
    public Thread getThread() { return Thread.currentThread(); }
    public boolean isCurrentThread() { return true; }
    public void quit() { }
    public void quitSafely() { }

    static void enqueue(Message m) {
        int i = 0;
        while (i < queue.size() && queue.get(i).when <= m.when) i++;
        queue.add(i, m);
    }

    /** Removes h's messages: a Runnable (r), or a code (what >= 0), or all (both unset); token must match if checkToken. */
    static void remove(Handler h, int what, Runnable r, Object token, boolean checkToken) {
        for (int i = queue.size() - 1; i >= 0; i--)
            if (matches(queue.get(i), h, what, r, token, checkToken)) queue.remove(i);
    }

    static boolean has(Handler h, int what, Object token, boolean checkToken) {
        for (Message m : queue) if (matches(m, h, what, null, token, checkToken)) return true;
        return false;
    }

    static boolean hasCallback(Handler h, Runnable r) {
        for (Message m : queue) if (m.target == h && m.callback == r) return true;
        return false;
    }

    private static boolean matches(Message m, Handler h, int what, Runnable r, Object token, boolean checkToken) {
        if (m.target != h) return false;
        if (checkToken && m.obj != token) return false;
        if (r != null) return m.callback == r;
        if (what >= 0) return m.callback == null && m.what == what;
        return true;
    }

    /** Delivers every message whose time has come (also ones they send for now). */
    public static int runDue() {
        int ran = 0;
        while (!queue.isEmpty() && queue.get(0).when <= SystemClock.uptimeMillis()) {
            Message m = queue.remove(0);
            m.target.dispatchMessage(m);
            ran++;
        }
        return ran;
    }

    /** When the next message is due, or -1 if there is none. */
    public static long nextTime() { return queue.isEmpty() ? -1 : queue.get(0).when; }
}
