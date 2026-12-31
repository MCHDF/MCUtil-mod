#version 330
#extension GL_ARB_separate_shader_objects : require

const vec3 ACCENT = vec3(.6, .8, 1.);

#include <mcutil:inlay.glsl>

Ink inlay(vec2 p, int side) {
    Ink ink = nothing();
    if (side == FLOOR) {
        float d = line(ring(p, 5.), .125);
        lay(ink, d, vec3(.7), .8);
    }
    return ink;
}
