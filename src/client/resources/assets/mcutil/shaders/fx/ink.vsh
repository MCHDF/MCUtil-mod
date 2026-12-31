#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:stage.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 Spot;
layout(location = 2) in vec4 Kind; // which surface, how much of it is there, and where its light is in the game's table

layout(location = 0) out vec3 place;
layout(location = 1) out vec2 spot;
layout(location = 2) out vec4 kind;

void main() {
    place = Position;
    spot = Spot;
    kind = Kind;
    gl_Position = Clip * vec4(Position, 1.);
}
