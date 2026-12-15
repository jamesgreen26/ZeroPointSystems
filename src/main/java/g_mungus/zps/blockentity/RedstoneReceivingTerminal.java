package g_mungus.zps.blockentity;

public interface RedstoneReceivingTerminal {
    void receiveSignal(int strength, int channel);

    /**
     * Whether this terminal hears only the other senders on a channel, not what it supplies itself. One that turns a
     * signal on one channel into one on another needs this, or what it sent would come back and hold itself on.
     */
    default boolean ignoresOwnSignal() {
        return false;
    }
}
