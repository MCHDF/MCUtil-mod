#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:queen.glsl>

// Everything of 공허의 여왕 that is of glass; with MIRROR as the floor mirrors it, upside down.

layout(location = 0) in vec3 Position;
layout(location = 1) in vec3 Normal;
layout(location = 2) in vec4 Spot; // how far to the side, half as wide there, how far along, 0 to 1, and for a blade how far from her eye
layout(location = 3) in vec4 Box;  // its engraving on her sheet: x, y, wide, high
layout(location = 4) in vec4 Look; // its lines are drawn up to this moment, more light on them, how far it has crumbled, light from within
layout(location = 5) in vec2 Kind; // what it is (see body.fsh), and its own number

layout(location = 0) out vec3 place;
layout(location = 1) out vec3 normal;
layout(location = 2) out vec4 spot;
layout(location = 3) flat out vec4 box;
layout(location = 4) out vec4 look;
layout(location = 5) flat out vec2 kind;

void main() {
    place = Position;
    normal = Normal;
#ifdef MIRROR
    place.y = -place.y;
    normal.y = -normal.y;
#endif
    spot = Spot;
    box = Box;
    look = Look;
    kind = Kind;
    gl_Position = uVP * vec4(place, 1.);
}
