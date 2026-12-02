package g_mungus.zps.client.exhaust;

import dev.engine_room.flywheel.api.backend.Backend;
import dev.engine_room.flywheel.api.backend.BackendManager;
import dev.engine_room.flywheel.api.instance.InstanceType;
import dev.engine_room.flywheel.api.layout.IntegerRepr;
import dev.engine_room.flywheel.api.layout.LayoutBuilder;
import dev.engine_room.flywheel.api.material.CardinalLightingMode;
import dev.engine_room.flywheel.api.material.Material;
import dev.engine_room.flywheel.api.material.Transparency;
import dev.engine_room.flywheel.api.material.WriteMask;
import dev.engine_room.flywheel.api.model.IndexSequence;
import dev.engine_room.flywheel.api.model.Mesh;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.api.vertex.MutableVertexList;
import dev.engine_room.flywheel.lib.instance.SimpleInstanceType;
import dev.engine_room.flywheel.lib.material.SimpleMaterial;
import dev.engine_room.flywheel.lib.material.SimpleLightShader;
import dev.engine_room.flywheel.lib.material.SimpleMaterialShaders;
import dev.engine_room.flywheel.lib.model.QuadMesh;
import dev.engine_room.flywheel.lib.model.SingleMeshModel;
import g_mungus.zps.ZPSMod;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryUtil;

/**
 * The Flywheel side of exhaust particles: the instance type that reads the batch ring, the
 * material, and the cube every particle is drawn with.
 *
 * <p>Every particle is drawn once, writing both targets of the weighted blended transparency
 * {@link ExhaustLayer} composites. The layer recognises the material by identity and sends its
 * draws to its own targets with its own blending; the transparency and write mask here only have
 * to keep Flywheel from writing depth.
 *
 * <p>Under a shader pack, through Colorwheel, the pack draws Flywheel geometry into its own targets
 * and the layer cannot take the draws. Each particle is then drawn with {@link #PACK_MATERIAL}
 * instead: ordinary unsorted translucency that the pack lights and composites as it does any other.
 *
 * <p>The materials' fragment shaders read the heat the instance shader puts in the texture
 * coordinate, so the two only work as a pair; nothing else should draw with these materials.
 */
public final class ExhaustRendering {

    public static final InstanceType<ExhaustInstance> INSTANCE_TYPE = SimpleInstanceType.builder(ExhaustInstance::new)
            .layout(LayoutBuilder.create()
                    .scalar("slot", IntegerRepr.INT)
                    .build())
            .writer((ptr, instance) -> MemoryUtil.memPutInt(ptr, instance.slot))
            .vertexShader(ZPSMod.resource("exhaust/exhaust.vert"))
            .cullShader(ZPSMod.resource("exhaust/cull.glsl"))
            .build();

    /** Plain white, so sampling it at the heat the texture coordinate carries changes nothing. */
    private static final ResourceLocation WHITE = ZPSMod.resource("textures/effect/exhaust_white.png");

    /** Weighted colour, lit, fogged and summed, and alongside it transmittance and nearest depth. */
    public static final Material MATERIAL = SimpleMaterial.builder()
            .shaders(new SimpleMaterialShaders(
                    ZPSMod.resource("exhaust/material.vert"),
                    ZPSMod.resource("exhaust/exhaust.frag")))
            .texture(WHITE)
            .mipmap(false)
            .transparency(Transparency.TRANSLUCENT)
            .writeMask(WriteMask.COLOR)
            // Each particle is lit once, in the instance shader, from the sections the effect tracks.
            .light(new SimpleLightShader(ZPSMod.resource("exhaust/light.glsl")))
            // The fragment shader shades smoke by face itself and leaves fire unshaded.
            .cardinalLightingMode(CardinalLightingMode.OFF)
            .useOverlay(false)
            .build();

    /** Under a shader pack: colour over what is behind, lit and fogged by the pack. */
    public static final Material PACK_MATERIAL = SimpleMaterial.builderOf(MATERIAL)
            .shaders(new SimpleMaterialShaders(
                    ZPSMod.resource("exhaust/material.vert"),
                    ZPSMod.resource("exhaust/pack.frag")))
            .build();

    // Ahead of the models, whose meshes' static data is built from them. Per face of a unit cube
    // centred on the origin: normal, then two edge directions whose cross product is the normal,
    // so each quad winds anticlockwise seen from outside.
    private static final int[][] FACES = {
            {1, 0, 0, 0, 1, 0, 0, 0, 1},
            {-1, 0, 0, 0, 0, 1, 0, 1, 0},
            {0, 1, 0, 0, 0, 1, 1, 0, 0},
            {0, -1, 0, 1, 0, 0, 0, 0, 1},
            {0, 0, 1, 1, 0, 0, 0, 1, 0},
            {0, 0, -1, 0, 1, 0, 1, 0, 0},
    };
    private static final int[][] CORNERS = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
    private static final Vector4fc BOUNDS = new Vector4f(0, 0, 0, (float) Math.sqrt(0.75));

