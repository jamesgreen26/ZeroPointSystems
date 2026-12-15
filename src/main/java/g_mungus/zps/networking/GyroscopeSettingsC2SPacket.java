package g_mungus.zps.networking;

import g_mungus.zps.blockentity.GyroscopeBlockEntity;
import g_mungus.zps.compat.Compat;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** What the Gyroscope's screen sends as its settings change: the torque at a full signal and every channel's axis. */
public record GyroscopeSettingsC2SPacket(BlockPos pos, double maxTorque, byte[] mapping) {

    public static void encode(GyroscopeSettingsC2SPacket packet, FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeDouble(packet.maxTorque);
        buffer.writeByteArray(packet.mapping);
    }

    public static GyroscopeSettingsC2SPacket decode(FriendlyByteBuf buffer) {
        return new GyroscopeSettingsC2SPacket(buffer.readBlockPos(), buffer.readDouble(),
                buffer.readByteArray(GyroscopeBlockEntity.MAPPING_SIZE));
    }

    public static void handle(GyroscopeSettingsC2SPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer sender = context.getSender();
            if (sender == null) {
                return;
            }
            ServerLevel level = sender.serverLevel();
            if (!(level.getBlockEntity(packet.pos) instanceof GyroscopeBlockEntity gyroscope)) {
                return;
            }
            // Ship-aware, so a Gyroscope riding a ship measures the right distance.
            Vec3 worldCenter = Compat.toWorldPos(level, Vec3.atCenterOf(packet.pos));
            if (worldCenter.distanceToSqr(sender.position()) > 64.0D) {
                return;
            }
            gyroscope.setSettings(packet.maxTorque, packet.mapping);
        });
        context.setPacketHandled(true);
    }
}
