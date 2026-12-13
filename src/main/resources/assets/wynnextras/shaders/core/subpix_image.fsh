#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in vec4 vertexColor;
in vec2 texCoord0;
flat in ivec4 regionRect;

out vec4 fragColor;

const int MAX_TAPS = 10;

vec4 fetchTexel(ivec2 pos) {
    if (pos.x < regionRect.x || pos.y < regionRect.y || pos.x >= regionRect.z || pos.y >= regionRect.w) {
        return vec4(0.0);
    }
    return texelFetch(Sampler0, pos, 0);
}

void axisTap(int k, float lo, float hi, bool exact, out int index, out float weight) {
    if (exact) {
        float start = floor(lo) + float(k);
        index = int(start);
        weight = max(min(hi, start + 1.0) - max(lo, start), 0.0);
    } else {
        float stepSize = (hi - lo) / float(MAX_TAPS);
        index = int(floor(lo + (float(k) + 0.5) * stepSize));
        weight = stepSize;
    }
}

void main() {
    vec2 texSize = vec2(textureSize(Sampler0, 0));
    vec2 texel = texCoord0 * texSize;

    vec2 footprint = max(fwidth(texel), vec2(1e-4));
    vec2 lo = texel - footprint * 0.5;
    vec2 hi = texel + footprint * 0.5;

    vec2 regionMin = vec2(regionRect.xy);
    vec2 regionMax = vec2(regionRect.zw);
    lo = clamp(lo, regionMin, regionMax - 1e-3);
    hi = clamp(hi, lo + 1e-3, regionMax);

    int spanX = int(ceil(hi.x) - floor(lo.x));
    int spanY = int(ceil(hi.y) - floor(lo.y));
    bool exactX = spanX <= MAX_TAPS;
    bool exactY = spanY <= MAX_TAPS;
    int tapsX = exactX ? spanX : MAX_TAPS;
    int tapsY = exactY ? spanY : MAX_TAPS;

    vec3 rgb = vec3(0.0);
    float alpha = 0.0;
    float total = 0.0;

    for (int j = 0; j < tapsY; j++) {
        int ty;
        float wy;
        axisTap(j, lo.y, hi.y, exactY, ty, wy);

        for (int i = 0; i < tapsX; i++) {
            int tx;
            float wx;
            axisTap(i, lo.x, hi.x, exactX, tx, wx);

            float w = wx * wy;
            vec4 t = fetchTexel(ivec2(tx, ty));
            rgb += t.rgb * t.a * w;
            alpha += t.a * w;
            total += w;
        }
    }

    if (alpha <= 0.0 || total <= 0.0) {
        discard;
    }

    vec4 color = vec4(rgb / alpha, alpha / total) * vertexColor;
    if (color.a < 0.004) {
        discard;
    }
    fragColor = color * ColorModulator;
}
