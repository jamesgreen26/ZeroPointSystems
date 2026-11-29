package g_mungus.zps.client.exhaust;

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
import dev.engine_room.flywheel.lib.model.SingleMeshModel;
import g_mungus.zps.ZPSMod;
import net.minecraft.client.renderer.texture.OverlayTexture;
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
 * <p>The material's fragment shader reads a varying the instance shader writes, so the two only
 * work as a pair; nothing else should draw with this material.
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

    /** Weighted colour, lit, fogged and summed, and alongside it transmittance and nearest depth. */
    public static final Material MATERIAL = SimpleMaterial.builder()
            .shaders(new SimpleMaterialShaders(
                    ZPSMod.resource("exhaust/material.vert"),
                    ZPSMod.resource("exhaust/exhaust.frag")))
            .transparency(Transparency.TRANSLUCENT)
            .writeMask(WriteMask.COLOR)
            // Each particle is lit once, in the instance shader, from the sections the effect tracks.
            .light(new SimpleLightShader(ZPSMod.resource("exhaust/light.glsl")))
            // The fragment shader shades smoke by face itself and leaves fire unshaded.
            .cardinalLightingMode(CardinalLightingMode.OFF)
            .useOverlay(false)
            .build();

    // Ahead of the model, whose mesh's static data is built from them. Per face of a unit cube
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

    private ExhaustRendering() {
    }

    /** One axis of a face's corner, -1 or 1. */
    private static int cornerAxis(int[] face, int[] corner, int axis) {
        return face[axis] + corner[0] * face[3 + axis] + corner[1] * face[6 + axis];
    }

    /**
     * A unit cube centred on the origin, so the shader can scale it about the particle's centre:
     * its eight corners, shared by the faces that meet there, so the instance shader works each
     * particle out eight times rather than twenty-four. Nothing reads a normal: exhaust.frag shades
     * by the face its ray meets.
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
                vertices.x(i, 0.5f * x);
                vertices.y(i, 0.5f * y);
                vertices.z(i, 0.5f * z);
                vertices.r(i, 1);
                vertices.g(i, 1);
                vertices.b(i, 1);
                vertices.a(i, 1);
                vertices.u(i, 0);
                vertices.v(i, 0);
                vertices.overlay(i, OverlayTexture.NO_OVERLAY);
                vertices.light(i, 0);
                vertices.normalX(i, normal * x);
                vertices.normalY(i, normal * y);
                vertices.normalZ(i, normal * z);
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
