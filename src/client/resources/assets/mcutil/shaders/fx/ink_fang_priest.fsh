#version 330
#extension GL_ARB_separate_shader_objects : require

// 송곳니 대사제: the floor is a mouth. Two jaws of old gold, written all over with the words of a rite, bend round the room from
// the throat to the doorway, and their long fangs reach into each other; between them, where the priest stands, an eye opens.
// The jaws move: they shut when the priest lets its fangs snap, and later they only breathe.

const vec3 ACCENT = vec3(.66, .52, 1.);

#include <mcutil:inlay.glsl>

const vec3 BONE = vec3(.86, .82, .74), GOLD = vec3(.82, .63, .30), NIGHT = vec3(.060, .040, .095), VIOLET = vec3(.46, .27, 1.);

#define GAPE CueA.x
#define AWAKE CueA.y

// A wave from the middle of the room, besides the one that runs with the light.
float snap(float far) {
    float d = far - CueA.z;
    return CueA.w * exp(-d * d * (d > 0. ? 4. : .18));
}

float breath(float n) {
    return .5 + .5 * sin(T * .9 + n);
}

// How far an eye is open: now and then it shuts for a moment, each one at a time of its own.
float lids(float n) {
    float u = fract(T * .085 + hash(vec2(n, 5.)));
    return 1. - smoothstep(.0, .05, u) * (1. - smoothstep(.07, .14, u));
}

// The two arcs of an eye, `size` its half length and half height; less than 0 between them.
float almond(vec2 p, vec2 size, float open) {
    float u = p.x / size.x, h = size.y * open;
    float slope = 2. * h * u / size.x;
    return max((abs(p.y) - h * (1. - u * u)) / sqrt(1. + slope * slope), abs(p.x) - size.x);
}

// An eye with lids of gold; the pupil stands upright and looks to `look`.
void eye(inout Ink ink, vec2 p, vec2 size, float open, vec2 look, float light, vec2 grain) {
    if (abs(p.x) > size.x + .3 || abs(p.y) > size.y + .3) return;
    float d = almond(p, size, open);
    lay(ink, step(d, 0.), NIGHT, 1.);
    ink.glow *= step(0., d);
    vec2 q = p - look;
    float r = length(q), iris = size.y * .78, a = atan(q.x, q.y);
    if (d < 0. && r < iris) {
        float streak = .55 + .45 * noise(vec2(a * 5.5, r / iris * 1.6 + 3.));
        float slit = length(vec2(q.x * (3.4 - .7 * sin(T * .5)), q.y)) - iris * .86;
        lay(ink, 1., vec3(.24, .16, .40), 1.);
        shine(ink, step(0., slit), VIOLET * light * streak * (.45 + .75 * smoothstep(.2, 1., r / iris)));
        lay(ink, step(slit, 0.), vec3(.02, .01, .03), 1.);
        shine(ink, step(abs(slit), PIXEL), ACCENT * light * .55);
        shine(ink, step(iris - PIXEL * 1.2, r), ACCENT * light * .5);
    }
    inset(ink, almond(p, size, max(open, .02)), size.y > 1. ? .16 : PIXEL * 2., GOLD, grain);
}

// ---- the jaws ----

// Half as wide as the mouth is in the middle, and half as long; both jaws are arcs that meet in points at its ends.
const float WIDE = 6.75, LONG = 8.05;
const float BOW = (WIDE * WIDE + LONG * LONG) / (2. * WIDE), OFF = BOW - WIDE;
const float APART = 1.46, MEDAL = 2.72;

