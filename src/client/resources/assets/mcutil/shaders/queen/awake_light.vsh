#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:queen.glsl>

// The lights of the white void, as in fx/light.vsh, but with places in the room.

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in vec4 Style;

layout(location = 0) out vec3 place;
layout(location = 1) out vec2 uv;
layout(location = 2) out vec4 color;
layout(location = 3) out vec4 style;

void main() {
    place = Position;
    uv = UV0;
    color = Color;
    style = Style;
    gl_Position = uVP * vec4(Position, 1.);
}
