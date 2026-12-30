#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:frame.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in vec4 Style;
layout(location = 4) in vec4 Normal;

layout(location = 0) out vec3 place;
layout(location = 1) out vec2 uv;
layout(location = 2) out vec4 color;
layout(location = 3) out vec4 style;
layout(location = 4) out vec4 normal;

void main() {
    place = Position;
    uv = UV0;
    color = Color;
    style = Style;
    normal = Normal;
    gl_Position = ViewProj * vec4(Position, 1.);
}
