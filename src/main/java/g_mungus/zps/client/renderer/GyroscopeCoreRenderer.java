package g_mungus.zps.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import g_mungus.zps.ZPSMod;
import g_mungus.zps.blockentity.GyroscopeBlockEntity;
import g_mungus.zps.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Fallback renderer for the Gyroscope's reaction wheel when Flywheel's backend is unavailable (e.g. on a ship or
 * with the backend turned off). {@link GyroscopeCoreVisual} draws it whenever Flywheel is active.
 */
public class GyroscopeCoreRenderer implements BlockEntityRenderer<GyroscopeBlockEntity> {
    public static final ModelResourceLocation CORE_MODEL =
            ModelResourceLocation.standalone(ZPSMod.resource("block/gyroscope_core"));
    private static final ItemStack MODEL_STACK = new ItemStack(ModItems.GYROSCOPE.get());

    private final ItemRenderer itemRenderer;

    public GyroscopeCoreRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(GyroscopeBlockEntity blockEntity, float partialTick, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (VisualizationManager.supportsVisualization(blockEntity.getLevel())) {
            return;
        }
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(CORE_MODEL);
        poseStack.pushPose();
        poseStack.mulPose(corePose(blockEntity.shownWheelOrientation(partialTick, new Quaternionf())));
        // ItemRenderer.render applies translate(-0.5, -0.5, -0.5); the model is already in block space.
        poseStack.translate(0.5f, 0.5f, 0.5f);
        itemRenderer.render(MODEL_STACK, ItemDisplayContext.NONE, false, poseStack, bufferSource,
                packedLight, packedOverlay, model);
        poseStack.popPose();
    }

    /** Places the wheel model, which sits in the middle of the block, in the block's space turned by {@code turn}. */
    public static Matrix4f corePose(Quaternionf turn) {
        return new Matrix4f()
                .translate(0.5f, 0.5f, 0.5f)
                .rotate(turn)
                .translate(-0.5f, -0.5f, -0.5f);
    }
}
