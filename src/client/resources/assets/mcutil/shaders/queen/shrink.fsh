#version 330
#extension GL_ARB_separate_shader_objects : require

// The next smaller picture of a sheet: every texel is the mean of four.

layout(location = 0) out vec4 fragColor;

uniform sampler2D From;

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy) * 2;
    vec4 below = texelFetch(From, at, 0) + texelFetch(From, at + ivec2(1, 0), 0);
    vec4 above = texelFetch(From, at + ivec2(0, 1), 0) + texelFetch(From, at + ivec2(1, 1), 0);
    fragColor = (below + above) * .25;
}
