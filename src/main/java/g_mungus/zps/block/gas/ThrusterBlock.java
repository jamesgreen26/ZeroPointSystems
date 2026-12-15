package g_mungus.zps.block.gas;

import g_mungus.zps.block.gas.core.GasEdgeProposal;
import g_mungus.zps.block.gas.core.GasNodeBlock;
import g_mungus.zps.blockentity.ModBlockEntities;
import g_mungus.zps.blockentity.gas.ThrusterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import g_mungus.zps.blockentity.gas.ThrusterGroups;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.DyeColor;
import g_mungus.zps.compat.Compat;
import g_mungus.zps.compat.GridSpace;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.valkyrienskies.kelvin.api.DuctNode;
import org.valkyrienskies.kelvin.api.DuctNodePos;
import org.valkyrienskies.kelvin.api.nodes.PipeDuctNode;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;

/**
 * Burns Stellane fed in from behind and pushes the grid it is on away from its nozzle. See
 * {@link ThrusterBlockEntity} for the burn.
 *
 * <p>{@link #FACING} is the nozzle, the side the exhaust leaves by; the single face opposite it is
 * the inlet. The redstone signal strength, held in {@link #POWER}, is the throttle: each step asks
 * for a fifteenth more gas.
 */
public class ThrusterBlock extends GasNodeBlock implements EntityBlock {

    /** The direction the exhaust leaves by. The network joins on the opposite face, and nowhere else. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** The throttle: the strongest redstone signal reaching the block. */
    public static final IntegerProperty POWER = BlockStateProperties.POWER;
    /** The dye it wears; thrusters of one colour on one ship push as one ({@link ThrusterGroups}). */
    public static final EnumProperty<ThrusterColor> COLOR = EnumProperty.create("color", ThrusterColor.class);

    private static final double RADIUS = 0.125;
    private static final double HALF_LENGTH = 0.25;

    /** A short combustion chamber, in cubic metres. */
    public static final double VOLUME = 0.25;
    public static final double MAX_PRESSURE = 16_375_049.0;
    public static final double MAX_TEMPERATURE = 1478.0;

