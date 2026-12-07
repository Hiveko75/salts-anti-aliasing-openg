#version 330
/*
 * Salt's Anti Aliasing post-processing shader.
 *
 * SMAA neighborhood pass that applies the edge weights to produce the final spatially smoothed color.
 * The JSON post-effect definitions bind these samplers and uniform blocks at runtime,
 * so the shader comments focus on the math and data flow inside the pass.
 */


// Scene, history, depth, or helper textures supplied by Minecraft's post-effect chain.
uniform sampler2D ColorSampler;
uniform sampler2D WeightsSampler;

// Packed runtime parameters; Java updates these values each frame or whenever config changes.
layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

// Full-screen pass coordinates and final color output for the current pixel.
in vec2 texCoord;

out vec4 fragColor;

// Vanilla Finest: the result goes into an 8-bit working copy. Rounding it with a small noise (less than one
// brightness step) keeps the smooth gradients of a main picture with more colour depth (cbbg's 16-bit one);
// plain rounding would bring back the colour bands there. A value that already sits on an 8-bit step stays
// exactly as it is, so with an 8-bit main picture only the pixels this pass changed can differ, by one step.
vec4 saltDither(vec4 color) {
    vec3 c = clamp(color.rgb, 0.0, 1.0);
    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    return vec4(floor(c * 255.0 + noise) / 255.0, color.a);
}

// Executes the per-pixel resolve/upscale/debug operation for this pass.
void main() {
    // Work in texel-relative offsets so the same shader scales across window sizes.
    vec2 texel = 1.0 / InSize;

    vec3 center = texture(ColorSampler, texCoord).rgb;
    vec3 west = texture(ColorSampler, texCoord + vec2(-texel.x, 0.0)).rgb;
    vec3 east = texture(ColorSampler, texCoord + vec2(texel.x, 0.0)).rgb;
    vec3 north = texture(ColorSampler, texCoord + vec2(0.0, -texel.y)).rgb;
    vec3 south = texture(ColorSampler, texCoord + vec2(0.0, texel.y)).rgb;

    vec4 weights = texture(WeightsSampler, texCoord);
    float totalWeight = weights.r + weights.g + weights.b + weights.a;

    vec3 resolved = center;
    if (totalWeight > 0.0001) {
        vec3 blended =
                center +
                west * weights.r +
                east * weights.g +
                north * weights.b +
                south * weights.a;

        resolved = blended / (1.0 + totalWeight);
        vec3 minNeighborhood = min(center, min(min(west, east), min(north, south)));
        vec3 maxNeighborhood = max(center, max(max(west, east), max(north, south)));
        resolved = clamp(resolved, minNeighborhood, maxNeighborhood);
    }

    fragColor = saltDither(vec4(resolved, 1.0));
}
