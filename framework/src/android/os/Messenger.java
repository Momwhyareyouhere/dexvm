package android.os;

/** Sends messages to a Handler. */
public final class Messenger {
    private final Handler target;
    public Messenger(Handler target) { this.target = target; }
    public void send(Message m) { target.sendMessage(m); }
}
