#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:beyond_black_knight.glsl>

layout(location = 0) in vec3 place;
layout(location = 1) in vec2 spot;
layout(location = 2) in vec4 kind;

layout(location = 0) out vec4 fragColor;

void main() {
    fragColor = vec4(sky(normalize(place - Eye.xyz)), 1.);
}
