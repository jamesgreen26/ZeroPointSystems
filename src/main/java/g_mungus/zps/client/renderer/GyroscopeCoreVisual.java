package g_mungus.zps.client.renderer;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import g_mungus.zps.blockentity.GyroscopeBlockEntity;
import org.joml.Quaternionf;

import java.util.function.Consumer;

/**
 * Turns the Gyroscope's reaction wheel as {@link GyroscopeBlockEntity#shownWheelOrientation} has it. A wheel at rest
 * re-submits nothing frame to frame.
 */
public class GyroscopeCoreVisual extends AbstractBlockEntityVisual<GyroscopeBlockEntity> implements SimpleDynamicVisual {
    private final TransformedInstance core;
    private final Quaternionf turn = new Quaternionf();
    private final Quaternionf lastTurn = new Quaternionf(Float.NaN, Float.NaN, Float.NaN, Float.NaN);

    public GyroscopeCoreVisual(VisualizationContext ctx, GyroscopeBlockEntity blockEntity, float partialTick) {
        super(ctx, blockEntity, partialTick);
        core = instancerProvider()
                .instancer(InstanceTypes.TRANSFORMED, Models.partial(ZPSPartialModels.GYROSCOPE_CORE))
                .createInstance();
        animate(partialTick);
    }

    @Override
    public void beginFrame(DynamicVisual.Context ctx) {
        animate(ctx.partialTick());
    }

    private void animate(float partialTick) {
        blockEntity.shownWheelOrientation(partialTick, turn);
        if (turn.equals(lastTurn)) {
            return;
        }
        lastTurn.set(turn);
        core.setIdentityTransform()
                .translate(getVisualPosition())
                .mul(GyroscopeCoreRenderer.corePose(turn))
                .setChanged();
    }

    @Override
    public void updateLight(float partialTick) {
        relight(core);
    }

    @Override
    protected void _delete() {
        core.delete();
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        consumer.accept(core);
    }
}