// One jaw's fangs, seen from its own side: x grows from the middle of the mouth outwards to the gum, y along the jaw.
void fangs(inout Ink ink, vec2 q, float shift, vec2 p) {
    float k = floor((q.y - shift) / APART + .5), at = k * APART + shift;
    if (abs(at) > 7.1) return;
    float gum = sqrt(BOW * BOW - at * at) - OFF;
    // Around the medal they stop short, elsewhere they reach between those of the other jaw.
    float in_ = abs(at) < MEDAL + .35 ? sqrt(max(0., (MEDAL + .42) * (MEDAL + .42) - at * at)) : -1.45 * smoothstep(0., 4., gum);
    float tip = in_ + (1.55 + .25 * breath(at * .3)) * GAPE;
    float u = q.x - tip, long_ = max(gum - in_, .1), full = min(long_ * .92, 4.4);
    float v = q.y - at - .30 * sign(at + .01) * (exp(-u * .75) - .12);
    float w = .60 * min(1., pow(max(u, 0.) / full, .72)) * smoothstep(0., 1.6, gum + .4);
    float d = u < 0. ? length(vec2(u, v)) : (abs(v) - w) * .93;
    if (d > .5) return;
    // Their light is strongest where they bite.
    float near = exp(-max(u, 0.) * .55);
    lay(ink, step(d, PIXEL * 2.01), NIGHT, .9);
    ink.glow *= step(PIXEL * 2.01, d);
    shine(ink, halo(d, .34) * step(0., d), VIOLET * (.16 + .62 * near) * (.75 + .25 * breath(at * 2.)));
    if (d > 0.) return;
    float grain = .88 + .16 * noise(vec2(u * 1.3, v * 9.)) + .10 * hash(floor(p / PIXEL));
    vec3 c = BONE * grain * (v > .12 * w ? .60 : .98) * mix(.78, 1.12, near);
    lay(ink, 1., c, 1.);
    lay(ink, step(-PIXEL, d), BONE * 1.18 * (v > 0. ? .72 : 1.), 1.);
    // A groove along it, and rings where it comes out of the gum.
    lay(ink, line(v + .28 * w, PIXEL) * step(.9, u) * step(u, long_ * .72), BONE * .52, 1.);
    float root = gum - q.x;
    lay(ink, step(root, 1.02) * step(.42, root), GOLD * (v > .12 * w ? .62 : .98) * grain, 1.);
    lay(ink, line(root - 1.02, PIXEL) + line(root - .78, PIXEL), NIGHT, 1.);
}

// ---- vexes ----

const vec2 VEX[16] = vec2[16](vec2(0., .92), vec2(.20, .92), vec2(.44, 1.30), vec2(.46, .72), vec2(.40, .36), vec2(.24, .20), vec2(.62, .52), vec2(1.95, 1.30), vec2(1.62, .62),
        vec2(1.85, .12), vec2(1.24, .14), vec2(1.18, -.42), vec2(.62, -.12), vec2(.30, -.50), vec2(.16, -1.15), vec2(0., -1.75));

// The distance to one; it is the same on both sides, and the line in its middle does not count.
float vex(vec2 q) {
    float d = 99., s = 1.;
    for (int i = 0; i < 16; i++) {
        vec2 a = VEX[i], b = VEX[(i + 1) % 16], e = b - a, w = q - a;
        if (i < 15) {
            vec2 o = w - e * clamp(dot(w, e) / dot(e, e), 0., 1.);
            d = min(d, dot(o, o));
        }
        bvec3 c = bvec3(q.y >= a.y, q.y < b.y, e.x * w.y > e.y * w.x);
        if (all(c) || all(not(c))) s = -s;
    }
    return s * sqrt(d);
}

