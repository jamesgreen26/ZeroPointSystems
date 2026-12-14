package g_mungus.zps.gametest;

import g_mungus.zps.ZPSMod;
import g_mungus.zps.block.ModBlocks;
import g_mungus.zps.block.cableNetwork.ControllerInteraction;
import g_mungus.zps.block.cableNetwork.OctoControllerBlock;
import g_mungus.zps.block.cableNetwork.core.Channels;
import g_mungus.zps.blockentity.ControllerBindings;
import g_mungus.zps.blockentity.OctoControllerBlockEntity;
import g_mungus.zps.networking.ControllerInputC2SPacket;
import io.netty.buffer.Unpooled;
import g_mungus.zps.entity.ControllerSeatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;

/**
 * Riding an Octo-Controller: the screen lights while someone is on it, sneaking gets them off, and
 * the rider's input sets each output's strength.
 */
@GameTestHolder(ZPSMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class ControllerGameTests {

    /**
     * A mock player standing in this test. Made at the world origin, a rider's first tick would
     * otherwise pick up items from a box stretched between there and its vehicle, which on 1.20.1's
     * layout crosses other tests.
     */
    private static Player mockRider(GameTestHelper helper) {
        Player player = helper.makeMockSurvivalPlayer();
        player.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(0.5, 1, 0.5)));
        return player;
    }

    private static final String TEMPLATE = "gametest/flat_7x4x7";
    private static final BlockPos CONTROLLER = new BlockPos(3, 2, 3);

    private static Player board(GameTestHelper helper) {
        return board(helper, CONTROLLER, Direction.NORTH);
    }

    private static Player board(GameTestHelper helper, BlockPos pos, Direction facing) {
        BlockState state = ModBlocks.OCTO_CONTROLLER.get().defaultBlockState()
                .setValue(OctoControllerBlock.FACING, facing);
        helper.setBlock(pos, state);
        Player player = mockRider(helper);
        if (!(helper.getBlockEntity(pos) instanceof OctoControllerBlockEntity controller)) {
            helper.fail("No controller block entity");
            return player;
        }
        controller.startRiding(player, false, helper.absolutePos(pos), state, helper.getLevel());
        if (!(player.getVehicle() instanceof ControllerSeatEntity)) {
            helper.fail("Using the controller should put the player on its seat");
        }
        return player;
    }

    private static boolean active(GameTestHelper helper) {
        return helper.getBlockState(CONTROLLER).getValue(ControllerInteraction.ACTIVE);
    }

    @GameTest(template = TEMPLATE)
    public static void theScreenLightsWhileRiddenAndGoesDarkAfter(GameTestHelper helper) {
        Player player = board(helper);
        helper.runAfterDelay(2, () -> {
            if (!active(helper)) {
                helper.fail("The controller should light up once someone is riding it");
            }
            player.stopRiding();
            helper.runAfterDelay(2, () -> {
                if (active(helper)) {
                    helper.fail("The controller should go dark once its rider gets off");
                }
                helper.succeed();
            });
        });
    }

    @GameTest(template = TEMPLATE)
    /**
     * The server sees sneaking only when it is not one of the controller's keys: the rider's client
     * shadows a bound one and never reports it. So any sneak that arrives gets the rider off.
     */
    public static void sneakingGetsTheRiderOff(GameTestHelper helper) {
        Player player = board(helper);
        helper.runAfterDelay(2, () -> {
            player.setShiftKeyDown(true);
            player.rideTick();
            if (player.getVehicle() instanceof ControllerSeatEntity) {
                helper.fail("Sneaking should take the rider off a controller");
                return;
            }
            helper.runAfterDelay(2, () -> {
                if (active(helper)) {
                    helper.fail("The controller should go dark once its rider sneaks off");
                }
                helper.succeed();
            });
        });
    }

    @GameTest(template = TEMPLATE)
    public static void removingTheSeatPutsTheControllerOut(GameTestHelper helper) {
        Player player = board(helper);
        helper.runAfterDelay(2, () -> {
            if (!(player.getVehicle() instanceof ControllerSeatEntity seat)) {
                helper.fail("The player should still be on the seat");
                return;
            }
            seat.discard();
            if (active(helper)) {
                helper.fail("A seat taken away under its rider should leave the controller dark");
            }
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void theSeatIsInTheControllerAndTheRiderStandsInFront(GameTestHelper helper) {
        Player player = board(helper);
        helper.runAfterDelay(2, () -> {
            if (!(player.getVehicle() instanceof ControllerSeatEntity seat)) {
                helper.fail("The player should still be on the seat");
                return;
            }
            if (!seat.blockPosition().equals(helper.absolutePos(CONTROLLER))) {
                helper.fail("The seat should be inside the controller's block, was at " + seat.blockPosition());
            }
            Vec3 feet = helper.absoluteVec(Vec3.atBottomCenterOf(CONTROLLER.north()));
            if (player.position().distanceTo(feet) > 1.0e-6) {
                helper.fail("The rider should stand on the floor in front of the controller at " + feet
                        + ", was at " + player.position());
            }
            helper.succeed();
        });
    }

    /** Two controllers facing each other across one cell: each seat stays with its own controller. */
    @GameTest(template = TEMPLATE)
    public static void controllersSharingAFrontCellKeepTheirOwnSeats(GameTestHelper helper) {
        BlockPos facingIt = CONTROLLER.north(2);
        Player first = board(helper, CONTROLLER, Direction.NORTH);
        Player second = board(helper, facingIt, Direction.SOUTH);
        helper.runAfterDelay(2, () -> {
            if (!(first.getVehicle() instanceof ControllerSeatEntity firstSeat)
                    || !(second.getVehicle() instanceof ControllerSeatEntity secondSeat)) {
                helper.fail("Both players should still be on their seats");
                return;
            }
            if (firstSeat.blockEntity != helper.getBlockEntity(CONTROLLER)
                    || secondSeat.blockEntity != helper.getBlockEntity(facingIt)) {
                helper.fail("Each seat should belong to the controller it was spawned by");
            }
            helper.succeed();
        });
    }

    /** Every strength 0-15 on every one of a Dodeca-Controller's twelve channels survives the trip to the server. */
    @GameTest(template = TEMPLATE)
    public static void theInputPacketCarriesEveryStrength(GameTestHelper helper) {
        for (int offset = 0; offset < 16; offset++) {
            int[] strengths = new int[12];
            for (int i = 0; i < strengths.length; i++) {
                strengths[i] = (i + offset) % 16;
            }
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            ControllerInputC2SPacket.encode(ControllerInputC2SPacket.of(strengths), buf);
            int[] received = ControllerInputC2SPacket.decode(buf).strengths(strengths.length);
            if (!Arrays.equals(strengths, received)) {
                helper.fail("Sent " + Arrays.toString(strengths) + ", received " + Arrays.toString(received));
                return;
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void inputStrengthsDriveTheOutputsUntilTheRiderLeaves(GameTestHelper helper) {
        Player player = board(helper);
        helper.runAfterDelay(2, () -> {
            if (!(player.getVehicle() instanceof ControllerSeatEntity seat) || seat.blockEntity == null) {
                helper.fail("The player should still be on the seat");
                return;
            }
            int[] strengths = {15, 0, 7, 1, 0, 12, 0, 3};
            seat.blockEntity.setSignals(ControllerInputC2SPacket.of(strengths).strengths(8));
            for (int i = 0; i < strengths.length; i++) {
                int actual = seat.blockEntity.getCurrentSuppliedSignal(Channels.OCT_A + i);
                if (actual != strengths[i]) {
                    helper.fail("Channel " + i + " should output " + strengths[i] + ", was " + actual);
                    return;
                }
            }
            player.stopRiding();
            helper.runAfterDelay(2, () -> {
                for (int i = 0; i < strengths.length; i++) {
                    if (seat.blockEntity.getCurrentSuppliedSignal(Channels.OCT_A + i) != 0) {
                        helper.fail("Channel " + i + " should go off once the rider leaves");
                        return;
                    }
                }
                helper.succeed();
            });
        });
    }

    /** Keys keep their old codes, so saved bindings still read; a trigger has no negative direction. */
    @GameTest(template = TEMPLATE)
    public static void bindingsCoverKeysButtonsAndAxisDirections(GameTestHelper helper) {
        int w = 87;
        int leftStickUp = ControllerBindings.gamepadAxis(1, true);
        int leftTrigger = ControllerBindings.gamepadAxis(ControllerBindings.FIRST_TRIGGER_AXIS, false);
        int leftTriggerNegative = ControllerBindings.gamepadAxis(ControllerBindings.FIRST_TRIGGER_AXIS, true);
        if (!ControllerBindings.isKey(w) || ControllerBindings.isGamepad(w)) helper.fail("W should be a key");
        if (!ControllerBindings.isGamepadButton(ControllerBindings.gamepadButton(0))) helper.fail("A should be a button");
        if (!ControllerBindings.isGamepadAxis(leftStickUp) || ControllerBindings.axis(leftStickUp) != 1
                || !ControllerBindings.isNegative(leftStickUp)) helper.fail("Left stick up should be axis 1, negative");
        if (!ControllerBindings.isValid(leftTrigger)) helper.fail("A pulled trigger should be bindable");
        if (ControllerBindings.isValid(leftTriggerNegative)) helper.fail("A trigger has no negative direction");
        if (ControllerBindings.isValid(ControllerBindings.LAST_KEY + 1)) helper.fail("Past the last key is not a binding");
        helper.succeed();
    }
}
