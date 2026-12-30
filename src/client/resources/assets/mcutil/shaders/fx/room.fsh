#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:tone.glsl>

// The room behind the lens as light; nothing where it has neither blocks nor anybody.

uniform sampler2D Room;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 c = texelFetch(Room, ivec2(gl_FragCoord.xy), 0);
    fragColor = vec4(toLight(c.rgb), 1.) * c.a;
}
