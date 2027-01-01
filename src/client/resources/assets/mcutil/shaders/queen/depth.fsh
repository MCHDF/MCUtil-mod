#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:room.glsl>

// How far away everything is once the world is drawn: the void itself wherever nothing of the world stands before it.

uniform sampler2D GameDepth;
uniform sampler2D PlaceDepth;

layout(location = 0) in vec2 texCoord;

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    float game = texelFetch(GameDepth, at, 0).r, own = texelFetch(PlaceDepth, at, 0).r;
    vec2 spot = texCoord * 2. - 1., through = window(spot);
#ifdef LATE
    // A shader pack may draw every picture a little aside, less than a pixel, to smooth its edges over several of them. So the walls
    // are taken to be where they come nearest within a pixel.
    if (through.y >= 0.) {
        vec2 pixel = 2. / vec2(textureSize(GameDepth, 0));
        for (int i = 0; i < 4; i++) through.y = max(through.y, window(spot + pixel * vec2(i / 2 * 2 - 1, i % 2 * 2 - 1)).y);
    }
#endif
    gl_FragDepth = through.y < 0. || game > depthIn(own, through) * 1.00002 ? game : own;
}
