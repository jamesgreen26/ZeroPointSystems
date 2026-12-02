package g_mungus.zps.client.exhaust;

import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visual.Effect;
import dev.engine_room.flywheel.api.visual.EffectVisual;
import dev.engine_room.flywheel.api.visual.ShaderLightVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.visual.AbstractVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.LevelAccessor;

import java.util.ArrayList;
import java.util.List;

/**
 * The one Flywheel effect that draws every thruster's exhaust. It belongs to {@link ExhaustParticles}
 * rather than to any block, so particles already in the air outlive the thruster that made them.
 */
final class ExhaustEffect implements Effect {

    private final ClientLevel level;

    ExhaustEffect(ClientLevel level) {
        this.level = level;
    }

    @Override
    public LevelAccessor level() {
        return level;
    }

    @Override
    public EffectVisual<?> visualize(VisualizationContext ctx, float partialTick) {
        return new Visual(ctx, level, partialTick);
    }

    /**
     * One instance per slot of the batch ring's used part, drawn with the layer's material or, under
     * a shader pack, the pack's (see {@link ExhaustRendering}). Instances are added and removed at
     * the end as the used part grows and shrinks, and are never touched otherwise; slots without a
     * live particle collapse to nothing in the shader. A backend change makes a new visual, so which
     * way it draws is settled once.
     *
     * <p>A new visual is filled as it is made, not at its first frame: when Flywheel moves its render
     * origin, which a camera riding a ship does every so many blocks, it remakes every visual in
     * place of that frame's update, so a visual left empty until {@link #beginFrame} would draw no
     * exhaust for that frame.
     */
    private static final class Visual extends AbstractVisual
            implements EffectVisual<ExhaustEffect>, SimpleDynamicVisual, ShaderLightVisual {

        private final List<ExhaustInstance> instances = new ArrayList<>();
        private final Model cube = ExhaustRendering.throughShaderPack() ? ExhaustRendering.PACK_CUBE : ExhaustRendering.CUBE;
        private SectionCollector sections;
        private LongSet trackedSections;

        Visual(VisualizationContext ctx, ClientLevel level, float partialTick) {
            super(ctx, level, partialTick);
            syncInstances();
        }

        /** Particles are lit from Flywheel's light sections, which only hold what is asked for. */
        @Override
        public void setSectionCollector(SectionCollector sections) {
            this.sections = sections;
            trackedSections = null;
            syncSections();
        }

        @Override
        public void beginFrame(DynamicVisual.Context ctx) {
            syncSections();
            syncInstances();
        }

        private void syncSections() {
            LongSet tracked = ExhaustParticles.trackedSections();
            if (sections != null && tracked != trackedSections) {
                trackedSections = tracked;
                sections.sections(tracked);
            }
        }

        private void syncInstances() {
            int wanted = ExhaustParticles.slotsInUse();
            while (instances.size() > wanted) {
                instances.removeLast().delete();
            }
            if (instances.size() == wanted) {
                return;
            }
            ExhaustInstance[] made = new ExhaustInstance[wanted - instances.size()];
            instancerProvider().instancer(ExhaustRendering.INSTANCE_TYPE, cube).createInstances(made);
            for (ExhaustInstance instance : made) {
                instance.slot = instances.size();
                instance.setChanged();
                instances.add(instance);
            }
        }

        @Override
        protected void _delete() {
            for (ExhaustInstance instance : instances) {
                instance.delete();
            }
            instances.clear();
        }
    }
}
