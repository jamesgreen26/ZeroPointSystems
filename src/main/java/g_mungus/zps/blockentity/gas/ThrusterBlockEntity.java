package g_mungus.zps.blockentity.gas;

import net.minecraft.util.Mth;
import g_mungus.zps.block.gas.ThrusterBlock;
import g_mungus.zps.block.gas.ThrusterColor;
import g_mungus.zps.blockentity.ModBlockEntities;
import g_mungus.zps.blockentity.gas.core.GasNodeBlockEntity;
import g_mungus.zps.client.exhaust.ThrusterExhaustEmitter;
import g_mungus.zps.commands.phystick.PhysTickProgram;
import g_mungus.zps.commands.phystick.PhysTickProgrammable;
import g_mungus.zps.compat.GridPhysics;
import g_mungus.zps.config.ZPSConfig;
import g_mungus.zps.room.RoomManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.valkyrienskies.kelvin.KelvinMod;
import org.valkyrienskies.kelvin.api.DuctNetwork;
import org.valkyrienskies.kelvin.api.DuctNodePos;
import org.valkyrienskies.kelvin.api.GasType;

import java.util.HashMap;
import java.util.Map;

/**
 * Burns what reaches its node and pushes its grid with it. The throttle, a phys tick program's {@code thrust} in a
 * step that runs one and the redstone signal otherwise, asks for that share of a full draw, taken from the node's
 * mix as it finds it, so a starved or low-pressure feed gives less than was asked and pushes less. Each gas in the
 * mix fills the request by its own share of its full draw, so a gas consumed fast takes more of itself to fill it.
 * <p>
 * What each gas does is a {@link ThrusterPropellant}: from its {@link g_mungus.zps.recipe.ThrusterFuelRecipe}, which
 * sets its consumption and thrust and which the shipped data gives Stellane (orange, burning into hot Steam) and Flux
 * (blue, twice as hard), or else {@link ThrusterPropellant#unburnt}: passing through at its own temperature and
 * showing in the plume as cold gas, drawn at {@link #UNBURNT_MOL_PER_TICK} and pushing by its mass, a full draw of air
 * {@link #UNBURNT_THRUST} as hard as one of Stellane, so it lasts far less for its push. A mixed feed shows all three
 * through one plume. All of it is let out in front of the nozzle, into a room if there is one ({@link RoomManager}).
 * <p>
 * The physics step throttles and the server tick settles. Each tick the server works out the thrust a full burn
 * of the node's gas would give and hands it to the physics step as one immutable vector, since Valkyrien Skies
 * runs that step on a thread of its own; each step pushes with its throttle's share of it, so a program can
 * change the push between ticks. The next tick burns the gas for the throttle the steps used on average. In the
 * world, where nothing steps it, the tick burns for the throttle as it stands.
 * <p>
 * A program's {@code thrust_vec} gimbals the nozzle: it pushes the way it is asked to, in the grid's own axes, as
 * far as {@link #GIMBAL_DEGREES} off the nozzle's axis allows ({@link #aim}). Clients are sent the direction the
 * steps pushed in on average each tick, and turn the nozzle and plume towards it smoothly.
 * <p>
 * A dyed thruster pushes from the mean position of every thruster of its colour on its ship ({@link ThrusterGroups}),
 * so a group balanced about the centre of mass counts as lined up with it.
 */
public class ThrusterBlockEntity extends GasNodeBlockEntity implements PhysTickProgrammable, ThrusterExhaustEmitter {

    // --- tuning -----------------------------------------------------------------------------

    /** Thrust at a full signal on pure Stellane, in newtons ({@link GridPhysics} units: a plain block has a mass of 1). */
    public static double maxThrust() {
        return ZPSConfig.thrusterMaxThrust();
    }

    /**
     * How hard a full draw of air pushes, against a full draw of burning Stellane. Every gas with no fuel recipe leaves
     * the nozzle as fast as air does, so each pushes by the mass it draws: the same push a kilogram.
     */
    public static final double UNBURNT_THRUST = 0.5;
    /** Moles a full signal draws each tick of a gas with no fuel recipe: about four times a fuel's. */
    public static final double UNBURNT_MOL_PER_TICK = 1;

