#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

// Same as minecraft:core/rendertype_text but with bilinear
uniform sampler2D Sampler0;

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
flat in ivec4 glyphRect;

out vec4 fragColor;

vec4 fetchTexel(ivec2 pos, ivec2 maxPos) {
    bool knownRect = glyphRect.z > glyphRect.x && glyphRect.w > glyphRect.y;
    if (knownRect && (any(lessThan(pos, glyphRect.xy)) || any(greaterThanEqual(pos, glyphRect.zw)))) {
        return vec4(0.0);
    }
    return texelFetch(Sampler0, clamp(pos, ivec2(0), maxPos), 0);
}

void main() {
    ivec2 size = textureSize(Sampler0, 0);
    vec2 texel = texCoord0 * vec2(size);


    const float FULL_BLEND_UNTIL = 2.0;
    const float MIN_BLEND = 0.25;
    vec2 seam = floor(texel + 0.5);
    vec2 texelsPerPixel = max(fwidth(texel), vec2(1.0e-5));
    vec2 blendPixels = clamp(FULL_BLEND_UNTIL * texelsPerPixel, MIN_BLEND, 1.0);
    texel = seam + clamp((texel - seam) / (texelsPerPixel * blendPixels), -0.5, 0.5);

    // Bilinear between 4 surrounding texel centres
    vec2 p = texel - 0.5;
    ivec2 base = ivec2(floor(p));
    vec2 f = p - vec2(base);
    ivec2 maxPos = size - 1;

    vec4 t00 = fetchTexel(base, maxPos);
    vec4 t10 = fetchTexel(base + ivec2(1, 0), maxPos);
    vec4 t01 = fetchTexel(base + ivec2(0, 1), maxPos);
    vec4 t11 = fetchTexel(base + ivec2(1, 1), maxPos);

    float w00 = (1.0 - f.x) * (1.0 - f.y);
    float w10 = f.x * (1.0 - f.y);
    float w01 = (1.0 - f.x) * f.y;
    float w11 = f.x * f.y;

    float a = t00.a * w00 + t10.a * w10 + t01.a * w01 + t11.a * w11;
    if (a <= 0.0) {
        discard;
    }

    vec3 rgb = (t00.rgb * t00.a * w00 + t10.rgb * t10.a * w10 + t01.rgb * t01.a * w01 + t11.rgb * t11.a * w11) / a;
    vec4 color = vec4(rgb, a) * vertexColor * ColorModulator;

    if (color.a < 0.01) {
        discard;
    }

    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
