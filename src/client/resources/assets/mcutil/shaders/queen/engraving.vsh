#version 330
#extension GL_ARB_separate_shader_objects : require

// An engraving on its sheet: that of the room with ROOM, else hers (see queen/Engraving.java).
#ifdef ROOM
const vec2 SHEET_SIZE = vec2(1024., 512.);
#else
const vec2 SHEET_SIZE = vec2(512., 192.);
#endif

layout(location = 0) in vec2 Position; // on the sheet, in texels
layout(location = 1) in vec4 Box;      // the engraving without its border: x, y, wide, high
layout(location = 2) in vec2 Kind;     // which engraving, and its seed

layout(location = 0) flat out vec4 box;
layout(location = 1) flat out vec2 kind;

void main() {
    box = Box;
    kind = Kind;
    gl_Position = vec4(Position / SHEET_SIZE * 2. - 1., 0., 1.);
}
