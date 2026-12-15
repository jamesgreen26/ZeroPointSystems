package g_mungus.zps.networking;

import g_mungus.zps.ZPSMod;
import g_mungus.zps.blockentity.GyroscopeBlockEntity;
import g_mungus.zps.compat.Compat;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What the Gyroscope's screen sends as its settings change: the torque at a full signal and every channel's axis. */
public record GyroscopeSettingsC2SPacket(BlockPos pos, double maxTorque, byte[] mapping)
        implements CustomPacketPayload {
    public static final Type<GyroscopeSettingsC2SPacket> TYPE = new Type<>(ZPSMod.resource("gyroscope_settings"));

    public static final StreamCodec<RegistryFriendlyByteBuf, GyroscopeSettingsC2SPacket> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public GyroscopeSettingsC2SPacket decode(RegistryFriendlyByteBuf buffer) {
                    return new GyroscopeSettingsC2SPacket(buffer.readBlockPos(), buffer.readDouble(),
                            buffer.readByteArray(GyroscopeBlockEntity.MAPPING_SIZE));
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, GyroscopeSettingsC2SPacket packet) {
                    buffer.writeBlockPos(packet.pos);
                    buffer.writeDouble(packet.maxTorque);
                    buffer.writeByteArray(packet.mapping);
                }
            };

    public static void handle(GyroscopeSettingsC2SPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer sender = (ServerPlayer) context.player();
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
    }

    @Override
    public Type<GyroscopeSettingsC2SPacket> type() {
        return TYPE;
    }
}
