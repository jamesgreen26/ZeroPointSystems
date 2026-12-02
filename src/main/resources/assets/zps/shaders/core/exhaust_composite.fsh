#version 330

// Resolves the exhaust layer, drawn at half resolution, over the finished level, by blending into it
// rather than reading a copy of it: a copy is a store and reload of the whole image on a tiled GPU.
// See ExhaustLayer.
//
// Exhaust colour and coverage, blended by source alpha, so mix(image, exhaust, coverage). Only
// where the nearest exhaust is no further than what's in the depth buffer, as the depth test
// decides: this writes the nearest exhaust's depth, tested LEQUAL. The depth buffer cannot be
// sampled for this instead: it is the target's own, and on a tiled GPU what was drawn into it
// last is still in tile memory, not in the texture. The image's alpha is left as it is.
uniform sampler2D Accum;
uniform sampler2D Reveal;
uniform sampler2D NearestDepth;
// The level's projection. Not ProjMat, which vanilla sets to its own on every draw.
uniform mat4 ExhaustProjMat;

out vec4 fragColor;

// Slack for comparing the exhaust's depth with the depth buffer's, in blocks.
const float DEPTH_EPSILON = 0.05;

// One layer pixel's weighted average colour, and how much it counts in the filter: its share by
// distance, and none if no exhaust is there.
void addTexel(ivec2 texel, float share, ivec2 last, inout vec3 color, inout float total) {
    vec4 accum = texelFetch(Accum, clamp(texel, ivec2(0), last), 0);
    if (accum.a > 1e-5) {
        color += share * accum.rgb / accum.a;
        total += share;
    }
}

void main() {
    // Each layer pixel stands for two by two here, and holds the revealage of each of the four in
    // its own channel (see exhaust.frag): coverage is exact, per pixel.
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    ivec2 texel = pixel / 2;
    vec4 reveals = texelFetch(Reveal, texel, 0);
    // This pixel's channel, x then y, low then high, picked arithmetically: macOS's compiler got a
    // ternary pick between swizzles (sub.y == 0 ? reveals.rg : reveals.ba) wrong, reading 0 for 1.
    ivec2 sub = pixel - texel * 2;
    int channel = sub.x + 2 * sub.y;
    float reveal = dot(reveals, vec4(equal(ivec4(channel), ivec4(0, 1, 2, 3))));
    float coverage = 1.0 - reveal;
    if (coverage < 1.0 / 255.0) {
        discard;
    }

    // The nearest exhaust, brought forward by the slack, as the depth buffer holds depth. The sky,
    // cleared to the far end, is behind any of it, also past an infinite far plane.
    float nearest = texelFetch(NearestDepth, texel, 0).r;
    vec4 clip = ExhaustProjMat * vec4(0.0, 0.0, -(nearest - DEPTH_EPSILON), 1.0);
    gl_FragDepth = clamp(clip.z / clip.w * 0.5 + 0.5, 0.0, 1.0);

    // Colour is smooth enough at half resolution: filtered between the four nearest layer pixels.
    // Each is averaged by its own weights before they're filtered together, as the weights run to
    // thousands of times as much near as far: filtered first, a near cube's colour would spread
    // over the far exhaust just past its edge. Pixels without exhaust are left out.
    ivec2 last = textureSize(Accum, 0) - 1;
    vec2 position = gl_FragCoord.xy / 2.0 - 0.5;
    ivec2 low = ivec2(floor(position));
    vec2 f = position - vec2(low);
    vec3 color = vec3(0.0);
    float total = 0.0;
    addTexel(low, (1.0 - f.x) * (1.0 - f.y), last, color, total);
    addTexel(low + ivec2(1, 0), f.x * (1.0 - f.y), last, color, total);
    addTexel(low + ivec2(0, 1), (1.0 - f.x) * f.y, last, color, total);
    addTexel(low + ivec2(1, 1), f.x * f.y, last, color, total);
    fragColor = vec4(color / max(total, 1e-5), coverage);
}
