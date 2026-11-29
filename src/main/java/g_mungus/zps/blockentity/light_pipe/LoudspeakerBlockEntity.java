package g_mungus.zps.blockentity.light_pipe;

import g_mungus.zps.blockentity.ModBlockEntities;
import g_mungus.zps.networking.LoudspeakerTtsPacket;
import g_mungus.zps.networking.ZPSGamePackets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class LoudspeakerBlockEntity extends AbstractTextDataReceiver {

    public LoudspeakerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LOUDSPEAKER.get(), pos, state);
    }

    @Override
    public void acceptText(int channel, String message) {
        if (!message.equals(currentDisplayText)) {
            sendTtsPacket(message, getWorldPos());
            currentDisplayText = message;
            setChanged();

            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(
                        worldPosition,
                        getBlockState(),
                        getBlockState(),
                        Block.UPDATE_CLIENTS
                );
            }
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        sendTtsPacket("", getWorldPos());
    }

    private void sendTtsPacket(String message, BlockPos worldPos) {
        // Never through level.getChunkAt: from setRemoved during a chunk unload it loads the chunk
        // being unloaded back in, which unloads again, and so on, and the server never stops.
        if (!(level instanceof ServerLevel serverLevel)) return;
        ZPSGamePackets.sendToTrackingChunk(serverLevel, new ChunkPos(worldPos), new LoudspeakerTtsPacket(worldPos, message));
    }

}
