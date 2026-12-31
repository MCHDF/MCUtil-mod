#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:stage.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;   // the light out there, and how much it shines by itself
layout(location = 3) in vec4 Indoors; // how much of the room's light is on it, where that is in the game's table, and how far it has crumbled

layout(location = 0) out vec3 place;
layout(location = 1) out vec2 uv;
layout(location = 2) out vec4 color;
layout(location = 3) out vec4 indoors;

void main() {
    place = Position;
    uv = UV0;
    color = Color;
    indoors = Indoors;
    gl_Position = Clip * vec4(Position, 1.);
}
