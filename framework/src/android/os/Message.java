package android.os;

/** A message for a Handler: a code (what), two ints and an object. */
public final class Message {
    public int what, arg1, arg2;
    public Object obj;
    public Messenger replyTo;
    Handler target;
    Runnable callback;
    long when;
    private Bundle data;

    public Message() { }

    public static Message obtain() { return new Message(); }
    public static Message obtain(Handler h) { Message m = new Message(); m.target = h; return m; }
    public static Message obtain(Handler h, int what) { Message m = obtain(h); m.what = what; return m; }
    public static Message obtain(Handler h, int what, Object obj) { Message m = obtain(h, what); m.obj = obj; return m; }
    public static Message obtain(Handler h, int what, int arg1, int arg2) { Message m = obtain(h, what); m.arg1 = arg1; m.arg2 = arg2; return m; }
    public static Message obtain(Handler h, int what, int arg1, int arg2, Object obj) { Message m = obtain(h, what, arg1, arg2); m.obj = obj; return m; }
    public static Message obtain(Handler h, Runnable callback) { Message m = obtain(h); m.callback = callback; return m; }
    public static Message obtain(Message o) {
        Message m = new Message();
        m.what = o.what; m.arg1 = o.arg1; m.arg2 = o.arg2; m.obj = o.obj; m.target = o.target; m.callback = o.callback;
        if (o.data != null) m.data = new Bundle(o.data);
        return m;
    }

    public Handler getTarget() { return target; }
    public void setTarget(Handler h) { target = h; }
    public Runnable getCallback() { return callback; }
    public long getWhen() { return when; }
    public Bundle getData() { if (data == null) data = new Bundle(); return data; }
    public Bundle peekData() { return data; }
    public void setData(Bundle b) { data = b; }
    public void sendToTarget() { target.sendMessage(this); }
    public void recycle() { }
    public void setAsynchronous(boolean async) { }
}
