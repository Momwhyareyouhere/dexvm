package android.os;

/**
 * Runs code later, on the main thread (see Looper): posted Runnables, and
 * Messages delivered to handleMessage.
 */
public class Handler {
    public interface Callback { boolean handleMessage(Message msg); }

    private final Callback callback;

    public Handler() { this((Callback) null); }
    public Handler(Callback callback) { this.callback = callback; }
    public Handler(Looper looper) { this((Callback) null); }
    public Handler(Looper looper, Callback callback) { this(callback); }

    public final Looper getLooper() { return Looper.getMainLooper(); }

    /** Override this to receive messages. */
    public void handleMessage(Message msg) { }

    public void dispatchMessage(Message msg) {
        if (msg.callback != null) msg.callback.run();
        else if (callback == null || !callback.handleMessage(msg)) handleMessage(msg);
    }

    // ---- Runnables
    public final boolean post(Runnable r) { return postDelayed(r, 0); }
    public final boolean postDelayed(Runnable r, long delayMillis) { return postAtTime(r, SystemClock.uptimeMillis() + Math.max(0, delayMillis)); }
    public final boolean postAtTime(Runnable r, long uptimeMillis) { return sendMessageAtTime(Message.obtain(this, r), uptimeMillis); }
    public final boolean postAtTime(Runnable r, Object token, long uptimeMillis) {
        Message m = Message.obtain(this, r);
        m.obj = token;
        return sendMessageAtTime(m, uptimeMillis);
    }
    public final boolean postAtFrontOfQueue(Runnable r) { return sendMessageAtTime(Message.obtain(this, r), 0); }
    public final void removeCallbacks(Runnable r) { Looper.remove(this, -1, r, null, false); }
    public final void removeCallbacks(Runnable r, Object token) { Looper.remove(this, -1, r, token, true); }

    // ---- Messages
    public final Message obtainMessage() { return Message.obtain(this); }
    public final Message obtainMessage(int what) { return Message.obtain(this, what); }
    public final Message obtainMessage(int what, Object obj) { return Message.obtain(this, what, obj); }
    public final Message obtainMessage(int what, int arg1, int arg2) { return Message.obtain(this, what, arg1, arg2); }
    public final Message obtainMessage(int what, int arg1, int arg2, Object obj) { return Message.obtain(this, what, arg1, arg2, obj); }

    public final boolean sendMessage(Message m) { return sendMessageDelayed(m, 0); }
    public final boolean sendEmptyMessage(int what) { return sendMessage(obtainMessage(what)); }
    public final boolean sendEmptyMessageDelayed(int what, long delay) { return sendMessageDelayed(obtainMessage(what), delay); }
    public final boolean sendEmptyMessageAtTime(int what, long when) { return sendMessageAtTime(obtainMessage(what), when); }
    public final boolean sendMessageDelayed(Message m, long delayMillis) { return sendMessageAtTime(m, SystemClock.uptimeMillis() + Math.max(0, delayMillis)); }
    public final boolean sendMessageAtFrontOfQueue(Message m) { return sendMessageAtTime(m, 0); }

    public boolean sendMessageAtTime(Message m, long uptimeMillis) {
        m.target = this;
        m.when = uptimeMillis;
        Looper.enqueue(m);
        return true;
    }

    public final void removeMessages(int what) { Looper.remove(this, what, null, null, false); }
    public final void removeMessages(int what, Object obj) { Looper.remove(this, what, null, obj, true); }
    public final void removeCallbacksAndMessages(Object token) { Looper.remove(this, -1, null, token, token != null); }
    public final boolean hasMessages(int what) { return Looper.has(this, what, null, false); }
    public final boolean hasMessages(int what, Object obj) { return Looper.has(this, what, obj, true); }
    public final boolean hasCallbacks(Runnable r) { return Looper.hasCallback(this, r); }
}
