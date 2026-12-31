#version 330
#extension GL_ARB_separate_shader_objects : require

// 창백한 고목: the room stands on the stump of a tree larger than itself. Its year rings lie in the floor, bowed around knots
// and torn by dryness, and its roots run out to the walls. Each time the light has been gone, there are more rings.
//
// CueA: how far the rings have grown, how fresh the last of them are, the beat of the heart, how far everything has woken.
// CueB: how far the eyes are held open, and how far the blow at the end has run.

const vec3 ACCENT = vec3(.80, .86, .83);

#include <mcutil:inlay.glsl>

const vec3 BONE = vec3(.93, .91, .86), SILVER = vec3(.62, .65, .65), BARK = vec3(.20, .175, .165), DEEP = vec3(.055, .048, .045);
const vec3 RESIN = vec3(1., .46, .10);
const float RIM = 6.0, ROOTS = 9.;

// Knots in the wood: where, and how large. An eye is hidden in each.
const vec3 KNOTS[5] = vec3[5](vec3(2.75, 1.75, .74), vec3(-3.20, 2.35, .88), vec3(-2.35, -2.85, .70), vec3(3.45, -2.35, .82), vec3(.35, 4.35, .64));

// The root that is nearest: across it, along it from the middle, and its number.
vec3 root(vec2 p) {
    vec3 q = fold(p, ROOTS);
    float a = (hash(vec2(q.z, 3.1)) - .5) * .34;
    return vec3(turn(a) * q.xy, q.z);
}

// Counts the years: from the middle outwards, every whole number is a ring.
vec2 years(float f) {
    return vec2(4.2 * f + 1.25 * sin(f * 1.4 + 2.) + .26 * sin(f * 3.9), 4.2 + 1.75 * cos(f * 1.4 + 2.) + 1.014 * cos(f * 3.9));
}

// An eye among the rings; `open` from 0 to 1.
void eye(inout Ink ink, vec2 e, float size, float open) {
    float x = e.x / (size * .66), lid = (1. - x * x) * size * .40 * open, in_ = abs(x) < 1. ? abs(e.y) - lid : 9.;
    lay(ink, step(length(e / vec2(1., .72)), size * .82), DEEP, .90);
    if (open < .15) {
        lay(ink, step(abs(x), 1.) * line(e.y - x * x * .07, PIXEL * 1.1), BONE * .8, 1.);
        return;
    }
    float iris = length(e) - size * .31;
    lay(ink, step(in_, PIXEL * 1.2) * step(abs(x), 1.1), BONE, 1.);
    lay(ink, step(in_, 0.), DEEP * .5, 1.);
    float on = step(in_, 0.) * step(iris, 0.) * step(PIXEL * .8, abs(e.x));
    shine(ink, on * (.70 + .35 * step(iris, -.10)), RESIN);
    shine(ink, step(in_, 0.) * step(0., iris) * .16, RESIN);
}

