// Only ever paired with the exhaust instance type, which puts each particle's heat in the texture
// coordinate. A varying of its own would not survive a shader pack's geometry stage under Colorwheel,
// which forwards only Flywheel's own attributes; the texture is plain white, so nothing is lost.

#include "zps:exhaust/face.glsl"

/// 1 white-hot through 0 cold smoke.
float zps_exhaustHeat() {
    return flw_vertexTexCoord.x;
}

/// The particle's colour and opacity at this fragment, given the shade of the face there (see
/// face.glsl): face shading for smoke, none for fire, which is emissive and flat.
vec4 zps_exhaustShade(float face) {
    vec4 color = flw_vertexColor;
    color.rgb *= mix(face, 1.0, zps_exhaustHeat());
    return color;
}

/// Distance from the eye along the view direction, in blocks.
float zps_exhaustViewDepth() {
    // Undone through the projection itself rather than its near and far: a far plane at infinity,
    // as Genesis sets one, makes the usual 2nf / (f + n - z(f - n)) infinity over infinity.
    return flw_projection[3][2] / ((2.0 * gl_FragCoord.z - 1.0) + flw_projection[2][2]);
}
