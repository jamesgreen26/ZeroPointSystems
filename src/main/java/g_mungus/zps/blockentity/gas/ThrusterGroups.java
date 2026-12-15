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
 * Whether the group is lined up is judged on its total push, as one thruster's would be, so members pushing across
 * each other, whose pushes cancel, do not make the rest turn the ship.
 * <p>
 * Kept from the physics steps themselves, which may run off the server thread: each step a live member notes its
 * position and its push under its ship and colour, and reads back the group's mean and the sum of its members'
 * latest pushes, which is at most a step behind for the others. A member not noted for {@link #STALE_TICKS}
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
     * Notes the member at {@code pos} in its ship's block space as present at {@code gameTime} and pushing with
     * {@code push} this step, and gives the group: the mean position and member count as of this game tick, and the
     * total of its members' latest pushes.
     */
    public static Mean note(Key key, BlockPos pos, long gameTime, Vec3 push) {
        sweep(gameTime);
        Group group = GROUPS.computeIfAbsent(key, k -> new Group());
        if (group.members.put(pos.immutable(), new Member(gameTime, push)) == null) {
            // A newcomer moves the mean at once, not from the next tick.
            group.snapshot = null;
        }
        Position position = group.position(gameTime);
        return new Mean(position.position(), position.members(), group.totalPush(gameTime));
    }

    /** Takes the member at {@code pos} out of a group at once, as when it is redyed, scraped or broken. */
    public static void leave(Key key, BlockPos pos) {
        Group group = GROUPS.get(key);
        if (group != null && group.members.remove(pos) != null) {
            group.snapshot = null;
        }
    }

    /**
     * The mean of a group's members' centres, in the ship's block space, how many members it has, and the sum of
     * their latest pushes, in the ship's axes.
     */
    public record Mean(Vec3 position, int members, Vec3 totalPush) {
    }

    private record Member(long seen, Vec3 push) {
    }

    private record Position(Vec3 position, int members) {
    }

    private static void sweep(long gameTime) {
        if (gameTime - lastSweep < SWEEP_TICKS && gameTime >= lastSweep) {
            return;
        }
        lastSweep = gameTime;
        GROUPS.values().removeIf(group -> {
            group.members.values().removeIf(member -> isStale(member.seen(), gameTime));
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
        final Map<BlockPos, Member> members = new ConcurrentHashMap<>();
        /** The mean as worked out for the game tick it was, worked out again once a tick or when one joins. */
        volatile Snapshot snapshot;

        /** The sum of the live members' latest pushes, worked out every step, as pushes change each step. */
        Vec3 totalPush(long gameTime) {
            Vec3 total = Vec3.ZERO;
            for (Member member : members.values()) {
                if (!isStale(member.seen(), gameTime)) {
                    total = total.add(member.push());
                }
            }
            return total;
        }

        Position position(long gameTime) {
            Snapshot cached = snapshot;
            if (cached != null && cached.gameTime == gameTime) {
                return cached.position;
            }
            double x = 0, y = 0, z = 0;
            int count = 0;
            for (Map.Entry<BlockPos, Member> member : members.entrySet()) {
                if (isStale(member.getValue().seen(), gameTime)) {
                    members.remove(member.getKey(), member.getValue());
                    continue;
                }
                x += member.getKey().getX() + 0.5;
                y += member.getKey().getY() + 0.5;
                z += member.getKey().getZ() + 0.5;
                count++;
            }
            Position position = new Position(count == 0 ? Vec3.ZERO : new Vec3(x / count, y / count, z / count), count);
            snapshot = new Snapshot(gameTime, position);
            return position;
        }

        record Snapshot(long gameTime, Position position) {
        }
    }
}
