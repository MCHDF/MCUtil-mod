#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:queen.glsl>

layout(location = 0) out vec2 spot;

// One triangle over the whole picture, behind everything; spot is the place on the screen, -1 to 1.
void main() {
    spot = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2) * 2. - 1.;
    gl_Position = vec4(spot, uEnd, 1.);
}
