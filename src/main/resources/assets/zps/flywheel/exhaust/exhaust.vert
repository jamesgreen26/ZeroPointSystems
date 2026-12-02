#include "zps:exhaust/batch.glsl"
#include "zps:exhaust/face.glsl"

// For exhaust.frag's coverage test, in the cube's own units, where it spans -0.5 to 0.5 each way:
// the point drawn, and the eye. Then the shade of each face the eye sees, by the cube's own axis
// it faces along: the layer's cube shares its corners between faces, so has no normal per face,
// and exhaust.frag picks the face its ray meets. Unused under a shader pack, whose pack.frag
// never reads them.
out vec3 zps_exhaustLocal;
flat out vec3 zps_exhaustEye;
flat out vec3 zps_exhaustFaceShades;

// How far the layer's cubes are grown, in full resolution pixels at their furthest. A layer pixel
// gets a fragment only where its centre is covered, but exhaust.frag tests four points around it
// up to 0.71 pixels away: grown by at least that, every pixel any point is covered in is drawn,
// and the test trims the cube back to its true outline.
const float ZPS_EXHAUST_GROW_PIXELS = 1.0;

void flw_instanceVertex(in FlwInstance i) {
    ZpsExhaustParticle p;
#ifdef _CLRWL_IS_SHADOW_PASS
    // A shader pack's shadow pass under Colorwheel: translucent smoke would cast solid cubes.
    bool drawn = false;
#else
    bool drawn = zps_exhaustParticle(i.slot, zps_exhaustBatchOf(i.slot), p);
#endif
    if (!drawn) {
        // Collapse the cube to a point: zero-area triangles are dropped before rasterising.
        flw_vertexPos = vec4(0.0, 0.0, 0.0, 1.0);
        flw_vertexTexCoord = vec2(0.0);
        zps_exhaustLocal = vec3(0.0);
        zps_exhaustEye = vec3(0.0);
        zps_exhaustFaceShades = vec3(0.0);
        return;
    }
    // One light per particle, from the block its centre is in, like a vanilla particle. The effect
    // tracks every section a plume can reach, so a miss means a bug and shows as black.
    vec2 light;
    if (!flw_lightFetch(ivec3(floor(p.position)) + flw_renderOrigin, light)) {
        light = vec2(0.0);
    }
    // The mesh's texture coordinate says whether it's drawn into the layer (see ExhaustRendering).
    float grow = 1.0;
    if (flw_vertexTexCoord.x > 0.5) {
        float furthest = distance(p.position, flw_cameraPos) + p.size;
        float pixel = 2.0 * furthest / (flw_projection[1][1] * flw_viewportSize.y);
        grow += 2.0 * ZPS_EXHAUST_GROW_PIXELS * pixel / p.size;
    }
    zps_exhaustLocal = flw_vertexPos.xyz * grow;
    zps_exhaustEye = transpose(p.rotation) * (flw_cameraPos - p.position) / p.size;
    // The face the eye sees along each axis is the one on its side; the eye is never inside a
    // cube that's drawn (see batch.glsl's near clearance).
    vec3 facing = 2.0 * vec3(greaterThanEqual(zps_exhaustEye, vec3(0.0))) - 1.0;
    zps_exhaustFaceShades = vec3(
            zps_exhaustFaceShade(facing.x * p.rotation[0]),
            zps_exhaustFaceShade(facing.y * p.rotation[1]),
            zps_exhaustFaceShade(facing.z * p.rotation[2]));
    flw_vertexPos = vec4(p.position + p.rotation * zps_exhaustLocal * p.size, 1.0);
    flw_vertexNormal = p.rotation * flw_vertexNormal;
    flw_vertexColor = p.color;
    flw_vertexLight = light;
    // Read back by shade.glsl.
    flw_vertexTexCoord = vec2(p.heat, 0.0);
}
