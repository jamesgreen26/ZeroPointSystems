package g_mungus.zps.client.exhaust;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.engine_room.flywheel.api.material.Material;
import g_mungus.zps.ZPSMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL40;

import java.io.IOException;

/**
 * Exhaust is drawn into a layer of its own and composited into the finished level, so that it sorts
 * against itself: within the layer, weighted blended transparency (McGuire and Bavoil 2013) makes
 * the order particles are drawn in irrelevant, between thrusters as much as within one plume.
 * Against everything else it sorts as vanilla's particles do, composited over the finished level
 * where it's nearer than whatever's there: in front of water and glass it shows over them, behind
 * them it's hidden.
 *
 * <p>Each frame with exhaust in it:
 * <ol>
 *     <li>{@code AFTER_SKY}: if any section live exhaust can be in is in view, the layer opens for
 *     the frame, its targets sized to the main target. If none is, it stays shut: its passes cost
 *     several milliseconds, and Flywheel's instancing backend draws exhaust off screen too, so a
 *     draw alone does not mean anything shows.</li>
 *     <li>{@code AFTER_ENTITIES}, just before Flywheel draws: the layer's depth buffer gets the level's
 *     depth so far at half resolution, each pixel the furthest of the four it stands for, and its
 *     targets are cleared.</li>
 *     <li>Flywheel's draws: {@link #afterSetup} sends the exhaust material's draws into the layer,
 *     one framebuffer with three targets as draw buffers, each blended as it needs. The
 *     accumulation target sums weighted colour; the revealage target multiplies down transmittance,
 *     a channel for each of the four full resolution pixels a layer pixel stands for; the third
 *     keeps the nearest exhaust depth. All are tested against the layer's depth.</li>
 *     <li>{@code AFTER_LEVEL}: one fullscreen pass blends the layer over the finished image, depth
 *     tested at the nearest exhaust against the finished depth buffer, which drops exhaust behind
 *     anything drawn since, as block entity renderers draw after Flywheel, and translucent surfaces
 *     after them.</li>
 * </ol>
 *
 * <p>The layer is half the resolution of the level, each way: blending is what exhaust costs, smoke
 * piles up, and a camera inside a plume blends every pixel many times over. Only shading is at half
 * resolution, though, not coverage: each fragment tests its cube against the four full resolution
 * pixels it stands for and writes their revealage apart (see exhaust.frag), so the outlines of
 * cubes are as sharp as drawn at full size, and the composite only filters colour. Exhaust takes
 * the furthest of the four depths each pixel stands for, so it's drawn where any of them would show
 * it, and the composite's depth test, per pixel at full resolution, then drops it from those where
 * something's in front: the edges of what it passes behind stay sharp too.
 *
 * <p>On a tiled GPU, as Apple's are, every switch away from the main target and back stores the
 * whole image and depth buffer and loads them again, about a millisecond each at Retina sizes. So
 * the frame leaves the main target only to prepare the layer and for the exhaust draws, and the
 * composite blends rather than reading a copy. Clears go where the targets are bound anyway.
 *
 * <p>Depths are compared per pixel at the nearest exhaust, so a surface cutting through a plume puts
 * all of that pixel's exhaust on one side of it. With Fabulous graphics the level keeps translucent
 * terrain out of the main depth buffer, so exhaust always goes over it.
 *
 * <p>Blending each draw buffer its own way takes OpenGL 4.0. Without it there is no exhaust.
 */
public final class ExhaustLayer {

    /** Beyond any view distance, in blocks: what an empty pixel's nearest exhaust depth is. */
    private static final float NO_EXHAUST = 60000f;

    /**
     * The composite's shader. On this version a shader applies the blend mode its JSON gives on every
     * draw, opaque if none, over whatever was set before it, so the JSON carries the composite's.
     */
    private static @Nullable ShaderInstance compositeShader;
    private static @Nullable ShaderInstance depthShader;

    /** The main target's size, and the layer's, half of it each way, rounded up. */
    private static int width;
    private static int height;
    private static int layerWidth;
    private static int layerHeight;
    private static int depthTexture;
    private static int accumTexture;
    private static int revealTexture;
    private static int nearestTexture;
    /** Draws to the accumulation target (draw buffer 0), the revealage target (1) and nearest depth (2). */
    private static int layerFramebuffer;

    /** Whether the targets are sized for this frame, so exhaust may be drawn into them. */
    private static boolean open;
    /** Whether the layer has its depth and has been cleared this frame, so exhaust may be drawn into it. */
    private static boolean ready;
    /** Whether exhaust was drawn this frame, so the targets have been cleared. */
    private static boolean drawn;
    /** The framebuffer an exhaust draw replaced, while one is under way; 0 otherwise. */
    private static int redirectedFrom;
    private static boolean redirecting;
    /** Whether the driver can blend draw buffers separately; null until first asked. */
    private static @Nullable Boolean supported;

