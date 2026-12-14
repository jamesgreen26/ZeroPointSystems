package g_mungus.zps.blockentity;

import g_mungus.zps.block.cableNetwork.ControllerInteraction;
import g_mungus.zps.entity.ControllerSeatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * What the Octo- and Dodeca-Controller share: a run of redstone channels driven by whoever is riding
 * the seat in front, and the keys that drive them.
 *
 * <p>The keys belong to the block, not to the player's controls: each controller is bound on its own,
 * from its own screen, and goes to clients with the block so the rider's client knows what to read.
 * Each is a keyboard key, a gamepad button or a gamepad axis direction, as {@link ControllerBindings}
 * numbers them. A key or button drives its channel full on or off; an axis drives it as far as it is
 * pushed.
 */
public abstract class ControllerBlockEntity<T extends ControllerSeatEntity> extends RideableNetworkTerminal<T>
        implements RedstoneSendingTerminal {

    /** A channel that is not bound. */
    public static final int UNBOUND = ControllerBindings.UNBOUND;

    /** W A S D; then the arrow keys up, left, down, right; then Z X C V — the keybinds of 2.6. */
    private static final int[] DEFAULT_KEYS = {87, 65, 83, 68, 265, 263, 264, 262, 90, 88, 67, 86};

    private static final String KEYS_TAG = "Keys";
    /**
     * The outputs as last sent. The receivers on the network keep what they were sent, so a
     * controller loaded or copied with a key held (as Genesis copies a ship into another dimension)
     * must know it, or letting go would match its fresh zeros and never reach them.
     */
    private static final String OUTPUTS_TAG = "Outputs";

    private final ConcurrentMap<Integer, Integer> outputSignals = new ConcurrentHashMap<>();
    private final int[] keys;

    protected ControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        for (int i = 0; i < channelCount(); i++) {
            outputSignals.put(firstChannel() + i, 0);
        }
        keys = defaultKeys(channelCount());
    }

    /** The network channel of the first output; the rest follow it in order. */
    protected abstract int firstChannel();

    public abstract int channelCount();

    public static int[] defaultKeys(int count) {
        return Arrays.copyOf(DEFAULT_KEYS, count);
    }

    @Override
    void registerSeatEntity(T seat) {
        seat.blockEntity = this;
    }

    @Override
    public int getCurrentSuppliedSignal(int channel) {
        return outputSignals.getOrDefault(channel, 0);
    }

    /** Sets every output to the rider's input, one strength per channel; channels past the end are turned off. */
    public void setSignals(int[] strengths) {
        for (int i = 0; i < channelCount(); i++) {
            int strength = i < strengths.length ? strengths[i] : 0;
            supplySignal(firstChannel() + i, Math.clamp(strength, 0, 15));
        }
    }

    /** Turns every output off, as when the rider leaves. */
    public void clearSignals() {
        setSignals(new int[0]);
    }

    /** Lights the screen while someone is riding; the seat keeps this in step with its rider. */
    public void setActive(boolean active) {
        if (level == null || level.isClientSide) return;
        BlockState state = getBlockState();
        if (state.hasProperty(ControllerInteraction.ACTIVE) && state.getValue(ControllerInteraction.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(ControllerInteraction.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
    }

    public boolean isActive() {
        BlockState state = getBlockState();
        return state.hasProperty(ControllerInteraction.ACTIVE) && state.getValue(ControllerInteraction.ACTIVE);
    }

    private void supplySignal(int channel, int strength) {
        if (outputSignals.get(channel) == strength) return;
        outputSignals.put(channel, strength);
        setChanged();
        updateAllSignals(level, getTerminals(channel));
    }

    // --- keys ----------------------------------------------------------------------------------

    public int getKey(int index) {
        return keys[index];
    }

    /** Every key at once, as the screen sends them; anything not one per channel is ignored. */
    public void setKeys(int[] newKeys) {
        if (newKeys.length != keys.length || Arrays.equals(keys, newKeys)) return;
        System.arraycopy(newKeys, 0, keys, 0, keys.length);
        keysChanged();
    }

    private void keysChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void loadKeys(CompoundTag tag) {
        if (!tag.contains(KEYS_TAG)) return;
        int[] saved = tag.getIntArray(KEYS_TAG);
        System.arraycopy(saved, 0, keys, 0, Math.min(saved.length, keys.length));
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        loadKeys(tag);
        int[] outputs = tag.getIntArray(OUTPUTS_TAG);
        for (int i = 0; i < Math.min(outputs.length, channelCount()); i++) {
            outputSignals.put(firstChannel() + i, outputs[i]);
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putIntArray(KEYS_TAG, keys);
        int[] outputs = new int[channelCount()];
        for (int i = 0; i < outputs.length; i++) {
            outputs[i] = outputSignals.getOrDefault(firstChannel() + i, 0);
        }
        tag.putIntArray(OUTPUTS_TAG, outputs);
    }

    /** Only the keys go to clients: the rider's client reads them, and the screen shows them. */
    @Override
    public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putIntArray(KEYS_TAG, keys);
        return tag;
    }

    @Override
    public void handleUpdateTag(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        loadKeys(tag);
    }


    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(@NotNull Connection net, @NotNull ClientboundBlockEntityDataPacket packet,
                             HolderLookup.@NotNull Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }
}
