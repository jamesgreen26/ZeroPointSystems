package g_mungus.zps.blockentity;

import g_mungus.zps.block.GyroscopeAxis;
import g_mungus.zps.block.GyroscopeBlock;
import g_mungus.zps.block.GyroscopeInput;
import g_mungus.zps.block.cableNetwork.core.Channels;
import g_mungus.zps.block.cableNetwork.core.NetworkNode;
import g_mungus.zps.commands.phystick.PhysTickProgram;
import g_mungus.zps.commands.phystick.PhysTickProgrammable;
import g_mungus.zps.compat.GridPhysics;
import g_mungus.zps.config.ZPSConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.List;

/**
 * The Gyroscope ({@link GyroscopeBlock}): turns the ship it is on with a pure torque, about its centre of mass
 * wherever it sits.
 * <p>
 * Torque costs FE: {@link ZPSConfig#gyroscopeFePerTorque} each tick for each newton-metre, with no limit but the FE
 * held. Redstone asks for torque through the settings: each of the eight channels, four for each input set
 * ({@link GyroscopeInput}), turns the ship about one of its axes ({@link GyroscopeAxis}), at the set {@link #maxTorque}
 * for a full signal and in proportion below it, the channels adding up. A channel hears the strongest of the faces in
 * its set. A phys tick program's {@code torque} stands in for redstone in the steps it runs in, as a share of the
 * same maximum, no more than whole.
 * <p>
 * The physics step does not touch the level ({@link g_mungus.zps.compat.GridPhysicsActor}): each tick hands it the
 * redstone torque and how much torque the FE held can pay for, and the next tick pays for what the steps used on
 * average.
 */