    private ExhaustLayer() {
    }

    public static void onRegisterShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), ZPSMod.resource("exhaust_composite"),
                DefaultVertexFormat.POSITION), loaded -> compositeShader = loaded);
        event.registerShader(new ShaderInstance(event.getResourceProvider(), ZPSMod.resource("exhaust_depth"),
                DefaultVertexFormat.POSITION), loaded -> depthShader = loaded);
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            open = ExhaustParticles.active() && inView(event.getFrustum()) && prepare();
            ready = false;
            drawn = false;
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            // Everything Flywheel draws exhaust against is drawn by now, but for block entity renderers
            if (open) {
                ready = prepareLayer();
            }
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            // Flywheel resets its state after drawing, which ends any redirect; this is a backstop.
            endRedirect();
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            if (drawn) {
                composite(event.getProjectionMatrix());
            }
            open = false;
            drawn = false;
        }
    }

    /** Whether any section live exhaust can be in is inside the frustum. */
    private static boolean inView(Frustum frustum) {
        for (long section : ExhaustParticles.trackedSections()) {
            int x = SectionPos.sectionToBlockCoord(SectionPos.x(section));
            int y = SectionPos.sectionToBlockCoord(SectionPos.y(section));
            int z = SectionPos.sectionToBlockCoord(SectionPos.z(section));
            if (frustum.isVisible(new AABB(x, y, z, x + 16, y + 16, z + 16))) {
                return true;
            }
        }
        return false;
    }

    /** Before Flywheel sets up any draw: an exhaust draw before it is over. */
    public static void beforeSetup() {
        endRedirect();
    }

    /** After Flywheel sets up a draw: an exhaust draw goes to the layer, with the layer's blending. */
    public static void afterSetup(Material material) {
        if (material != ExhaustRendering.MATERIAL) {
            return;
        }
        if (!ready) {
            // Nowhere to draw it: draw nothing rather than smear it over the level. Flywheel sets
            // the colour mask again for its next draw.
            RenderSystem.colorMask(false, false, false, false);
            return;
        }
        redirectedFrom = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        redirecting = true;
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, layerFramebuffer);
        RenderSystem.viewport(0, 0, layerWidth, layerHeight);
        // Accumulation, every draw buffer as far as Minecraft's state cache knows:
        // rgb += rgb * (a * w), alpha += a * w
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        // Past the cache, which endRedirect squares again. Revealage, each channel: c *= 1 - src
        GL40.glBlendFunci(1, GL11.GL_ZERO, GL11.GL_ONE_MINUS_SRC_COLOR);
        GL40.glBlendEquationi(1, GL14.GL_FUNC_ADD);
        // Nearest depth: min(dst, src)
        GL40.glBlendFunci(2, GL11.GL_ONE, GL11.GL_ONE);
        GL40.glBlendEquationi(2, GL14.GL_MIN);
        drawn = true;
    }

    /** After Flywheel has drawn everything. */
    public static void afterReset() {
        endRedirect();
    }

    private static void endRedirect() {
        if (!redirecting) {
            return;
        }
        redirecting = false;
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, redirectedFrom);
        RenderSystem.viewport(0, 0, width, height);
        // Back to one blend for every draw buffer, the one the state cache holds, so the cache is
        // right for draw buffers 1 and 2 too: the cache skips calls that match it.
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE);
        GL14.glBlendEquation(GL14.GL_FUNC_ADD);
    }

    private static boolean supported() {
        if (supported == null) {
            supported = GL.getCapabilities().OpenGL40;
            if (!supported) {
                ZPSMod.LOGGER.warn("Exhaust needs OpenGL 4.0 to blend its two targets separately; no exhaust will be drawn");
            }
        }
        return supported;
    }

    /** Sizes the targets to the main target, and clears them. False if they could not be made. */
    private static boolean prepare() {
        if (!supported()) {
            return false;
        }
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (main.width != width || main.height != height) {
            delete();
            width = main.width;
            height = main.height;
            layerWidth = (width + 1) / 2;
            layerHeight = (height + 1) / 2;
            depthTexture = texture(GL30.GL_DEPTH_COMPONENT32F, GL11.GL_DEPTH_COMPONENT);
            accumTexture = texture(GL30.GL_RGBA16F, GL11.GL_RGBA);
            revealTexture = texture(GL30.GL_RGBA16F, GL11.GL_RGBA);
            nearestTexture = texture(GL30.GL_R16F, GL11.GL_RED);
            layerFramebuffer = framebuffer(accumTexture, revealTexture, nearestTexture);
            if (layerFramebuffer == 0) {
                delete();
                return false;
            }
        }
        return true;
    }

    /**
     * Gives the layer the level's depth so far at half resolution, the furthest of each four pixels,
     * and clears its targets, then binds what was bound again.
     *
     * @return whether it could, so exhaust may be drawn into it
     */
    private static boolean prepareLayer() {
        ShaderInstance shader = depthShader;
        if (shader == null) {
            return false;
        }
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        int previous = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, layerFramebuffer);
        RenderSystem.viewport(0, 0, layerWidth, layerHeight);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        // Every pixel's depth is written, so there's no clearing it first
        shader.setSampler("SceneDepth", main.getDepthTextureId());
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        drawQuad(shader);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.colorMask(true, true, true, true);

        GL30.glClearBufferfv(GL11.GL_COLOR, 0, new float[]{0f, 0f, 0f, 0f});
        GL30.glClearBufferfv(GL11.GL_COLOR, 1, new float[]{1f, 1f, 1f, 1f});
        GL30.glClearBufferfv(GL11.GL_COLOR, 2, new float[]{NO_EXHAUST, 0f, 0f, 0f});
        if (scissor) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
        }
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previous);
        RenderSystem.viewport(0, 0, width, height);
        return true;
    }

    private static int texture(int internalFormat, int format) {
        int id = GlStateManager._genTexture();
        GlStateManager._bindTexture(id);
        ExhaustField.withPlainUnpack(() -> GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, layerWidth,
                layerHeight, 0, format, GL11.GL_FLOAT, (java.nio.ByteBuffer) null));
        // Only ever fetched texel by texel: the composite filters colour itself (see exhaust_composite.fsh)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL30.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL30.GL_CLAMP_TO_EDGE);
        GlStateManager._bindTexture(0);
        return id;
    }

    /** A framebuffer drawing to {@code colors}, draw buffer by draw buffer, with the layer's depth buffer. */
    private static int framebuffer(int... colors) {
        int previous = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        int id = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, id);
        int[] drawBuffers = new int[colors.length];
        for (int i = 0; i < colors.length; i++) {
            drawBuffers[i] = GL30.GL_COLOR_ATTACHMENT0 + i;
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, drawBuffers[i], GL11.GL_TEXTURE_2D, colors[i], 0);
        }
        GL20.glDrawBuffers(drawBuffers);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, depthTexture, 0);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            ZPSMod.LOGGER.error("Exhaust layer framebuffer incomplete: 0x{}", Integer.toHexString(status));
            GL30.glDeleteFramebuffers(id);
            return 0;
        }
        return id;
    }

    private static void delete() {
        if (layerFramebuffer != 0) {
            GL30.glDeleteFramebuffers(layerFramebuffer);
        }
        for (int texture : new int[]{depthTexture, accumTexture, revealTexture, nearestTexture}) {
            if (texture != 0) {
                GlStateManager._deleteTexture(texture);
            }
        }
        layerFramebuffer = 0;
        depthTexture = accumTexture = revealTexture = nearestTexture = 0;
        width = height = layerWidth = layerHeight = 0;
    }

    /**
     * Blends the layer over the finished image, where its nearest exhaust is no further than what's
     * there, as the depth test decides: {@code mix(image, exhaust, coverage)}. The image's alpha is
     * left as it is.
     *
     * <p>The blending is given twice, in the shader's JSON and here, and the two must agree. The
     * shader applies its own on the draw, but skips it when it matches the last blend mode any
     * shader applied, which other code may have changed since; this covers that case.
     */
    private static void composite(Matrix4f projection) {
        ShaderInstance shader = compositeShader;
        if (shader == null) {
            return;
        }
        shader.setSampler("Accum", accumTexture);
        shader.setSampler("Reveal", revealTexture);
        shader.setSampler("NearestDepth", nearestTexture);
        shader.safeGetUniform("ExhaustProjMat").set(projection);
        // A shader's blend mode enables blending only when the last one applied was opaque.
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        drawFullscreen(shader, GL11.GL_LEQUAL);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** One quad over the whole target, never depth-written, depth-tested by {@code depthFunc}. */
    private static void drawFullscreen(ShaderInstance shader, int depthFunc) {
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(depthFunc);
        RenderSystem.depthMask(false);
        drawQuad(shader);
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
    }

    /** One quad over the whole target, with the depth state as it is. */
    private static void drawQuad(ShaderInstance shader) {
        RenderSystem.disableCull();
        RenderSystem.setShader(() -> shader);
        BufferBuilder quad = Tesselator.getInstance().getBuilder();
        quad.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        quad.vertex(-1f, -1f, 0f).endVertex();
        quad.vertex(1f, -1f, 0f).endVertex();
        quad.vertex(1f, 1f, 0f).endVertex();
        quad.vertex(-1f, 1f, 0f).endVertex();
        BufferUploader.drawWithShader(quad.end());
        RenderSystem.enableCull();
    }
}
