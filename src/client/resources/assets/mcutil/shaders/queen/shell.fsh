#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:void_sky.glsl>
#include <mcutil:void_glass.glsl>

// The room of glass, and the light that turns the stone into it. Where the light has not come yet the game's own blocks stay: there the
// alpha is below .5, and twice that alpha is how dark they have become, for the last pass; the colour is what the light throws ahead.

layout(location = 0) in vec3 place;
layout(location = 1) in vec3 normal;
layout(location = 2) in vec3 glyph;
layout(location = 3) in vec4 spot;
layout(location = 4) flat in int what; // see shell.vsh
layout(location = 5) in float grown;

layout(location = 0) out vec4 fragColor;

uniform sampler2D Sheet;

const vec2 SHEET_SIZE = vec2(1024., 512.);

// How much of the strip from a to b lies within a pixel at e that is 2 h wide.
float cover(float e, float h, float a, float b) {
    return clamp((min(e + h, b) - max(e - h, a)) / (2. * h), 0., 1.);
}

// Glass in the air where the field ends, only close by.
void fieldEdge() {
    float d = distance(place.xz, uMe);
    float near = smoothstep(3.8, 1.8, d) * smoothstep(.6, 1.7, d) * smoothstep(50., 8., spot.y) * uFar.y * .6;
    if (near <= .01) discard;
    vec2 g = floor(spot.xy);
    float light = max(step(mod(g.x, 16.), .5) * .32, step(mod(g.y + floor(g.x / 16.) * 5., 24.), .5) * step(mod(g.x, 16.), 3.) * .42);
    fragColor = vec4(wire(light) * near * step(.05, light), near * (light > .05 ? .5 : .10));
}

// The old stone; ahead: how far the light still is from here.
void stone(float ahead, bool begun) {
    float shine = begun ? exp(-ahead * 22.) * .30 : 0., warm = 1. - (begun ? .55 * exp(-ahead * 9.) : 0.);
    fragColor = vec4(uPal[7] * shine, .499 * (1. - uRoom.z * warm));
}

void main() {
    vec4 engraved = texture(Sheet, glyph.xy / SHEET_SIZE);
    vec2 q = spot.xy, width = fwidth(q);
    if (what == 8) {
        fieldEdge();
        return;
    }
    // Which light draws it: 0 none, it is glass from the start; 1 that of the floor, 2 the walls, 3 the ceiling, 4 the pillars, 5 the hall,
    // where glyph.x is the moment; 6 far cubes and hours, 7 the key.
    int kind = int(glyph.z + .5);
    // The room has no pillars before their light draws them. What lies between their stones says when it gets there.
    if (kind == 0 && glyph.x > 0. && glyph.x >= uGrow.w) discard;
    bool sheet = kind > 0 && kind != 5;
    float light = sheet ? engraved.r : 0., shade = sheet ? engraved.g : .34, moment = sheet ? engraved.a : glyph.x;
    float run = kind == 1 ? uGrow.x : kind == 2 ? uGrow.y : kind == 3 ? uGrow.z : kind == 4 ? uGrow.w : kind == 5 ? uHall : kind == 6 ? grown : 2.;
    bool wasStone = kind > 0 && kind < 6;
    if (wasStone && moment >= run) {
        // The room has no pillars of stone: the light draws them out of nothing.
        if (kind == 4) discard;
        stone(moment - run, run >= .001);
        return;
    }

    // The seams round every piece.
    float px = max(width.x, width.y), h = max(.5, px * .5), e = min(min(q.x, q.y), min(spot.z - q.x, spot.w - q.y));
    if (px < 1.) e = floor(e) + .5;
    float seam = kind == 0 ? 1. : kind == 5 ? uSeam : what == 0 || what > 4 ? 0. : uSeam;
    light = max(light, max(cover(e, h, 0., 1.) * mix(.5, .75, seam), cover(e, h, 2., 3.) * .25) * step(.01, seam));
    light *= step(moment, run);
    // A ring of light that runs over all lines.
    float ring = distance(place.xz, uPulse.xy) - uPulse.z, wave = uPulse.w * exp(-ring * ring * (ring < 0. ? .10 : 1.2));
    light += step(.06, light) * (uFlash + wave * .55);

    // Glass: its own shade, the space behind it, on the floor also the space above it.
    vec3 N = normalize(normal), way = normalize(place - uEye), back = skyPlain(way);
    vec3 c = pane(shade + wave * .25) * (.75 + .5 * max(0., N.y)) + uPal[4] * max(0., dot(N, vec3(0., .26, -.965))) * uHole.x * .30;
    float alpha = 1.;
    if (what < 5) {
        c += back * (N.y > .5 ? .10 : .26);
        if (N.y > .5 && what == 0) {
            c += min(skyAt(reflect(way, N)), vec3(1.4)) * vec3(.45, .90, 1.) * mirrors(way);
        }
        c = max(c, wire(light) * (1. + .5 * step(.9, light)));
    } else if (what == 7) {
        c = max(c * 1.6, wire(light + .2) * 1.4);
    } else {
        bool behind = what == 5 || what == 9;
        c = max(c, wire(light) * (behind ? .42 : 1.));
        alpha = (behind ? .55 : max(.80, smoothstep(.05, .3, light))) * smoothstep(0., .45, run);
        float fog = what > 8 ? .12 : 1. - exp(-max(0., distance(place, uEye) - 13.) * .017);
        c = mix(c, back, fog);
    }
    // The bright front that eats the stone.
    if (wasStone && moment >= run - .05) {
        c += smoothstep(.05, 0., run - moment) * uPal[8] * (light > .1 ? 1.1 : .22);
    }
    fragColor = vec4(c * alpha, alpha);
}
