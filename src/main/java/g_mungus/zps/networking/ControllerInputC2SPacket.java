package g_mungus.zps.networking;

import g_mungus.zps.entity.ControllerSeatEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * How hard the rider is driving each of a controller's channels. Sent on change, and again every
 * half second.
 *
 * <p>Each channel's strength is 0-15, four bits, and the packet carries them as four bit planes: bit
 * {@code i} of {@code bitN} is bit N of channel {@code i}'s strength. A held key is 15, so it sets
 * its channel's bit in all four.
 */
public record ControllerInputC2SPacket(int bit0, int bit1, int bit2, int bit3) {

    /** Packs one 0-15 strength per channel, the first channel in bit 0 of each plane. */
    public static ControllerInputC2SPacket of(int[] strengths) {
        int[] planes = new int[4];
        for (int i = 0; i < Math.min(strengths.length, Integer.SIZE); i++) {
            for (int bit = 0; bit < planes.length; bit++) {
                if ((strengths[i] & (1 << bit)) != 0) {
                    planes[bit] |= 1 << i;
                }
            }
        }
        return new ControllerInputC2SPacket(planes[0], planes[1], planes[2], planes[3]);
    }

    /** The strength of one channel, 0-15. */
    public int strength(int channel) {
        return (bit0 >>> channel & 1)
                | (bit1 >>> channel & 1) << 1
                | (bit2 >>> channel & 1) << 2
                | (bit3 >>> channel & 1) << 3;
    }

    /** The strengths of the first {@code count} channels. */
    public int[] strengths(int count) {
        int[] strengths = new int[count];
        for (int i = 0; i < count; i++) {
            strengths[i] = strength(i);
        }
        return strengths;
    }

    public static void encode(ControllerInputC2SPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.bit0);
        buffer.writeVarInt(packet.bit1);
        buffer.writeVarInt(packet.bit2);
        buffer.writeVarInt(packet.bit3);
    }

    public static ControllerInputC2SPacket decode(FriendlyByteBuf buffer) {
        return new ControllerInputC2SPacket(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
    }

    public static void handle(ControllerInputC2SPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer sender = context.getSender();
            if (sender != null && sender.getVehicle() instanceof ControllerSeatEntity seat && seat.blockEntity != null) {
                seat.blockEntity.setSignals(packet.strengths(seat.blockEntity.channelCount()));
            }
        });
        context.setPacketHandled(true);
    }
}
