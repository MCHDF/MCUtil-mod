#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:queen.glsl>

// The head of 공허의 여왕: a card that always faces whoever looks, six corners without a buffer; with MIRROR as the floor mirrors it, upside
// down.

layout(location = 0) out vec2 spot; // in radii of her eye, from its middle
layout(location = 1) out vec3 place;

const vec2 CORNERS[6] = vec2[6](vec2(-1., -1.), vec2(1., -1.), vec2(1., 1.), vec2(-1., -1.), vec2(1., 1.), vec2(-1., 1.));

void main() {
    vec3 middle = uC, up = uY;
#ifdef MIRROR
    middle.y = -middle.y;
    up = -up;
#endif
    spot = CORNERS[gl_VertexIndex] * 2.6;
    place = middle + uX * spot.x + up * spot.y;
    gl_Position = uVP * vec4(place, 1.);
}