public class GyroscopeBlockEntity extends NetworkTerminalImpl
        implements RedstoneSendingTerminal, RedstoneReceivingTerminal, PhysTickProgrammable {

    public static final int ENERGY_CAPACITY = 200_000;
    /** The torque a full signal asks for until it is set otherwise, in newton-metres: a thruster's push on a lever of one. */
    public static final double DEFAULT_MAX_TORQUE = 400;
    /** The most {@link #maxTorque} may be set to. */
    public static final double MAX_SETTABLE_TORQUE = 1.0e6;
    /** One setting for each channel of each input set. */
    public static final int MAPPING_SIZE = GyroscopeInput.SETS.length * 4;

    /** Game ticks the block may go without its server tick before its physics steps stop turning: see the thruster's. */
    private static final int STALE_TICKS = 3;
    /** Game ticks between syncs of the FE held to clients while it changes. */
    private static final int ENERGY_SYNC_TICKS = 10;

    private static final String HEARD_KEY = "Heard";
    private static final String ENERGY_KEY = "Energy";
    private static final String MAX_TORQUE_KEY = "MaxTorque";
    private static final String MAPPING_KEY = "Mapping";
    private static final String FE_OWED_KEY = "FeOwed";
    private static final String SHOWN_TORQUE_KEY = "ShownTorque";

    /** Steps a whole share of {@link #maxTorque} is shown to clients in, along each axis. */
    private static final int SHOWN_TORQUE_STEPS = 16;
    /** The wheel's top speed, in radians per tick: three turns a second. */
    private static final float WHEEL_MAX_SPIN = (float) (Math.PI * 2 * 3 / 20);
    /** What a whole share of the maximum torque adds to the wheel's spin each tick: flat out in a second and a half. */
    private static final float WHEEL_ACCELERATION = WHEEL_MAX_SPIN / 30;
    /** The share of its spin the wheel loses each tick, so it coasts down over a few seconds. */
    private static final float WHEEL_FRICTION = 0.01f;

    /** What each channel of each face last heard, face by {@link Direction#get3DDataValue}, then channel. */
    private final int[] heard = new int[6 * 4];
    private final GyroscopeEnergy energy = new GyroscopeEnergy();
    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);
    private volatile double maxTorque = DEFAULT_MAX_TORQUE;
    /** What each channel turns the ship about, by {@link #mappingIndex}, as {@link GyroscopeAxis} ordinals. */
    private byte[] mapping = new byte[MAPPING_SIZE];
    /** FE used and not yet taken, less than one. */
    private double feOwed;
    private int syncedEnergy = -1;

    private final PhysTickProgram program = new PhysTickProgram(this::onPhysTickProgramStopped);
    /** The torque the settings ask for from redstone, for the physics step; in the grid's axes, newton-metres. */
    private volatile Vec3 redstoneTorque = Vec3.ZERO;
    /** The most torque one tick's FE can pay for, for the physics step. */
    private volatile double affordableTorque;
    /** What a phys tick program's {@code torque} set this step, as a share of the maximum; null for none. */
    private volatile @Nullable Vec3 programTorque;
    private volatile long lastServerTick = Long.MIN_VALUE;
    private final TorqueSamples samples = new TorqueSamples();
    /** The torque the last tick applied on average, in {@link #SHOWN_TORQUE_STEPS} of the maximum per axis: for clients. */
    private byte[] shownTorque = new byte[3];

    // Client: the reaction wheel, spun the other way by the torque the Gyroscope applies.
    /** The wheel's spin, in the block's axes, radians per tick. */
    private final Vector3f wheelSpin = new Vector3f();
    private final Quaternionf wheelOrientation = new Quaternionf();
    private final Quaternionf lastWheelOrientation = new Quaternionf();

    public GyroscopeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GYROSCOPE.get(), pos, state);
    }

    /** Where a set's channel ({@link Channels#QUAD_1} to {@link Channels#QUAD_4}) is in the settings. */
    public static int mappingIndex(GyroscopeInput set, int quad) {
        return set.setIndex() * 4 + (quad - Channels.QUAD_1);
    }

    private static int heardIndex(Direction face, int quad) {
        return face.get3DDataValue() * 4 + (quad - Channels.QUAD_1);
    }

    // --- ticking ------------------------------------------------------------------------------

    public void tick() {
        if (level == null) {
            return;
        }
        if (level.isClientSide()) {
            spinWheel();
            return;
        }
        lastServerTick = level.getGameTime();
        TorqueSamples.Average applied = payForTorque();
        redstoneTorque = askedTorque();
        tickPhysTickProgram();
        double fePerTorque = ZPSConfig.gyroscopeFePerTorque();
        affordableTorque = fePerTorque <= 0 ? Double.MAX_VALUE : energy.getEnergyStored() / fePerTorque;
        showTorque(applied != TorqueSamples.Average.NONE ? applied.torque() : unappliedTorque());
        syncEnergy();
    }

    /**
     * With no physics step to apply it, off a ship, the torque redstone asks for as far as the FE held would pay for
     * it: shown all the same, and paid for by nothing.
     */
    private Vec3 unappliedTorque() {
        Vec3 torque = redstoneTorque;
        double length = torque.length();
        return length > affordableTorque ? torque.scale(affordableTorque / length) : torque;
    }

    /** Takes the FE for the torque the physics steps used on average since the last tick; that average. */
    private TorqueSamples.Average payForTorque() {
        TorqueSamples.Average average = samples.take();
        if (average.length() <= 0) {
            return average;
        }
        feOwed += average.length() * ZPSConfig.gyroscopeFePerTorque();
        int whole = (int) Math.min(Integer.MAX_VALUE, Math.floor(feOwed));
        if (whole > 0) {
            energy.drain(whole);
            feOwed -= whole;
        }
        setChanged();
        return average;
    }

    /** The torque the inputs' signals ask for through the settings, in the grid's axes. */
    private Vec3 askedTorque() {
        Vec3 sum = Vec3.ZERO;
        for (GyroscopeInput set : GyroscopeInput.SETS) {
            for (int quad = Channels.QUAD_1; quad <= Channels.QUAD_4; quad++) {
                int signal = signal(set, quad);
                if (signal > 0) {
                    sum = sum.add(axis(set, quad).vector().scale(signal / 15.0));
                }
            }
        }
        return sum.scale(maxTorque);
    }

    /** What a set's channel carries: the strongest of the faces in the set. */
    public int signal(GyroscopeInput set, int quad) {
        BlockState state = getBlockState();
        int strongest = 0;
        for (Direction face : Direction.values()) {
            if (GyroscopeBlock.input(state, face) == set) {
                strongest = Math.max(strongest, heard(face, quad));
            }
        }
        return strongest;
    }

    /** Sends clients the torque shown, as a share of the maximum, when that changes by a step. */
    private void showTorque(Vec3 torque) {
        double max = maxTorque;
        byte[] shown = new byte[3];
        if (max > 0) {
            double[] axes = {torque.x, torque.y, torque.z};
            for (int i = 0; i < 3; i++) {
                shown[i] = (byte) Mth.clamp(Math.round(axes[i] / max * SHOWN_TORQUE_STEPS),
                        -SHOWN_TORQUE_STEPS, SHOWN_TORQUE_STEPS);
            }
        }
        if (!Arrays.equals(shown, shownTorque)) {
            shownTorque = shown;
            sync();
        }
    }

    // --- client -------------------------------------------------------------------------------

    /**
     * Client: a tick of the reaction wheel. The torque the Gyroscope applies to the ship, it applies the other way to
     * the wheel, which spins up while it lasts, up to its top speed, and coasts down after.
     */
    private void spinWheel() {
        lastWheelOrientation.set(wheelOrientation);
        float scale = WHEEL_ACCELERATION / SHOWN_TORQUE_STEPS;
        wheelSpin.sub(shownTorque[0] * scale, shownTorque[1] * scale, shownTorque[2] * scale)
                .mul(1 - WHEEL_FRICTION);
        float speed = wheelSpin.length();
        if (speed > WHEEL_MAX_SPIN) {
            wheelSpin.mul(WHEEL_MAX_SPIN / speed);
            speed = WHEEL_MAX_SPIN;
        }
        if (speed > 1.0e-5f) {
            new Quaternionf().fromAxisAngleRad(wheelSpin.x / speed, wheelSpin.y / speed, wheelSpin.z / speed, speed)
                    .mul(wheelOrientation, wheelOrientation)
                    .normalize();
        } else {
            wheelSpin.zero();
        }
    }

    /** Client: how the wheel is turned, in the block's axes, between the last tick and this one. */
    public Quaternionf shownWheelOrientation(float partialTick, Quaternionf dest) {
        return lastWheelOrientation.slerp(wheelOrientation, partialTick, dest);
    }

    private void syncEnergy() {
        if (level == null || energy.getEnergyStored() == syncedEnergy
                || level.getGameTime() % ENERGY_SYNC_TICKS != 0) {
            return;
        }
        syncedEnergy = energy.getEnergyStored();
        sync();
    }

    private void sync() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // --- physics ------------------------------------------------------------------------------

    /**
     * Turns the ship by what the program's {@code torque} asked for in this step, or else by what redstone asks for,
     * as far as the FE held pays for.
     */
    @Override
    public void onGridPhysicsTick(GridPhysics physics) {
        if (!isLive()) {
            return;
        }
        // A step whose program runs no torque goes by redstone.
        programTorque = null;
        runPhysTickProgram(physics);
        Vec3 asked = programTorque;
        Vec3 torque = asked != null ? asked.scale(maxTorque) : redstoneTorque;
        double length = torque.length();
        double affordable = affordableTorque;
        if (length > affordable) {
            torque = affordable > 0 ? torque.scale(affordable / length) : Vec3.ZERO;
            length = affordable;
        }
        if (length <= 0) {
            return;
        }
        samples.add(torque);
        physics.applyTorque(torque);
    }

    /** Whether the server still ticks this block: see the thruster's. */
    public boolean isLive() {
        Level at = level;
        return !isRemoved() && at != null && at.getGameTime() - lastServerTick <= STALE_TICKS;
    }

    /** What redstone asks for through the settings, as the last tick worked it out, in newton-metres. */
    public Vec3 redstoneTorque() {
        return redstoneTorque;
    }

    /** {@code torque}: the torque for this step, in the grid's axes, as a share of the maximum; held to 1. */
    public void setProgramTorque(Vec3 share) {
        double length = share.length();
        programTorque = length > 1 ? share.scale(1 / length) : share;
    }

    @Override
    public PhysTickProgram physTickProgram() {
        return program;
    }

    @Override
    public void onPhysTickProgramStopped() {
        programTorque = null;
    }

    // --- signals ------------------------------------------------------------------------------

    public int heard(Direction face, int quad) {
        return heard[heardIndex(face, quad)];
    }

    /** Sends nothing: a sender only so that retracing a channel hands it what the others send. */
    @Override
    public int getCurrentSuppliedSignal(int channel) {
        return 0;
    }

    @Override
    public void receiveSignal(int strength, int channel) {
        Direction face = Channels.faceOf(channel);
        if (face == null) {
            return;
        }
        int index = heardIndex(face, Channels.toQuad(channel));
        if (heard[index] != strength) {
            heard[index] = strength;
            setChanged();
        }
    }

    /** A channel's network was traced again: hear what it carries now. */
    @Override
    public void defineTerminals(List<NetworkNode> terminals, int channel) {
        super.defineTerminals(terminals, channel);
        updateSignal(level, channel);
    }

    // --- settings -----------------------------------------------------------------------------

    public double maxTorque() {
        return maxTorque;
    }

    public GyroscopeAxis axis(GyroscopeInput set, int quad) {
        return GyroscopeAxis.of(mapping[mappingIndex(set, quad)]);
    }

    public byte[] mapping() {
        return mapping.clone();
    }

    /** From the settings screen: the torque at a full signal, and what each channel turns the ship about. */
    public void setSettings(double maxTorque, byte[] mapping) {
        this.maxTorque = Mth.clamp(Double.isFinite(maxTorque) ? maxTorque : DEFAULT_MAX_TORQUE, 0, MAX_SETTABLE_TORQUE);
        byte[] copied = new byte[MAPPING_SIZE];
        for (int i = 0; i < Math.min(mapping.length, MAPPING_SIZE); i++) {
            copied[i] = (byte) GyroscopeAxis.of(mapping[i]).ordinal();
        }
        this.mapping = copied;
        setChanged();
        sync();
    }

    // --- energy -------------------------------------------------------------------------------

    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return energy;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) {
            return energyCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
    }

    public int energyStored() {
        return energy.getEnergyStored();
    }

    public int energyCapacity() {
        return energy.getMaxEnergyStored();
    }

    private final class GyroscopeEnergy extends EnergyStorage {
        private GyroscopeEnergy() {
            super(ENERGY_CAPACITY, ZPSConfig.standardTransferFePerTick(), 0);
        }

        void drain(int amount) {
            energy = Math.max(0, energy - amount);
        }

        void set(int amount) {
            energy = Mth.clamp(amount, 0, capacity);
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int received = super.receiveEnergy(maxReceive, simulate);
            if (received > 0 && !simulate) {
                setChanged();
            }
            return received;
        }
    }

    // --- saving -------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putIntArray(HEARD_KEY, heard);
        tag.putDouble(FE_OWED_KEY, feOwed);
        writeShared(tag);
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        int[] saved = tag.getIntArray(HEARD_KEY);
        System.arraycopy(saved, 0, heard, 0, Math.min(saved.length, heard.length));
        feOwed = tag.getDouble(FE_OWED_KEY);
        readShared(tag);
    }

    /** What clients are sent as well: the FE held and the settings. */
    private void writeShared(CompoundTag tag) {
        tag.putInt(ENERGY_KEY, energy.getEnergyStored());
        tag.putDouble(MAX_TORQUE_KEY, maxTorque);
        tag.putByteArray(MAPPING_KEY, mapping);
    }

    private void readShared(CompoundTag tag) {
        if (tag.contains(SHOWN_TORQUE_KEY)) {
            shownTorque = Arrays.copyOf(tag.getByteArray(SHOWN_TORQUE_KEY), 3);
        }
        energy.set(tag.getInt(ENERGY_KEY));
        maxTorque = tag.contains(MAX_TORQUE_KEY) ? tag.getDouble(MAX_TORQUE_KEY) : DEFAULT_MAX_TORQUE;
        mapping = Arrays.copyOf(tag.getByteArray(MAPPING_KEY), MAPPING_SIZE);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        writeShared(tag);
        tag.putByteArray(SHOWN_TORQUE_KEY, shownTorque);
        return tag;
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(@NotNull Connection net, @NotNull ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null && !tag.isEmpty()) {
            readShared(tag);
        }
    }

    /** The torque the physics steps used, for the next tick to pay for and show. */
    private static final class TorqueSamples {
        private double lengthSum;
        private double x;
        private double y;
        private double z;
        private int steps;

        /** The average since the last {@link #take}: of the torque's size, and of the torque itself. */
        record Average(double length, Vec3 torque) {
            static final Average NONE = new Average(0, Vec3.ZERO);
        }

        synchronized void add(Vec3 torque) {
            lengthSum += torque.length();
            x += torque.x;
            y += torque.y;
            z += torque.z;
            steps++;
        }

        /** The average since the last call, none for no steps. */
        synchronized Average take() {
            Average average = steps == 0 ? Average.NONE
                    : new Average(lengthSum / steps, new Vec3(x / steps, y / steps, z / steps));
            lengthSum = 0;
            x = 0;
            y = 0;
            z = 0;
            steps = 0;
            return average;
        }
    }
}
