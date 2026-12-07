#version 330
/*
 * Salt's Anti Aliasing post-processing shader.
 *
 * NIS-style sharpening pass that restores perceived detail after the scene has been rendered or upscaled at a different resolution.
 * The JSON post-effect definitions bind these samplers and uniform blocks at runtime,
 * so the shader comments focus on the math and data flow inside the pass.
 */


// Scene, history, depth, or helper textures supplied by Minecraft's post-effect chain.
uniform sampler2D InSampler;

// Packed runtime parameters; Java updates these values each frame or whenever config changes.
layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform NisSharpenConfig {
    float Sharpness;
    float EdgeBoost;
    float ClampBoost;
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

float luma(vec3 color) {
    return dot(color, vec3(0.299, 0.587, 0.114));
}

// Executes the per-pixel resolve/upscale/debug operation for this pass.
void main() {
    // Work in texel-relative offsets so the same shader scales across window sizes.
    vec2 texelSize = 1.0 / InSize;

    vec3 center = texture(InSampler, texCoord).rgb;
    vec3 north = texture(InSampler, texCoord + vec2(0.0, -texelSize.y)).rgb;
    vec3 south = texture(InSampler, texCoord + vec2(0.0, texelSize.y)).rgb;
    vec3 west = texture(InSampler, texCoord + vec2(-texelSize.x, 0.0)).rgb;
    vec3 east = texture(InSampler, texCoord + vec2(texelSize.x, 0.0)).rgb;
    vec3 northWest = texture(InSampler, texCoord + vec2(-texelSize.x, -texelSize.y)).rgb;
    vec3 northEast = texture(InSampler, texCoord + vec2(texelSize.x, -texelSize.y)).rgb;
    vec3 southWest = texture(InSampler, texCoord + vec2(-texelSize.x, texelSize.y)).rgb;
    vec3 southEast = texture(InSampler, texCoord + vec2(texelSize.x, texelSize.y)).rgb;

    vec3 blurred =
            center * 0.25 +
            (north + south + west + east) * 0.125 +
            (northWest + northEast + southWest + southEast) * 0.0625;

    float centerLuma = luma(center);
    float edgeSignal = max(
            max(abs(centerLuma - luma(north)), abs(centerLuma - luma(south))),
            max(abs(centerLuma - luma(west)), abs(centerLuma - luma(east)))
    );

    float adaptiveBoost = mix(0.75, EdgeBoost, smoothstep(0.01, 0.12, edgeSignal));
    vec3 sharpened = center + (center - blurred) * (Sharpness * 4.0 * adaptiveBoost);

    vec3 minNeighborhood = min(
            center,
            min(
                    min(min(north, south), min(west, east)),
                    min(min(northWest, northEast), min(southWest, southEast))
            )
    );
    vec3 maxNeighborhood = max(
            center,
            max(
                    max(max(north, south), max(west, east)),
                    max(max(northWest, northEast), max(southWest, southEast))
            )
    );

    vec3 clampPad = (maxNeighborhood - minNeighborhood) * ClampBoost;
    vec3 outputColor = clamp(sharpened, minNeighborhood - clampPad, maxNeighborhood + clampPad);
    fragColor = saltDither(vec4(outputColor, 1.0));
}
