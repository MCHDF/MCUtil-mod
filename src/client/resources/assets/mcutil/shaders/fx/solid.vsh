#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:frame.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in vec4 Wash;
layout(location = 4) in vec2 Gone; // how far it has crumbled away; 1 if it is held right before the eye

layout(location = 0) out vec3 place;
layout(location = 1) out vec2 uv;
layout(location = 2) out vec4 color;
layout(location = 3) out vec4 wash;
layout(location = 4) out float gone;

void main() {
    place = Position;
    uv = UV0;
    color = Color;
    wash = Wash;
    gone = Gone.x;
    vec4 at = ViewProj * vec4(Position, 1.);
    if (Gone.y > .5) {
        // Depth is 1 at the eye: this squeezes it into a hundredth in front of every wall, which is never nearer than
        // .4, and behind the hand, which Iris puts into the world between .4375 and .5625.
        float depth = (at.z / at.w - Depth.w) / Depth.z;
        at.z = ((.42 + .01 * depth) * Depth.z + Depth.w) * at.w;
    }
    gl_Position = at;
}
