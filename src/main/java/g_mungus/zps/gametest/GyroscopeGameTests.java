package g_mungus.zps.gametest;

import g_mungus.zps.ZPSMod;
import g_mungus.zps.block.GyroscopeAxis;
import g_mungus.zps.block.GyroscopeBlock;
import g_mungus.zps.block.GyroscopeInput;
import g_mungus.zps.block.ModBlocks;
import g_mungus.zps.block.cableNetwork.DenseCableSeparatorBlock;
import g_mungus.zps.block.cableNetwork.TransformerBlock;
import g_mungus.zps.block.cableNetwork.core.Channels;
import g_mungus.zps.blockentity.GyroscopeBlockEntity;
import g_mungus.munguscript.language.builtin.BuiltInTypes;
import g_mungus.zps.commands.api_impl.ZPSScripts;
import g_mungus.zps.compat.GridPhysics;
import g_mungus.zps.config.ZPSConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Gyroscope: sneaking with an empty hand on a face cycles it through no input and the two input sets, the faces
 * of a set sharing its channels at the strongest; each channel of an input turns the ship about the
 * axis set for it, at the set torque for a full signal; a phys tick program's {@code torque} stands in for redstone;
 * and the torque is paid for in FE, no more of it than the FE held pays for.
 */
@GameTestHolder(ZPSMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class GyroscopeGameTests {

    private static final String TEMPLATE = "gametest/flat_7x4x7";
    private static final BlockPos GYROSCOPE = new BlockPos(3, 2, 3);

    private static GyroscopeBlockEntity placeGyroscope(GameTestHelper helper) {
        helper.setBlock(GYROSCOPE, ModBlocks.GYROSCOPE.get().defaultBlockState());
        return gyroscopeAt(helper);
    }

    /** Places a Gyroscope and runs {@code then} once it has ticked, so its physics steps count it as live. */
    private static void withGyroscope(GameTestHelper helper, Runnable then) {
        placeGyroscope(helper);
        helper.runAfterDelay(1, then);
    }

    private static GyroscopeBlockEntity gyroscopeAt(GameTestHelper helper) {
        if (!(helper.getBlockEntity(GYROSCOPE) instanceof GyroscopeBlockEntity gyroscope)) {
            helper.fail("No gyroscope block entity at " + GYROSCOPE);
            throw new IllegalStateException();
        }
        return gyroscope;
    }

    /** Sneaks and uses an empty hand on {@code face} of the Gyroscope. */
    private static void sneakUse(GameTestHelper helper, Direction face) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        BlockPos absolute = helper.absolutePos(GYROSCOPE);
        helper.useBlock(GYROSCOPE, player, new BlockHitResult(Vec3.atCenterOf(absolute).relative(face, 0.5), face,
                absolute, false));
    }

    /**
     * Sneaking with an empty hand cycles the face used through no input, the first set and the second, and back to
     * none; no other face changes.
     */
    @GameTest(template = TEMPLATE)
    public static void gyroscope_inputsCycleOnTheFaceUsed(GameTestHelper helper) {
        placeGyroscope(helper);
        for (GyroscopeInput expected : List.of(GyroscopeInput.FIRST, GyroscopeInput.SECOND, GyroscopeInput.NONE)) {
            sneakUse(helper, Direction.DOWN);
            BlockState state = helper.getBlockState(GYROSCOPE);
            for (Direction face : Direction.values()) {
                GyroscopeInput input = GyroscopeBlock.input(state, face);
                GyroscopeInput wanted = face == Direction.DOWN ? expected : GyroscopeInput.NONE;
                helper.assertTrue(input == wanted, "The " + face + " face should be " + wanted + ", is " + input);
            }
        }
        helper.succeed();
    }

    /**
     * Faces in one set share its channels, each taking the strongest of them; a face in the other set feeds only that
     * set's channels.
     */
    @GameTest(template = TEMPLATE)
    public static void gyroscope_facesInASetTakeTheStrongest(GameTestHelper helper) {
        placeGyroscope(helper);
        helper.setBlock(GYROSCOPE, helper.getBlockState(GYROSCOPE)
                .setValue(GyroscopeBlock.INPUTS.get(Direction.NORTH), GyroscopeInput.FIRST)
                .setValue(GyroscopeBlock.INPUTS.get(Direction.SOUTH), GyroscopeInput.FIRST)
                .setValue(GyroscopeBlock.INPUTS.get(Direction.EAST), GyroscopeInput.SECOND));
        GyroscopeBlockEntity gyroscope = gyroscopeAt(helper);
        byte[] mapping = gyroscope.mapping();
        mapping[GyroscopeBlockEntity.mappingIndex(GyroscopeInput.FIRST, Channels.QUAD_1)] =
                (byte) GyroscopeAxis.POS_X.ordinal();
        mapping[GyroscopeBlockEntity.mappingIndex(GyroscopeInput.SECOND, Channels.QUAD_1)] =
                (byte) GyroscopeAxis.POS_Z.ordinal();
        gyroscope.setSettings(150, mapping);
        gyroscope.receiveSignal(5, Channels.faceQuad(Direction.NORTH, Channels.QUAD_1));
        gyroscope.receiveSignal(12, Channels.faceQuad(Direction.SOUTH, Channels.QUAD_1));
        gyroscope.receiveSignal(3, Channels.faceQuad(Direction.EAST, Channels.QUAD_1));
        // A face with no input is not heard, whatever reaches it.
        gyroscope.receiveSignal(15, Channels.faceQuad(Direction.WEST, Channels.QUAD_1));
        helper.runAfterDelay(1, () -> {
            Vec3 torque = gyroscope.redstoneTorque();
            Vec3 expected = new Vec3(150 * 12 / 15.0, 0, 150 * 3 / 15.0);
            helper.assertTrue(torque.distanceTo(expected) < 1e-9,
                    "Set 1 should take its stronger face (12) about +X and set 2 its own (3) about +Z: expected "
                            + expected + ", asks for " + torque);
            helper.succeed();
        });
    }

    /** gyro_in_1 to 4 read input set 1's channels and gyro_in_5 to 8 set 2's, each its strongest face. */
    @GameTest(template = TEMPLATE)
    public static void gyroscope_inputGettersReadEachChannel(GameTestHelper helper) {
        placeGyroscope(helper);
        helper.setBlock(GYROSCOPE, helper.getBlockState(GYROSCOPE)
                .setValue(GyroscopeBlock.INPUTS.get(Direction.NORTH), GyroscopeInput.FIRST)
                .setValue(GyroscopeBlock.INPUTS.get(Direction.SOUTH), GyroscopeInput.FIRST)
                .setValue(GyroscopeBlock.INPUTS.get(Direction.EAST), GyroscopeInput.SECOND));
        GyroscopeBlockEntity gyroscope = gyroscopeAt(helper);
        gyroscope.receiveSignal(5, Channels.faceQuad(Direction.NORTH, Channels.QUAD_1));
        gyroscope.receiveSignal(12, Channels.faceQuad(Direction.SOUTH, Channels.QUAD_1));
        gyroscope.receiveSignal(7, Channels.faceQuad(Direction.NORTH, Channels.QUAD_3));
        gyroscope.receiveSignal(3, Channels.faceQuad(Direction.EAST, Channels.QUAD_2));
        gyroscope.receiveSignal(15, Channels.faceQuad(Direction.EAST, Channels.QUAD_4));
        // A face with no input is not heard.
        gyroscope.receiveSignal(9, Channels.faceQuad(Direction.WEST, Channels.QUAD_2));
        int[] expected = {12, 0, 7, 0, 0, 3, 0, 15};
        BlockPos target = helper.absolutePos(GYROSCOPE);
        for (int i = 0; i < expected.length; i++) {
            String getter = "gyro_in_" + (i + 1);
            Integer read = ZPSScripts.get().evaluate(getter, BuiltInTypes.INT, source(helper), target);
            helper.assertTrue(read != null && read == expected[i],
                    getter + " should read " + expected[i] + ", reads " + read);
        }
        helper.succeed();
    }

    /**
     * A dense cable into an input on the bottom: each lever lights one channel of it, four levers four channels; a
     * channel set to +Y at full signal asks for the set torque about +Y.
     */
    @GameTest(template = TEMPLATE)
    public static void gyroscope_denseChannelsAskForTorqueAboutTheirAxes(GameTestHelper helper) {
        withGyroscope(helper, () -> denseChannelsAskForTorque(helper));
    }

    private static void denseChannelsAskForTorque(GameTestHelper helper) {
        sneakUse(helper, Direction.DOWN);
        GyroscopeBlockEntity gyroscope = gyroscopeAt(helper);

        // A separator under the gyroscope, its dense side up, with a converter on each other side and a lever on each.
        BlockPos separator = GYROSCOPE.below();
        helper.setBlock(separator, ModBlocks.DENSE_CABLE_SEPARATOR.get().defaultBlockState()
                .setValue(DenseCableSeparatorBlock.FACING, Direction.UP));
        List<Direction> sides = List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);
        for (Direction side : sides) {
            helper.setBlock(separator.relative(side), ModBlocks.REDSTONE_CONVERTER.get().defaultBlockState()
                    .setValue(TransformerBlock.FACING, side));
        }

        Set<Integer> lit = new HashSet<>();
        int litQuad = -1;
        for (Direction side : sides) {
            lever(helper, separator.relative(side, 2), side, true);
            List<Integer> on = new ArrayList<>();
            for (int quad = Channels.QUAD_1; quad <= Channels.QUAD_4; quad++) {
                if (gyroscope.heard(Direction.DOWN, quad) == 15) {
                    on.add(quad);
                }
            }
            helper.assertTrue(on.size() == 1, "The " + side + " lever should light one channel, lights " + on);
            lit.add(on.getFirst());
            litQuad = on.getFirst();
            lever(helper, separator.relative(side, 2), side, false);
        }
        helper.assertTrue(lit.size() == 4, "The four levers should light the four channels, light " + lit);

        // The last lever on again, its channel set to +Y.
        Direction lastSide = sides.getLast();
        lever(helper, separator.relative(lastSide, 2), lastSide, true);
        byte[] mapping = gyroscope.mapping();
        mapping[GyroscopeBlockEntity.mappingIndex(GyroscopeInput.FIRST, litQuad)] = (byte) GyroscopeAxis.POS_Y.ordinal();
        gyroscope.setSettings(250, mapping);
        helper.runAfterDelay(1, () -> {
            Vec3 torque = gyroscope.redstoneTorque();
            helper.assertTrue(torque.distanceTo(new Vec3(0, 250, 0)) < 1e-9,
                    "A full signal on a +Y channel should ask for 250 about +Y, asks for " + torque);
            helper.succeed();
        });
    }

    private static void lever(GameTestHelper helper, BlockPos at, Direction facing, boolean on) {
        helper.setBlock(at, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.WALL)
                .setValue(LeverBlock.FACING, facing)
                .setValue(LeverBlock.POWERED, on));
    }

    private static CommandSourceStack source(GameTestHelper helper) {
        return helper.getLevel().getServer().createCommandSourceStack().withLevel(helper.getLevel());
    }

    private static void charge(GameTestHelper helper, int fe) {
        IEnergyStorage energy = gyroscopeAt(helper).getEnergyStorage(null);
        int taken = 0;
        while (taken < fe) {
            int now = energy.receiveEnergy(fe - taken, false);
            if (now <= 0) {
                break;
            }
            taken += now;
        }
        helper.assertTrue(taken == fe, "It should take " + fe + " FE, took " + taken);
    }

    /**
     * {@code torque} turns the ship by its share of the set torque in the ship's
     * axes, and the next tick pays for it in FE.
     */
    @GameTest(template = TEMPLATE)
    public static void gyroscope_scriptTorqueTurnsTheShipAndCostsFe(GameTestHelper helper) {
        withGyroscope(helper, () -> scriptTorqueTurnsTheShip(helper));
    }

    private static void scriptTorqueTurnsTheShip(GameTestHelper helper) {
        GyroscopeBlockEntity gyroscope = gyroscopeAt(helper);
        gyroscope.setSettings(200, gyroscope.mapping());
        charge(helper, 10_000);
        helper.runAfterDelay(1, () -> {
            program(helper, gyroscope, "torque 0 0.5 0");
            int before = gyroscope.energyStored();
            Vec3 torque = step(gyroscope);
            helper.assertTrue(torque.distanceTo(new Vec3(0, 100, 0)) < 1e-9,
                    "Half of 200 about +Y should turn the ship by (0, 100, 0), turns it by " + torque);
            helper.runAfterDelay(1, () -> {
                int expected = (int) Math.floor(100 * ZPSConfig.gyroscopeFePerTorque());
                int paid = before - gyroscope.energyStored();
                helper.assertTrue(paid == expected, "100 N·m for a tick should cost " + expected + " FE, cost " + paid);
                helper.succeed();
            });
        });
    }

    /** Clients are shown the torque the steps applied, in sixteenths of the maximum, for the wheel to spin by. */
    @GameTest(template = TEMPLATE)
    public static void gyroscope_clientsAreShownTheAppliedTorque(GameTestHelper helper) {
        withGyroscope(helper, () -> {
            GyroscopeBlockEntity gyroscope = gyroscopeAt(helper);
            gyroscope.setSettings(200, gyroscope.mapping());
            charge(helper, 10_000);
            helper.runAfterDelay(1, () -> {
                program(helper, gyroscope, "torque 0 0.5 -0.25");
                step(gyroscope);
                helper.runAfterDelay(1, () -> {
                    byte[] shown = gyroscope.getUpdateTag(helper.getLevel().registryAccess()).getByteArray("ShownTorque");
                    helper.assertTrue(Arrays.equals(shown, new byte[]{0, 8, -4}),
                            "Half of the maximum about +Y and a quarter about -Z should show as [0, 8, -4], shows "
                                    + Arrays.toString(shown));
                    helper.runAfterDelay(1, () -> {
                        byte[] idle = gyroscope.getUpdateTag(helper.getLevel().registryAccess())
                                .getByteArray("ShownTorque");
                        helper.assertTrue(Arrays.equals(idle, new byte[3]),
                                "A tick with no steps and no redstone should show no torque, shows "
                                        + Arrays.toString(idle));
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Off a ship, with no physics step to apply it, the torque redstone asks for is shown all the same, as far as the
     * FE held would pay for it, and costs nothing.
     */
    @GameTest(template = TEMPLATE)
    public static void gyroscope_offAShipShowsTheRedstoneTorque(GameTestHelper helper) {
        placeGyroscope(helper);
        helper.setBlock(GYROSCOPE, helper.getBlockState(GYROSCOPE)
                .setValue(GyroscopeBlock.INPUTS.get(Direction.NORTH), GyroscopeInput.FIRST));
        GyroscopeBlockEntity gyroscope = gyroscopeAt(helper);
        byte[] mapping = gyroscope.mapping();
        mapping[GyroscopeBlockEntity.mappingIndex(GyroscopeInput.FIRST, Channels.QUAD_1)] =
                (byte) GyroscopeAxis.POS_X.ordinal();
        gyroscope.setSettings(200, mapping);
        gyroscope.receiveSignal(15, Channels.faceQuad(Direction.NORTH, Channels.QUAD_1));
        helper.runAfterDelay(2, () -> {
            byte[] unpowered = shownTorque(helper, gyroscope);
            helper.assertTrue(Arrays.equals(unpowered, new byte[3]),
                    "With no FE it should show no torque, shows " + Arrays.toString(unpowered));
            // Pays for 50 N·m of the 200 asked for.
            charge(helper, (int) Math.ceil(50 * ZPSConfig.gyroscopeFePerTorque()));
            int charged = gyroscope.energyStored();
            helper.runAfterDelay(2, () -> {
                byte[] shown = shownTorque(helper, gyroscope);
                helper.assertTrue(Arrays.equals(shown, new byte[]{4, 0, 0}),
                        "50 N·m of 200 about +X should show as [4, 0, 0], shows " + Arrays.toString(shown));
                helper.assertTrue(gyroscope.energyStored() == charged,
                        "Shown torque should cost nothing, used " + (charged - gyroscope.energyStored()) + " FE");
                helper.succeed();
            });
        });
    }

    private static byte[] shownTorque(GameTestHelper helper, GyroscopeBlockEntity gyroscope) {
        return gyroscope.getUpdateTag(helper.getLevel().registryAccess()).getByteArray("ShownTorque");
    }

    /** No more torque than the FE held pays for in a tick, and none at all without FE. */
    @GameTest(template = TEMPLATE)
    public static void gyroscope_torqueIsLimitedByFe(GameTestHelper helper) {
        withGyroscope(helper, () -> torqueIsLimitedByFe(helper));
    }

    private static void torqueIsLimitedByFe(GameTestHelper helper) {
        GyroscopeBlockEntity gyroscope = gyroscopeAt(helper);
        gyroscope.setSettings(1_000_000, gyroscope.mapping());
        helper.runAfterDelay(1, () -> {
            program(helper, gyroscope, "torque 1 0 0");
            helper.assertTrue(step(gyroscope).equals(Vec3.ZERO), "With no FE it should not turn the ship");
            charge(helper, 100);
            helper.runAfterDelay(1, () -> {
                // Sent again, as a script sends it every tick: off a ship, a program stops on the next tick.
                program(helper, gyroscope, "torque 1 0 0");
                double affordable = 100 / ZPSConfig.gyroscopeFePerTorque();
                Vec3 torque = step(gyroscope);
                helper.assertTrue(Math.abs(torque.x - affordable) < 1e-6 && torque.y == 0 && torque.z == 0,
                        "100 FE should pay for " + affordable + " about +X, turns by " + torque);
                helper.succeed();
            });
        });
    }

    private static void program(GameTestHelper helper, GyroscopeBlockEntity gyroscope, String command) {
        gyroscope.physTickProgram().accept(command, source(helper), helper.getLevel(), gyroscope.getBlockPos());
    }

    /** One physics step of the gyroscope's grid; the torque it turned it by. */
    private static Vec3 step(GyroscopeBlockEntity gyroscope) {
        RecordingPhysics physics = new RecordingPhysics();
        gyroscope.onGridPhysicsTick(physics);
        return physics.torque;
    }

    private static final class RecordingPhysics implements GridPhysics {
        Vec3 torque = Vec3.ZERO;

        @Override
        public void applyForce(Vec3 point, Vec3 force) {
        }

        @Override
        public void applyTorque(Vec3 torque) {
            this.torque = this.torque.add(torque);
        }

        @Override
        public Vec3 linearVelocity() {
            return Vec3.ZERO;
        }

        @Override
        public Vec3 angularVelocity() {
            return Vec3.ZERO;
        }

        @Override
        public Vec3 position() {
            return Vec3.ZERO;
        }

        @Override
        public double mass() {
            return 8;
        }

        @Override
        public Vec3 centreOfMass() {
            return Vec3.ZERO;
        }

        @Override
        public Vec3 toWorldDirection(Vec3 direction) {
            return direction;
        }

        @Override
        public Vec3 toGridDirection(Vec3 direction) {
            return direction;
        }

        @Override
        public Vec3 toWorldPosition(Vec3 position) {
            return position;
        }

        @Override
        public Vec3 toGridPosition(Vec3 position) {
            return position;
        }

        @Override
        public Object gridId() {
            return "gyroscope";
        }
    }
}
