#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:void_colors.glsl>
#include <mcutil:void_glass.glsl>
#include <mcutil:void_storm.glsl>
#include <mcutil:void_halo.glsl>

// The lights of the white void. style.x picks one, the other three numbers steer it; color.a is how much of it there is. With MIRROR it is
// drawn as the floor mirrors it; with FRONT over the finished room, where the depth has to be looked up.

layout(location = 0) in vec3 place;
layout(location = 1) in vec2 uv;
layout(location = 2) in vec4 color;
layout(location = 3) in vec4 style;

layout(location = 0) out vec4 fragColor;

#ifdef FRONT
uniform sampler2D WorldDepth;
uniform sampler2D HandDepth;

// Whether the world or the player's hand is in front.
bool covered() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    float world = texelFetch(WorldDepth, at, 0).r, hand = texelFetch(HandDepth, at, 0).r;
    return gl_FragCoord.z < world || (hand > 0. && hand != world);
}
#endif

void main() {
#ifdef FRONT
    if (covered()) discard;
#endif
    float much = color.a;
#ifdef MIRROR
    vec3 way = normalize(place - uEye);
    if (!inMirror(way)) discard;
    much *= .10 + .55 * glance(way);
#endif
    int st = int(style.x + .5);
    float a = style.y, b = style.z, c = style.w;
    // Light, light that keeps its teal, and how much of what is behind is hidden.
    vec3 it = st == 30 ? petal(uv, a, b, c)
            : st == 31 ? curtain(uv, a, b, c)
            : st == 32 ? fallingStar(uv, a, b)
            : st == 33 ? flower(uv, a, b, c)
            : st == 34 ? halo(uv, a, b, c)
            : st == 35 ? astrolabe(uv, a, b, c)
            : st == 36 ? holeDisc(uv, a, b, c)
            : wall(uv, a, b);
    if (it.x <= 0. && it.y <= 0. && it.z <= 0.) discard;
    fragColor = vec4(shine(it.x, it.y) * much, clamp(it.z, 0., 1.) * min(1., much));
}
