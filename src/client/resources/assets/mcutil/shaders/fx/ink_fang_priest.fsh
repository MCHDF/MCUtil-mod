#version 330
#extension GL_ARB_separate_shader_objects : require

// 송곳니 대사제: the floor is a mouth. Two jaws of old gold, written all over with the words of a rite, bend round the room from
// the throat to the doorway, and their long fangs reach into each other; between them, where the priest stands, a gullet full
// of teeth goes down. The jaws move and the gullet swallows when the priest lets its fangs snap; later they only breathe.

const vec3 ACCENT = vec3(.66, .52, 1.);

#include <mcutil:inlay.glsl>

const vec3 BONE = vec3(.86, .82, .74), GOLD = vec3(.82, .63, .30), NIGHT = vec3(.060, .040, .095), VIOLET = vec3(.46, .27, 1.), FLESH = vec3(.42, .25, .56);

#define GAPE CueA.x
#define AWAKE CueA.y
#define SWALLOW CueB.x
#define TURNED CueB.y

// A wave from the middle of the room, besides the one that runs with the light.
float snap(float far) {
    float d = far - CueA.z;
    return CueA.w * exp(-d * d * (d > 0. ? 4. : .18));
}

float breath(float n) {
    return .5 + .5 * sin(T * .9 + n);
}

// How far a small mouth or an eye is open: now and then it shuts for a moment, each one at a time of its own.
float lids(float n) {
    float u = fract(T * .085 + hash(vec2(n, 5.)));
    return 1. - smoothstep(.0, .05, u) * (1. - smoothstep(.07, .14, u));
}

// The two arcs of an eye or a mouth, `size` its half length and half height; less than 0 between them.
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
    inset(ink, almond(p, size, max(open, .02)), PIXEL * 2., GOLD, grain);
}

// ---- the jaws ----

// Half as wide as the mouth is in the middle, and half as long; both jaws are arcs that meet in points at its ends.
const float WIDE = 6.75, LONG = 8.05;
const float BOW = (WIDE * WIDE + LONG * LONG) / (2. * WIDE), OFF = BOW - WIDE;
const float APART = 1.46, MEDAL = 3.30;

