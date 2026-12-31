#version 330
#extension GL_ARB_separate_shader_objects : require

// 회오리 술사: a rose of the winds in weathered copper. Blades of wind curl out of it to the walls, and light runs along them.

const vec3 ACCENT = vec3(.62, .82, 1.);

#include <mcutil:inlay.glsl>

const vec3 COPPER = vec3(.86, .50, .37), GREEN = vec3(.36, .70, .60), PALE = vec3(.86, .90, .88), WIND = vec3(.42, .66, 1.);

// Copper that has weathered here more and there less.
vec3 copper(vec2 p) {
    return mix(COPPER, GREEN, smoothstep(.30, .62, noise(p * .55 + 4.) + (hash(floor(p / PIXEL)) - .5) * .25));
}

// A wave that rolls over, sixteen pixels long and 11 high, standing on y = 0; 1 where it is drawn.
const int WAVE[11] = int[11](0x8007,0x60F0,0x2108,0x2204,0x2242,0x22A2,0x2222,0x21C2,0x1004,0x0C18,0x03E0);

float roller(vec2 p) {
    ivec2 q = ivec2(floor(p / PIXEL));
    return q.y < 0 || q.y >= 11 ? 0. : float((WAVE[q.y] >> (q.x & 15)) & 1);
}

Ink onFloor(vec2 p) {
    Ink ink = nothing();
    vec2 a = polar(p);
    float r = a.y, out_ = edge(p);

    // Twelve blades of wind, from the dial to the walls, each with a thin line beside it.
    if (r > 6.7 && out_ > 1.35) {
        float s = a.x * 12. + log(r) * 5.2, k = floor(s);
        float d = (fract(s) - .5) * r * TAU / 12. * .42;
        float taper = smoothstep(6.7, 7.6, r) * .30;
        inset(ink, d, max(PIXEL, taper * (.5 + .5 * sin(r * 1.1 + k))), copper(p + k), p);
        inset(ink, d - .34, PIXEL, PALE, p);
        float run = fract(r * .16 - T * .22 + hash(vec2(k, 3.)));
        shine(ink, halo(d, .30) * smoothstep(.72, 1., run), WIND * .75);
        shine(ink, line(d - .34, PIXEL) * smoothstep(.55, 1., run), WIND);
    }

    // The dial: rings, ticks, signs.
    float dial = min(abs(r - 4.95), abs(r - 6.55));
    inset(ink, r - 6.55, .19, copper(p), p);
    inset(ink, r - 6.30, PIXEL, PALE, p);
    inset(ink, r - 4.95, .125, copper(p + 9.), p);
    vec3 tick = fold(p, 72.);
    float long_ = mod(tick.z, 6.) < .5 ? .42 : .20;
    if (abs(r - 5.12 - long_ * .5) < long_ * .5) lay(ink, line(tick.x, PIXEL * (long_ > .3 ? 2. : 1.)), PALE, 1.);
    float sign_ = runes(p, 5.90, 24., .47, 0., 2.);
    lay(ink, sign_, PALE, 1.);
    float around = smoothstep(.80, 1., fract(a.x * 2. - T * .07));
    shine(ink, sign_ * (.22 + .9 * around), WIND);
    shine(ink, halo(r - 6.55, .34) * (.10 + .55 * around), WIND);

    // The rose itself: eight points, each with a bright and a dark side.
    for (int i = 1; i >= 0; i--) {
        vec2 q = i == 1 ? turn(TAU / 8.) * p : p;
        float d = star(q, i == 1 ? 3.5 : 4.75, i == 1 ? 1.35 : 1.15, 4.);
        vec3 f = fold(q, 4.);
        bool lit = f.x * (mod(f.z, 2.) < .5 ? 1. : -1.) > 0.;
        inset(ink, d, i == 1 ? (lit ? GREEN * 1.05 : GREEN * .62) : (lit ? PALE : copper(p) * .72), p);
        shine(ink, halo(d, .28) * (i == 1 ? .12 : .26), WIND);
    }
    inset(ink, r - 2.35, PIXEL * 2., PALE, p);

    // Its heart, three winds that chase each other.
    inset(ink, r - 1.32, copper(p + 20.) * .8, p);
    inset(ink, r - 1.20, .125, PALE, p);
    if (r < 1.12) {
        float s = fract(a.x * 3. - sqrt(r) * 1.45);
        lay(ink, step(s, .46), PALE * (.7 + .3 * s), 1.);
        float glow = smoothstep(.55, 1., fract(s - T * .35));
        shine(ink, step(s, .46) * (.25 + .55 * glow), WIND);
    }

    // A border along the walls, rolling waves.
    if (out_ < 1.35) {
        vec2 m = abs(p - middle()), size = vec2(Room.z - Room.x, Room.w - Room.y) * .5;
        bool side = size.x - m.x < size.y - m.y;
        float along = side ? p.y : p.x;
        inset(ink, out_ - 1.22, .125, copper(p + 5.), p);
        inset(ink, out_ - .36, PIXEL * 2., copper(p + 5.), p);
        float wave_ = roller(vec2(along, out_ - .45));
        lay(ink, wave_, PALE, 1.);
        shine(ink, wave_ * (.12 + .7 * smoothstep(.75, 1., fract(along * .07 - T * .12))), WIND);
    }
    return ink;
}

// Wind that brushes along the walls, and a frieze of the same waves above it.
Ink onWall(vec2 p, int side) {
    Ink ink = nothing();
    float wave_ = roller(vec2(p.x, p.y - 5.12));
    if (p.y > 5.0 && p.y < 5.95) {
        lay(ink, wave_, PALE, .9);
        shine(ink, wave_ * (.10 + .7 * smoothstep(.75, 1., fract(p.x * .07 - T * .12))), WIND);
    }
    for (int i = 0; i < 3; i++) {
        float n = float(i), y = 1.7 + n * 1.05 + .28 * sin(p.x * .55 + n * 2.1) + .10 * sin(p.x * 1.4 + n);
        float run = fract(p.x * .055 - T * (.06 + .02 * n) + n * .37);
        float there = step(.35, noise(vec2(p.x * .35 + n * 9., 1.)));
        lay(ink, line(p.y - y, PIXEL) * there, PALE, .55);
        shine(ink, line(p.y - y, PIXEL) * smoothstep(.70, 1., run) * there, WIND * .9);
    }
    return ink;
}

// The eye of the storm.
Ink onCeiling(vec2 p) {
    Ink ink = nothing();
    vec2 a = polar(p);
    float r = a.y;
    if (r < 7.4 && r > .9) {
        float s = a.x * 5. - log(r) * 3.4 + T * .015, d = (fract(s) - .5) * r * TAU / 5. * .55;
        inset(ink, d, PIXEL * (r > 3.5 ? 2. : 1.), copper(p), p);
        shine(ink, halo(d, .26) * smoothstep(.6, 1., fract(r * .2 + T * .16)) * .8, WIND);
    }
    inset(ink, r - 7.4, .125, copper(p + 3.), p);
    inset(ink, r - .8, .125, PALE, p);
    return ink;
}

Ink inlay(vec2 p, int side) {
    if (side == FLOOR) return onFloor(p);
    if (side == CEILING) return onCeiling(p);
    return onWall(p, side);
}