    public static final Model CUBE = new SingleMeshModel(new CornerCubeMesh(), MATERIAL);
    public static final Model PACK_CUBE = new SingleMeshModel(new CubeMesh(), PACK_MATERIAL);

    /** Colorwheel's backends, which Flywheel only picks while an Iris shader pack is in use. */
    private static final String COLORWHEEL = "colorwheel";

    private ExhaustRendering() {
    }

    /** Whether Flywheel draws through a shader pack, so exhaust must be drawn with {@link #PACK_MATERIAL}. */
    public static boolean throughShaderPack() {
        Backend backend = BackendManager.currentBackend();
        ResourceLocation id = Backend.REGISTRY.getId(backend);
        return id != null && COLORWHEEL.equals(id.getNamespace());
    }

    /** One axis of a face's corner, -1 or 1. */
    private static int cornerAxis(int[] face, int[] corner, int axis) {
        return face[axis] + corner[0] * face[3 + axis] + corner[1] * face[6 + axis];
    }

    private static void writeVertex(MutableVertexList vertices, int i, float x, float y, float z,
            float normalX, float normalY, float normalZ, boolean dilate) {
        vertices.x(i, x);
        vertices.y(i, y);
        vertices.z(i, z);
        vertices.r(i, 1);
        vertices.g(i, 1);
        vertices.b(i, 1);
        vertices.a(i, 1);
        vertices.u(i, dilate ? 1 : 0);
        vertices.v(i, 0);
        vertices.overlay(i, OverlayTexture.NO_OVERLAY);
        vertices.light(i, 0);
        vertices.normalX(i, normalX);
        vertices.normalY(i, normalY);
        vertices.normalZ(i, normalZ);
    }

    /**
     * The cube under a shader pack: four corners a face, each face with its own normal, for the
     * pack to light by. The texture coordinate, which exhaust.vert replaces with heat, is 0: the
     * cube is not grown for a coverage test.
     */
    private static final class CubeMesh implements QuadMesh {

        @Override
        public int vertexCount() {
            return FACES.length * 4;
        }

        @Override
        public void write(MutableVertexList vertices) {
            int i = 0;
            for (int[] f : FACES) {
                for (int[] c : CORNERS) {
                    writeVertex(vertices, i++, 0.5f * cornerAxis(f, c, 0), 0.5f * cornerAxis(f, c, 1),
                            0.5f * cornerAxis(f, c, 2), f[0], f[1], f[2], false);
                }
            }
        }

        @Override
        public Vector4fc boundingSphere() {
            return BOUNDS;
        }
    }

    /**
     * The layer's cube: its eight corners, shared by the faces that meet there, so the instance
     * shader works each particle out eight times rather than twenty-four. Nothing in the layer reads
     * a normal: exhaust.frag shades by the face its ray meets. The texture coordinate is 1, to grow
     * the cube for the layer's coverage test (see exhaust.vert).
     */
    private static final class CornerCubeMesh implements Mesh {

        /** Corner i is at -0.5 or 0.5 along x, y and z by bits 0, 1 and 2. */
        private static int corner(int[] face, int[] corner) {
            int index = 0;
            for (int axis = 0; axis < 3; axis++) {
                if (cornerAxis(face, corner, axis) > 0) {
                    index |= 1 << axis;
                }
            }
            return index;
        }

        /** Two triangles a face, wound as QuadIndexSequence winds a quad. */
        private static final int[] INDICES = new int[FACES.length * 6];
        static {
            int i = 0;
            for (int[] f : FACES) {
                int[] quad = new int[4];
                for (int c = 0; c < 4; c++) {
                    quad[c] = corner(f, CORNERS[c]);
                }
                for (int q : new int[]{0, 1, 2, 0, 2, 3}) {
                    INDICES[i++] = quad[q];
                }
            }
        }

        /** Flywheel keys index sequences by identity: one for every mesh of this kind. */
        private static final IndexSequence SEQUENCE = (ptr, count) -> {
            for (int i = 0; i < count; i++) {
                MemoryUtil.memPutInt(ptr + 4L * i, INDICES[i]);
            }
        };

        @Override
        public int vertexCount() {
            return 8;
        }

        @Override
        public void write(MutableVertexList vertices) {
            float normal = (float) (1 / Math.sqrt(3));
            for (int i = 0; i < 8; i++) {
                float x = (i & 1) != 0 ? 1 : -1;
                float y = (i & 2) != 0 ? 1 : -1;
                float z = (i & 4) != 0 ? 1 : -1;
                writeVertex(vertices, i, 0.5f * x, 0.5f * y, 0.5f * z, normal * x, normal * y, normal * z, true);
            }
        }

        @Override
        public IndexSequence indexSequence() {
            return SEQUENCE;
        }

        @Override
        public int indexCount() {
            return INDICES.length;
        }

        @Override
        public Vector4fc boundingSphere() {
            return BOUNDS;
        }
    }
}
