package android.os;

/** The main looper's queue; only idle handlers are offered (each runs once, soon). */
public final class MessageQueue {
    static final MessageQueue MAIN = new MessageQueue();
    public interface IdleHandler { boolean queueIdle(); }

    private MessageQueue() { }

    public void addIdleHandler(final IdleHandler h) {
        new Handler().post(new Runnable() {
            public void run() { h.queueIdle(); }
        });
    }
    public void removeIdleHandler(IdleHandler h) { }
    public boolean isIdle() { return true; }
}
