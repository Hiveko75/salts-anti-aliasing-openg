#version 450
/*
 * SMAA 1x neighborhood resolve. The reference gather chooses the dominant
 * orientation and blends the exact coverage pair with fractional offsets,
 * retaining fine texture detail and the source alpha channel.
 */

uniform sampler2D ColorSampler;
uniform sampler2D WeightsSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// Vanilla Finest: the result goes into an 8-bit working copy. Rounding it with a small noise (less than one
// brightness step) keeps the smooth gradients of a main picture with more colour depth (cbbg's 16-bit one);
// plain rounding would bring back the colour bands there. A value that already sits on an 8-bit step stays
// exactly as it is, so with an 8-bit main picture only the pixels this pass changed can differ, by one step.
vec4 saltDither(vec4 color) {
    vec3 c = clamp(color.rgb, 0.0, 1.0);
    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    return vec4(floor(c * 255.0 + noise) / 255.0, color.a);
}

#define SMAA_GLSL_3 1
layout(std140) uniform SmaaConfig {
    float EdgeThreshold;
    float SearchSteps;
    float DiagonalSteps;
    float CornerRounding;
};
#define SMAA_THRESHOLD EdgeThreshold
#define SMAA_MAX_SEARCH_STEPS int(SearchSteps)
#define SMAA_MAX_SEARCH_STEPS_DIAG int(DiagonalSteps)
#define SMAA_CORNER_ROUNDING int(CornerRounding)
#define SMAA_RT_METRICS vec4(1.0 / InSize, InSize)
#include <salts_anti_aliasing:smaa.glsl>

void main() {
    vec4 offset;
    SMAANeighborhoodBlendingVS(texCoord, offset);
    fragColor = saltDither(SMAANeighborhoodBlendingPS(texCoord, offset, ColorSampler, WeightsSampler));
}
