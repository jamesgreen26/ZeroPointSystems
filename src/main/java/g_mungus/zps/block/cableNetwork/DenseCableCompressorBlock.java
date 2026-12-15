package g_mungus.zps.block.cableNetwork;

import g_mungus.zps.block.cableNetwork.core.BuiltinCableStandards;
import g_mungus.zps.block.cableNetwork.core.CableComponentBlock;
import g_mungus.zps.block.cableNetwork.core.Channels;
import g_mungus.zps.block.cableNetwork.core.NetworkNode;
import g_mungus.zps.blockentity.DenseCableCompressorBlockEntity;
import g_mungus.zps.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Packs a dense cable's four signals into one plain cable signal and unpacks it again, both ways at once and
 * redstone only. {@link #FACING} is the dense side, which carries channels 1 to 4; the opposite face takes a plain
 * cable. Each dense channel is one bit of the plain signal, channel 1 the lowest: on at any strength above 0, so
 * channels 1 and 3 on read 5. The other way, each bit of the plain signal turns its channel on at 15 or off.
 * <p>
 * Nothing passes through the block itself: it is a terminal on all five channels, and its block entity does the
 * converting ({@link DenseCableCompressorBlockEntity}), each side hearing only the others' senders on its channels.
 */
public class DenseCableCompressorBlock extends CableComponentBlock implements EntityBlock {

    /** The dense side; the plain cable joins on the opposite face. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    /** The four dense channels, then the plain one. */
    private static final int[] CHANNELS = {Channels.MAIN, Channels.QUAD_1, Channels.QUAD_2, Channels.QUAD_3,
            Channels.QUAD_4};

    public DenseCableCompressorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    /** Dense side towards where the player looks, as the separator's; sneaking turns it round. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getNearestLookingDirection();
        if (context.getPlayer() != null && context.getPlayer().isShiftKeyDown()) {
            facing = facing.getOpposite();
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getLightBlock(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return level.getMaxLightLevel();
    }

    @Override
    protected @NotNull BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected @NotNull BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    // --- network ----------------------------------------------------------------------------

    @Override
    public String getCableStandard() {
        return BuiltinCableStandards.DEFAULT;
    }

    /** Nothing about the block changes with its neighbours; only the network has to be traced again. */
    @Override
    public void updateConnections(BlockState state, Level level, BlockPos pos) {
        updateNetwork(pos, level);
    }

    /** Traced on the plain channel as well as the four dense ones. */
    @Override
    public void updateNetwork(BlockPos pos, Level level) {
        updateNetworkChannels(pos, level, CHANNELS);
    }

    @Override
    public boolean isTerminal() {
        return true;
    }

    @Override
    public int getTotalChannelCount() {
        return 4;
    }

    /** Four channels on the dense side, one on the back, nothing on the other four faces. */
    @Override
    public int getChannelCountForConnection(BlockPos self, BlockPos from, Level level) {
        BlockState state = level.getBlockState(self);
        if (!state.hasProperty(FACING)) {
            return 0;
        }
        Direction facing = state.getValue(FACING);
        if (from.equals(self.relative(facing))) {
            return 4;
        }
        if (from.equals(self.relative(facing.getOpposite()))) {
            return 1;
        }
        return 0;
    }

    /** A dense channel leads out of the dense side, the plain one out of the back; none crosses the block. */
    @Override
    public List<BlockPos> getConnectingNeighbors(NetworkNode self, Level level) {
        BlockState state = level.getBlockState(self.pos());
        if (!state.hasProperty(FACING)) {
            return List.of();
        }
        Direction facing = state.getValue(FACING);
        return List.of(self.channel() == Channels.MAIN
                ? self.pos().relative(facing.getOpposite())
                : self.pos().relative(facing));
    }

    @Override
    public int getNewChannel(BlockPos self, NetworkNode input, Level level) {
        BlockState state = level.getBlockState(self);
        if (state.hasProperty(FACING) && input.pos().equals(self.relative(state.getValue(FACING)))) {
            return Channels.toQuad(input.channel());
        }
        return Channels.MAIN;
    }

    // --- block entity -----------------------------------------------------------------------

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return ModBlockEntities.DENSE_CABLE_COMPRESSOR.get().create(pos, state);
    }
}