Ink onFloor(vec2 p) {
    Ink ink = nothing();
    float r = length(p);
    vec3 q = root(p);
    float n = noise(p * .43 + 11.) - .5, m = noise(p * 1.25 + 40.) - .5;

    // How far out this is in the wood: bowed by the roots at the rim, and round every knot.
    float f = r + n * 1.5 * smoothstep(.4, 4., r) + m * .22;
    f -= (.35 + .65 * hash(vec2(q.z, 4.3))) * exp(-q.x * q.x * .95) * smoothstep(2.6, 6.6, r) * step(0., q.y);
    float near = 9.;
    int knot = 0;
    for (int i = 0; i < 5; i++) {
        vec2 v = p - KNOTS[i].xy;
        float d = dot(v, v) / (KNOTS[i].z * KNOTS[i].z);
        f -= KNOTS[i].z * 1.55 * exp(-d * .75);
        if (d < near) {
            near = d;
            knot = i;
        }
    }
    float past = CueA.x - r - m * .8;
    if (past < 0.) return ink;
    float blow = r - CueB.y, fresh = exp(-past * 1.1) * CueA.y + step(.01, CueB.y) * exp(-blow * blow * (blow > 0. ? 6. : .4)) * max(0., 1.1 - CueB.y / 15.);

    if (f < RIM + .62) {
        vec2 y = years(f);
        float id = floor(y.x), d = (fract(y.x) - .5) / y.y, tone = hash(vec2(id, 8.)), part = noise(vec2(atan(p.x, -p.y) * 2.3 + id * 7.3, id));
        bool bark = f > RIM;
        lay(ink, 1., bark ? BARK * .55 : mix(BARK * .62, BARK * 1.1, tone), bark ? .92 : .56);
        if (!bark) {
            // Early wood is lost in the dark, a few years stand out.
            float strong = step(.60, tone), there = step(.18 + .16 * (1. - strong), part + m * .5);
            float on = line(d, min(PIXEL * (strong > .5 ? 2.1 : 1.1), .55 / y.y)) * there;
            lay(ink, on, (strong > .5 ? BONE * .84 : SILVER * (.62 + .7 * tone)) * (.80 + .36 * hash(floor(p / PIXEL) + 3.)), 1.);
            shine(ink, on * (strong > .5 ? .05 : .02) * (1. + 7. * fresh), ACCENT);
                    } else {
            // Scales of bark.
            float s = fract(r * 2.4 + noise(vec2(atan(p.x, -p.y) * 9., 3.)) * 2.);
            lay(ink, step(s, .26), BARK * 1.35, .95);
        }
        inset(ink, f - RIM, PIXEL * 2., BONE * .86, p);
        inset(ink, f - RIM - .56, PIXEL, SILVER * .8, p);
        shine(ink, halo(f - RIM, .30) * (.05 + 1.0 * fresh + .06 * CueA.w), ACCENT);

        // It has dried and split: from the rim inwards and from the heart outwards.
        for (int i = 0; i < 6; i++) {
            float a = float(i) * 1.047 + (hash(vec2(i, 9.)) - .5) * .7;
            vec2 c = turn(a) * p;
            if (c.y < 0. || abs(c.x) > .9) continue;
            bool from_ = i % 2 == 0;
            float len = from_ ? 1.9 + 1.7 * hash(vec2(i, 2.)) : 2.6 + 1.6 * hash(vec2(i, 2.));
            float u = from_ ? (c.y - .7) / len : (RIM + .5 - c.y) / len;
            float mid = (noise(vec2(c.y * 1.5, float(i) * 5.)) - .5) * .62 * smoothstep(0., .5, abs(from_ ? u : 1. - u)) + (noise(vec2(c.y * 6., float(i))) - .5) * .13;
            float w = u < 0. || u > 1. ? -1. : (from_ ? .17 : .26) * sqrt(1. - u) + .015, e = abs(c.x - mid) - w;
            if (w < 0. || e > PIXEL * 1.2) continue;
            lay(ink, 1., e > 0. ? BONE * .82 : DEEP, 1.);
            // Resin stands in it.
            float beat = from_ ? smoothstep(.55, 1., 1. - abs(fract(u * .5 - T * .22) * 2. - 1.)) : 0.;
            shine(ink, step(e, -w * .45) * (from_ ? .22 + .50 * beat : .10) * (.35 + .65 * CueA.w), RESIN);
        }
        eye(ink, turn(.22 * float(knot) - .45) * (p - KNOTS[knot].xy), KNOTS[knot].z,
                max(CueB.x, smoothstep(.40, .52, noise(vec2(T * .33, float(knot) * 8.3))) * step(.9, CueA.w)));
    } else {
        // Roots, each dividing once on its way to the wall.
        float at = q.y - RIM - .3, fork = 1.0 + 1.5 * hash(vec2(q.z, 7.));
        float bend = sin(at * 1.15 + q.z * 2.4) * .34 * smoothstep(0., 2., at);
        float x = q.x - bend, away = max(0., at - fork);
        float two = abs(x) - (.62 * away - .035 * away * away), w = mix(.44, .10, smoothstep(0., 6.5, at)) * (away > 0. ? .72 : 1.);
        float d = away > 0. ? abs(two) - w : abs(x) - w;
        // Hair roots.
        float hair = abs(two - .5 - .55 * fract(at * .55) * step(.35, hash(vec2(floor(at * .55), q.z))) - m * .4);
        if (d > .25 && at > .6) {
            lay(ink, line(hair, PIXEL) * step(fract(at * .55), .85), SILVER * .55, .9);
        }
        lay(ink, step(d, PIXEL * 2.), DEEP, .55);
        lay(ink, step(d, PIXEL), BONE * (.62 + .3 * noise(p * 3.)), 1.);
        lay(ink, step(d, 0.), BARK * (.75 + .5 * step(.5, fract((away > 0. ? two : x) * 6. + m))), 1.);
        shine(ink, step(PIXEL, d) * halo(d, .30) * (.05 + .9 * fresh + .10 * CueA.w), ACCENT);
        // Something runs through them, out of the heart and into the forest.
        float run = smoothstep(.86, 1., 1. - abs(fract(q.y * .085 - T * .10 + hash(vec2(q.z, 1.))) * 2. - 1.));
        shine(ink, line(away > 0. ? two : x, PIXEL * 1.2) * run * .85 * CueA.w, RESIN);
    }

    // The heart.
    float h = r + m * .5 + n * .3, beat = CueA.z;
    if (h < 1.05) {
        lay(ink, 1., DEEP, .95);
        inset(ink, h - .92, PIXEL * 2., BONE, p);
        inset(ink, h - .66, PIXEL, RESIN * .62, p);
        inset(ink, h - .43, PIXEL, RESIN * .62, p);
        shine(ink, step(h, .24 + .08 * beat) * (.55 + .5 * beat), RESIN);
        shine(ink, (line(h - .43, PIXEL) * .7 + line(h - .66, PIXEL) * .45) * (.35 + .9 * beat), RESIN);
        shine(ink, floor(max(0., 1. - h) * 5.) * .2 * (.07 + .20 * beat), RESIN);
    }
    return ink;
}

