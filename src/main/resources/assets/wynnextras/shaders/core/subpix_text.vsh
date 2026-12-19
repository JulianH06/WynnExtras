#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>


layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV2;

layout(location = 0) out vec4 vertexColor;
layout(location = 1) out vec2 texCoord0;
layout(location = 2) flat out ivec4 glyphRect;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    vertexColor = Color;
    texCoord0 = UV0;

    ivec2 bits = UV2 & 0xFFFF;
    ivec2 rectMin = bits & 0xFF;
    ivec2 rectSize = (bits >> 8) & 0x7F;
    glyphRect = ivec4(rectMin, rectMin + rectSize);
}
