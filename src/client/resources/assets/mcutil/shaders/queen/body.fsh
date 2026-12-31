#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:void_sky.glsl>
#include <mcutil:void_glass.glsl>
#include <mcutil:void_colors.glsl>

// The glass of 공허의 여왕. What it is: 0 the plates of her dress, 1 a crystal, 2 her heart, 3 a hand, 4 a wall of the closing box, 5 her
// veil, 6 a blade round her eye.

layout(location = 0) in vec3 place;
layout(location = 1) in vec3 normal;
layout(location = 2) in vec4 spot;
layout(location = 3) flat in vec4 box;
layout(location = 4) in vec4 look;
layout(location = 5) flat in vec2 kind;

layout(location = 0) out vec4 fragColor;

uniform sampler2D Sheet;

const vec2 SHEET_SIZE = vec2(512., 192.);

// A blade. As on the star of a compass one half of it lies in the light and the other in the dark; in the dark half one sees the stars
// through the glass. pixel: how large a pixel is across it and along its edge.
vec3 blade(vec3 N, vec3 way, vec2 texel, vec2 pixel) {
    float away = abs(spot.x), along = spot.z, k = away / max(spot.y, 1e-4);
    float lit = clamp((spot.x < 0. ? .80 : 0.) + .50 * smoothstep(.45, .95, dot(N, normalize(vec3(-.50, .72, .48)))), 0., 1.);
    float bevel = step(.64, k);
    // The light that runs out over all of them, and a glint that passes from one to the next.
    float behind = (spot.w - uBlade.x) * 1.7, run = exp(-behind * behind) * uBlade.y;
    float turn = fract(uT * .115 - kind.y / 8.) * 7., glint = smoothstep(.08, 0., abs(along - turn + .12 * k)) * step(turn, 1.2);
    float light = mix(.45 + 1.9 * bevel * (1. - .5 * along), 7.3 - 2.6 * along + .9 * bevel, lit) + look.y * 3. + run * 3. + glint * (1.5 + 1.5 * lit);
    vec3 c = uPal[int(clamp(floor(light + .5 + (dots(ivec2(texel)) - .5) * .95), 0., 8.))];
    if (bevel < .5) {
        c += skyPlain(normalize(way - N * .55)) * .75 * (1. - lit);
    }
    if (away <= .62 * pixel.x && along <= .95) {
        c = max(c, uPal[run > .45 ? 9 : along < .5 ? 8 : 7]);
    }
    if (spot.y - away <= 1.05 * pixel.y) {
        c = max(c, run > .45 || glint > .5 || along > .9 ? uPal[9] * 1.15 : uPal[8]);
    }
    return c;
}

vec3 crystal(vec3 N, vec3 way, float light, float shade) {
    float facet = .55 + .6 * abs(dot(N, normalize(vec3(.5, .6, .62))));
    vec3 c = pane(shade) * 1.5 + uPal[5] * .6 * facet + skyPlain(reflect(way, N)) * .35;
    return max(c, wire(light + .10) * facet * 1.25);
}

// Dress, hands and box. side: how squarely one looks at it; within: whether one sees its inner side, which her heart lights.
vec3 dress(vec3 N, vec3 way, vec2 texel, float light, float shade, float side, bool within) {
    vec3 toHeart = place - uHeart.xyz;
#ifdef MIRROR
    toHeart.y = place.y + uHeart.y;
#endif
    float lamp = uHeart.w * look.w / (1. + dot(toHeart, toHeart) * .30) * (within ? 1.25 : .22);
    lamp = floor(lamp * 5. + .5 + (dots(ivec2(texel)) - .5) * .8) / 5.;
    vec3 c = pane(shade) * (.65 + .55 * max(0., N.y)) + skyPlain(normalize(way - N * .55)) * (within ? .12 : .62);
    c += uPal[5] * pow(max(0., 1. - abs(side)), 3.) * .45;
    c += mix(uPal[5], uPal[7], min(1., lamp)) * lamp * (within ? 1. : .7);
    return max(c, wire(light) * (within ? .62 : 1.) * (1. + .5 * step(.9, light)));
}

void main() {
    vec2 uv = vec2(clamp(spot.x / max(spot.y, 1e-4) * .5 + .5, .003, .997), clamp(spot.z, .003, .997)), texel = uv * box.zw;
    vec4 engraved = texture(Sheet, (box.xy + texel) / SHEET_SIZE);
    float edge = spot.y - abs(spot.x);
    vec2 pixel = max(vec2(1e-5), vec2(length(vec2(dFdx(spot.x), dFdy(spot.x))), length(vec2(dFdx(edge), dFdy(edge)))));
    int what = int(kind.x + .5);
    if (engraved.a < .5 && what != 6) discard;
    // It crumbles texel by texel, and the texels that go next are bright.
    float order = hash(floor(texel) + kind.y * 17.3), gone = look.z;
    if (order < gone) discard;
    float light = max(engraved.r * step(engraved.b, look.x), step(order, gone + .12) * step(.001, gone));

    vec3 N = normalize(normal), way = normalize(place - uEye);
#ifdef MIRROR
    if (what == 5 || !inMirror(way)) discard;
#endif
    float side = dot(N, way);
    bool within = side > 0.;
    if (within) N = -N;
#ifdef MIRROR
    float height = -place.y;
#else
    float height = place.y;
#endif
    float band = (height - uBand.x) / uBand.y;
    light += step(.06, light) * (uBand.z * exp(-band * band) + look.y + uHerFlash);

    if (what == 5) {
        fragColor = vec4(wire(light) * look.w, light > .05 ? .35 * look.w : 0.);
        return;
    }
    vec3 c = what == 6 ? blade(N, way, texel, pixel)
            : what == 1 ? crystal(N, way, light, engraved.g)
            : what == 2 ? max(uPal[5], wire(max(light, .30))) * (.92 + .22 * uHeart.w) * (.75 + .35 * abs(side))
            : dress(N, way, texel, light, engraved.g, side, within);
#ifdef MIRROR
    fragColor = vec4(c * mirrors(way) * .85, 0.);
#else
    // Moments beyond 1 say that it keeps its teal when all else turns white.
    if (look.x > 1.5) {
        c = calmed(c) * (look.x > 2.5 ? .62 : 1.02) + vec3(.012, 0., 0.);
    }
    fragColor = vec4(c, 1.);
#endif
}
