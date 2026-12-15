package g_mungus.zps.gametest;

import g_mungus.zps.ZPSMod;
import g_mungus.zps.config.ZPSConfig;
import g_mungus.zps.block.ModBlocks;
import g_mungus.zps.block.gas.ThrusterBlock;
import g_mungus.zps.block.gas.core.GasEdgeNegotiator;
import g_mungus.zps.blockentity.gas.ThrusterBlockEntity;
import g_mungus.zps.blockentity.gas.ThrusterPropellant;
import g_mungus.zps.commands.api.ZPSScriptTypes;
import g_mungus.zps.commands.api_impl.ScriptCommandFailure;
import g_mungus.zps.commands.api_impl.ZPSScripts;
import g_mungus.zps.commands.phystick.PhysTickProgrammableTarget;
import g_mungus.zps.compat.Compat;
import g_mungus.zps.compat.GridPhysics;
import g_mungus.zps.gas.ModGases;
import g_mungus.zps.room.Room;
import g_mungus.zps.room.RoomManager;
import g_mungus.zps.world.AtmosphericComposition;
import net.minecraft.commands.CommandSourceStack;
import g_mungus.zps.block.gas.ThrusterColor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.valkyrienskies.kelvin.KelvinMod;
import org.valkyrienskies.kelvin.api.DuctNodePos;
import org.valkyrienskies.kelvin.api.GasType;
import org.valkyrienskies.kelvin.impl.registry.GasTypeRegistry;

import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The thruster: the signal asks for gas in fifteenths, Stellane burns into Steam and pushes, Flux burns and pushes
 * twice as hard, other gas passes through cold four times as fast and pushes half as hard, and the push reaches the grid's physics step pointing away from the nozzle.
 * Gas is put straight into the thruster's node, so nothing but the thruster takes it out.
 */
