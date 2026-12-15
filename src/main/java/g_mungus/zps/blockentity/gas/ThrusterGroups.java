package g_mungus.zps.blockentity.gas;

import g_mungus.zps.ZPSMod;
import g_mungus.zps.block.gas.ThrusterColor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dyed thrusters on one ship push as one: every thruster of a colour pushes as if it sat at the mean position of
 * all of them, so a group balanced about the centre of mass is lined up with it however it is throttled or fed.
 * <p>
 * Kept from the physics steps themselves, which may run off the server thread: each step a live member notes its
 * position under its ship and colour, and reads back the group's mean. A member not noted for {@link #STALE_TICKS}
 * game ticks, one broken, moved off the ship or redyed, has left. Nothing is saved; the groups fill again in the
 * first steps after a load.
 */
@Mod.EventBusSubscriber(modid = ZPSMod.MOD_ID)
public final class ThrusterGroups {

    /** Game ticks a member may go unnoted before it counts as gone. */
    static final int STALE_TICKS = 3;
    /** Game ticks between sweeps for groups whose members have all gone. */
    private static final int SWEEP_TICKS = 200;

    private static final Map<Key, Group> GROUPS = new ConcurrentHashMap<>();
    private static volatile long lastSweep = Long.MIN_VALUE;

    private ThrusterGroups() {
    }

    /** A group: one ship, as its grid mod names it, and one colour. */
    public record Key(Object grid, ThrusterColor color) {
    }

    /**
     * Notes the member at {@code pos} in its ship's block space as present at {@code gameTime}, and gives the group:
     * the mean position and member count as of this game tick.
     */
    public static Mean note(Key key, BlockPos pos, long gameTime) {
        sweep(gameTime);
        Group group = GROUPS.computeIfAbsent(key, k -> new Group());
        if (group.members.put(pos.immutable(), gameTime) == null) {
            // A newcomer moves the mean at once, not from the next tick.
            group.snapshot = null;
        }
        return group.mean(gameTime);
    }

    /** Takes the member at {@code pos} out of a group at once, as when it is redyed, scraped or broken. */
    public static void leave(Key key, BlockPos pos) {
        Group group = GROUPS.get(key);
        if (group != null && group.members.remove(pos) != null) {
            group.snapshot = null;
        }
    }

    /** The mean of a group's members' centres, in the ship's block space, and how many members it has. */
    public record Mean(Vec3 position, int members) {
    }

    private static void sweep(long gameTime) {
        if (gameTime - lastSweep < SWEEP_TICKS && gameTime >= lastSweep) {
            return;
        }
        lastSweep = gameTime;
        GROUPS.values().removeIf(group -> {
            group.members.values().removeIf(seen -> isStale(seen, gameTime));
            return group.members.isEmpty();
        });
    }

    private static boolean isStale(long seen, long gameTime) {
        return gameTime - seen > STALE_TICKS || seen > gameTime;
    }

    /** Another world's game time means nothing here, and a ship id may come round again. */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        GROUPS.clear();
        lastSweep = Long.MIN_VALUE;
    }

    private static final class Group {
        final Map<BlockPos, Long> members = new ConcurrentHashMap<>();
        /** The mean as worked out for the game tick it was, worked out again once a tick or when one joins. */
        volatile Snapshot snapshot;

        Mean mean(long gameTime) {
            Snapshot cached = snapshot;
            if (cached != null && cached.gameTime == gameTime) {
                return cached.mean;
            }
            double x = 0, y = 0, z = 0;
            int count = 0;
            for (Map.Entry<BlockPos, Long> member : members.entrySet()) {
                if (isStale(member.getValue(), gameTime)) {
                    members.remove(member.getKey(), member.getValue());
                    continue;
                }
                x += member.getKey().getX() + 0.5;
                y += member.getKey().getY() + 0.5;
                z += member.getKey().getZ() + 0.5;
                count++;
            }
            Mean mean = new Mean(count == 0 ? Vec3.ZERO : new Vec3(x / count, y / count, z / count), count);
            snapshot = new Snapshot(gameTime, mean);
            return mean;
        }

        record Snapshot(long gameTime, Mean mean) {
        }
    }
}
