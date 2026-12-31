#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:queen.glsl>

// Light in her room for fx/light.fsh, which counts from the camera and in the world's directions.

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in vec4 Style;
layout(location = 4) in vec3 Normal;

layout(location = 0) out vec3 place;
layout(location = 1) out vec2 uv;
layout(location = 2) out vec4 color;
layout(location = 3) out vec4 style;
layout(location = 4) out vec4 normal;

vec3 turned(vec3 p) {
    return vec3(p.x * uRoom.y + p.z * uRoom.x, p.y, p.z * uRoom.y - p.x * uRoom.x);
}

void main() {
    place = turned(Position - uEye);
    uv = UV0;
    color = Color;
    style = Style;
#ifdef OVER
    normal = vec4(turned(Normal), 1.);
#else
    normal = vec4(turned(Normal), 0.);
#endif
    gl_Position = uVP * vec4(Position, 1.);
}
