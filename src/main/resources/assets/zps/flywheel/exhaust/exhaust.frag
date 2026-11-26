#include "zps:exhaust/shade.glsl"

// Weighted blended transparency (McGuire and Bavoil 2013) in one draw, into a layer half the
// resolution of the level each way. ExhaustLayer binds three targets as draw buffers 0 to 2 and
// blends each its own way (glBlendFunci):
//
//   0 accumulation: blended additively, colour scaled by alpha, so it sums rgb * a * w and a * w.
//     This is flw_fragColor, which Flywheel lights and fogs after this function, colour alone.
//   1 revealage, one channel per full resolution pixel of the four this layer pixel stands for:
//     blended multiplicatively, so each ends up as the product of every fragment's (1 - a) there,
//     how much of what is behind shows through. Written here, so unlit and unfogged.
//   2 nearest exhaust depth, blended by minimum, for the composite's depth test.
//
// Colour is shaded once per layer pixel, but coverage is worked out at each of the four: a ray
// from the eye through each is tested against the particle's cube, so its outline is as sharp as
// at full resolution. The whole cube rather than the face drawn, so its own edges leave no seams.
//
// Flywheel binds its own output to location 0 before linking, so these can take 1 and 2.
layout(location = 1) out vec4 zps_exhaustReveal;
layout(location = 2) out float zps_exhaustDepth;

in vec3 zps_exhaustLocal;
flat in vec3 zps_exhaustEye;

// From how far from the eye exhaust fades in, to how far it's whole, in blocks.
const float NEAR_FADE_START = 0.3;
const float NEAR_FADE_END = 1.5;

/// Whether a ray from the eye along dir hits the cube, in the cube's units (see exhaust.vert).
float zps_exhaustHits(vec3 dir) {
    // Nudged off zero, so an axis it runs along gives infinities rather than 0 * infinity.
    dir = mix(dir, vec3(1e-6), lessThan(abs(dir), vec3(1e-6)));
    vec3 perUnit = 1.0 / dir;
    vec3 a = (-0.5 - zps_exhaustEye) * perUnit;
    vec3 b = (0.5 - zps_exhaustEye) * perUnit;
    vec3 tIn = min(a, b);
    vec3 tOut = max(a, b);
    float enter = max(max(tIn.x, tIn.y), max(tIn.z, 0.0));
    float leave = min(tOut.x, min(tOut.y, tOut.z));
    return enter <= leave ? 1.0 : 0.0;
}

void flw_materialFragment() {
    // Before anything can discard: derivatives need the whole 2x2 quad.
    vec3 dx = 0.25 * dFdx(zps_exhaustLocal);
    vec3 dy = 0.25 * dFdy(zps_exhaustLocal);

    vec4 color = zps_exhaustShade();
    // Faded out right by the eye. A face there seen nearly edge on, its plane all but through the
    // eye, is a sliver across the whole screen, and the weighting below counts the nearest most, as
    // much as thousands of times what's a few blocks off: it would show as a line of its colour.
    float z = zps_exhaustViewDepth();
    color.a *= smoothstep(NEAR_FADE_START, NEAR_FADE_END, z);
    if (color.a < 1.0 / 255.0) {
        discard;
    }

    // The four full resolution pixel centres, a quarter of a layer pixel off its centre each way,
    // in the order ExhaustLayer's composite reads them: x then y, low then high. The points are on
    // the plane of the face drawn, which the rays carry on through to wherever they meet the cube.
    vec3 ray = zps_exhaustLocal - zps_exhaustEye;
    vec4 covered = vec4(
            zps_exhaustHits(ray - dx - dy),
            zps_exhaustHits(ray + dx - dy),
            zps_exhaustHits(ray - dx + dy),
            zps_exhaustHits(ray + dx + dy));
    // Only the cube grown for the test is here (see exhaust.vert).
    float coverage = dot(covered, vec4(0.25));
    if (coverage == 0.0) {
        discard;
    }

    // Equation 7 of the paper: nearer fragments count for more, so a near plume is not averaged
    // away by a far one behind it. Counted by how much of the layer pixel the cube covers, so a
    // colour shared by all four pixels leans to what covers most of them.
    float weight = clamp(10.0 / (1e-5 + pow(z / 5.0, 2.0) + pow(z / 200.0, 6.0)), 1e-2, 3e3);
    flw_fragColor = vec4(color.rgb, color.a * weight * coverage);
    flw_fragLight = mix(flw_fragLight, vec2(1.0), zps_exhaustHeat());
    zps_exhaustReveal = color.a * covered;
    zps_exhaustDepth = z;
}
