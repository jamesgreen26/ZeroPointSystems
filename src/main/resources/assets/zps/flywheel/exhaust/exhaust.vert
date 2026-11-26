#include "zps:exhaust/batch.glsl"

out float zps_exhaustHeat;
// For exhaust.frag's coverage test, in the cube's own units, where it spans -0.5 to 0.5 each way:
// the point drawn, and the eye.
out vec3 zps_exhaustLocal;
flat out vec3 zps_exhaustEye;

// How far the layer's cubes are grown, in full resolution pixels at their furthest. A layer pixel
// gets a fragment only where its centre is covered, but exhaust.frag tests four points around it
// up to 0.71 pixels away: grown by at least that, every pixel any point is covered in is drawn,
// and the test trims the cube back to its true outline.
const float ZPS_EXHAUST_GROW_PIXELS = 1.0;

void flw_instanceVertex(in FlwInstance i) {
    ZpsExhaustParticle p;
    if (!zps_exhaustParticle(i.slot, p)) {
        // Collapse the cube to a point: zero-area triangles are dropped before rasterising.
        flw_vertexPos = vec4(0.0, 0.0, 0.0, 1.0);
        zps_exhaustHeat = 0.0;
        zps_exhaustLocal = vec3(0.0);
        zps_exhaustEye = vec3(0.0);
        return;
    }
    // One light per particle, from the block its centre is in, like a vanilla particle. The effect
    // tracks every section a plume can reach, so a miss means a bug and shows as black.
    vec2 light;
    if (!flw_lightFetch(ivec3(floor(p.position)) + flw_renderOrigin, light)) {
        light = vec2(0.0);
    }
    float furthest = distance(p.position, flw_cameraPos) + p.size;
    float pixel = 2.0 * furthest / (flw_projection[1][1] * flw_viewportSize.y);
    float grow = 1.0 + 2.0 * ZPS_EXHAUST_GROW_PIXELS * pixel / p.size;
    zps_exhaustLocal = flw_vertexPos.xyz * grow;
    zps_exhaustEye = transpose(p.rotation) * (flw_cameraPos - p.position) / p.size;
    flw_vertexPos = vec4(p.position + p.rotation * zps_exhaustLocal * p.size, 1.0);
    flw_vertexNormal = p.rotation * flw_vertexNormal;
    flw_vertexColor = p.color;
    flw_vertexLight = light;
    zps_exhaustHeat = p.heat;
}