    /*
     * Steering, by how far the thrust points off the line through the centre of mass, in degrees, 0 to 90 either
     * way along it. The push is always whole.
     * Up to STRAIGHT the thruster does not turn the grid at all and damps it in full (see DAMPING), so one nearly
     * lined up with the centre of mass drives it straight; from FULL_TURN it turns it as a force at the nozzle
     * would and does not damp, so it does not fight the drift a turn brings. Between, the turn fades in smoothly
     * and the damping out by as much.
     */
    public static final double STRAIGHT_DEGREES = 20;
    public static final double FULL_TURN_DEGREES = 35;

    /**
     * Damping: each unit of push through the centre of mass also resists sliding across the thrust and going
     * backwards against it, by this much per block per second of that speed, so a driven grid goes where it is
     * pointed and turns around quickly.
     */
    public static final double DAMPING = 1.0 / 64;
    /**
     * The fastest the damping may take speed off, as a share of it per second. Keeps a light grid with a big
     * thruster from overshooting into a wobble within one physics step.
     */
    public static final double MAX_DAMPING_RATE = 10;

    /** How far {@code thrust_vec} may turn the push off the nozzle's axis, in degrees: a 90 degree cone. */
    public static final double GIMBAL_DEGREES = 45;
    /** How far into the block the nozzle pivots from its centre, along the axis, in blocks: the body's front face. */
    public static final double GIMBAL_PIVOT = 0.375;
    /**
     * Where the exhaust leaves, from the block's centre along the nozzle, in blocks: just past the nozzle's mouth
     * (the model's bell ends at 0.747), so the plume starts clear of the block.
     */
    private static final double EXHAUST_OFFSET = 0.75;
    /** The share of the way to the synced gimbal the nozzle turns each client tick. */
    private static final double GIMBAL_SMOOTHING = 0.2;
    /** Steps of a unit the gimbal's two sideways parts are sent to clients in. */
    private static final int GIMBAL_STEPS = 64;

    /** Below this many kilograms a share is not worth taking. */
    private static final double MIN_TRANSFER = 1e-9;
    /** Steps the burn and its blue and cold shares are sent to clients in. */
    private static final int SYNC_STEPS = 32;
    /** The burn a signal of 1 shows, the least any burn shows. */
    private static final int MIN_BURN_STEPS = (int) Math.round(SYNC_STEPS / 15.0);

    private static final String BURN_KEY = "Burn";
    private static final String BLUE_KEY = "Blue";
    private static final String COLD_KEY = "Cold";
    private static final String GIMBAL_U_KEY = "GimbalU";
    private static final String GIMBAL_V_KEY = "GimbalV";

    /** Ticks a grid's steps may skip, Valkyrien Skies' being out of step with ticks, before it counts as gone. */
    private static final int MISSED_STEP_TICKS = 2;
    /**
     * Game ticks a thruster may go without its server tick before its physics steps stop pushing. A grid mod keeps its
     * own list of what to step, which can outlive the block entity: one left behind when blocks are moved to another
     * grid, removed or no longer ticking, would otherwise push its old grid forever with the thrust it last had.
     */
    private static final int STALE_TICKS = 3;

    /** Thrust at a full throttle for the physics step, in the grid's own axes; zero with nothing to burn. */
    private volatile Vec3 fullThrust = Vec3.ZERO;
    /** Thrust from what was burnt last tick, in the grid's own axes. */
    private volatile Vec3 thrust = Vec3.ZERO;
    /** The redstone signal, 0 to 1, as the server tick last read it. */
    private volatile double redstoneThrottle;
    /** What a phys tick program's {@code thrust} set this step, which stands in for the signal; NaN for none. */
    private volatile double programThrottle = Double.NaN;
    /** The push direction a phys tick program's {@code thrust_vec} set this step, a unit vector; null for the axis. */
    private volatile @Nullable Vec3 programDirection;

