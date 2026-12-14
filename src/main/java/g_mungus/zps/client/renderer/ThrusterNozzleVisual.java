package g_mungus.zps.client.renderer;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import g_mungus.zps.block.gas.ThrusterBlock;
import g_mungus.zps.blockentity.gas.ThrusterBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * Turns the thruster's nozzle towards where it is blowing, as {@link ThrusterBlockEntity#shownNozzleDirection}
 * smooths it. A nozzle holding still re-submits nothing frame to frame.
 */
public class ThrusterNozzleVisual extends AbstractBlockEntityVisual<ThrusterBlockEntity> implements SimpleDynamicVisual {
    private final TransformedInstance nozzle;
    private Vec3 lastNozzle;
    private Direction lastFacing;

    public ThrusterNozzleVisual(VisualizationContext ctx, ThrusterBlockEntity blockEntity, float partialTick) {
        super(ctx, blockEntity, partialTick);
        nozzle = instancerProvider()
                .instancer(InstanceTypes.TRANSFORMED, Models.partial(ZPSPartialModels.THRUSTER_NOZZLE))
                .createInstance();
        animate(partialTick);
    }

    @Override
    public void beginFrame(DynamicVisual.Context ctx) {
        animate(ctx.partialTick());
    }

    private void animate(float partialTick) {
        Direction facing = blockState.getValue(ThrusterBlock.FACING);
        Vec3 pointing = blockEntity.shownNozzleDirection(partialTick);
        if (pointing.equals(lastNozzle) && facing == lastFacing) {
            return;
        }
        lastNozzle = pointing;
        lastFacing = facing;
        nozzle.setIdentityTransform()
                .translate(getVisualPosition())
                .mul(ThrusterNozzleRenderer.nozzlePose(facing, pointing))
                .setChanged();
    }

    @Override
    public void updateLight(float partialTick) {
        relight(nozzle);
    }

    @Override
    protected void _delete() {
        nozzle.delete();
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        consumer.accept(nozzle);
    }
}
