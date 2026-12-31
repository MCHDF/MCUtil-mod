#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:queen.glsl>
#include <mcutil:tone.glsl>

// The void as light, with all the brightness that the game's own picture cannot hold, wherever nothing of the world stands before it.

uniform sampler2D Scene;
uniform sampler2D WorldDepth;
uniform sampler2D HandDepth;
uniform sampler2D Place;
uniform sampler2D PlaceDepth;

layout(location = 0) out vec4 light;

const float STONE = .4; // about how much of the lamps' light falls on it
/** More than anything else covers, and what is laid over it leaves more than 1 of it: so the last pass knows at once what it is. */
const float GLASS = 2.;

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    float world = texelFetch(WorldDepth, at, 0).r, hand = texelFetch(HandDepth, at, 0).r;
    if (world != texelFetch(PlaceDepth, at, 0).r || hand > 0. && hand != world) discard;
    vec4 c = texelFetch(Place, at, 0);
    if (c.a < .5) { // still stone, which the game has drawn: light on it, and how much darker it has grown
        float left = 1. - c.a * 2.;
#ifndef LATE
        left *= STONE / (STONE + uRoom.w); // the light that has come for those who stand here is not for the stone
#endif
        light = vec4(c.rgb, 1. - left);
        return;
    }
#ifndef LATE
    // What the game has laid over it since, such as smoke or a shadow, is only in the game's picture.
    vec3 scene = texelFetch(Scene, at, 0).rgb, change = abs(scene - toScreen(c.rgb));
    if (max(change.r, max(change.g, change.b)) > 1.5 / 255.) c.rgb = toLight(scene);
#endif
    light = vec4(c.rgb, GLASS);
}