    /**
     * Follows the model rather than filling the cube. With a full-cube shape, flat lighting lights every
     * face from the neighbour it points at, so faces turned toward a solid block render black.
     */
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.values()) {
            SHAPES.put(facing, Shapes.or(
                    box(facing, 0, 16, 2, 14),
                    box(facing, 2, 14, 0, 4),
                    box(facing, 2, 14, 14, 16)));
        }
    }

    /** A box spanning {@code [lo, hi]} across the axis and {@code [back, front]} along it, front at the nozzle. */
    private static VoxelShape box(Direction facing, double lo, double hi, double back, double front) {
        double near = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? back : 16 - front;
        double far = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? front : 16 - back;
        return switch (facing.getAxis()) {
            case X -> Block.box(near, lo, lo, far, hi, hi);
            case Y -> Block.box(lo, near, lo, hi, far, hi);
            case Z -> Block.box(lo, lo, near, hi, hi, far);
        };
    }

    public ThrusterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(POWER, 0)
                .setValue(COLOR, ThrusterColor.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, POWER, COLOR);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction looking = context.getNearestLookingDirection();
        // Nozzle back toward the player, like a dispenser; sneaking turns it away.
        Direction facing = context.getPlayer() != null && context.getPlayer().isShiftKeyDown()
                ? looking
                : looking.getOpposite();
        return defaultBlockState()
                .setValue(FACING, facing)
                .setValue(POWER, context.getLevel().getBestNeighborSignal(context.getClickedPos()));
    }

    @Override
    public void neighborChanged(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                @NotNull Block block, @NotNull BlockPos fromPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, fromPos, movedByPiston);

        if (level.isClientSide()) {
            return;
        }
        int power = level.getBestNeighborSignal(pos);
        if (power != state.getValue(POWER)) {
            level.setBlock(pos, state.setValue(POWER, power), Block.UPDATE_ALL);
        }
    }

    // --- dye --------------------------------------------------------------------------------

    /** A dye paints the thruster its colour, joining it to that colour's group on its ship. */
    @Override
    protected @NotNull ItemInteractionResult useItemOn(@NotNull ItemStack stack, @NotNull BlockState state,
                                                       @NotNull Level level, @NotNull BlockPos pos,
                                                       @NotNull Player player, @NotNull InteractionHand hand,
                                                       @NotNull BlockHitResult hit) {
        if (stack.canPerformAction(ItemAbilities.AXE_SCRAPE) && state.getValue(COLOR) != ThrusterColor.NONE) {
            if (!level.isClientSide()) {
                scrape(stack, state, level, pos, player, hand);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (!(stack.getItem() instanceof DyeItem dye)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        ThrusterColor color = ThrusterColor.of(dye.getDyeColor());
        if (color == null || state.getValue(COLOR) == color) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, state.setValue(COLOR, color), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    /**
     * An axe in hand scrapes the dye off as it would copper's oxidation, but the flakes are paint in the dye's
     * colour rather than copper's particles.
     */
    private static void scrape(ItemStack axe, BlockState state, Level level, BlockPos pos, Player player,
                               InteractionHand hand) {
        BlockState scraped = state.setValue(COLOR, ThrusterColor.NONE);
        level.setBlock(pos, scraped, Block.UPDATE_ALL_IMMEDIATE);
        level.playSound(null, pos, SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, scraped));
        DyeColor dye = state.getValue(COLOR).dye();
        if (dye != null && level instanceof ServerLevel server) {
            paintFlakes(server, pos, state.getValue(FACING), dye);
        }
        player.awardStat(Stats.ITEM_USED.get(axe.getItem()));
        axe.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
    }

    /** Flakes of paint off the band, all round the body at mid-length, placed in the world if on a ship. */
    private static void paintFlakes(ServerLevel level, BlockPos pos, Direction facing, DyeColor dye) {
        int rgb = dye.getTextureDiffuseColor();
        DustParticleOptions flake = new DustParticleOptions(
                new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), 0.8F);
        GridSpace grid = Compat.gridOf(level, pos);
        Vec3 centre = Vec3.atCenterOf(pos);
        Vec3 along = Vec3.atLowerCornerOf(facing.getNormal());
        RandomSource random = level.getRandom();
        for (Direction side : Direction.values()) {
            if (side.getAxis() == facing.getAxis()) {
                continue;
            }
            Vec3 out = Vec3.atLowerCornerOf(side.getNormal());
            Vec3 across = out.cross(along);
            for (int i = 0; i < 4; i++) {
                Vec3 at = centre.add(out.scale(0.53))
                        .add(across.scale(random.nextDouble() * 0.9 - 0.45))
                        .add(along.scale(random.nextDouble() * 0.12 - 0.06));
                if (grid != null) {
                    at = grid.toWorld(at);
                }
                level.sendParticles(flake, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0);
            }
        }
    }

    /** An axe scrapes the dye off, as it does copper's oxidation, and the thruster leaves its group. */
    @Override
    public @Nullable BlockState getToolModifiedState(@NotNull BlockState state, @NotNull UseOnContext context,
                                                     @NotNull ItemAbility itemAbility, boolean simulate) {
        if (itemAbility == ItemAbilities.AXE_SCRAPE && state.getValue(COLOR) != ThrusterColor.NONE) {
            return state.setValue(COLOR, ThrusterColor.NONE);
        }
        return super.getToolModifiedState(state, context, itemAbility, simulate);
    }

    // --- gas network ------------------------------------------------------------------------

    @Override
    public @NotNull DuctNode createNode(@NotNull DuctNodePos pos) {
        return new PipeDuctNode(pos, new HashSet<>(),
                VOLUME, MAX_PRESSURE, MAX_TEMPERATURE, 449.0);
    }

    /** Joins on the inlet face alone, behind the nozzle. */
    @Override
    public @Nullable GasEdgeProposal proposeEdge(BlockGetter level, BlockPos self, Direction toNeighbor) {
        BlockState state = level.getBlockState(self);
        if (!state.hasProperty(FACING) || toNeighbor != state.getValue(FACING).getOpposite()) {
            return null;
        }
        return GasEdgeProposal.pipe(RADIUS, HALF_LENGTH);
    }

    /** Nothing about the shape depends on the neighbours, so there is never a state to take. */
    @Override
    public @Nullable BlockState getConnectedState(BlockGetter level, BlockState state, BlockPos pos) {
        return null;
    }

    // --- shape ------------------------------------------------------------------------------

    @Override
    protected @NotNull VoxelShape getShape(BlockState state, @NotNull BlockGetter level,
                                           @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** Sturdy on every face despite the recessed shape, so blocks can still be placed against it. */
    @Override
    protected @NotNull VoxelShape getBlockSupportShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                                       @NotNull BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected @NotNull BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected @NotNull BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return ModBlockEntities.THRUSTER.get().create(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(@NotNull Level level,
                                                                           @NotNull BlockState state,
                                                                           @NotNull BlockEntityType<T> type) {
        return type != ModBlockEntities.THRUSTER.get()
                ? null
                : (tickLevel, pos, tickState, blockEntity) ->
                        ((ThrusterBlockEntity) blockEntity).tick();
    }
}