    private final PhysTickProgram program = new PhysTickProgram(this::onPhysTickProgramStopped);
    /** The dyed group this thruster last pushed in, to leave when that changes; null for none. */
    private volatile ThrusterGroups.Key groupKey;
    /** The game time of the last server tick; see {@link #STALE_TICKS}. */
    private volatile long lastServerTick = Long.MIN_VALUE;
    private final ThrottleSamples samples = new ThrottleSamples();
    /** The steps' average throttle and push direction the last tick that had any, and how many ticks ago that was. */
    private double sampledThrottle;
    private @Nullable Vec3 sampledDirection;
    private int ticksSinceSampled = Integer.MAX_VALUE;

    /**
     * Gas drawn last tick against a full draw, and the blue-burning and unburnt shares of it by moles, in
     * {@link #SYNC_STEPS}.
     */
    private int burnSteps;
    private int blueSteps;
    private int coldSteps;
    /**
     * The push direction the steps used last tick, as its parts along the two axes across the nozzle's
     * ({@link #gimbalAxes}), in {@link #GIMBAL_STEPS}.
     */
    private int gimbalU;
    private int gimbalV;

    /** Client: the exhaust direction the nozzle shows, turning smoothly towards the synced one, and last tick's. */
    private @Nullable Vec3 shownExhaust;
    private @Nullable Vec3 lastShownExhaust;