// One jaw's fangs, seen from its own side: x grows from the middle of the mouth outwards to the gum, y along the jaw.
void fangs(inout Ink ink, vec2 q, float shift, vec2 p) {
    float k = floor((q.y - shift) / APART + .5), at = k * APART + shift;
    if (abs(at) > 7.1) return;
    float gum = sqrt(BOW * BOW - at * at) - OFF;
    // Around the gullet they stop short, elsewhere they reach between those of the other jaw.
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

// ---- the gullet ----

// Rings of teeth one inside the other, all alike, only smaller and darker, so that one looks down into a funnel of flesh; the
// outer ones hang over the inner ones. They turn against each other when it swallows.
void gullet(inout Ink ink, vec2 p, float r, float around) {
    const float N = 16.;
    float narrow = mix(.28, .755, SWALLOW), grain = .88 + .20 * hash(floor(p / PIXEL));
    // What glows at its bottom is dim, and folds of flesh wander down into it.
    float down = fract(log2(r + .10) * 1.7 + T * .11 + .22 * sin(around * TAU * 3. + r * 2.) + .55 * noise(p * 2.2));
    lay(ink, 1., FLESH * (down > .80 ? .80 : .32) * smoothstep(-.1, .9, r) * grain, 1.);
    ink.glow = VIOLET * step(r, 1.9) * (down < .30 ? .06 : .14 + .36 * floor(down * 4.) / 4.) * smoothstep(.12, .95, r);
    for (int i = 2; i >= 0; i--) {
        float k = float(i), way = mod(k, 2.) * 2. - 1.;
        // The deeper, the less round, and a swallowing runs down through them.
        float outer = (MEDAL - .10) * pow(narrow, k) * (1. + min(k, 1.) * (.035 * sin(T * .9 - k * .9) + .045 * sin(around * TAU * 3. + k * 2.1)));
        if (r > outer) continue;
        float at = around * N + way * (TURNED + .10 * sin(T * .45 + k)) + k * .5, u = (outer - r) / (outer * (1. - narrow));
        float n = mod(floor(at + way * .30 * u * u), N), v = fract(at + way * .30 * u * u) - .5, pitch = r * TAU / N;
        float long_ = 1.18 + .40 * hash(vec2(n, k + 2.)), t = u / long_;
        vec3 dim = mix(vec3(1.), vec3(.66, .54, .95), k / 2.);
        // The wall of flesh between them, dark towards the next ring, whose teeth lie in their shadow.
        if (u < 1.) {
            float folds = .80 + .35 * step(.5, fract(at * 3. + .25));
            lay(ink, 1., FLESH * dim * mix(.80, .22, u * u) * folds * grain, 1.);
            ink.glow = VIOLET * (.12 + .10 * k) * floor(u * u * 5. + .5) / 5.;
        } else {
            float shade = smoothstep(1., 1.5, u);
            ink.metal *= .45 + .55 * shade;
            ink.glow *= .45 + .55 * shade;
        }
        float d = (abs(v) - .37 * pow(max(0., 1. - t), .85)) * pitch;
        if (t < 1.) {
            float dark = i > 0 ? 0. : PIXEL * 1.1;
            lay(ink, step(d, dark), NIGHT * .5, 1.);
            ink.glow *= step(dark, d);
            lay(ink, step(d, 0.), BONE * dim * (v * way > .04 ? .68 : 1.16) * (.80 + .40 * t) * grain, 1.);
        }
        // The gum swells round the foot of each tooth.
        float gum = (u - .21 - .075 * cos(v * TAU)) * outer * (1. - narrow);
        lay(ink, step(gum, PIXEL), NIGHT, 1.);
        ink.glow *= step(PIXEL, gum);
        lay(ink, step(gum, 0.), FLESH * dim * (gum > -PIXEL * 1.5 ? 1.7 : 1.) * grain, 1.);
    }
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

    if (r < MEDAL + .4) {
        ink.glow *= step(MEDAL + .1, r);
        if (r < MEDAL) gullet(ink, p, r, polar(p).x);
        inset(ink, r - MEDAL, .19, GOLD, p);
        shine(ink, halo(r - MEDAL, .5) * step(MEDAL + .1, r) * (.30 + .15 * breath(2.)), VIOLET);
    }
    ink.glow *= 1. + 3. * snap(r);
    ink.glow += ACCENT * ink.cover * snap(r) * .16;
    return ink;
}

// A small mouth, `size` half as long and high, whose teeth fit into each other when it shuts.
void maw(inout Ink ink, vec2 p, vec2 size, float open, vec2 grain) {
    float bent = p.y + .36 * (1. - p.x * p.x / (size.x * size.x)); // it grins
    vec2 q = vec2(p.x, bent);
    if (abs(q.x) > size.x + .2 || abs(q.y) > size.y + .5) return;
    float d = almond(q, size, .52 + .48 * open);
    lay(ink, step(d, 0.), NIGHT, 1.);
    shine(ink, step(d, 0.) * (.06 + .16 * open) * smoothstep(size.y, 0., abs(q.y)), VIOLET);
    if (d < 0.) {
        // The upper ones stand in the gaps between the lower ones.
        for (int i = -1; i <= 1; i += 2) {
            float up = float(i), at = q.x / .38 + (i > 0 ? .5 : 0.), v = fract(at) - .5, n = floor(at);
            float lip = size.y * (.52 + .48 * open) * (1. - q.x * q.x / (size.x * size.x)), long_ = min(lip * 1.6, .62) * (.85 + .3 * hash(vec2(n, up)));
            float u = (lip - q.y * up) / max(long_, .01);
            float tooth = (abs(v) - .46 * (1. - u)) * .38;
            lay(ink, step(tooth, PIXEL * .8) * step(u, 1.15), NIGHT, 1.);
            ink.glow *= 1. - step(tooth, 0.) * step(u, 1.);
            lay(ink, step(tooth, 0.) * step(u, 1.), BONE * (v > 0. ? .60 : .95), 1.);
        }
    }
    inset(ink, almond(q, size, .52 + .48 * open), .19, FLESH * (q.y > 0. ? 1.30 : .95), grain);
}

// The far wall is a face, with two eyes at the throat. Between the other ribs hang strings of teeth, over small mouths and
// the words of the rite; vexes are drawn towards the throat.
Ink onWall(vec2 p, int side) {
    Ink ink = nothing();
    float n = floor((p.x + 2.) / 4.), u = p.x - n * 4., high = State.x;
    float id = n + float(side) * 11.;
    if (abs(u) > 1.47) return ink;
    if (side == BACK && abs(n) < 1.5) {
        if (n == 0.) return ink;
        vec2 q = vec2(u * n, p.y - high + 2.35);
        q.y -= q.x * .34;
        eye(ink, q, vec2(1.42, .82), AWAKE * lids(1.), vec2(-.15, -.05), .85, p);
        float brow = length(vec2(q.x, q.y + 1.1)) - 2.28;
        if (abs(q.x) < 1.42 && q.y > 0.) inset(ink, brow, .19, GOLD * .8, p);
        ink.glow *= 1. + 3. * snap(9.5 + p.y);
        return ink;
    }
    // The string.
    float hung = p.y - high + 2.05 + .42 * (1. - u * u / 2.16);
    inset(ink, hung, PIXEL, GOLD * .8, p);
    float k = floor(u / .42 + .5), long_ = .30 + .16 * step(abs(k), .5) + .08 * hash(vec2(id, k)), v = u - k * .42;
    float tooth = max(abs(v) - .13 * (1. + hung / long_), hung);
    if (hung < 0. && hung > -.8 && abs(k) < 3.5) inset(ink, tooth, BONE * (v > 0. ? .62 : .95), p);
    if (side == BACK) {
        vec2 q = vec2(abs(u), p.y - 3.35 - .10 * sin(T * .8 + n)) / .72;
        float d = vex(q);
        inset(ink, d, mix(vec3(.40, .34, .56), vec3(.70, .64, .82), smoothstep(-.2, 1.2, q.y)), p);
        lay(ink, line(d, PIXEL) * step(d, 0.), BONE, 1.);
        shine(ink, halo(d, .45) * step(0., d) * .22, VIOLET);
        float look = length((q - vec2(.20, .60)) * vec2(1., 1.5)) - .12;
        lay(ink, step(look, 0.), NIGHT, 1.);
        shine(ink, step(look, 0.), ACCENT * .9);
    } else if (mod(n, 2.) < .5) {
        float open = lids(id) * (.75 + .25 * breath(id));
        maw(ink, vec2(u, p.y - (side == FRONT && n == 0. ? 3.72 : 3.25)), vec2(1.22, .62), open, p);
    } else {
        for (int i = 0; i < 3; i++) {
            float at = float(i), sign_ = rune(vec2(u, p.y - 3.85 + at * .76), hash(vec2(id, at)) * 16., .60);
            lay(ink, sign_, BONE * .8, .9);
            shine(ink, sign_ * (.10 + .45 * smoothstep(.6, 1., fract(at * .18 + T * .07 + hash(vec2(id, 1.))))), ACCENT);
        }
        inset(ink, max(abs(abs(u) - .56), abs(p.y - 3.10) - 1.2), PIXEL, GOLD * .8, p);
    }
    ink.glow *= 1. + 3. * snap(9.5 + p.y);
    return ink;
}

// The palate: ridges of flesh that all run to the middle, where the lamp hangs as the uvula.
Ink onCeiling(vec2 p) {
    Ink ink = nothing();
    float x = abs(p.x), y = abs(p.y), rib = abs(mod(p.y, 4.) - 2.);
    // Teardrop, its point towards the throat.
    vec2 q = vec2(x, -p.y);
    float drop = q.y < .55 ? length(q) - 1.05 : max(q.x - 1.05 * sqrt(max(0., 1. - pow(max(q.y, 0.) / 3.1, 1.4))) * step(q.y, 3.1), q.y - 3.1);
    if (drop > .1 && rib > .5) {
        float h = y - .075 * x * x + .22 * noise(p * vec2(.9, 1.3)), f = fract(h / 1.05);
        float fold_ = step(f, .52);
        lay(ink, step(f, .60), NIGHT, .55);
        lay(ink, fold_, FLESH * (f < .10 ? 1.15 : f < .30 ? .80 : .50) * (.88 + .2 * hash(floor(p / PIXEL))), .88);
        shine(ink, step(f, .10) * smoothstep(9., 1.5, length(p)) * (.02 + .22 * smoothstep(.75, 1., fract(length(p) * .10 + T * .09))), VIOLET);
    }
    // The seam in the middle.
    if (x < .5 && y > 1.) {
        float v = fract(p.y * 1.25) - .5;
        inset(ink, box(vec2(x, v / 1.25), vec2(.17 + .10 * step(0., v), .27)), BONE * (v > 0. ? .62 : .90), p);
    }
    inset(ink, drop, FLESH * (q.x > .5 ? .8 : 1.15), p);
    inset(ink, drop, PIXEL * 2., GOLD, p);
    shine(ink, halo(drop, .5) * step(.08, drop) * .30, VIOLET);
    ink.glow *= 1. + 2. * snap(16. + length(p));
    return ink;
}

Ink inlay(vec2 p, int side) {
    if (side == FLOOR) return onFloor(p);
    if (side == CEILING) return onCeiling(p);
    return onWall(p, side);
}
