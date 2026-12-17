package g_mungus.zps.gametest;

import g_mungus.zps.ZPSMod;
import g_mungus.zps.commands.api.ZPSScriptTypes;
import g_mungus.zps.commands.api_impl.ZPSScripts;
import g_mungus.zps.compat.Compat;
import g_mungus.zps.compat.GridPhysics;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;

/** The {@code ship} script words on a Sable sublevel, read on the server tick. */
@GameTestHolder(ZPSMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class ShipScriptsSableGameTests {

    private static final String TEMPLATE = "gametest/flat_11x9x11";
    /** Ticks the torque spins the sublevel up for, then ticks it coasts before it is read. */
    private static final int SPIN_TICKS = 10;
    private static final int READ_TICK = 16;

    /**
     * On a sublevel tipped onto its side and spinning, {@code ship ang_vel} read on the server tick is about the
     * world's axes and {@code ship local_ang_vel} about the sublevel's, as the physics step reads them; Sable's own
     * figure is about the sublevel's axes, which only agrees with the world's while it is untipped.
     */
    @GameTest(template = TEMPLATE, batch = "shipScriptsSable_angVel", skyAccess = true, timeoutTicks = 200)
    public static void angularVelocity_isAboutTheWorldsAxes(GameTestHelper helper) {
        if (!Compat.isSableLoaded()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        List<BlockPos> blocks = new ArrayList<>();
        for (int x = 4; x <= 6; x++) {
            for (int z = 4; z <= 6; z++) {
                BlockPos pos = new BlockPos(x, 3, z);
                helper.setBlock(pos, Blocks.STONE);
                blocks.add(helper.absolutePos(pos));
            }
        }
        BlockPos min = helper.absolutePos(new BlockPos(4, 3, 4));
        BlockPos max = helper.absolutePos(new BlockPos(6, 3, 6));
        SableBeamRig[] rig = {null};
        int[] tick = {-3};
        helper.onEachTick(() -> {
            int at = tick[0]++;
            if (at == -1) {
                // On its side: the sublevel's up is the world's north or south.
                rig[0] = SableBeamRig.assemble(level, min, max, blocks, new Quaterniond().rotateX(Math.PI / 2),
                        new Vector3d(min.getX() + 1.5, min.getY() + 40, min.getZ() + 1.5));
                // About the plate's normal, an axis it spins about steadily.
                SableGridPhysicsProbe.everySubstep(rig[0], physics -> physics.applyTorque(new Vec3(0, 60, 0)));
                SableGridPhysicsProbe.setPhysicsPaused(level, false);
                return;
            }
            if (at == SPIN_TICKS) {
                SableGridPhysicsProbe.stop();
            }
            if (at != READ_TICK) {
                return;
            }
            GridPhysics physics = SableGridPhysicsProbe.physicsOf(rig[0]);
            Vec3 expectedWorld = physics.angularVelocity();
            Vec3 expectedLocal = physics.toGridDirection(expectedWorld);
            BlockPos onShip = rig[0].blocksLeft().getFirst();
            CommandSourceStack source = level.getServer().createCommandSourceStack().withLevel(level);
            Vec3 world = ZPSScripts.get().evaluate("ship ang_vel", ZPSScriptTypes.VEC_DIR, source, onShip);
            Vec3 local = ZPSScripts.get().evaluate("ship local_ang_vel", ZPSScriptTypes.VEC_DIR, source, onShip);
            SableGridPhysicsProbe.setPhysicsPaused(level, true);
            rig[0].remove();

            helper.assertTrue(expectedWorld.length() > 0.5,
                    "The torque should have spun the sublevel up, it turns at " + expectedWorld);
            helper.assertTrue(Math.abs(expectedWorld.y) < 0.1 * expectedWorld.length(),
                    "Tipped on its side, the sublevel should not turn about the world's up, turns about "
                            + expectedWorld);
            assertClose(helper, "ship ang_vel", world, expectedWorld);
            assertClose(helper, "ship local_ang_vel", local, expectedLocal);
            helper.succeed();
        });
    }

    /** Within a tenth of the expected speed, which leaves room for the tick's average against the step's figure. */
    private static void assertClose(GameTestHelper helper, String word, Vec3 read, Vec3 expected) {
        helper.assertTrue(read != null && read.distanceTo(expected) < 0.1 * expected.length(),
                word + " should read about " + expected + " as the physics step does, reads " + read);
    }
}
