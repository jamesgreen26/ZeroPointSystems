package g_mungus.zps.compat;

import g_mungus.zps.commands.api.RegisterScriptCommandsEvent;
import g_mungus.zps.commands.api.RegisterScriptTypesEvent;
import g_mungus.zps.networking.RoomGridS2CPacket;
import g_mungus.zps.networking.ZPSGamePackets;
import g_mungus.zps.room.RoomManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.primitives.AABBdc;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.util.functions.DoubleTernaryConsumer;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.assembly.ShipAssembler;
import org.valkyrienskies.mod.common.util.EntityDragger;
import org.valkyrienskies.mod.common.util.EntityDraggingInformation;
import org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider;
import org.valkyrienskies.mod.common.util.VectorConversionsMCKt;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public class VSCompat {

    /** The ship each player's client was last told owns the room the player is in; {@link RoomGridS2CPacket#NONE} for none. */
    private static final Map<ServerPlayer, Long> SENT_ROOM_SHIP = new WeakHashMap<>();

    /** Client side: the ship owning the room the local player is in, as the server last said. */
    private static volatile long localPlayerRoomShip = RoomGridS2CPacket.NONE;

    /// Only call after verifying that VS is loaded.
    /// Has the ship that owns the room around entity drag it, when no ship drags it already.
    ///
    /// VS drags an entity with the last ship it stood on, for a second or so after it last stood
    /// there, and then lets it go: anything adrift in a cabin is left behind. This is called once
    /// a tick for every entity, ahead of VS's dragging at the end of the tick. An entity no ship is
    /// dragging is handed to its room's ship as if it had just boarded; one that ship is dragging
    /// already has its time started over, so the drag never runs out while it is in the room.
    ///
    /// A player's dragging is its own client's, which then tells the server: the server tells
    /// that client which ship owns the player's room (#syncRoomShip), and leaves its own copy of
    /// the player to follow what the client reports.
    static void carryWithRoom(Entity entity) {
        long ship;
        if (entity.level() instanceof ServerLevel level) {
            if (entity instanceof ServerPlayer) {
                return;
            }
            ship = roomShipAround(level, entity);
        } else if (entity instanceof Player player && player.isLocalPlayer()) {
            ship = localPlayerRoomShip;
        } else {
            // Everything else on a client is dragged as the server says.
            return;
        }
        if (ship == RoomGridS2CPacket.NONE || entity.isPassenger() || !EntityDragger.isDraggable(entity)) {
            return;
        }
        EntityDraggingInformation dragging = ((IEntityDraggingInformationProvider) entity).getDraggingInformation();
        if (!dragging.isEntityBeingDraggedByAShip()) {
            // Cleared first, so that a ship it stood on long ago counts as boarded afresh: VS then
            // takes the ship's motion out of what the entity was doing, rather than adding to it.
            dragging.setLastShipStoodOn(null);
            dragging.setLastShipStoodOn(ship);
        } else if (dragging.getLastShipStoodOn() == ship) {
            dragging.setTicksSinceStoodOnShip(0);
        }
    }

    /// Only call after verifying that VS is loaded.
    /// Tells player's client which ship owns the room the player is in, whenever that changes.
    static void syncRoomShip(ServerPlayer player) {
        if (player instanceof FakePlayer || !ZPSGamePackets.INSTANCE.isRemotePresent(player.connection.connection)) {
            return;
        }
        long ship = roomShipAround(player.serverLevel(), player);
        // A player the client has heard nothing about yet is told even of no room: it may remember an old one.
        Long sent = SENT_ROOM_SHIP.put(player, ship);
        if (sent == null || sent != ship) {
            ZPSGamePackets.sendToPlayer(player, new RoomGridS2CPacket(ship));
        }
    }

    static void setLocalPlayerRoomShip(long ship) {
        localPlayerRoomShip = ship;
    }

    /// The id of the ship holding a room, active or dormant, around entity's eyes, or
    /// RoomGridS2CPacket#NONE.
    private static long roomShipAround(ServerLevel level, Entity entity) {
        RoomManager rooms = RoomManager.get(level);
        if (rooms.roomCount() == 0) {
            return RoomGridS2CPacket.NONE;
        }
        Vector3d eyes = VectorConversionsMCKt.toJOML(entity.getEyePosition());
        for (Ship ship : VSGameUtilsKt.getShipsIntersecting(level, entity.getBoundingBox())) {
            Vector3d local = ship.getTransform().getWorldToShip().transformPosition(eyes, new Vector3d());
            if (rooms.knownRoomAt(BlockPos.containing(local.x, local.y, local.z)) != null) {
                return ship.getId();
            }
        }
        return RoomGridS2CPacket.NONE;
    }

    /// Only call after verifying that VS is loaded
    static boolean assemble(ServerLevel level, BoundingBox volume) {
        if (!level.hasChunksAt(volume.minX(), volume.minZ(), volume.maxX(), volume.maxZ())) return false;

        Set<BlockPos> blocks = new HashSet<>();
        for (BlockPos pos : BlockPos.betweenClosed(volume.minX(), volume.minY(), volume.minZ(),
                volume.maxX(), volume.maxY(), volume.maxZ())) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && ShipAssembler.INSTANCE.isValidShipBlock(state)) blocks.add(pos.immutable());
        }
        if (blocks.isEmpty()) return false;

        ShipAssembler.assembleToShip(level, blocks, 1.0);
        return true;
    }

    /// Only call after verifying that VS is loaded
    static Vec3 shipToWorld(ServerLevel level, BlockPos pos) {
        return VSGameUtilsKt.toWorldCoordinates(level, pos);
    }

    /// Only call after verifying that VS is loaded
    static Vec3 shipToWorld(Level level, Vec3 pos) {
        return VSGameUtilsKt.toWorldCoordinates(level, pos);
    }

    /// Only call after verifying that VS is loaded.
    /// True when pos is in the shipyard but no ship manages it.
    static boolean isOrphanedShipyardPos(Level level, BlockPos pos) {
        return VSGameUtilsKt.isBlockInShipyard(level, pos)
                && VSGameUtilsKt.getShipManagingPos(level, pos) == null;
    }

    /// Only call after verifying that VS is loaded.
    /// Transforms pos (in the ship-space of the ship managing anchorPos) into world coordinates.
    /// anchorPos resolves the ship, so positions outside the ship's strict bounds still transform
    /// correctly. Returns pos unchanged if anchorPos is not on a ship.
    static Vec3 shipToWorld(Level level, BlockPos anchorPos, Vec3 pos) {
        Ship ship = VSGameUtilsKt.getShipManagingPos(level, anchorPos);
        if (ship == null) return pos;
        Vector3d world = ship.getTransform().getShipToWorld()
                .transformPosition(VectorConversionsMCKt.toJOML(pos));
        return VectorConversionsMCKt.toMinecraft(world);
    }

    /// Only call after verifying that VS is loaded.
    /// Transforms a world-space position into the local space of the ship managing anchorPos.
    /// Returns worldPos unchanged if anchorPos is not on a ship.
    static Vec3 worldToShip(Level level, BlockPos anchorPos, Vec3 worldPos) {
        Ship ship = VSGameUtilsKt.getShipManagingPos(level, anchorPos);
        if (ship == null) return worldPos;
        Vector3d local = ship.getTransform().getWorldToShip()
                .transformPosition(VectorConversionsMCKt.toJOML(worldPos));
        return VectorConversionsMCKt.toMinecraft(local);
    }

    /// Only call after verifying that VS is loaded.
    static @Nullable GridSpace gridOf(Level level, BlockPos pos) {
        Ship ship = VSGameUtilsKt.getShipManagingPos(level, pos);
        return ship == null ? null : new ShipSpace(ship);
    }

    /// Only call after verifying that VS is loaded.
    /// VS's own "which ships are near here" query hands back the point as each nearby ship sees
    /// it rather than the ships, so the ships are looked up again from those points.
    static List<GridSpace> gridsTouching(Level level, AABB worldBounds) {
        Vec3 centre = worldBounds.getCenter();
        double radius = 0.5 * Math.max(worldBounds.getXsize(), Math.max(worldBounds.getYsize(), worldBounds.getZsize()));
        List<GridSpace> grids = new ArrayList<>();
        VSGameUtilsKt.transformToNearbyShipsAndWorld(level, centre.x, centre.y, centre.z, radius,
                (DoubleTernaryConsumer) (x, y, z) -> {
                    Ship ship = VSGameUtilsKt.getShipManagingPos(level, x, y, z);
                    if (ship == null || !intersects(ship.getWorldAABB(), worldBounds)) {
                        return;
                    }
                    ShipSpace space = new ShipSpace(ship);
                    if (grids.stream().noneMatch(space::isSameGrid)) {
                        grids.add(space);
                    }
                });
        return grids;
    }

    private static boolean intersects(AABBdc ship, AABB bounds) {
        return ship.minX() <= bounds.maxX && ship.maxX() >= bounds.minX
                && ship.minY() <= bounds.maxY && ship.maxY() >= bounds.minY
                && ship.minZ() <= bounds.maxZ && ship.maxZ() >= bounds.minZ;
    }

    private static boolean isStatic(Ship ship) {
        return ship instanceof ServerShip serverShip? serverShip.isStatic() : ship.getPrevTickTransform().equals(ship.getTransform());
    }

    private record ShipSpace(Ship ship) implements GridSpace {
        @Override
        public Vec3 toLocal(Vec3 world) {
            return VectorConversionsMCKt.toMinecraft(ship.getTransform().getWorldToShip()
                    .transformPosition(VectorConversionsMCKt.toJOML(world)));
        }

        @Override
        public Vec3 toWorld(Vec3 local) {
            return VectorConversionsMCKt.toMinecraft(ship.getTransform().getShipToWorld()
                    .transformPosition(VectorConversionsMCKt.toJOML(local)));
        }

        /// Linear plus angular, both of which VS gives per second.
        @Override
        public Vec3 velocityAt(Vec3 world) {
            if (isStatic(ship)) return Vec3.ZERO;
            Vector3d arm = VectorConversionsMCKt.toJOML(world).sub(ship.getTransform().getPositionInWorld());
            Vector3d velocity = new Vector3d(ship.getAngularVelocity()).cross(arm).add(ship.getVelocity());
            return VectorConversionsMCKt.toMinecraft(velocity.div(20.0));
        }

        @Override
        public boolean isSameGrid(GridSpace other) {
            return other instanceof ShipSpace otherSpace && otherSpace.ship().getId() == ship.getId();
        }
    }

    static void registerScriptTypes(RegisterScriptTypesEvent event) {
        ShipScripts.registerScriptTypes(event);
    }

    static void registerScriptCommands(RegisterScriptCommandsEvent event) {
        ShipScripts.registerScriptCommands(event, context -> {
            Ship ship = VSGameUtilsKt.getShipManagingPos(context.level(), context.pos());
            return ship == null ? null : new ShipView(ship);
        }, null);
    }

    /** A ship as the server tick sees it, in {@link GridPhysics}' units like its physics step. */
    private record ShipView(Ship ship) implements ShipScripts.ShipView {
        @Override
        public String name() {
            return ship.getSlug();
        }

        @Override
        public String id() {
            return Long.toString(ship.getId());
        }

        /** The ship's extent in the world, scaled as it is. */
        @Override
        public Vec3 boundingBox() {
            AABBic aabb = ship.getShipAABB();
            if (aabb == null) {
                return Vec3.ZERO;
            }
            return new Vec3(
                    aabb.maxX() - aabb.minX(),
                    aabb.maxY() - aabb.minY(),
                    aabb.maxZ() - aabb.minZ()
            ).scale(ship.getTransform().getShipToWorldScaling().x());
        }

        @Override
        public Vec3 position() {
            return VectorConversionsMCKt.toMinecraft(ship.getTransform().getPositionInWorld());
        }

        @Override
        public Vec3 worldVelocity() {
            return VectorConversionsMCKt.toMinecraft(ship.getVelocity());
        }

        @Override
        public Vec3 angularVelocity() {
            return VectorConversionsMCKt.toMinecraft(ship.getAngularVelocity());
        }

        @Override
        public Vec3 centreOfMass() {
            return VectorConversionsMCKt.toMinecraft(ship.getTransform().getPositionInShip());
        }

        @Override
        public double mass() {
            return ship instanceof ServerShip server ? server.getInertiaData().getMass() / VSGridPhysics.KG_PER_BLOCK : 0;
        }

        @Override
        public Vec3 toWorldDirection(Vec3 direction) {
            return VectorConversionsMCKt.toMinecraft(ship.getTransform()
                    .transformDirectionNoScalingFromShipToWorld(VectorConversionsMCKt.toJOML(direction), new Vector3d()));
        }

        @Override
        public Vec3 toGridDirection(Vec3 direction) {
            return VectorConversionsMCKt.toMinecraft(ship.getTransform()
                    .transformDirectionNoScalingFromWorldToShip(VectorConversionsMCKt.toJOML(direction), new Vector3d()));
        }

        @Override
        public Vec3 toWorldPosition(Vec3 position) {
            return VectorConversionsMCKt.toMinecraft(ship.getTransform().getShipToWorld()
                    .transformPosition(VectorConversionsMCKt.toJOML(position)));
        }

        @Override
        public Vec3 toGridPosition(Vec3 position) {
            return VectorConversionsMCKt.toMinecraft(ship.getTransform().getWorldToShip()
                    .transformPosition(VectorConversionsMCKt.toJOML(position)));
        }
    }
}
