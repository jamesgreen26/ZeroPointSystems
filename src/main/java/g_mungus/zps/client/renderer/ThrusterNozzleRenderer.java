package g_mungus.zps.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import g_mungus.zps.ZPSMod;
import g_mungus.zps.block.gas.ThrusterBlock;
import g_mungus.zps.blockentity.gas.ThrusterBlockEntity;
import g_mungus.zps.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Fallback renderer for the thruster's gimballed nozzle when Flywheel's backend is unavailable (e.g. on a ship or
 * with the backend turned off). {@link ThrusterNozzleVisual} draws it whenever Flywheel is active.
 */
public class ThrusterNozzleRenderer implements BlockEntityRenderer<ThrusterBlockEntity> {
    public static final ModelResourceLocation NOZZLE_MODEL =
            ModelResourceLocation.standalone(ZPSMod.resource("block/thruster_nozzle"));
    private static final ItemStack MODEL_STACK = new ItemStack(ModItems.THRUSTER.get());

    private final ItemRenderer itemRenderer;

    public ThrusterNozzleRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    /** Keeps the nozzle, which sticks out of the block and swings further, from being culled with it. */
    @Override
    public @NotNull AABB getRenderBoundingBox(ThrusterBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos()).inflate(1);
    }

    @Override
    public void render(ThrusterBlockEntity blockEntity, float partialTick, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (VisualizationManager.supportsVisualization(blockEntity.getLevel())) {
            return;
        }
        renderNozzle(itemRenderer, poseStack, bufferSource, packedLight, packedOverlay,
                blockEntity.getBlockState().getValue(ThrusterBlock.FACING),
                blockEntity.shownNozzleDirection(partialTick));
    }

    /** The nozzle of a thruster facing {@code facing}, turned to point along {@code pointing}, in the block's space. */
    public static void renderNozzle(ItemRenderer itemRenderer, PoseStack poseStack, MultiBufferSource bufferSource,
                                    int packedLight, int packedOverlay, Direction facing, Vec3 pointing) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(NOZZLE_MODEL);
        poseStack.pushPose();
        poseStack.mulPose(nozzlePose(facing, pointing));
        // ItemRenderer.render applies translate(-0.5, -0.5, -0.5); the model is already in block space.
        poseStack.translate(0.5f, 0.5f, 0.5f);
        itemRenderer.render(MODEL_STACK, ItemDisplayContext.NONE, false, poseStack, bufferSource,
                packedLight, packedOverlay, model);
        poseStack.popPose();
    }

    /**
     * Places the nozzle model, which points south, in the block's own space (0 to 1): turned to {@code facing} as
     * the blockstate turns the body, then tilted about the pivot ({@link ThrusterBlockEntity#GIMBAL_PIVOT}) to
     * point along {@code pointing}, a unit vector.
     */
    public static Matrix4f nozzlePose(Direction facing, Vec3 pointing) {
        Vector3f axis = facing.step();
        Vector3f pivot = new Vector3f(axis).mul((float) ThrusterBlockEntity.GIMBAL_PIVOT).add(0.5f, 0.5f, 0.5f);
        Quaternionf tilt = new Quaternionf().rotationTo(axis, pointing.toVector3f());
        return new Matrix4f()
                .translate(pivot)
                .rotate(tilt)
                .translate(pivot.negate(new Vector3f()))
                .translate(0.5f, 0.5f, 0.5f)
                .rotate(facingRotation(facing))
                .translate(-0.5f, -0.5f, -0.5f);
    }

    /** The turn the blockstate gives the thruster's model for {@code facing}: x, then y, both clockwise. */
    private static Quaternionf facingRotation(Direction facing) {
        int x = switch (facing) {
            case UP -> 90;
            case DOWN -> 270;
            default -> 0;
        };
        int y = switch (facing) {
            case NORTH, DOWN -> 180;
            case EAST -> 270;
            case WEST -> 90;
            default -> 0;
        };
        return new Quaternionf()
                .rotateY((float) Math.toRadians(-y))
                .rotateX((float) Math.toRadians(-x));
    }
}
