#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:queen.glsl>
#include <mcutil:void_vault.glsl>

// As queen/cover.vsh, for the white sky: the way to a place on the screen, and the same way in the turned sky.

layout(location = 0) out vec3 way;
layout(location = 1) out vec3 turned;

void main() {
    vec2 spot = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2) * 2. - 1.;
    way = uFw + uR * spot.x + uU * spot.y;
    turned = turnTo(way, normalize(uHer - uEye));
    gl_Position = vec4(spot, uEnd, 1.);
}