Ink onFloor(vec2 p) {
    Ink ink = nothing();
    vec2 a = abs(p);
    float out_ = edge(p), r = length(p);
    float bow = length(vec2(a.x + OFF, p.y)) - BOW; // the gums; less than 0 in the mouth

    // Teeth along the walls.
    if (out_ < 1.42) {
        vec2 m = abs(p - middle()), size = vec2(Room.z - Room.x, Room.w - Room.y) * .5;
        float along = size.x - m.x < size.y - m.y ? p.y : p.x;
        float u = (fract(along * 1.6) - .5) / 1.6, d = abs(u) - .26 * smoothstep(.42, 1.12, out_);
        if (out_ < 1.2 && out_ > .42) inset(ink, d, BONE * (u > 0. ? .62 : .95), p);
        inset(ink, out_ - 1.24, .125, GOLD, p);
        shine(ink, halo(out_ - 1.24, .30) * step(.08, abs(out_ - 1.24)) * (.10 + .25 * breath(along * .5)), VIOLET);
        return ink;
    }

    if (bow < .5) {
        // The dark of the mouth, deepest where it opens.
        lay(ink, step(bow, 0.), NIGHT, .34 + .38 * exp(-a.x * .8));
        fangs(ink, p, 0., p);
        fangs(ink, vec2(-p.x, p.y), APART * .5, p);
    }
    // The gums, and on them the words.
    if (abs(bow) < .75) {
        lay(ink, step(abs(bow), .52), NIGHT, 1.);
        ink.glow *= step(.52, abs(bow));
        inset(ink, abs(bow) - .43, .125, GOLD, p);
        vec3 q = fold(vec2(p.y, a.x + OFF), 72.);
        float n = q.z + (p.x < 0. ? 40. : 0.), sign_ = rune(vec2(q.x, bow), floor(hash(vec2(n, 4.)) * 16.), .47) * step(a.y, LONG - .7);
        lay(ink, sign_, BONE, 1.);
        shine(ink, sign_ * (.18 + .60 * smoothstep(.55, 1., fract(p.y * .06 - T * .06 + (p.x < 0. ? .5 : 0.)))), ACCENT);
    }
    // Where the jaws meet, a hinge with a stone in it.
    float hinge = a.x * .8 + abs(a.y - LONG + .42) - .78;
    if (hinge < .2) {
        ink.glow *= step(.07, hinge);
        inset(ink, hinge, GOLD * (p.x < 0. ? 1.05 : .72), p);
        lay(ink, step(hinge, -.36), NIGHT, 1.);
        shine(ink, step(hinge, -.42) * (.45 + .35 * breath(p.y)), VIOLET);
    }
    // Vexes in the corners, on their way to the middle.
    if (bow > .5) {
        vec2 c = a - vec2(6.62, 6.42), q = vec2(abs(c.x - c.y), -c.x - c.y) * .7071 / .98;
        q.y -= .10 * sin(T * .8 + (p.x > 0. ? 1.7 : 0.) + (p.y > 0. ? 3.1 : 0.));
        if (length(q) < 2.6) {
            float d = vex(q);
            inset(ink, d, mix(vec3(.40, .34, .56), vec3(.70, .64, .82), smoothstep(-.2, 1.2, q.y)), p);
            lay(ink, line(d, PIXEL) * step(d, 0.), BONE, 1.);
            // The bones of their wings.
            if (d < 0. && q.x > .5) lay(ink, line(seg(q, vec2(.5, .3), vec2(1.62, .62)), PIXEL) + line(seg(q, vec2(.5, .2), vec2(1.24, .14)), PIXEL), NIGHT, .8);
            shine(ink, halo(d, .40) * step(0., d) * (.16 + .16 * breath(p.x)), VIOLET);
            float look = length((q - vec2(.20, .60)) * vec2(1., 1.5)) - .11;
            lay(ink, step(look, 0.), NIGHT, 1.);
            shine(ink, step(look, 0.), ACCENT * .9);
        }
    }

    // The medal in the middle with the eye in it.
    if (r < MEDAL + .3) {
        lay(ink, step(r, MEDAL), NIGHT, 1.);
        ink.glow *= step(MEDAL, r);
        inset(ink, r - MEDAL, .19, GOLD, p);
        inset(ink, r - MEDAL + .28, PIXEL, BONE, p);
        // Lashes, which are teeth.
        vec3 q = fold(p, 24.);
        float lash = max(abs(q.x) - .16 * (r - 1.72) / .62, 1.72 - r);
        if (r < MEDAL - .34 && abs(p.y) > 1.35 * AWAKE * lids(0.) * (1. - p.x * p.x / 5.8) + .12) lay(ink, step(lash, 0.), BONE * (q.x > 0. ? .6 : .95), 1.);
        eye(ink, p, vec2(2.40, 1.42), AWAKE * lids(0.), vec2(0.), .55, p);
        shine(ink, halo(r - MEDAL, .5) * step(MEDAL + .1, r) * (.30 + .15 * breath(2.)), VIOLET);
    }
    ink.glow *= 1. + 3. * snap(r);
    ink.glow += ACCENT * ink.cover * snap(r) * .16;
    return ink;
}