@GameTestHolder(ZPSMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class ThrusterGameTests {

    private static final String TEMPLATE = "gametest/flat_7x4x7";
    private static final String ROOM_TEMPLATE = "gametest/flat_11x9x11";

    private static final BlockPos THRUSTER = new BlockPos(3, 2, 3);
    /** Far more of each gas than a few ticks at a full signal ask for. */
    private static final double MOLES = 10;
    private static final int BURN_TICKS = 5;

    private static DuctNodePos node(GameTestHelper helper, BlockPos relative) {
        return GasEdgeNegotiator.nodePos(helper.getLevel(), helper.absolutePos(relative));
    }

    private static ThrusterBlockEntity placeThruster(GameTestHelper helper, BlockPos at, Direction facing, int power) {
        helper.setBlock(at, ModBlocks.THRUSTER.get().defaultBlockState()
                .setValue(ThrusterBlock.FACING, facing)
                .setValue(ThrusterBlock.POWER, power));
        if (!(helper.getBlockEntity(at) instanceof ThrusterBlockEntity thruster)) {
            helper.fail("The thruster has no block entity");
            throw new IllegalStateException();
        }
        return thruster;
    }

    private static void feed(GameTestHelper helper, BlockPos at, GasType gas, double moles) {
        KelvinMod.INSTANCE.forceGetKelvin().addGasAtTemperature(node(helper, at), gas, gas.molesToMass(moles), 300.0);
    }

    private static double massOf(GameTestHelper helper, BlockPos at, GasType gas) {
        return KelvinMod.INSTANCE.forceGetKelvin().getGasMassAt(node(helper, at)).getOrDefault(gas, 0.0);
    }

    private static void assertThrust(GameTestHelper helper, ThrusterBlockEntity thruster, double expected, String what) {
        // Facing south, so it pushes north.
        Vec3 thrust = thruster.thrust();
        helper.assertTrue(thrust.distanceTo(new Vec3(0, 0, -expected)) < expected * 1e-6 + 1e-9,
                what + ": the thrust should be " + expected + " northward, is " + thrust);
    }

    @GameTest(template = TEMPLATE)
    public static void unpowered_burnsNothing(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 0);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        double before = massOf(helper, THRUSTER, ModGases.STELLANE);
        helper.runAfterDelay(BURN_TICKS, () -> {
            helper.assertTrue(massOf(helper, THRUSTER, ModGases.STELLANE) == before, "An unpowered thruster should draw nothing");
            helper.assertTrue(thruster.thrust().lengthSqr() == 0, "An unpowered thruster should not push");
            helper.assertTrue(thruster.burn() == 0, "An unpowered thruster should show no plume");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void fullSignalOnStellane_pushesAtFullThrust(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 15);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            assertThrust(helper, thruster, ThrusterBlockEntity.maxThrust(), "Pure Stellane at 15");
            helper.assertTrue(thruster.burn() == 1, "A fed thruster at 15 should burn at full, burns " + thruster.burn());
            helper.assertTrue(thruster.coldFraction() == 0, "Pure Stellane should leave nothing cold");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void signalFive_asksForAThird(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 5);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        double before = massOf(helper, THRUSTER, ModGases.STELLANE);
        helper.runAfterDelay(BURN_TICKS, () -> {
            assertThrust(helper, thruster, ThrusterBlockEntity.maxThrust() / 3, "Pure Stellane at 5");
            double burnt = before - massOf(helper, THRUSTER, ModGases.STELLANE);
            // The shipped Stellane recipe burns 0.01 kg a second at a full signal.
            double perTick = 0.01 / 20 / 3;
            // Whole ticks only, and the block entity may have ticked once more or less than the delay.
            double ticks = burnt / perTick;
            helper.assertTrue(Math.abs(ticks - Math.round(ticks)) < 1e-6 && Math.abs(ticks - BURN_TICKS) <= 1,
                    "At 5 the thruster should burn " + perTick + " kg a tick, burnt " + burnt + " in " + BURN_TICKS);
            helper.succeed();
        });
    }

    /**
     * Half Steam by moles: each gas fills the request by its share of its own full draw, Steam's being far bigger, and
     * each share pushes at its own full-draw rate; the plume is half cold.
     */
    @GameTest(template = TEMPLATE)
    public static void impureFeed_pushesLessAndShowsCold(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 15);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        feed(helper, THRUSTER, ModGases.STEAM, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            ThrusterPropellant stellane = ThrusterPropellant.of(helper.getLevel(), ModGases.STELLANE);
            ThrusterPropellant steam = ThrusterPropellant.of(helper.getLevel(), ModGases.STEAM);
            double stellaneDraws = ModGases.STELLANE.molesToMass(MOLES) / stellane.fullDrawKgPerTick();
            double steamDraws = ModGases.STEAM.molesToMass(MOLES) / steam.fullDrawKgPerTick();
            assertThrust(helper, thruster, (stellaneDraws * stellane.fullThrust() + steamDraws * steam.fullThrust())
                    / (stellaneDraws + steamDraws), "Half Stellane, half Steam");
            helper.assertTrue(thruster.burn() == 1, "The mix should still be drawn at full, is " + thruster.burn());
            helper.assertTrue(thruster.coldFraction() == 0.5f, "Half the plume should be cold, is " + thruster.coldFraction());
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void pureFlux_pushesTwiceAsHardAndBurnsBlue(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 15);
        feed(helper, THRUSTER, ModGases.FLUX, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            // The shipped Flux recipe pushes twice as hard as Stellane.
            assertThrust(helper, thruster, ThrusterBlockEntity.maxThrust() * 2, "Pure Flux");
            helper.assertTrue(thruster.blueFraction() == 1, "Pure Flux should be all blue, is " + thruster.blueFraction());
            helper.assertTrue(thruster.coldFraction() == 0, "Pure Flux should leave nothing cold");
            helper.succeed();
        });
    }

    /** A quarter Flux, a quarter Steam by moles: every share pushes at its own rate and shows in one plume. */
    @GameTest(template = TEMPLATE)
    public static void threeWayMix_showsAllThree(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 15);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES * 2);
        feed(helper, THRUSTER, ModGases.FLUX, MOLES);
        feed(helper, THRUSTER, ModGases.STEAM, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            // Shares of the request: two of Stellane, one of Flux, and the Steam's mole fills a fraction of one.
            // Each gas's share of the request is its mass over its own full draw.
            double expected = 0;
            double draws = 0;
            for (var feed : List.of(Map.entry(ModGases.STELLANE, 2.0), Map.entry(ModGases.FLUX, 1.0),
                    Map.entry(ModGases.STEAM, 1.0))) {
                ThrusterPropellant propellant = ThrusterPropellant.of(helper.getLevel(), feed.getKey());
                double share = feed.getKey().molesToMass(feed.getValue()) / propellant.fullDrawKgPerTick();
                expected += share * propellant.fullThrust();
                draws += share;
            }
            assertThrust(helper, thruster, expected / draws, "Half Stellane, a quarter Flux, a quarter Steam");
            helper.assertTrue(thruster.blueFraction() == 0.25f, "A quarter of the plume should be blue, is " + thruster.blueFraction());
            helper.assertTrue(thruster.coldFraction() == 0.25f, "A quarter of the plume should be cold, is " + thruster.coldFraction());
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void pureAir_pushesAtTheUnburntThrust(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 15);
        feed(helper, THRUSTER, GasTypeRegistry.INSTANCE.getGasType(AtmosphericComposition.AIR), MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            assertThrust(helper, thruster, ThrusterBlockEntity.maxThrust() * ThrusterBlockEntity.UNBURNT_THRUST, "Pure air");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void noStellane_stillPushesALittle(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 15);
        feed(helper, THRUSTER, ModGases.STEAM, MOLES);
        double before = massOf(helper, THRUSTER, ModGases.STEAM);
        helper.runAfterDelay(BURN_TICKS, () -> {
            // As fast out of the nozzle as air, so pushing by its mass against air's.
            GasType air = GasTypeRegistry.INSTANCE.getGasType(AtmosphericComposition.AIR);
            assertThrust(helper, thruster, ThrusterBlockEntity.maxThrust() * ThrusterBlockEntity.UNBURNT_THRUST
                    * ModGases.STEAM.getDensity() / air.getDensity(), "Pure Steam");
            helper.assertTrue(thruster.coldFraction() == 1, "Pure Steam should be all cold");
            helper.assertTrue(thruster.burn() == 1, "Pure Steam at 15 should show a full burn, shows " + thruster.burn());
            double drawn = ModGases.STEAM.massToMoles(before - massOf(helper, THRUSTER, ModGases.STEAM));
            double perTick = ThrusterBlockEntity.UNBURNT_MOL_PER_TICK;
            // Whole ticks only, and the block entity may have ticked once more or less than the delay.
            double ticks = drawn / perTick;
            helper.assertTrue(Math.abs(ticks - Math.round(ticks)) < 1e-6 && Math.abs(ticks - BURN_TICKS) <= 1,
                    "Steam at 15 should be drawn at " + perTick + " mol a tick, drew " + drawn + " in " + BURN_TICKS);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void starved_pushesWhatItGets(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 15);
        helper.runAfterDelay(BURN_TICKS, () -> {
            helper.assertTrue(thruster.thrust().lengthSqr() == 0, "A thruster with no gas should not push");
            helper.assertTrue(thruster.burn() == 0, "A thruster with no gas should show no plume");
            helper.succeed();
        });
    }

    /**
     * Runs one physics step of a thruster blowing up, pushing down at full thrust, with the grid's centre of mass
     * {@code offset} from the thruster's centre.
     */
    private static void stepWithCentreOfMassAt(GameTestHelper helper, Vec3 offset, Consumer<RecordingPhysics> check) {
        stepMoving(helper, offset, Vec3.ZERO, 1, check);
    }

    /** As {@link #stepWithCentreOfMassAt}, the grid moving at {@code velocity} and weighing {@code mass}. */
    private static void stepMoving(GameTestHelper helper, Vec3 offset, Vec3 velocity, double mass,
                                   Consumer<RecordingPhysics> check) {
        stepScaled(helper, offset, velocity, mass, 1, check);
    }

    /** As {@link #stepMoving}, the grid at {@code scale}. */
    private static void stepScaled(GameTestHelper helper, Vec3 offset, Vec3 velocity, double mass, double scale,
                                   Consumer<RecordingPhysics> check) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.UP, 15);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            RecordingPhysics physics = new RecordingPhysics(
                    Vec3.atCenterOf(helper.absolutePos(THRUSTER)).add(offset), velocity, mass, scale);
            thruster.onGridPhysicsTick(physics);
            check.accept(physics);
            helper.succeed();
        });
    }

    private static Vec3 downThrust() {
        return new Vec3(0, -ThrusterBlockEntity.maxThrust(), 0);
    }

    /** Inside the 90 degree cone, a thrust_vec push goes where it is asked, its length the throttle. */
    @GameTest(template = TEMPLATE)
    public static void aimInsideTheCone_pushesWhereAsked(GameTestHelper helper) {
        Vec3 request = new Vec3(0.3, 1, 0).normalize().scale(0.5);
        ThrusterBlockEntity.Aim aim = ThrusterBlockEntity.aim(new Vec3(0, 1, 0), request);
        helper.assertTrue(aim.direction().distanceTo(request.normalize()) < 1e-9,
                "The push should point where asked, points " + aim.direction());
        helper.assertTrue(Math.abs(aim.throttle() - 0.5) < 1e-9, "The throttle should be the length, is " + aim.throttle());
        ThrusterBlockEntity.Aim long_ = ThrusterBlockEntity.aim(new Vec3(0, 1, 0), new Vec3(0, 3, 0));
        helper.assertTrue(long_.throttle() == 1, "A push longer than 1 should be a full throttle, is " + long_.throttle());
        helper.succeed();
    }

    /** Outside the cone, the push goes along its nearest edge, only the part of the request along it kept. */
    @GameTest(template = TEMPLATE)
    public static void aimOutsideTheCone_clampsToTheEdge(GameTestHelper helper) {
        double half = Math.sqrt(0.5);
        ThrusterBlockEntity.Aim aim = ThrusterBlockEntity.aim(new Vec3(0, 1, 0), new Vec3(1, 0, 0));
        helper.assertTrue(aim.direction().distanceTo(new Vec3(half, half, 0)) < 1e-9,
                "Square across, the push should be at the cone's edge, is " + aim.direction());
        helper.assertTrue(Math.abs(aim.throttle() - half) < 1e-9,
                "Square across, the throttle should be the part along the edge, is " + aim.throttle());
        ThrusterBlockEntity.Aim back = ThrusterBlockEntity.aim(new Vec3(0, 1, 0), new Vec3(0.2, -1, 0));
        helper.assertTrue(back.throttle() == 0, "Pointing backwards should give no throttle, gives " + back.throttle());
        ThrusterBlockEntity.Aim none = ThrusterBlockEntity.aim(new Vec3(0, 1, 0), Vec3.ZERO);
        helper.assertTrue(none.throttle() == 0 && none.direction().equals(new Vec3(0, 1, 0)),
                "No push should be no throttle along the axis, is " + none);
        helper.succeed();
    }

    /** Lined up with the centre of mass: the whole thrust through it, and no turn. */
    @GameTest(template = TEMPLATE)
    public static void thrustThroughTheCentreOfMass_onlyPushes(GameTestHelper helper) {
        // Just off the line, inside the push-only zone.
        stepWithCentreOfMassAt(helper, new Vec3(1, -5, 0), physics -> {
            helper.assertTrue(physics.forces.size() == 1, "One force should be applied, " + physics.forces.size() + " were");
            helper.assertTrue(physics.forces.get(0)[0].equals(physics.centreOfMass()),
                    "The force should act at the centre of mass, acts at " + physics.forces.get(0)[0]);
            helper.assertTrue(physics.forces.get(0)[1].distanceTo(downThrust()) < 1e-6,
                    "The whole thrust should push, pushes " + physics.forces.get(0)[1]);
            helper.assertTrue(physics.torques.isEmpty(), "Nothing should turn the grid, turned by " + physics.torques);
        });
    }

    /** Square across the centre of mass: the whole push, and the whole turn the thrust would give. */
    @GameTest(template = TEMPLATE)
    public static void thrustAcrossTheCentreOfMass_pushesAndTurns(GameTestHelper helper) {
        Vec3 offset = new Vec3(5, -1, 0);
        stepWithCentreOfMassAt(helper, offset, physics -> {
            helper.assertTrue(physics.forces.size() == 1 && physics.forces.get(0)[1].distanceTo(downThrust()) < 1e-6,
                    "The whole thrust should push through the centre of mass");
            helper.assertTrue(physics.torques.size() == 1, "One torque should be applied, " + physics.torques.size() + " were");
            Vec3 expected = offset.reverse().cross(downThrust());
            helper.assertTrue(physics.torques.get(0).distanceTo(expected) < 1e-6,
                    "The turn should be lever x thrust, " + expected + ", is " + physics.torques.get(0));
        });
    }

    /** At 45 degrees: the push and turn of a force at the thruster, as if nothing were guessed. */
    @GameTest(template = TEMPLATE)
    public static void thrustAtFortyFive_pushesAndTurnsInFull(GameTestHelper helper) {
        Vec3 offset = new Vec3(5, -5, 0);
        stepWithCentreOfMassAt(helper, offset, physics -> {
            helper.assertTrue(physics.forces.size() == 1 && physics.forces.get(0)[1].distanceTo(downThrust()) < 1e-6,
                    "The whole thrust should push");
            helper.assertTrue(physics.torques.size() == 1
                            && physics.torques.get(0).distanceTo(offset.reverse().cross(downThrust())) < 1e-6,
                    "The whole turn should be applied, is " + physics.torques);
        });
    }

    /** A driven grid sliding sideways is pushed back against the slide, in proportion to the thrust. */
    @GameTest(template = TEMPLATE)
    public static void drivenGridSlidingSideways_isDamped(GameTestHelper helper) {
        // Moving with the thrust and sideways: only the sideways part is resisted.
        stepMoving(helper, new Vec3(0, -5, 0), new Vec3(3, -2, 0), 1000, physics -> {
            double coefficient = ThrusterBlockEntity.maxThrust() * ThrusterBlockEntity.DAMPING;
            Vec3 expected = downThrust().add(-3 * coefficient, 0, 0)
                    .add(ThrusterBlockEntity.speedLimit(downThrust(), new Vec3(3, -2, 0)));
            helper.assertTrue(physics.forces.size() == 1 && physics.forces.get(0)[1].distanceTo(expected) < 1e-6,
                    "The push should carry " + expected + ", carries " + physics.forces.get(0)[1]);
        });
    }

    /** A driven grid going backwards against its thrust is pushed forwards harder, in proportion to the thrust. */
    @GameTest(template = TEMPLATE)
    public static void drivenGridGoingBackwards_isPushedHarder(GameTestHelper helper) {
        // Thrust is down; moving up against it, and sideways.
        stepMoving(helper, new Vec3(0, -5, 0), new Vec3(3, 2, 0), 1000, physics -> {
            double coefficient = ThrusterBlockEntity.maxThrust() * ThrusterBlockEntity.DAMPING;
            Vec3 expected = downThrust().add(-3 * coefficient, -2 * coefficient, 0)
                    .add(ThrusterBlockEntity.speedLimit(downThrust(), new Vec3(3, 2, 0)));
            helper.assertTrue(physics.forces.size() == 1 && physics.forces.get(0)[1].distanceTo(expected) < 1e-6,
                    "The push should carry " + expected + ", carries " + physics.forces.get(0)[1]);
        });
    }

    /** On a light grid the damping is held to a rate that cannot overshoot in a step. */
    @GameTest(template = TEMPLATE)
    public static void dampingOnALightGrid_isCapped(GameTestHelper helper) {
        // Half the mass at which full thrust's damping reaches the cap.
        double mass = ThrusterBlockEntity.maxThrust() * ThrusterBlockEntity.DAMPING / ThrusterBlockEntity.MAX_DAMPING_RATE / 2;
        stepMoving(helper, new Vec3(0, -5, 0), new Vec3(3, 0, 0), mass, physics -> {
            Vec3 expected = downThrust().add(-3 * mass * ThrusterBlockEntity.MAX_DAMPING_RATE, 0, 0)
                    .add(ThrusterBlockEntity.speedLimit(downThrust(), new Vec3(3, 0, 0)));
            helper.assertTrue(physics.forces.size() == 1 && physics.forces.get(0)[1].distanceTo(expected) < 1e-6,
                    "The push should carry " + expected + ", carries " + physics.forces.get(0)[1]);
        });
    }

    /** A thruster square across the centre of mass is there to turn: it pushes but does not fight the drift. */
    @GameTest(template = TEMPLATE)
    public static void turningThruster_doesNotDamp(GameTestHelper helper) {
        Vec3 velocity = new Vec3(0, 0, 3);
        Vec3 expected = downThrust().add(ThrusterBlockEntity.speedLimit(downThrust(), velocity));
        stepMoving(helper, new Vec3(5, -1, 0), velocity, 1000, physics ->
                helper.assertTrue(physics.forces.size() == 1 && physics.forces.get(0)[1].distanceTo(expected) < 1e-6,
                        "Only the thrust and the speed limit should push, with no damping, pushes " + physics.forces.get(0)[1]));
    }

    /** Driven the way it is going at the max speed, a grid is held back as hard as it is pushed, and levels off. */
    @GameTest(template = TEMPLATE)
    public static void atTheMaxSpeed_thrustIsCancelled(GameTestHelper helper) {
        stepMoving(helper, new Vec3(0, -5, 0), new Vec3(0, -ZPSConfig.thrusterMaxSpeed(), 0), 1000, physics ->
                helper.assertTrue(physics.forces.size() == 1 && physics.forces.get(0)[1].length() < 1e-6,
                        "Nothing should be left of the push at the max speed, " + physics.forces.get(0)[1] + " is"));
    }

    /**
     * A grid at 1/16 scale, as in Genesis's space, moving and weighing what it would at full size scaled to match:
     * pushed and turned as at full size, scaled to its mass and size, so it goes the same in its own blocks.
     */
    @GameTest(template = TEMPLATE)
    public static void scaledGrid_isPushedAsAtFullSizeScaledDown(GameTestHelper helper) {
        double scale = 1 / 16.0;
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.UP, 15);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            // Off the line enough to turn and still damp a little, where the steering zones fade between.
            Vec3 centreOfMass = Vec3.atCenterOf(helper.absolutePos(THRUSTER)).add(2, -5, 0);
            Vec3 velocity = new Vec3(3, -2, 0);
            RecordingPhysics full = new RecordingPhysics(centreOfMass, velocity, 1000);
            thruster.onGridPhysicsTick(full);
            RecordingPhysics scaled = new RecordingPhysics(centreOfMass, velocity.scale(scale),
                    1000 * scale * scale * scale, scale);
            thruster.onGridPhysicsTick(scaled);

            Vec3 force = full.forces.get(0)[1].scale(Math.pow(scale, 4));
            Vec3 torque = full.torques.get(0).scale(Math.pow(scale, 5));
            helper.assertTrue(scaled.forces.get(0)[1].distanceTo(force) < 1e-9,
                    "The push should be " + force + ", is " + scaled.forces.get(0)[1]);
            helper.assertTrue(scaled.torques.get(0).distanceTo(torque) < 1e-12,
                    "The turn should be " + torque + ", is " + scaled.torques.get(0));
            helper.succeed();
        });
    }

    /** A grid at 1/16 scale levels off at 1/16 the max speed. */
    @GameTest(template = TEMPLATE)
    public static void scaledGrid_levelsOffAtItsShareOfTheMaxSpeed(GameTestHelper helper) {
        double scale = 1 / 16.0;
        stepScaled(helper, new Vec3(0, -5, 0), new Vec3(0, -ZPSConfig.thrusterMaxSpeed() * scale, 0), 1, scale, physics ->
                helper.assertTrue(physics.forces.size() == 1 && physics.forces.get(0)[1].length() < 1e-12,
                        "Nothing should be left of the push at its max speed, " + physics.forces.get(0)[1] + " is"));
    }

    /** The speed limit is against the velocity, in proportion to speed over the max, up to the push along it. */
    @GameTest(template = TEMPLATE)
    public static void speedLimit_growsWithSpeedUpToThePushAlongIt(GameTestHelper helper) {
        double max = ZPSConfig.thrusterMaxSpeed();
        Vec3 push = new Vec3(0, -10, 0);
        Vec3 half = ThrusterBlockEntity.speedLimit(push, new Vec3(0, -0.5 * max, 0));
        helper.assertTrue(half.distanceTo(new Vec3(0, 5, 0)) < 1e-9,
                "At half the max speed, half the push should hold the grid back, is " + half);
        Vec3 over = ThrusterBlockEntity.speedLimit(push, new Vec3(0, -2 * max, 0));
        helper.assertTrue(over.distanceTo(new Vec3(0, 10, 0)) < 1e-9,
                "Past the max speed, the whole push should hold the grid back, is " + over);
        // At 45 degrees down: only the push along the motion counts, 10 / sqrt 2.
        Vec3 diagonal = ThrusterBlockEntity.speedLimit(push, new Vec3(max, -max, 0));
        helper.assertTrue(diagonal.distanceTo(new Vec3(-5, 5, 0)) < 1e-9,
                "Only the push along the motion should be held back, is " + diagonal);
        helper.assertTrue(ThrusterBlockEntity.speedLimit(push, new Vec3(2 * max, 0, 0)).lengthSqr() == 0,
                "Pushing across the motion should not be held back");
        helper.assertTrue(ThrusterBlockEntity.speedLimit(push, new Vec3(0, 2 * max, 0)).lengthSqr() == 0,
                "Pushing against the motion should not be held back");
        helper.assertTrue(ThrusterBlockEntity.speedLimit(push, Vec3.ZERO).lengthSqr() == 0,
                "A grid at rest should not be held back");
        helper.succeed();
    }

    /** Between straight and full the turn fades in smoothly and the damping out: halfway through, half of each. */
    @GameTest(template = TEMPLATE)
    public static void steering_fadesBetweenTheZones(GameTestHelper helper) {
        double halfway = Math.toRadians((ThrusterBlockEntity.STRAIGHT_DEGREES + ThrusterBlockEntity.FULL_TURN_DEGREES) / 2);
        Vec3 force = new Vec3(0, -1, 0);
        Vec3 lever = new Vec3(Math.sin(halfway), -Math.cos(halfway), 0);
        double whole = lever.cross(force).length();
        helper.assertTrue(Math.abs(ThrusterBlockEntity.turn(lever, force).length() - whole / 2) < 1e-9,
                "Half the turn should be applied, is " + ThrusterBlockEntity.turn(lever, force));
        helper.assertTrue(Math.abs(ThrusterBlockEntity.dampingShare(lever, force) - 0.5) < 1e-9,
                "Half the damping should be applied, is " + ThrusterBlockEntity.dampingShare(lever, force));
        // Pushing towards the centre of mass reads the same as pushing away from it.
        helper.assertTrue(Math.abs(ThrusterBlockEntity.turn(lever.reverse(), force).length() - whole / 2) < 1e-9,
                "A thruster across the centre of mass should turn the same");
        helper.succeed();
    }

    /** A thruster in the wall of a sealed box, nozzle in: what it burns goes into the box as Steam. */
    @GameTest(template = ROOM_TEMPLATE)
    public static void burntStellane_leavesAsSteam(GameTestHelper helper) {
        BlockPos min = new BlockPos(3, 1, 3);
        BlockPos max = new BlockPos(7, 5, 7);
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    boolean wall = x == min.getX() || x == max.getX() || y == min.getY() || y == max.getY()
                            || z == min.getZ() || z == max.getZ();
                    helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
        BlockPos inside = new BlockPos(5, 3, 5);
        RoomManager rooms = RoomManager.get(helper.getLevel());
        // The test world is reused between runs, and a room saved by an earlier run would still be here.
        Room stale = rooms.knownRoomAt(helper.absolutePos(inside));
        if (stale != null) {
            rooms.dissolve(stale);
        }
        BlockPos wall = new BlockPos(3, 3, 5);
        ThrusterBlockEntity thruster = placeThruster(helper, wall, Direction.EAST, 15);
        feed(helper, wall, ModGases.STELLANE, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            // One thruster's Steam is a trickle the room's leak soon settles, which puts it to sleep; look straight
            // after a burn, before the room has ticked.
            thruster.tick();
            Room room = rooms.roomAt(helper.absolutePos(inside));
            helper.assertTrue(room != null, "The burn should have gone into the box as a room");
            double steam = room.massKg().getOrDefault(ModGases.STEAM.getResourceLocation(), 0.0);
            helper.assertTrue(steam > 0, "The room should hold Steam, holds " + room.massKg());
            helper.assertTrue(!room.massKg().containsKey(ModGases.STELLANE.getResourceLocation()),
                    "No Stellane should come out unburnt, the room holds " + room.massKg());
            helper.succeed();
        });
    }

    // --- phys tick programs ------------------------------------------------------------------

    private static CommandSourceStack source(GameTestHelper helper) {
        return helper.getLevel().getServer().createCommandSourceStack().withLevel(helper.getLevel());
    }

    private static void program(GameTestHelper helper, ThrusterBlockEntity thruster, String command) {
        thruster.physTickProgram().accept(command, source(helper), helper.getLevel(), helper.absolutePos(THRUSTER));
    }

    /** One physics step of an unturned, unmoving grid at the thruster; returns the force it pushed with. */
    private static Vec3 step(GameTestHelper helper, ThrusterBlockEntity thruster, Vec3 velocity) {
        RecordingPhysics physics = new RecordingPhysics(Vec3.atCenterOf(helper.absolutePos(THRUSTER)), velocity, 1);
        thruster.onGridPhysicsTick(physics);
        return physics.forces.isEmpty() ? Vec3.ZERO : physics.forces.get(0)[1];
    }

    /** {@code dir_to_local} turns a world vector into the ship's axes, keeping its length, and {@code dir_to_world} back. */
    @GameTest(template = TEMPLATE)
    public static void dirToLocalAndDirToWorld_turnBetweenTheAxes(GameTestHelper helper) {
        if (!Compat.isVSLoaded()) {
            helper.succeed();
            return;
        }
        // Nozzle south, so it pushes north; the ship turned 30 degrees about up.
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 0);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        Quaterniond turned = new Quaterniond().rotateY(Math.toRadians(30));
        helper.runAfterDelay(BURN_TICKS, () -> {
            double full = ThrusterBlockEntity.maxThrust();
            // Half a push to the world's north, which in the ship's axes is 30 degrees round from its own north.
            program(helper, thruster, "thrust_vec value_of(ship dir_to_local 0 0 -0.5)");
            Vec3 local = stepTurned(helper, thruster, turned);
            Vector3d expected = turned.conjugate(new Quaterniond()).transform(new Vector3d(0, 0, -0.5 * full));
            helper.assertTrue(local.distanceTo(new Vec3(expected.x, expected.y, expected.z)) < 1e-6,
                    "dir_to_local should turn world north into the ship's axes at its length, pushes " + local);
            program(helper, thruster, "thrust_vec value_of(ship dir_to_local value_of(ship dir_to_world 0 0 -1))");
            Vec3 back = stepTurned(helper, thruster, turned);
            helper.assertTrue(back.distanceTo(new Vec3(0, 0, -full)) < 1e-6,
                    "dir_to_world then dir_to_local should give the vector back, pushes " + back);
            helper.succeed();
        });
    }

    /**
     * {@code pos_to_local} places a world position in the ship's block space, and {@code pos_to_world} back: aiming
     * from the centre of mass at a point to the world's north pushes north in the ship's axes.
     */
    @GameTest(template = TEMPLATE)
    public static void posToLocalAndPosToWorld_moveBetweenTheSpaces(GameTestHelper helper) {
        if (!Compat.isVSLoaded()) {
            helper.succeed();
            return;
        }
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 0);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        Quaterniond turned = new Quaterniond().rotateY(Math.toRadians(30));
        helper.runAfterDelay(BURN_TICKS, () -> {
            double full = ThrusterBlockEntity.maxThrust();
            // The fake grid's centre of mass is the thruster's centre, where it sits in the world as well.
            Vec3 north = Vec3.atCenterOf(helper.absolutePos(THRUSTER)).add(0, 0, -10);
            String at = ZPSScriptTypes.formatVec3(north);
            program(helper, thruster, "thrust_vec value_of(ship com direction_to value_of(ship pos_to_local " + at + "))");
            Vec3 local = stepTurned(helper, thruster, turned);
            Vector3d expected = turned.conjugate(new Quaterniond()).transform(new Vector3d(0, 0, -full));
            helper.assertTrue(local.distanceTo(new Vec3(expected.x, expected.y, expected.z)) < 1e-6,
                    "pos_to_local should place a point to the world's north along the ship's turned north, pushes "
                            + local);
            program(helper, thruster, "thrust_vec value_of(ship com direction_to value_of(ship pos_to_local "
                    + "value_of(ship pos_to_world " + at + ")))");
            Vec3 back = stepTurned(helper, thruster, turned);
            helper.assertTrue(back.distanceTo(new Vec3(0, 0, -full)) < 1e-6,
                    "pos_to_world then pos_to_local should give the position back, pushes " + back);
            helper.succeed();
        });
    }

    /** As {@link #step}, unmoving, the grid turned by {@code rotation}. */
    private static Vec3 stepTurned(GameTestHelper helper, ThrusterBlockEntity thruster, Quaterniond rotation) {
        RecordingPhysics physics = new RecordingPhysics(Vec3.atCenterOf(helper.absolutePos(THRUSTER)), Vec3.ZERO, 1,
                rotation);
        thruster.onGridPhysicsTick(physics);
        return physics.forces.isEmpty() ? Vec3.ZERO : physics.forces.get(0)[1];
    }

    private static final BlockPos LEFT = new BlockPos(1, 2, 3);
    private static final BlockPos RIGHT = new BlockPos(5, 2, 3);

    /**
     * Two thrusters pushing down, four blocks apart, on a fake grid whose centre of mass is two blocks above their
     * middle and half a block towards {@code RIGHT}; steps both twice, so a group has seen both, and gives the
     * torques of the second.
     */
    private static Vec3 pairTorque(GameTestHelper helper, ThrusterBlockEntity left, ThrusterBlockEntity right,
                                   Object grid) {
        Vec3 middle = Vec3.atCenterOf(helper.absolutePos(LEFT)).add(Vec3.atCenterOf(helper.absolutePos(RIGHT))).scale(0.5);
        Vec3 centreOfMass = middle.add(0.5, 2, 0);
        Vec3 torque = Vec3.ZERO;
        for (int pass = 0; pass < 2; pass++) {
            torque = Vec3.ZERO;
            for (ThrusterBlockEntity thruster : List.of(left, right)) {
                RecordingPhysics physics = new RecordingPhysics(centreOfMass, Vec3.ZERO, 1).onGrid(grid);
                thruster.onGridPhysicsTick(physics);
                for (Vec3 turn : physics.torques) {
                    torque = torque.add(turn);
                }
            }
        }
        return torque;
    }

    private static void dye(GameTestHelper helper, BlockPos at, ThrusterColor color) {
        helper.setBlock(at, helper.getBlockState(at).setValue(ThrusterBlock.COLOR, color));
    }

    /**
     * A balanced pair the centre of mass sits a little off: undyed, each thruster is far off its own line and turns
     * the grid, and the offset leaves a turn; dyed alike, they push from their middle, which is lined up, and do not.
     */
    @GameTest(template = TEMPLATE)
    public static void dyedPair_pushesFromItsMiddle(GameTestHelper helper) {
        ThrusterBlockEntity left = placeThruster(helper, LEFT, Direction.UP, 15);
        ThrusterBlockEntity right = placeThruster(helper, RIGHT, Direction.UP, 15);
        feed(helper, LEFT, ModGases.STELLANE, MOLES);
        feed(helper, RIGHT, ModGases.STELLANE, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            Vec3 undyed = pairTorque(helper, left, right, "undyed-pair");
            helper.assertTrue(undyed.length() > 1, "Undyed, the pair should turn the grid, turns " + undyed);
            dye(helper, LEFT, ThrusterColor.RED);
            dye(helper, RIGHT, ThrusterColor.RED);
            Vec3 dyed = pairTorque(helper, left, right, "dyed-pair");
            helper.assertTrue(dyed.lengthSqr() == 0, "Dyed alike, the pair should not turn the grid, turns " + dyed);
            helper.succeed();
        });
    }

    /** An idle member still holds its group's place, so its partner pushes from their middle alone. */
    @GameTest(template = TEMPLATE)
    public static void dyedPair_idleMemberKeepsThePlace(GameTestHelper helper) {
        ThrusterBlockEntity left = placeThruster(helper, LEFT, Direction.UP, 15);
        ThrusterBlockEntity right = placeThruster(helper, RIGHT, Direction.UP, 0);
        feed(helper, LEFT, ModGases.STELLANE, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            Vec3 alone = pairTorque(helper, left, right, "undyed-idle");
            helper.assertTrue(alone.length() > 1, "Undyed, the firing thruster should turn the grid, turns " + alone);
            dye(helper, LEFT, ThrusterColor.BLUE);
            dye(helper, RIGHT, ThrusterColor.BLUE);
            Vec3 grouped = pairTorque(helper, left, right, "dyed-idle");
            helper.assertTrue(grouped.lengthSqr() == 0,
                    "Dyed alike, the firing thruster should push from the pair's middle, turns " + grouped);
            dye(helper, RIGHT, ThrusterColor.GREEN);
            Vec3 split = pairTorque(helper, left, right, "dyed-idle");
            helper.assertTrue(split.length() > 1, "In different colours they should not group, turns " + split);
            helper.succeed();
        });
    }

    /**
     * A dyed group is lined up or not by its total push, as one thruster would be. A lift pair and a north and south
     * pair aimed straight up, held to their gimbals' edges so they push up and across each other, with the centre of
     * mass two blocks above the group and a little aside: the cross pushes cancel and the total is lined up, so the
     * group does not turn the grid. Judged one by one, the aimed pair would be far off the line and turn it.
     */
    @GameTest(template = TEMPLATE)
    public static void dyedGroup_judgedOnItsTotalPush(GameTestHelper helper) {
        BlockPos north = new BlockPos(3, 2, 2);
        BlockPos south = new BlockPos(3, 2, 4);
        List<ThrusterBlockEntity> group = List.of(
                placeThruster(helper, LEFT, Direction.DOWN, 15),
                placeThruster(helper, RIGHT, Direction.DOWN, 15),
                placeThruster(helper, north, Direction.NORTH, 0),
                placeThruster(helper, south, Direction.SOUTH, 0));
        for (BlockPos at : List.of(LEFT, RIGHT, north, south)) {
            feed(helper, at, ModGases.STELLANE, MOLES);
        }
        helper.runAfterDelay(BURN_TICKS, () -> {
            for (BlockPos at : List.of(LEFT, RIGHT, north, south)) {
                dye(helper, at, ThrusterColor.CYAN);
            }
            for (ThrusterBlockEntity aimed : List.of(group.get(2), group.get(3))) {
                aimed.physTickProgram().accept("thrust_vec 0 1 0", source(helper), helper.getLevel(),
                        aimed.getBlockPos());
            }
            Vec3 middle = Vec3.ZERO;
            for (ThrusterBlockEntity thruster : group) {
                middle = middle.add(Vec3.atCenterOf(thruster.getBlockPos()).scale(0.25));
            }
            Vec3 centreOfMass = middle.add(0.4, 2, 0);
            Vec3 torque = Vec3.ZERO;
            Vec3 push = Vec3.ZERO;
            for (int pass = 0; pass < 2; pass++) {
                torque = Vec3.ZERO;
                push = Vec3.ZERO;
                for (ThrusterBlockEntity thruster : group) {
                    RecordingPhysics physics = new RecordingPhysics(centreOfMass, Vec3.ZERO, 1).onGrid("cyan-group");
                    thruster.onGridPhysicsTick(physics);
                    for (Vec3 turn : physics.torques) {
                        torque = torque.add(turn);
                    }
                    for (Vec3[] force : physics.forces) {
                        push = push.add(force[1]);
                    }
                }
            }
            helper.assertTrue(push.y > 0 && Math.abs(push.z) < 1e-6,
                    "The aimed pair should push up and across each other, cancelling across, the group pushes " + push);
            helper.assertTrue(torque.lengthSqr() < 1e-12,
                    "Lined up by its total push, the group should not turn the grid, turns " + torque);
            helper.succeed();
        });
    }

    /** A dye paints a thruster and is used up; an axe scrapes the dye back off. */
    @GameTest(template = TEMPLATE)
    public static void dyeAndAxe_paintAndScrape(GameTestHelper helper) {
        placeThruster(helper, THRUSTER, Direction.UP, 0);
        Player player = helper.makeMockPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_DYE, 2));
        helper.useBlock(THRUSTER, player);
        helper.assertTrue(helper.getBlockState(THRUSTER).getValue(ThrusterBlock.COLOR) == ThrusterColor.RED,
                "A red dye should paint the thruster red");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "Dyeing should use one dye");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        helper.useBlock(THRUSTER, player);
        helper.assertTrue(helper.getBlockState(THRUSTER).getValue(ThrusterBlock.COLOR) == ThrusterColor.NONE,
                "An axe should scrape the dye off, the thruster is "
                        + helper.getBlockState(THRUSTER).getValue(ThrusterBlock.COLOR));
        helper.assertTrue(player.getMainHandItem().getDamageValue() == 1, "Scraping should wear the axe");
        helper.succeed();
    }

    /**
     * A thruster whose block is gone pushes nothing, though a grid mod may still step it: Sable keeps its own list of
     * what to step, which can outlive a block entity moved to another grid, and one that pushed on would turn its old
     * grid with the thrust it last had.
     */
    @GameTest(template = TEMPLATE)
    public static void removedThruster_pushesNothing(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.UP, 15);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            helper.assertTrue(step(helper, thruster, Vec3.ZERO).lengthSqr() > 0, "A live thruster should push");
            helper.setBlock(THRUSTER, Blocks.AIR);
            helper.assertTrue(thruster.isRemoved(), "Breaking the block should remove its block entity");
            Vec3 force = step(helper, thruster, Vec3.ZERO);
            helper.assertTrue(force.lengthSqr() == 0, "A removed thruster should push nothing, pushes " + force);
            helper.succeed();
        });
    }

    /**
     * A thruster left behind with no block under it, still in its chunk but no longer ticking, as blocks moved off a
     * grid can leave one, stops pushing within a few ticks.
     */
    @GameTest(template = TEMPLATE)
    public static void orphanedThruster_stopsPushing(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.UP, 15);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            helper.assertTrue(step(helper, thruster, Vec3.ZERO).lengthSqr() > 0, "A live thruster should push");
            // Clear the block under the block entity without telling it, so it stays but stops ticking.
            BlockPos at = helper.absolutePos(THRUSTER);
            LevelChunk chunk = helper.getLevel().getChunkAt(at);
            chunk.getSection(chunk.getSectionIndex(at.getY()))
                    .setBlockState(at.getX() & 15, at.getY() & 15, at.getZ() & 15, Blocks.AIR.defaultBlockState());
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(!thruster.isRemoved(), "The orphan should still be in its chunk, not removed");
                Vec3 force = step(helper, thruster, Vec3.ZERO);
                helper.assertTrue(force.lengthSqr() == 0, "An orphaned thruster should push nothing, pushes " + force);
                helper.succeed();
            });
        });
    }

    /** {@code thrust} in a program stands in for the signal: half pushes half, and the next tick burns half. */
    @GameTest(template = TEMPLATE)
    public static void programThrottle_pushesItsShareAndBurnsForIt(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 0);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            program(helper, thruster, "thrust 0.5");
            Vec3 force = step(helper, thruster, Vec3.ZERO);
            double half = ThrusterBlockEntity.maxThrust() / 2;
            helper.assertTrue(force.distanceTo(new Vec3(0, 0, -half)) < 1e-6,
                    "Half a throttle should push " + half + " northward, pushes " + force);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(thruster.burn() == 0.5f, "The tick after should burn for half, burns " + thruster.burn());
                helper.succeed();
            });
        });
    }

    /** However little it burns, a burning thruster shows the plume of a signal of 1. */
    @GameTest(template = TEMPLATE)
    public static void tinyBurn_stillShowsAPlume(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 0);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            program(helper, thruster, "thrust 0.01");
            helper.assertTrue(step(helper, thruster, Vec3.ZERO).lengthSqr() > 0,
                    "A hundredth of a throttle should still push");
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(thruster.burn() >= Math.round(32 / 15.0) / 32f,
                        "A tiny burn should show at least a signal of 1's plume, shows " + thruster.burn());
                helper.succeed();
            });
        });
    }

    /**
     * A program that fails in a step stops, and the next send of it starts it again but fails with the reason, so
     * the Serial Bus that sent it shows why. A program sent in its place has nothing to report.
     */
    @GameTest(template = TEMPLATE)
    public static void program_failureIsReportedByTheNextSend(GameTestHelper helper) {
        if (!Compat.isVSLoaded()) {
            helper.succeed();
            return;
        }
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 0);
        helper.runAfterDelay(1, () -> {
            String command = "thrust value_of(ship local_vel y)";
            program(helper, thruster, command);
            // A step with no velocity to read fails the ship words.
            step(helper, thruster, null);
            helper.assertTrue(!thruster.physTickProgram().isRunning(), "A failing program should stop");
            String reason = null;
            try {
                program(helper, thruster, command);
            } catch (IllegalStateException e) {
                reason = e.getMessage();
            }
            helper.assertTrue(reason != null && reason.startsWith("The phys tick program stopped"),
                    "Sending it again should report the failure, got " + reason);
            helper.assertTrue(thruster.physTickProgram().isRunning(), "and start it again all the same");
            program(helper, thruster, command);

            step(helper, thruster, null);
            program(helper, thruster, "thrust 1");
            helper.assertTrue(thruster.physTickProgram().isRunning(),
                    "Another program should replace a failed one without reporting it");
            helper.succeed();
        });
    }

    /**
     * A program whose block is on no grid has no steps to run in, so the next server tick stops it and hands the
     * throttle back to the signal, as when a thruster leaves its ship, without waiting for it to go stale.
     */
    @GameTest(template = TEMPLATE)
    public static void program_stopsOffAGrid(GameTestHelper helper) {
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 0);
        helper.runAfterDelay(1, () -> {
            program(helper, thruster, "thrust 1");
            step(helper, thruster, Vec3.ZERO);
            helper.assertTrue(thruster.throttle() == 1, "The program should set the throttle, is " + thruster.throttle());
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(!thruster.physTickProgram().isRunning(), "The program should have stopped");
                helper.assertTrue(thruster.throttle() == 0, "A stopped program should leave the signal's throttle, is "
                        + thruster.throttle());
                helper.succeed();
            });
        });
    }

    /** A step whose program runs no {@code thrust} goes by the signal; one that runs {@code thrust 0} does not. */
    @GameTest(template = TEMPLATE)
    public static void program_withoutThrustLeavesTheSignal(GameTestHelper helper) {
        if (!Compat.isVSLoaded()) {
            helper.succeed();
            return;
        }
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 15);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            program(helper, thruster, "if ship local_vel y > 0 thrust 0");
            helper.assertTrue(step(helper, thruster, new Vec3(0, 1, 0)).lengthSqr() == 0,
                    "Rising, thrust 0 should cut the signal");
            Vec3 falling = step(helper, thruster, new Vec3(0, -1, 0));
            helper.assertTrue(Math.abs(falling.z + ThrusterBlockEntity.maxThrust()) < 1e-6,
                    "Falling, with no thrust run, the full signal should push, pushes " + falling);
            helper.succeed();
        });
    }

    /** The ship words read the step itself, so a program can answer to the motion of every step. */
    @GameTest(template = TEMPLATE)
    public static void program_readsTheStepItRunsIn(GameTestHelper helper) {
        if (!Compat.isVSLoaded()) {
            helper.succeed();
            return;
        }
        ThrusterBlockEntity thruster = placeThruster(helper, THRUSTER, Direction.SOUTH, 0);
        feed(helper, THRUSTER, ModGases.STELLANE, MOLES);
        helper.runAfterDelay(BURN_TICKS, () -> {
            program(helper, thruster, "if ship local_vel y > 0 thrust 0 else thrust 1");
            helper.assertTrue(step(helper, thruster, new Vec3(0, 1, 0)).lengthSqr() == 0,
                    "Rising, the program should cut the throttle");
            Vec3 falling = step(helper, thruster, new Vec3(0, -1, 0));
            helper.assertTrue(Math.abs(falling.z + ThrusterBlockEntity.maxThrust()) < 1e-6,
                    "Falling, the program should open the throttle, pushes " + falling);
            helper.succeed();
        });
    }

    /** {@code on_phys_tick} is refused where there is no physics step to run in. */
    @GameTest(template = TEMPLATE)
    public static void onPhysTick_isRefusedInTheWorld(GameTestHelper helper) {
        placeThruster(helper, THRUSTER, Direction.SOUTH, 0);
        ScriptCommandFailure failure = ZPSScripts.get().tryRun("on_phys_tick command(thrust 1)", source(helper),
                helper.absolutePos(THRUSTER));
        helper.assertTrue(failure != null, "on_phys_tick should fail on a thruster in the world");
        ScriptCommandFailure outside = ZPSScripts.get().tryRun("thrust 0.5", source(helper),
                helper.absolutePos(THRUSTER));
        helper.assertTrue(outside != null, "thrust should fail outside on_phys_tick");
        helper.succeed();
    }

    /** Only executors meant for a program parse in one: anything else is refused before it can run. */
    @GameTest(template = TEMPLATE)
    public static void onPhysTick_refusesOtherExecutors(GameTestHelper helper) {
        placeThruster(helper, THRUSTER, Direction.SOUTH, 0);
        List<String> commands = new ArrayList<>(List.of("on_phys_tick command(set_redstone 15)",
                "on_phys_tick command(on_phys_tick command(thrust 1))"));
        if (Compat.isVSLoaded()) {
            commands.add("on_phys_tick command(if ship mass > 0 thrust 1 else set_redstone 0)");
        }
        for (String command : commands) {
            ScriptCommandFailure failure = ZPSScripts.get().tryRun(command, source(helper), helper.absolutePos(THRUSTER));
            helper.assertTrue(failure != null && failure.reason().contains("cannot be used inside on_phys_tick"),
                    "'" + command + "' should be refused inside on_phys_tick, got " + failure);
        }
        helper.succeed();
    }

    /** The thruster's page lists {@code on_phys_tick}, which is for any block that takes a program. */
    @GameTest(template = TEMPLATE)
    public static void thruster_isListedAsTakingPrograms(GameTestHelper helper) {
        helper.assertTrue(PhysTickProgrammableTarget.INSTANCE.listedBlocks().contains(ZPSMod.resource("thruster")),
                "The thruster should be listed for on_phys_tick, the list is "
                        + PhysTickProgrammableTarget.INSTANCE.listedBlocks());
        helper.succeed();
    }

    /** Records what is applied; unless given a turn, the grid's axes are the world's. */
    private static final class RecordingPhysics implements GridPhysics {
        private final Vec3 centreOfMass;
        private final Vec3 velocity;
        private final double mass;
        private final double scale;
        /** Turns the grid's axes into the world's. */
        private final Quaterniond rotation;
        /** Which grid this stands for, so steps of one fake grid group dyed thrusters together. */
        private Object gridId = "recording";
        final List<Vec3[]> forces = new ArrayList<>();
        final List<Vec3> torques = new ArrayList<>();

        RecordingPhysics(Vec3 centreOfMass, Vec3 velocity, double mass) {
            this(centreOfMass, velocity, mass, 1, new Quaterniond());
        }

        RecordingPhysics(Vec3 centreOfMass, Vec3 velocity, double mass, double scale) {
            this(centreOfMass, velocity, mass, scale, new Quaterniond());
        }

        RecordingPhysics(Vec3 centreOfMass, Vec3 velocity, double mass, Quaterniond rotation) {
            this(centreOfMass, velocity, mass, 1, rotation);
        }

        RecordingPhysics(Vec3 centreOfMass, Vec3 velocity, double mass, double scale, Quaterniond rotation) {
            this.rotation = rotation;
            this.centreOfMass = centreOfMass;
            this.velocity = velocity;
            this.mass = mass;
            this.scale = scale;
        }

        @Override
        public double scale() {
            return scale;
        }

        @Override
        public void applyForce(Vec3 point, Vec3 force) {
            forces.add(new Vec3[]{point, force});
        }

        @Override
        public void applyTorque(Vec3 torque) {
            torques.add(torque);
        }

        @Override
        public Vec3 linearVelocity() {
            return velocity;
        }

        @Override
        public Vec3 angularVelocity() {
            return Vec3.ZERO;
        }

        @Override
        public Vec3 position() {
            return centreOfMass;
        }

        @Override
        public double mass() {
            return mass;
        }

        @Override
        public Vec3 centreOfMass() {
            return centreOfMass;
        }

        @Override
        public Vec3 toWorldDirection(Vec3 direction) {
            return turn(rotation, direction);
        }

        @Override
        public Vec3 toGridDirection(Vec3 direction) {
            return turn(rotation.conjugate(new Quaterniond()), direction);
        }

        RecordingPhysics onGrid(Object id) {
            gridId = id;
            return this;
        }

        @Override
        public Object gridId() {
            return gridId;
        }

        /** Turned about the centre of mass, which is where the grid is in the world. */
        @Override
        public Vec3 toWorldPosition(Vec3 position) {
            return centreOfMass.add(toWorldDirection(position.subtract(centreOfMass)));
        }

        @Override
        public Vec3 toGridPosition(Vec3 position) {
            return centreOfMass.add(toGridDirection(position.subtract(centreOfMass)));
        }

        private static Vec3 turn(Quaterniond rotation, Vec3 direction) {
            Vector3d turned = rotation.transform(new Vector3d(direction.x, direction.y, direction.z));
            return new Vec3(turned.x, turned.y, turned.z);
        }
    }
}
