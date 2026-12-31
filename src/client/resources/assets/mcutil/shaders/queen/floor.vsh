#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:queen.glsl>

// The floor of the room, a finger's breadth above the glass: six corners without a buffer.

layout(location = 0) out vec2 spot; // in blocks: x, and z

const vec2 CORNERS[6] = vec2[6](vec2(0., 0.), vec2(1., 0.), vec2(1., 1.), vec2(0., 0.), vec2(1., 1.), vec2(0., 1.));

void main() {
    spot = CORNERS[gl_VertexIndex] * 19.;
    gl_Position = uVP * vec4(spot.x, .012, spot.y, 1.);
}
