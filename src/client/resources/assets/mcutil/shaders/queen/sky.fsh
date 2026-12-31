#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:void_sky.glsl>

layout(location = 0) in vec2 spot;

layout(location = 0) out vec4 fragColor;

void main() {
    fragColor = vec4(skyAt(normalize(uFw + uR * spot.x + uU * spot.y)), 1.);
}
