#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:frame.glsl>
#include <mcutil:noise.glsl>

// Hides the room in the lens behind what is close to the eyes and before the wall: whoever attacks, what the player holds
// and, seen from behind, the player themself. Everything farther away is seen through.

uniform sampler2D WorldDepth;
uniform sampler2D HandDepth;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    float world = texelFetch(WorldDepth, at, 0).r, near = texelFetch(HandDepth, at, 0).r;
    bool hand = near > 0. && near != world;
    if (!hand) {
        if (world == 0.) discard;
        vec3 p = placeAt(texCoord, world);
        if (dot(p, Wall.xyz) < Wall.w + .5 || length(p) > mix(4.5, 6., hash(gl_FragCoord.xy))) discard;
    }
    gl_FragDepth = hand ? 1. : world;
    fragColor = vec4(0.);
}
