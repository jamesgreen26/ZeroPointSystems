package g_mungus.zps.blockentity;

import g_mungus.zps.block.cableNetwork.core.Channels;
import g_mungus.zps.block.cableNetwork.core.NetworkNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The converting half of {@link g_mungus.zps.block.cableNetwork.DenseCableCompressorBlock}: hears each of its five
 * channels, leaving out its own supply ({@link #ignoresOwnSignal}), and supplies the plain channel with the dense
 * channels packed into bits and each dense channel with its bit of the plain one.
 */
public class DenseCableCompressorBlockEntity extends NetworkTerminalImpl
        implements RedstoneSendingTerminal, RedstoneReceivingTerminal {

    /** Signal on a dense channel whose bit is on. */
    public static final int BIT_ON = 15;
    private static final String HEARD_KEY = "Heard";

    /** What the other senders give each channel, by channel: MAIN and QUAD_1 to QUAD_4. */
    private final int[] heard = new int[Channels.QUAD_4 + 1];

    public DenseCableCompressorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DENSE_CABLE_COMPRESSOR.get(), pos, state);
    }

    /** The dense channels packed into bits, channel 1 the lowest; a channel above 0 is on. */
    public int packed() {
        int value = 0;
        for (int channel = Channels.QUAD_1; channel <= Channels.QUAD_4; channel++) {
            if (heard[channel] > 0) {
                value |= 1 << (channel - Channels.QUAD_1);
            }
        }
        return value;
    }

    @Override
    public int getCurrentSuppliedSignal(int channel) {
        if (channel == Channels.MAIN) {
            return packed();
        }
        if (channel >= Channels.QUAD_1 && channel <= Channels.QUAD_4) {
            return (heard[Channels.MAIN] >> (channel - Channels.QUAD_1) & 1) != 0 ? BIT_ON : 0;
        }
        return 0;
    }

    @Override
    public boolean ignoresOwnSignal() {
        return true;
    }

    @Override
    public void receiveSignal(int strength, int channel) {
        if (channel < 0 || channel >= heard.length || heard[channel] == strength) {
            return;
        }
        heard[channel] = strength;
        setChanged();
        if (channel == Channels.MAIN) {
            for (int quad = Channels.QUAD_1; quad <= Channels.QUAD_4; quad++) {
                updateSignal(level, quad);
            }
        } else {
            updateSignal(level, Channels.MAIN);
        }
    }

    /** A channel's network was traced again: tell it what this block supplies. */
    @Override
    public void defineTerminals(List<NetworkNode> terminals, int channel) {
        super.defineTerminals(terminals, channel);
        updateSignal(level, channel);
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putIntArray(HEARD_KEY, heard);
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        int[] saved = tag.getIntArray(HEARD_KEY);
        System.arraycopy(saved, 0, heard, 0, Math.min(saved.length, heard.length));
    }
}
