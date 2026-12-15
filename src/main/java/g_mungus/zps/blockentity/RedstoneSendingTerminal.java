package g_mungus.zps.blockentity;

import g_mungus.zps.block.cableNetwork.core.NetworkNode;
import net.minecraft.world.level.Level;

import java.util.List;

public interface RedstoneSendingTerminal extends NetworkTerminal {
    int getCurrentSuppliedSignal(int channel);

    default void updateSignal(Level level, int channel) {
        updateAllSignals(level, getTerminals(channel));
    }

    default void updateAllSignals(Level level, List<NetworkNode> terminals) {
        if (level == null) {
            return;
        }
        int[] supplied = new int[terminals.size()];
        int maxSuppliedSignal = 0;
        for (int i = 0; i < terminals.size(); i++) {
            NetworkNode node = terminals.get(i);
            if (level.getBlockEntity(node.pos()) instanceof RedstoneSendingTerminal terminal) {
                supplied[i] = terminal.getCurrentSuppliedSignal(node.channel());
                maxSuppliedSignal = Math.max(maxSuppliedSignal, supplied[i]);
            }
        }

        for (NetworkNode node : terminals) {
            if (level.getBlockEntity(node.pos()) instanceof RedstoneReceivingTerminal receivingTerminal) {
                int signal = maxSuppliedSignal;
                if (receivingTerminal.ignoresOwnSignal()) {
                    // The strongest of the others: anything this block supplies, on any of its channels, left out.
                    signal = 0;
                    for (int i = 0; i < terminals.size(); i++) {
                        if (!terminals.get(i).pos().equals(node.pos())) {
                            signal = Math.max(signal, supplied[i]);
                        }
                    }
                }
                receivingTerminal.receiveSignal(signal, node.channel());
            }
        }
    }
}
