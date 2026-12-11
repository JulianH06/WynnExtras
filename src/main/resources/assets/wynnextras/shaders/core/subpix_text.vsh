#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// Same as minecraft:core/rendertype_text but without lightmap, and glyph passed in as vertex instead of uniform

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
flat out ivec4 glyphRect;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vertexColor = Color;
    texCoord0 = UV0;

    ivec2 bits = UV2 & 0xFFFF;
    ivec2 rectMin = bits & 0xFF;
    ivec2 rectSize = (bits >> 8) & 0x7F;
    glyphRect = ivec4(rectMin, rectMin + rectSize);
}
