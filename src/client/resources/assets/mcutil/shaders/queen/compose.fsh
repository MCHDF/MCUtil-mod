#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:room.glsl>
#include <mcutil:tone.glsl>

// Lays the void into the game's picture before the world is drawn. Its walls then no longer show, because they lie behind it.

uniform sampler2D Place;
uniform sampler2D PlaceDepth;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    vec4 c = texelFetch(Place, at, 0);
    vec2 through = window(texCoord * 2. - 1.);
    // Where the room is still of stone the game draws it.
    if (through.y < 0. || c.a < .5) discard;
    fragColor = vec4(toScreen(c.rgb), 1.);
    gl_FragDepth = depthIn(texelFetch(PlaceDepth, at, 0).r, through);
}