    public ThrusterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.THRUSTER.get(), pos, state);
    }

    public void tick() {
        if (level == null) {
            return;
        }
        if (level.isClientSide()) {
            tickGimbal();
            tickExhaust();
            return;
        }

        lastServerTick = level.getGameTime();
        redstoneThrottle = getBlockState().getValue(ThrusterBlock.POWER) / 15.0;
        Settled settled = settle();
        burnFuel(settled.throttle(), settled.direction());
        tickPhysTickProgram();
        syncNodeState();
    }

    /**
     * The throttle to burn for this tick and the direction it pushed in: on a grid, what its physics steps used on
     * average since the last tick; in the world, what it stands at. A tick that a grid's steps skipped burns as the
     * last one that had some.
     */
    private Settled settle() {
        ThrottleSamples.Average average = samples.take();
        if (average.steps() > 0) {
            sampledThrottle = average.throttle();
            sampledDirection = average.direction();
            ticksSinceSampled = 0;
            return new Settled(sampledThrottle, directionOr(sampledDirection));
        }
        if (ticksSinceSampled < MISSED_STEP_TICKS) {
            ticksSinceSampled++;
            return new Settled(sampledThrottle, directionOr(sampledDirection));
        }
        return new Settled(throttle(), pushDirection());
    }

    private record Settled(double throttle, Vec3 direction) {
    }

    private Vec3 directionOr(@Nullable Vec3 direction) {
        return direction != null ? direction : axis();
    }

    /** The way the thrust pushes with the nozzle straight, a unit vector in the grid's own axes: away from the nozzle. */
    public Vec3 axis() {
        return Vec3.atLowerCornerOf(getBlockState().getValue(ThrusterBlock.FACING).getNormal()).scale(-1);
    }

    /** The way the thrust pushes this step: where a running program's {@code thrust_vec} aimed it, or the axis. */
    public Vec3 pushDirection() {
        Vec3 set = programDirection;
        return program.isRunning() && set != null ? set : axis();
    }

    /** The throttle, 0 to 1: what a running phys tick program's {@code thrust} set this step, or else the signal's. */
    public double throttle() {
        double set = programThrottle;
        return program.isRunning() && !Double.isNaN(set) ? set : redstoneThrottle;
    }

    /** {@code thrust} in a phys tick program: the throttle for this step, in place of the signal. */
    public void setProgramThrottle(double throttle) {
        programThrottle = Mth.clamp(throttle, 0, 1);
    }

    /**
     * {@code thrust_vec} in a phys tick program: the push for this step as a vector in the grid's own axes, its
     * length the throttle, in place of the signal; see {@link #aim}.
     */
    public void setProgramThrust(Vec3 push) {
        Aim aim = aim(axis(), push);
        programDirection = aim.direction();
        programThrottle = aim.throttle();
    }

    /** Where a thruster pushes and how hard, a unit direction and a throttle from 0 to 1. */
    public record Aim(Vec3 direction, double throttle) {
    }

    /**
     * Aims a push of {@code request} for a nozzle pushing along {@code axis}: its direction and its length as the
     * throttle, up to 1. Pointing more than {@link #GIMBAL_DEGREES} off the axis, the push goes along the edge of
     * that cone nearest to it, with only the part of {@code request} along the edge as the throttle, so one that
     * points backwards gives none.
     *
     * @param axis    the way the push points with the nozzle straight, a unit vector
     * @param request the push asked for, in the same axes
     */
    public static Aim aim(Vec3 axis, Vec3 request) {
        double length = request.length();
        if (length < 1e-9) {
            return new Aim(axis, 0);
        }
        Vec3 wanted = request.scale(1 / length);
        double along = wanted.dot(axis);
        double gimbal = Math.toRadians(GIMBAL_DEGREES);
        if (along >= Math.cos(gimbal)) {
            return new Aim(wanted, Math.min(length, 1));
        }
        Vec3 across = wanted.subtract(axis.scale(along));
        if (across.lengthSqr() < 1e-12) {
            return new Aim(axis, 0);
        }
        Vec3 edge = axis.scale(Math.cos(gimbal)).add(across.normalize().scale(Math.sin(gimbal)));
        return new Aim(edge, Mth.clamp(request.dot(edge), 0, 1));
    }

    @Override
    public PhysTickProgram physTickProgram() {
        return program;
    }

    @Override
    public void onPhysTickProgramStopped() {
        programThrottle = Double.NaN;
        programDirection = null;
    }

    /** Burns for {@code throttle}, the thrust pushing along {@code direction}, a unit vector in the grid's axes. */
    private void burnFuel(double throttle, Vec3 direction) {
        BlockState state = getBlockState();
        Direction facing = state.getValue(ThrusterBlock.FACING);
        Vec3 backwards = Vec3.atLowerCornerOf(facing.getNormal()).scale(-1);

        DuctNetwork<?> kelvin = KelvinMod.INSTANCE.forceGetKelvin();
        DuctNodePos node = getDuctNodePosition();
        Map<GasType, Double> gases = Map.copyOf(getGases());
        Map<GasType, ThrusterPropellant> propellants = new HashMap<>();
        // In full draws: a gas consumed faster fills less of one a kilogram.
        double available = 0;
        double push = 0;
        for (Map.Entry<GasType, Double> entry : gases.entrySet()) {
            ThrusterPropellant propellant = ThrusterPropellant.of(level, entry.getKey());
            propellants.put(entry.getKey(), propellant);
            available += entry.getValue() / propellant.fullDrawKgPerTick();
            push += propellant.pushPerKg() * entry.getValue();
        }
        // What a full burn would draw, each gas in proportion to its share as below.
        fullThrust = push > 0 ? backwards.scale(push * Math.min(1.0, 1 / available)) : Vec3.ZERO;

        double drawn = 0;
        double filled = 0;
        double blue = 0;
        double cold = 0;
        double force = 0;
        // What leaves the nozzle, by the temperature it leaves at.
        Map<Double, Map<GasType, Double>> released = new HashMap<>();
        if (throttle > 0 && available > 0) {
            // Each gas in proportion to its share, so a trace is not starved by an abundant one.
            double fraction = Math.min(1.0, throttle / available);
            for (Map.Entry<GasType, Double> entry : gases.entrySet()) {
                GasType gas = entry.getKey();
                double take = entry.getValue() * fraction;
                if (take <= MIN_TRANSFER || !kelvin.removeGas(node, gas, take)) {
                    continue;
                }
                ThrusterPropellant propellant = propellants.get(gas);
                double moles = gas.massToMoles(take);
                drawn += moles;
                filled += take / propellant.fullDrawKgPerTick();
                force += propellant.pushPerKg() * take;
                switch (propellant.flame()) {
                    case BLUE -> blue += moles;
                    case COLD -> cold += moles;
                    case ORANGE -> {
                    }
                }
                GasType result = propellant.result() != null ? propellant.result() : gas;
                double temperature = Double.isNaN(propellant.temperatureK()) ? getTemperature() : propellant.temperatureK();
                released.computeIfAbsent(temperature, t -> new HashMap<>()).merge(result, take, Double::sum);
            }
        }

        thrust = force > 0 ? direction.scale(force) : Vec3.ZERO;

        if (level instanceof ServerLevel serverLevel) {
            BlockPos front = worldPosition.relative(facing);
            RoomManager rooms = RoomManager.get(serverLevel);
            released.forEach((temperature, out) -> rooms.addGas(serverLevel, front, out, temperature));
        }

        // Any burn at all shows at least the plume of a signal of 1, so a thruster never pushes without one.
        int burn = (int) Math.round(Math.min(1.0, filled) * SYNC_STEPS);
        Direction[] across = gimbalAxes(facing);
        setSynced(drawn > 0 ? Math.max(burn, MIN_BURN_STEPS) : 0,
                drawn > 0 ? (int) Math.round(blue / drawn * SYNC_STEPS) : 0,
                drawn > 0 ? (int) Math.round(cold / drawn * SYNC_STEPS) : 0,
                gimbalSteps(direction, across[0]),
                gimbalSteps(direction, across[1]));
    }

    private static int gimbalSteps(Vec3 direction, Direction across) {
        return (int) Math.round(direction.dot(Vec3.atLowerCornerOf(across.getNormal())) * GIMBAL_STEPS);
    }

    /** The two axes across a nozzle facing {@code facing} that the gimbal is synced along. */
    private static Direction[] gimbalAxes(Direction facing) {
        return switch (facing.getAxis()) {
            case X -> new Direction[]{Direction.UP, Direction.SOUTH};
            case Y -> new Direction[]{Direction.EAST, Direction.SOUTH};
            case Z -> new Direction[]{Direction.EAST, Direction.UP};
        };
    }

    private void setSynced(int burn, int blue, int cold, int u, int v) {
        if (burn == burnSteps && blue == blueSteps && cold == coldSteps && u == gimbalU && v == gimbalV) {
            return;
        }
        burnSteps = burn;
        blueSteps = blue;
        coldSteps = cold;
        gimbalU = u;
        gimbalV = v;
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Gas drawn last tick, 0 to 1 of a full signal's worth by request: the throttle the feed actually allowed. */
    public float burn() {
        return burnSteps / (float) SYNC_STEPS;
    }

    /** The burning Flux share of what was drawn last tick, by moles. */
    public float blueFraction() {
        return blueSteps / (float) SYNC_STEPS;
    }

    /** The unburnt share of what was drawn last tick, by moles. */
    public float coldFraction() {
        return coldSteps / (float) SYNC_STEPS;
    }

    /**
     * The push direction last tick, a unit vector in the grid's own axes, as synced: what the steps used on average,
     * to within {@link #GIMBAL_STEPS}.
     */
    public Vec3 syncedPushDirection() {
        Direction facing = getBlockState().getValue(ThrusterBlock.FACING);
        Direction[] across = gimbalAxes(facing);
        double u = gimbalU / (double) GIMBAL_STEPS;
        double v = gimbalV / (double) GIMBAL_STEPS;
        double along = Math.sqrt(Math.max(0, 1 - u * u - v * v));
        return Vec3.atLowerCornerOf(facing.getNormal()).scale(-along)
                .add(Vec3.atLowerCornerOf(across[0].getNormal()).scale(u))
                .add(Vec3.atLowerCornerOf(across[1].getNormal()).scale(v))
                .normalize();
    }

    /** The thrust from what was burnt last tick, in the grid's own axes. */
    public Vec3 thrust() {
        return thrust;
    }

    /** The thrust a full throttle gives from the node's gas, as handed to the physics step. */
    public Vec3 fullThrust() {
        return fullThrust;
    }

    // --- physics ----------------------------------------------------------------------------

    /**
     * Runs the phys tick program, then pushes the grid with the throttle's share of the full thrust through the
     * centre of mass, along the axis or where {@code thrust_vec} aimed it, damps its drift and going backwards ({@link #damping}) as much as {@link #dampingShare}
     * allows, and turns it as much as {@link #turn} allows. The throttle is noted for the next tick to burn for.
     * <p>
     * All of it is worked out as the grid would be at full size, then scaled to the world: a grid at 1/16 scale has
     * 1/16³ the mass, and goes the same in its own blocks only for 1/16⁴ the force and 1/16⁵ the torque. Seen from
     * aboard, it flies as at full size; to the world it is 16 times slower, its max speed included.
     */
    @Override
    public void onGridPhysicsTick(GridPhysics physics) {
        if (!isLive()) {
            return;
        }
        // A step whose program runs no thrust goes by the signal.
        programThrottle = Double.NaN;
        programDirection = null;
        runPhysTickProgram(physics);
        double throttle = throttle();
        Vec3 direction = pushDirection();
        samples.add(throttle, direction);
        Vec3 full = fullThrust;
        // Straight, the full thrust as it was handed over; aimed, as hard along the aim.
        boolean aimed = program.isRunning() && programDirection != null;
        Vec3 force = aimed ? direction.scale(full.length() * throttle) : full.scale(throttle);
        // A dyed thruster pushes from its group's mean, and is noted in it even while idle, so the group's
        // position does not move as its members are throttled or run dry.
        Placement placement = placement(physics, force);
        if (force.lengthSqr() == 0) {
            return;
        }
        double scale = physics.scale();
        double massScale = scale * scale * scale;
        Vec3 centreOfMass = physics.centreOfMass();
        Vec3 lever = placement.position().subtract(centreOfMass);
        Vec3 velocity = physics.toGridDirection(physics.linearVelocity()).scale(1 / scale);
        // Lined up or not by the group's total push, as one thruster: the members' turns add up to its turn.
        double turnShare = turnShare(lever, placement.totalPush());
        // The group's members share one damping limit, as one thruster would have.
        Vec3 damping = damping(force, velocity, physics.mass() / massScale / placement.members())
                .scale(1 - turnShare);
        physics.applyForce(centreOfMass, force.add(damping).add(speedLimit(force, velocity)).scale(massScale * scale));
        Vec3 turn = lever.cross(force).scale(turnShare);
        if (turn.lengthSqr() > 0) {
            physics.applyTorque(turn.scale(massScale * scale * scale));
        }
    }

    /**
     * Where a thruster pushes from, in its grid's block space, how many thrusters push from there with it, and their
     * total push, which decides whether they are lined up with the centre of mass.
     */
    private record Placement(Vec3 position, int members, Vec3 totalPush) {
    }

    /**
     * Where this thruster pushes from: undyed, its own centre; dyed, the mean of its colour's group on this grid,
     * noting it there ({@link ThrusterGroups}).
     */
    private Placement placement(GridPhysics physics, Vec3 push) {
        ThrusterColor color = getBlockState().getValue(ThrusterBlock.COLOR);
        Level at = level;
        ThrusterGroups.Key key = color == ThrusterColor.NONE || at == null
                ? null : new ThrusterGroups.Key(physics.gridId(), color);
        // Redyed, scraped or on another grid: out of the old group at once, rather than once it notices.
        ThrusterGroups.Key left = groupKey;
        if (left != null && !left.equals(key)) {
            ThrusterGroups.leave(left, worldPosition);
        }
        groupKey = key;
        if (key == null) {
            return new Placement(Vec3.atCenterOf(worldPosition), 1, push);
        }
        ThrusterGroups.Mean mean = ThrusterGroups.note(key, worldPosition, at.getGameTime(), push);
        return new Placement(mean.position(), Math.max(1, mean.members()), mean.totalPush());
    }

    /** Broken or moved off: out of its group at once. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        ThrusterGroups.Key left = groupKey;
        if (left != null) {
            ThrusterGroups.leave(left, worldPosition);
            groupKey = null;
        }
    }

    /**
     * Whether this thruster is still in the world and ticking, so its physics steps may push: not removed, and
     * ticked within {@link #STALE_TICKS}.
     */
    public boolean isLive() {
        Level at = level;
        return !isRemoved() && at != null && at.getGameTime() - lastServerTick <= STALE_TICKS;
    }

    /**
     * The torque a thrust turns its grid with: the {@code lever x force} a force at the nozzle would give, except
     * that a thruster nearly lined up with the centre of mass is taken to be there to drive the grid straight and
     * turns it less or not at all, see {@link #STRAIGHT_DEGREES}.
     *
     * @param lever from the centre of mass to where the thrust acts
     * @param force the thrust
     */
    public static Vec3 turn(Vec3 lever, Vec3 force) {
        return lever.cross(force).scale(turnShare(lever, force));
    }

    /** How much of a force at the nozzle's turn a thruster applies, 0 to 1; see {@link #STRAIGHT_DEGREES}. */
    public static double turnShare(Vec3 lever, Vec3 force) {
        return smoothstep(STRAIGHT_DEGREES, FULL_TURN_DEGREES, offAxisDegrees(lever, force));
    }

    /**
     * How much of {@link #damping} a thruster applies, 0 to 1: whatever {@link #turnShare} leaves, so one there to
     * drive the grid straight damps in full and one there to turn it not at all.
     */
    public static double dampingShare(Vec3 lever, Vec3 force) {
        return 1 - turnShare(lever, force);
    }

    /**
     * How far {@code force} points off the line through the centre of mass, 0 to 90 degrees: folded so pushing
     * towards the centre of mass reads the same as pushing away from it. A thruster on the centre of mass, with no
     * lever, counts as lined up.
     */
    private static double offAxisDegrees(Vec3 lever, Vec3 force) {
        double leverLength = lever.length();
        double forceLength = force.length();
        if (forceLength == 0 || leverLength < 1e-6) {
            return 0;
        }
        double alignment = Math.min(1, Math.abs(lever.dot(force)) / (leverLength * forceLength));
        return Math.toDegrees(Math.acos(alignment));
    }

    /**
     * The force against going anywhere but where a push points: against the velocity off the push's axis, and
     * against any going backwards along it, which adds to the push. Going forwards is left alone. In proportion to
     * the push ({@link #DAMPING}), but never faster than {@link #MAX_DAMPING_RATE} allows for the mass.
     *
     * @param push     the push through the centre of mass
     * @param velocity the centre of mass's velocity, in the same axes as {@code push}
     */
    public static Vec3 damping(Vec3 push, Vec3 velocity, double mass) {
        double pushLength = push.length();
        if (pushLength == 0) {
            return Vec3.ZERO;
        }
        Vec3 axis = push.scale(1 / pushLength);
        double forwards = velocity.dot(axis);
        Vec3 resisted = velocity.subtract(axis.scale(Math.max(forwards, 0)));
        double coefficient = Math.min(pushLength * DAMPING, mass * MAX_DAMPING_RATE);
        return resisted.scale(-coefficient);
    }

    /**
     * The force holding a grid to {@link ZPSConfig#thrusterMaxSpeed}: against the velocity, as strong as the part of
     * the push along it times the grid's speed over the max speed, up to 1. Pushing across the motion or against it
     * is not held back. Pushing the way it is going, a grid levels off at the max speed, where this cancels the push.
     *
     * @param push     the push through the centre of mass
     * @param velocity the centre of mass's velocity, in the grid's own blocks per second, in the same axes as
     *                 {@code push}
     */
    public static Vec3 speedLimit(Vec3 push, Vec3 velocity) {
        double speed = velocity.length();
        double maxSpeed = ZPSConfig.thrusterMaxSpeed();
        if (speed < 1e-9 || maxSpeed <= 0) {
            return Vec3.ZERO;
        }
        Vec3 heading = velocity.scale(1 / speed);
        double forwards = Math.max(push.dot(heading), 0);
        double share = Math.min(speed / maxSpeed, 1);
        return heading.scale(-forwards * share);
    }

    /** 0 up to {@code from}, 1 from {@code to}, and an S-curve between with no kink at either end. */
    private static double smoothstep(double from, double to, double x) {
        double t = Mth.clamp((x - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /**
     * The throttles and push directions the physics steps used since the last tick, which the steps add to and the
     * tick takes.
     */
    private static final class ThrottleSamples {
        private double sum;
        private Vec3 directions = Vec3.ZERO;
        private int steps;

        synchronized void add(double throttle, Vec3 direction) {
            sum += throttle;
            directions = directions.add(direction);
            steps++;
        }

        synchronized Average take() {
            Average average = new Average(steps == 0 ? 0 : sum / steps,
                    directions.lengthSqr() < 1e-12 ? null : directions.normalize(), steps);
            sum = 0;
            directions = Vec3.ZERO;
            steps = 0;
            return average;
        }

        /** {@code direction} is null when the steps' directions cancel out, or there were none. */
        record Average(double throttle, @Nullable Vec3 direction, int steps) {
        }
    }

    // --- exhaust ----------------------------------------------------------------------------

    /** Client: turns the shown nozzle a step towards the synced gimbal. */
    private void tickGimbal() {
        Vec3 target = syncedPushDirection().reverse();
        lastShownExhaust = shownExhaust;
        shownExhaust = shownExhaust == null
                ? target
                : smoothTowards(shownExhaust, target);
        if (lastShownExhaust == null) {
            lastShownExhaust = shownExhaust;
        }
    }

    private static Vec3 smoothTowards(Vec3 from, Vec3 to) {
        Vec3 next = from.add(to.subtract(from).scale(GIMBAL_SMOOTHING));
        // Halfway round, as when the block is turned over, the blend would pass through zero.
        return next.lengthSqr() < 1e-6 ? to : next.normalize();
    }

    /**
     * Client: the way the nozzle and its exhaust point, a unit vector in the block's space, smoothed and
     * interpolated to {@code partialTick}.
     */
    public Vec3 shownExhaustDirection(float partialTick) {
        Vec3 shown = shownExhaust;
        Vec3 last = lastShownExhaust;
        if (shown == null || last == null) {
            return syncedPushDirection().reverse();
        }
        Vec3 blended = last.lerp(shown, partialTick);
        return blended.lengthSqr() < 1e-6 ? shown : blended.normalize();
    }

    /**
     * Client: the way the nozzle model points, a unit vector in the block's space: half as far off the axis as the
     * exhaust ({@link #shownExhaustDirection}), so a full gimbal does not swing it far out of the block. The plume
     * still leaves along the exhaust direction.
     */
    public Vec3 shownNozzleDirection(float partialTick) {
        Vec3 facing = Vec3.atLowerCornerOf(getBlockState().getValue(ThrusterBlock.FACING).getNormal());
        // Between two unit vectors, their sum bisects the angle; the exhaust is never more than 45 degrees off.
        return facing.add(shownExhaustDirection(partialTick)).normalize();
    }

    /** Where the nozzle pivots, in the block's space. */
    public Vec3 gimbalPivot() {
        Vec3 facing = Vec3.atLowerCornerOf(getBlockState().getValue(ThrusterBlock.FACING).getNormal());
        return Vec3.atCenterOf(worldPosition).add(facing.scale(GIMBAL_PIVOT));
    }

    @Override
    public @Nullable ExhaustParams getCurrentExhaust() {
        float burn = burn();
        if (burn <= 0) {
            return null;
        }
        Vec3 direction = shownExhaustDirection(1);
        Vec3 nozzle = shownNozzleDirection(1);
        return new ExhaustParams(
                burn,
                0.5f,
                0.3f + 0.7f * burn,
                gimbalPivot().add(nozzle.scale(EXHAUST_OFFSET - GIMBAL_PIVOT)),
                direction,
                ExhaustColor.ORANGE,
                blueFraction(),
                coldFraction()
        );
    }

    // --- client sync ------------------------------------------------------------------------

    /** Only the burn goes to clients; node state travels on {@code GasNodeSyncS2CPacket}. */
    /** Keeps the nozzle, which sticks out of the block and swings further, from being culled with it. */
    @Override
    public @NotNull AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putByte(BURN_KEY, (byte) burnSteps);
        tag.putByte(BLUE_KEY, (byte) blueSteps);
        tag.putByte(COLD_KEY, (byte) coldSteps);
        tag.putByte(GIMBAL_U_KEY, (byte) gimbalU);
        tag.putByte(GIMBAL_V_KEY, (byte) gimbalV);
        return tag;
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) {
            handleUpdateTag(packet.getTag());
        }
    }

    @Override
    public void handleUpdateTag(@NotNull CompoundTag tag) {
        burnSteps = tag.getByte(BURN_KEY);
        blueSteps = tag.getByte(BLUE_KEY);
        coldSteps = tag.getByte(COLD_KEY);
        gimbalU = tag.getByte(GIMBAL_U_KEY);
        gimbalV = tag.getByte(GIMBAL_V_KEY);
    }
}
