#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:shone.glsl>
#include <mcutil:tone.glsl>

// The game's finished picture as light, lit by the lamps and scans of the effects, with their light laid over it.

uniform sampler2D Scene;
uniform sampler2D Light;

layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    float world = texelFetch(WorldDepth, at, 0).r, near = texelFetch(HandDepth, at, 0).r;
    bool hand = near > 0. && near != world;
    vec3 scan, c = shone(toLight(texelFetch(Scene, at, 0).rgb), world, hand, scan) + scan;
    if (hand) c = washed(c);
    vec4 light = texelFetch(Light, at, 0);
    fragColor = vec4(c * (1. - light.a) + light.rgb, 1.);
}