// Cracks in bark, running upwards and into each other, and a root here and there that has found its way through the wall.
Ink onWall(vec2 p, int side) {
    Ink ink = nothing();
    float s = float(side) * 31.7;
    float x = p.x + (noise(vec2(p.y * .9, floor(p.x) * 3. + s)) - .5) * .5 + (noise(p * 2.3 + s) - .5) * .22;
    float id = floor(x / .62), d = (fract(x / .62) - .5) * .62, there = step(.44, noise(vec2(p.y * .55 + id * 5.3, id + s)));
    lay(ink, line(d, PIXEL * 2.) * there, DEEP, .85);
    lay(ink, line(d - PIXEL * 1.5, PIXEL) * there * step(.5, hash(vec2(id, s))), SILVER * .62, .9);
    // The roots.
    float u = p.x / 3.4 + s, k = floor(u), h = hash(vec2(k, s + 2.));
    float top = 2.2 + 4.6 * h, v = p.y / top;
    if (v < 1.) {
        float c = (fract(u) - .5) * 3.4 - (h - .5) * 1.6 - sin(p.y * (.8 + h) + k * 3.) * .40;
        float w = .26 * (1. - v) + .03, off = max(0., p.y - top * .42), e = min(abs(c) - w, abs(c - off * (h > .5 ? .7 : -.7)) - w * .7);
        lay(ink, step(e, PIXEL * 2.), DEEP, .6);
        lay(ink, step(e, PIXEL), BONE * .72, 1.);
        lay(ink, step(e, 0.), BARK * (.8 + .4 * step(.5, fract(c * 7.))), 1.);
        shine(ink, step(PIXEL, e) * halo(e, .22) * .07, ACCENT);
    }
    return ink;
}

// A branch from a to b that bows by `bow`, with three twigs.
float bough(vec2 p, vec2 a, vec2 b, float bow, float seed) {
    vec2 v = b - a;
    float len = length(v);
    v /= len;
    vec2 q = vec2(dot(p - a, v), dot(p - a, vec2(-v.y, v.x)));
    float u = q.x / len;
    q.y -= bow * 4. * u * (1. - u) + sin(q.x * 1.3 + seed) * .16;
    float d = u < 0. || u > 1. ? 9. : abs(q.y) - .34 * (1. - u) - .03;
    for (int i = 0; i < 3; i++) {
        float x = len * (.25 + .22 * float(i)), way = i % 2 == 0 ? 1. : -1., t = (q.x - x) / (1.9 - .35 * float(i));
        if (t > 0. && t < 1.) d = min(d, abs(q.y * way - t * 1.5 + .35 * t * t) - .13 * (1. - t) - .02);
    }
    return d;
}

Ink onCeiling(vec2 p) {
    Ink ink = nothing();
    vec4 r = Room;
    float d = bough(p, r.xy, vec2(2.6, 1.4), .9, 1.);
    d = min(d, bough(p, vec2(r.z, r.y + 5.), vec2(-3.4, -1.2), -1.1, 4.));
    d = min(d, bough(p, vec2(r.x, r.w - 3.5), vec2(3.8, 3.4), -.8, 7.));
    d = min(d, bough(p, vec2(r.z - 2., r.w), vec2(-1.6, 1.8), .9, 2.));
    d = min(d, bough(p, vec2(1.5, r.y), vec2(-5.6, 2.8), -1., 5.));
    lay(ink, step(d, PIXEL * 2.), DEEP, .6);
    lay(ink, step(d, PIXEL), BONE * .75, 1.);
    lay(ink, step(d, 0.), BARK * (.8 + .4 * hash(floor(p / PIXEL))), 1.);
    shine(ink, step(PIXEL, d) * halo(d, .25) * .07, ACCENT);
    return ink;
}

Ink inlay(vec2 p, int side) {
    if (side == FLOOR) return onFloor(p);
    if (side == CEILING) return onCeiling(p);
    return onWall(p, side);
}
