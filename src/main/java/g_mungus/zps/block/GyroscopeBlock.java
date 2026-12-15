package g_mungus.zps.block;

import g_mungus.zps.block.cableNetwork.core.BuiltinCableStandards;
import g_mungus.zps.block.cableNetwork.core.CableComponentBlock;
import g_mungus.zps.block.cableNetwork.core.Channels;
import g_mungus.zps.block.cableNetwork.core.NetworkNode;
import g_mungus.zps.blockentity.GyroscopeBlockEntity;
import g_mungus.zps.blockentity.ModBlockEntities;
import g_mungus.zps.client.screens.GyroscopeClientHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Turns the ship it is on ({@link GyroscopeBlockEntity}). It listens to dense cables only, never to plain redstone,
 * and only on the faces it has been given an input on: sneaking and using an empty hand on a face cycles it through
 * no input, the first input set and the second ({@link #INPUTS}). Each input brings four channels in
 * ({@link Channels#faceQuad}); the faces of one set share its four, each taking the strongest. Using it otherwise opens
 * its settings, which say what each of the eight channels turns the ship about.
 */
public class GyroscopeBlock extends CableComponentBlock implements EntityBlock {

    /** What each face takes: nothing, or a dense cable into one of the two input sets. */
    public static final Map<Direction, EnumProperty<GyroscopeInput>> INPUTS = inputs();

    public GyroscopeBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (EnumProperty<GyroscopeInput> input : INPUTS.values()) {
            state = state.setValue(input, GyroscopeInput.NONE);
        }
        registerDefaultState(state);
    }

    private static Map<Direction, EnumProperty<GyroscopeInput>> inputs() {
        Map<Direction, EnumProperty<GyroscopeInput>> inputs = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            inputs.put(direction, EnumProperty.create("input_" + direction.getSerializedName(), GyroscopeInput.class));
        }
        return Map.copyOf(inputs);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        for (Direction direction : Direction.values()) {
            builder.add(INPUTS.get(direction));
        }
    }

    public static GyroscopeInput input(BlockState state, Direction face) {
        return state.getBlock() instanceof GyroscopeBlock ? state.getValue(INPUTS.get(face)) : GyroscopeInput.NONE;
    }

    public static boolean hasInput(BlockState state, Direction face) {
        return input(state, face) != GyroscopeInput.NONE;
    }

    // --- interaction ----------------------------------------------------------------------------

    /** An item in hand is used as it would be anywhere, so cables and blocks go on as they should. */
    @Override
    protected @NotNull ItemInteractionResult useItemOn(@NotNull ItemStack stack, @NotNull BlockState state,
                                                       @NotNull Level level, @NotNull BlockPos pos,
                                                       @NotNull Player player, @NotNull InteractionHand hand,
                                                       @NotNull BlockHitResult hit) {
        return stack.isEmpty()
                ? super.useItemOn(stack, state, level, pos, player, hand, hit)
                : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    /** Sneaking cycles the face used through no input and the two sets; otherwise the settings open. */
    @Override
    protected InteractionResult useComponent(BlockState state, Level level, BlockPos pos, Player player,
                                             InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            Direction face = hit.getDirection();
            if (!level.isClientSide()) {
                GyroscopeInput next = state.getValue(INPUTS.get(face)).next();
                level.setBlock(pos, state.setValue(INPUTS.get(face), next), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.COPPER_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6F,
                        switch (next) {
                            case NONE -> 0.9F;
                            case FIRST -> 1.1F;
                            case SECOND -> 1.3F;
                        });
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if (level.isClientSide()) {
            GyroscopeClientHooks.openScreen(pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    // --- rotation -----------------------------------------------------------------------------

    @Override
    protected @NotNull BlockState rotate(@NotNull BlockState state, @NotNull Rotation rotation) {
        BlockState turned = state;
        for (Direction face : Direction.values()) {
            turned = turned.setValue(INPUTS.get(rotation.rotate(face)), state.getValue(INPUTS.get(face)));
        }
        return turned;
    }

    @Override
    protected @NotNull BlockState mirror(@NotNull BlockState state, @NotNull Mirror mirror) {
        BlockState mirrored = state;
        for (Direction face : Direction.values()) {
            mirrored = mirrored.setValue(INPUTS.get(mirror.mirror(face)), state.getValue(INPUTS.get(face)));
        }
        return mirrored;
    }

    // --- network ------------------------------------------------------------------------------

    @Override
    public String getCableStandard() {
        return BuiltinCableStandards.DEFAULT;
    }

    @Override
    public void updateConnections(BlockState state, Level level, BlockPos pos) {
        updateNetwork(pos, level);
    }

    /** Traced on the four channels of each input. */
    @Override
    public void updateNetwork(BlockPos pos, Level level) {
        BlockState state = level.getBlockState(pos);
        List<Integer> channels = new ArrayList<>();
        for (Direction face : Direction.values()) {
            if (hasInput(state, face)) {
                for (int quad = Channels.QUAD_1; quad <= Channels.QUAD_4; quad++) {
                    channels.add(Channels.faceQuad(face, quad));
                }
            }
        }
        updateNetworkChannels(pos, level, channels.stream().mapToInt(Integer::intValue).toArray());
    }

    @Override
    public boolean isTerminal() {
        return true;
    }

    @Override
    public int getTotalChannelCount() {
        return 4;
    }

    /** A dense cable's four channels on each input, nothing elsewhere. */
    @Override
    public int getChannelCountForConnection(BlockPos self, BlockPos from, Level level) {
        Direction face = faceTowards(self, from);
        return face != null && hasInput(level.getBlockState(self), face) ? 4 : 0;
    }

    @Override
    public List<BlockPos> getConnectingNeighbors(NetworkNode self, Level level) {
        Direction face = Channels.faceOf(self.channel());
        if (face == null || !hasInput(level.getBlockState(self.pos()), face)) {
            return List.of();
        }
        return List.of(self.pos().relative(face));
    }

    @Override
    public int getNewChannel(BlockPos self, NetworkNode input, Level level) {
        Direction face = faceTowards(self, input.pos());
        return face == null ? Channels.MAIN : Channels.faceQuad(face, Channels.toQuad(input.channel()));
    }

    private static @Nullable Direction faceTowards(BlockPos self, BlockPos other) {
        BlockPos delta = other.subtract(self);
        return Direction.fromDelta(delta.getX(), delta.getY(), delta.getZ());
    }

    // --- block entity -------------------------------------------------------------------------

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return ModBlockEntities.GYROSCOPE.get().create(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(@NotNull Level level,
                                                                           @NotNull BlockState state,
                                                                           @NotNull BlockEntityType<T> type) {
        return type != ModBlockEntities.GYROSCOPE.get()
                ? null
                : (tickLevel, pos, tickState, blockEntity) -> ((GyroscopeBlockEntity) blockEntity).tick();
    }
}
