#version 330
#extension GL_ARB_separate_shader_objects : require

// What lies beyond a hole, over a finished picture of the world.

uniform sampler2D Beyond;
uniform sampler2D WorldDepth;

layout(location = 0) in vec3 place;
layout(location = 1) in vec2 spot;
layout(location = 2) in vec4 kind;

layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    // Depth is 1 at the eye: something stands before the hole.
    if (texelFetch(WorldDepth, at, 0).r > gl_FragCoord.z) discard;
    fragColor = vec4(texelFetch(Beyond, at, 0).rgb, 1.);
}
