#version 330

// The level's depth at half resolution, for the exhaust layer to be drawn against: each pixel the
// furthest of the four it stands for, so exhaust is drawn wherever any of them would show it. The
// composite's depth test, at full resolution, drops it from those where something's in front. See
// ExhaustLayer.
uniform sampler2D SceneDepth;

void main() {
    ivec2 last = textureSize(SceneDepth, 0) - 1;
    ivec2 corner = ivec2(gl_FragCoord.xy) * 2;
    float furthest = texelFetch(SceneDepth, min(corner, last), 0).r;
    furthest = max(furthest, texelFetch(SceneDepth, min(corner + ivec2(1, 0), last), 0).r);
    furthest = max(furthest, texelFetch(SceneDepth, min(corner + ivec2(0, 1), last), 0).r);
    furthest = max(furthest, texelFetch(SceneDepth, min(corner + ivec2(1, 1), last), 0).r);
    gl_FragDepth = furthest;
}
