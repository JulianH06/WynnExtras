#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// Like minecraft:core/position_tex_color, with the texel rect of the drawn region passed through UV1 (min) and UV2 (max)

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;

out vec4 vertexColor;
out vec2 texCoord0;
flat out ivec4 regionRect;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    vertexColor = Color;
    texCoord0 = UV0;
    regionRect = ivec4(UV1, UV2);
}
