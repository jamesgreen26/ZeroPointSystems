// Block-style face shading, shared by the instance shader and the materials' fragment shaders:
// top 1, bottom 0.5, north/south 0.8, east/west 0.6. Faces of a tumbling cube are tilted, so the
// shades are blended by how much the face points each way.

/// The shade of a face pointing along the unit normal n, in world space.
float zps_exhaustFaceShade(vec3 n) {
    return dot(n * n, vec3(0.6, n.y > 0.0 ? 1.0 : 0.5, 0.8));
}