// Between the ribs of the chapel there are eyes, and the words of the rite; the two at the throat make a face of the wall.
Ink onWall(vec2 p, int side) {
    Ink ink = nothing();
    float n = floor((p.x + 2.) / 4.), u = p.x - n * 4., high = State.x;
    float id = n + float(side) * 11.;
    if (side == BACK && abs(n) == 1.) {
        vec2 q = vec2(u * n, p.y - high + 2.35);
        q.y -= q.x * .34;
        eye(ink, q, vec2(1.42, .82), AWAKE * lids(1.), vec2(-.15, -.05), .85, p);
        float brow = length(vec2(q.x, q.y + 1.1)) - 2.28;
        if (abs(q.x) < 1.42 && q.y > 0.) inset(ink, brow, .19, GOLD * .8, p);
    } else if (abs(u) < 1.45 && mod(n, 2.) < .5) {
        vec2 q = vec2(u, p.y - 3.55);
        eye(ink, q, vec2(1.10, .56), lids(id), vec2(.22 * sin(T * .23 + id), 0.), .55, p);
        // Teeth for lashes.
        float k = floor(u / .30 + .5), lash = abs(u - k * .30) - .10 * (1. - (abs(q.y) - .62 + .40 * u * u) / .34);
        if (abs(k) < 3.5 && abs(q.y) > .62 - .40 * u * u && abs(q.y) < .96 - .40 * u * u) lay(ink, step(lash, 0.), BONE * .8, 1.);
    } else if (abs(u) < 1.45) {
        for (int i = 0; i < 3; i++) {
            float k = float(i), sign_ = rune(vec2(u, p.y - 4.35 + k * .80), hash(vec2(id, k)) * 16., .60);
            lay(ink, sign_, BONE * .8, .9);
            shine(ink, sign_ * (.10 + .45 * smoothstep(.6, 1., fract(k * .18 + T * .07 + hash(vec2(id, 1.))))), ACCENT);
        }
        inset(ink, max(abs(abs(u) - .56), abs(p.y - 3.55) - 1.35), PIXEL, GOLD * .8, p);
    }
    float flash = snap(9.5 + p.y);
    ink.glow *= 1. + 3. * flash;
    return ink;
}

// A spine along the roof, and the lamp in its middle is the pupil of an eye.
Ink onCeiling(vec2 p) {
    Ink ink = nothing();
    float r = length(p), x = abs(p.x);
    if (r > 2.3) {
        float v = (fract(p.y) - .5);
        float bone = min(box(vec2(x, v), vec2(.26, .33)), max(abs(v + (x - .2) * .42) - .15 * (1.25 - x), x - 1.05));
        inset(ink, bone, BONE * (v > 0. ? .62 : .88), p);
        shine(ink, step(length(vec2(x, v)), .10) * (.2 + .4 * smoothstep(.7, 1., fract(p.y * .08 + T * .08))), ACCENT);
    }
    eye(ink, p, vec2(3.1, 1.75), 1., vec2(0.), .40, p);
    vec3 q = fold(p, 28.);
    float lid = almond(p, vec2(3.1, 1.75), 1.);
    if (lid > .2 && lid < .85) lay(ink, step(abs(q.x), .17 * (1. - (lid - .2) / .65)), BONE * .8, 1.);
    ink.glow *= 1. + 2. * snap(16. + r);
    return ink;
}

Ink inlay(vec2 p, int side) {
    if (side == FLOOR) return onFloor(p);
    if (side == CEILING) return onCeiling(p);
    return onWall(p, side);
}
