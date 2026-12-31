#version 330
#extension GL_ARB_separate_shader_objects : require

// 심연의 파수꾼: sound that can be seen. A shrieker's mouth full of teeth in the middle, four feelers around it, and waves that
// go out from all five and run into each other; along the walls the beat of a heart as a jagged line. Sculk grows out of the
// mouth and up the walls. The ceiling shows the ribs of what the room lies in.

const vec3 ACCENT = vec3(.13, .80, .76);

#include <mcutil:inlay.glsl>

const vec3 BONE = vec3(.78, .87, .76), MOSS = vec3(.42, .57, .54), PETROL = vec3(.05, .35, .43), SLATE = vec3(.40, .50, .60), DEEP = vec3(.030, .060, .080);
const vec3 SOUL = vec3(.06, .66, .64), NIGHT = vec3(.03, .27, .46);

/** How hard the heart beats just now. */
#define HEART CueA.x
/** Where the feelers sit, and how far it is from one wave to the next. */
const float FEELER = 5.05, WAVES = .625;

// Bone, darker towards the end of a tooth or a rib.
vec3 bone(vec2 p, float end) {
    float n = hash(floor(p / PIXEL) + 11.);
    return mix(BONE, mix(MOSS, SLATE, end), step(.62, end * .9 + n * .35)) * (.86 + .20 * n);
}

// Teeth on the circle r that point to the middle, n of them; x is less than 0 inside, y from 0 at the root to 1 at the tip.
vec2 teeth(vec2 p, float r, float n, float long_, float turned) {
    vec2 q = fold(turn(turned) * p, n).xy;
    float u = (r - q.y) / long_, wide = TAU * r / n * .42 * (1. - u * u * .35) * (1. - u);
    return u < 0. || u > 1. ? vec2(9., 0.) : vec2(abs(q.x) - wide, u);
}

// A root of sculk that starts at 0, 0 and goes along +y for `long_`, with branches on both sides. The distance to it.
float root(vec2 p, float long_, float seed) {
    p.x += (noise(vec2(p.y * .9, seed)) - .5) * 1.5 * smoothstep(0., 1.5, p.y);
    p += (vec2(noise(p * 2.3 + seed), noise(p * 2.3 + seed + 40.)) - .5) * .42;
    float d = seg(p, vec2(0.), vec2(0., long_)) - .10 * (1. - p.y / long_);
    for (int i = 0; i < 4; i++) {
        float n = float(i), side = mod(n, 2.) < .5 ? 1. : -1., at = long_ * (.22 + n * .17), far = long_ * (.34 - n * .05);
        vec2 a = vec2(0., at), b = a + vec2(side * .80, .62) * far;
        d = min(d, seg(p, a, b));
        vec2 c = mix(a, b, .55);
        d = min(d, seg(p, c, c + vec2(side * .15, .95) * far * .55));
    }
    return d;
}

// Sculk as a line: dark skin that swells here and there, a few pixels in it that glow, and light that runs outwards in it.
void grow(inout Ink ink, float d, vec2 p, float far) {
    vec2 pixel = floor(p / PIXEL);
    d -= .20 * smoothstep(.52, .85, noise(p * 1.7 + 3.)) * step(.3, hash(floor(pixel * .5)));
    lay(ink, step(d, .13), DEEP * (.8 + .5 * hash(pixel)), .92);
    float vein = step(d, .045), run = smoothstep(.55, 1., fract(far * .11 - T * .16));
    lay(ink, vein, PETROL * (.7 + .5 * hash(pixel + 5.)), 1.);
    shine(ink, vein * (.10 + .16 * HEART + .34 * run) * step(.25, hash(pixel + 9.)), SOUL);
    shine(ink, step(d, .13) * (1. - vein) * step(.90, hash(pixel + 2.)) * (.25 + .45 * HEART), ACCENT);
}

// The beat of a heart as it is written down, one every 4.75 blocks: how far the line is from its middle.
const int POINTS = 12;
const vec2 BEAT[POINTS] = vec2[POINTS](vec2(0., 0.), vec2(1.05, 0.), vec2(1.30, .13), vec2(1.55, 0.), vec2(1.90, 0.), vec2(2.06, -.14),
    vec2(2.34, .44), vec2(2.62, -.40), vec2(2.82, 0.), vec2(3.25, 0.), vec2(3.60, .17), vec2(3.95, 0.));

float beat(vec2 p) {
    float u = fract(p.x / 4.75) * 4.75, d = 9.;
    for (int i = 0; i < POINTS; i++) {
        d = min(d, seg(vec2(u, p.y), BEAT[i], i == POINTS - 1 ? vec2(4.75, 0.) : BEAT[i + 1]));
    }
    return d;
}

Ink onFloor(vec2 p) {
    Ink ink = nothing();
    float r = length(p), out_ = edge(p);
    vec2 pixel = floor(p / PIXEL), f = abs(p) - FEELER;
    float s = length(f);

    // Waves out of the mouth and out of the feelers. Where they meet they make a net of light and dark.
    if (r > 2.9 && out_ > 1.75) {
        float a = r / WAVES, b = s / WAVES;
        float ragged = hash(pixel + 1.) * .5;
        bool one = r + ragged < 6.9, two = s + ragged < 3.75 && s > 1.05;
        // Where they run side by side both are drawn, where they cross there is a net.
        float cross_ = abs(p.x * f.y * sign(p.y) - p.y * f.x * sign(p.x)) / (r * s);
        if (one && two && cross_ + (hash(pixel + 6.) - .5) * .06 > .42) {
            bool dark = (fract(a) < .5) == (fract(b) < .5);
            lay(ink, 1., dark ? PETROL * (.80 + .4 * hash(pixel)) : DEEP * 1.6, dark ? 1. : .62);
            shine(ink, dark ? .035 + .10 * HEART : 0., SOUL);
        } else if (one || two) {
            float main_ = two ? 1. : mod(floor(a), 3.);
            if (one) inset(ink, (fract(a) - .5) * WAVES, PIXEL * (main_ < .5 ? 2. : 1.), main_ < .5 ? SLATE : PETROL * 1.5, p);
            if (two) inset(ink, (fract(b) - .5) * WAVES, PIXEL, PETROL * 1.5, p);
        }
        // A crest that runs along with the sound.
        float crest = smoothstep(.72, 1., fract((one ? r : s) * .13 - T * .30));
        shine(ink, line((fract(one ? a : b) - .5) * WAVES, PIXEL) * float(one || two) * (.10 + .34 * crest), mix(SOUL, NIGHT, smoothstep(3., 7., r)));
    }

    // Sculk from the mouth to the walls, between the feelers.
    vec3 q = fold(p, 4.);
    if (r > 2.6) grow(ink, root(vec2(q.x, q.y - 2.6), 6.6, q.z * 7.7 + 3.), p, r);

    // The feelers: a plate with corners of bone, and in it what listens.
    if (s < 1.6) {
        float plate = box(f, vec2(.74));
        inset(ink, plate, PETROL * (.75 + .5 * hash(pixel)), p);
        vec2 c = abs(f);
        lay(ink, step(plate, 0.) * step(min(abs(c.x - .66), abs(c.y - .66)), .085) * step(.95, c.x + c.y), bone(p, .25), 1.);
        float leaf = star(f, .52, .13, 4.);
        lay(ink, step(leaf, .06), DEEP, 1.);
        shine(ink, step(leaf, 0.) * (.28 + .75 * HEART), mix(SOUL, ACCENT, .5));
        lay(ink, step(leaf, 0.), PETROL * 1.4, 1.);
        shine(ink, halo(plate, .30) * step(0., plate) * (.05 + .30 * HEART), SOUL);
    }

    // The mouth.
    if (r < 3.) {
        lay(ink, step(r, 2.62), DEEP * (.7 + .5 * hash(pixel)), .95);
        // What sounds in it: crescents that chase each other, and rings that come up out of the depth.
        float turn_ = polar(p).x * 2. - T * .03, u = fract(turn_) / .74, v = fract(turn_ + .55) / .70;
        float arc = step(u, 1.) * line(r - 1.02 - .10 * u, .40 * sin(u * 3.1416)) + step(v, 1.) * line(r - .48, .27 * sin(v * 3.1416));
        lay(ink, arc, PETROL * (.7 + .6 * hash(pixel + 4.)), 1.);
        shine(ink, arc * step(.35, hash(pixel + 21.)) * (.16 + .70 * HEART), SOUL);
        float up = fract(r * .55 - T * .22);
        shine(ink, step(r, 1.55) * smoothstep(.80, 1., up) * .16, SOUL);
        vec2 long_ = teeth(p, 2.47, 14., 1.02, 0.), short_ = teeth(p, 2.47, 14., .52, TAU / 28.);
        inset(ink, short_.x, bone(p, .35 + short_.y * .6), p);
        inset(ink, long_.x, bone(p, long_.y * .9), p);
        // The jaw is made of seven plates.
        inset(ink, r - 2.60, .25, bone(p, .10 + .45 * step(2.60, r)), p);
        lay(ink, line(fold(turn(TAU / 14.) * p, 7.).x, PIXEL) * step(2.44, r) * step(r, 2.74), DEEP, 1.);
        shine(ink, halo(r - 2.80, .22) * step(2.74, r) * (.06 + .34 * HEART), SOUL);
    }

    // Along the walls the beat is written down, between two scales.
    if (out_ < 1.80) {
        vec2 m = p - middle(), size = vec2(Room.z - Room.x, Room.w - Room.y) * .5, away = size - abs(m);
        bool side = away.x < away.y;
        float along = side ? m.y * sign(m.x) : -m.x * sign(m.y), round_ = along + (side ? size.y : size.x);
        lay(ink, step(.28, out_) * step(out_, 1.62), DEEP * (.9 + .4 * hash(pixel)), .80);
        inset(ink, out_ - 1.64, .125, PETROL * 1.25, p);
        inset(ink, out_ - .27, PIXEL * 2., PETROL * 1.25, p);
        float tick = mod(floor(round_ / PIXEL), 8.), tall = mod(floor(round_ / PIXEL), 40.) < 1. ? .24 : .10;
        lay(ink, step(tick, .5) * step(out_, .36 + tall) * step(.36, out_), bone(p, .3), 1.);
        lay(ink, step(tick, .5) * step(1.55 - tall, out_) * step(out_, 1.55), bone(p, .3), 1.);
        float d = beat(vec2(round_, .95 - out_)), run = fract(round_ * .0526 - T * .13);
        lay(ink, step(d, .06), PETROL * 1.7, 1.);
        shine(ink, step(d, .06) * (.12 + .85 * pow(run, 5.)) + halo(d, .22) * .28 * pow(run, 5.), mix(SOUL, ACCENT, .4));
        // In the corners the teeth of a catalyst.
        if (max(away.x, away.y) < 1.72) {
            vec2 c = away - .86;
            inset(ink, box(c, vec2(.78)), DEEP * 1.3, p);
            float k = max(abs(c.x), abs(c.y)), t = min(abs(c.x), abs(c.y));
            float tooth = abs(fract(t * 2.0 + .5) - .5) * .5 + (.74 - k) * .52 - .24;
            lay(ink, step(tooth, 0.) * step(k, .74) * step(.24, k), bone(p, (.74 - k) * 1.8), 1.);
            float eye = max(abs(c.x), abs(c.y));
            lay(ink, step(eye, .19), PETROL * 1.5, 1.);
            shine(ink, step(eye, .13) * (.3 + .6 * HEART), ACCENT);
        }
    }
    return ink;
}

// The signs of the city that lies down there, eleven pixels wide and high: a warden, the frame, sound that goes out, ribs, a
// feeler, a lantern, an eye that is shut, a gate in a gate.
const int SIGNS[88] = int[88](
    0x505, 0x70D, 0x38E, 0x1FC, 0x124, 0x1FC, 0x18C, 0x0F8, 0x1FC, 0x154, 0x18C,
    0x7FF, 0x7FF, 0x603, 0x603, 0x623, 0x673, 0x623, 0x603, 0x603, 0x603, 0x707,
    0x020, 0x050, 0x088, 0x124, 0x252, 0x4A9, 0x252, 0x124, 0x088, 0x050, 0x020,
    0x020, 0x1FC, 0x222, 0x5FD, 0x422, 0x5FD, 0x222, 0x1FC, 0x020, 0x070, 0x020,
    0x401, 0x603, 0x306, 0x18C, 0x0D8, 0x070, 0x7FF, 0x5AD, 0x401, 0x7FF, 0x000,
    0x020, 0x070, 0x0D8, 0x1FC, 0x18C, 0x1AC, 0x1AC, 0x18C, 0x1FC, 0x070, 0x000,
    0x000, 0x0F8, 0x306, 0x401, 0x401, 0x306, 0x0F8, 0x154, 0x292, 0x020, 0x000,
    0x7FF, 0x401, 0x5FD, 0x505, 0x575, 0x555, 0x555, 0x555, 0x555, 0x555, 0x555);

float sign_(vec2 p, float id) {
    ivec2 q = ivec2(floor(p / PIXEL)) + 5;
    if (q.x < 0 || q.y < 0 || q.x > 10 || q.y > 10) return 0.;
    return float((SIGNS[int(mod(id, 8.)) * 11 + 10 - q.y] >> q.x) & 1);
}

// The waves of the feelers climb the walls, and between them sculk does; over that a frieze of signs.
Ink onWall(vec2 p, int side) {
    Ink ink = nothing();
    vec2 pixel = floor(p / PIXEL);
    if (p.y < 4.9) {
        // How far from the wall they sit.
        float off = (side == LEFT ? -Room.x : side == RIGHT ? Room.z : side == BACK ? -Room.y : Room.w) - FEELER;
        float s = length(vec3(abs(p.x) - FEELER, p.y, off)), a = s / WAVES, n = mod(floor(a), 3.);
        if (s + hash(pixel + 1.) * .5 < 6.6) {
            float crest = smoothstep(.72, 1., fract(s * .13 - T * .30));
            inset(ink, (fract(a) - .5) * WAVES, PIXEL * (n < .5 ? 2. : 1.), n < .5 ? SLATE : PETROL * 1.5, p);
            shine(ink, line((fract(a) - .5) * WAVES, PIXEL) * (.06 + .40 * crest), SOUL);
        }
        float k = floor(p.x / 9.5 + .5), seed = k * 5.3 + float(side) * 13.1;
        vec2 q = vec2(p.x - k * 9.5, p.y + .3);
        if (abs(q.x) < 3.4) {
            float d = min(root(q, 4.9, seed), min(root(turn(.62) * q, 3.9, seed + 3.), root(turn(-.70) * q, 3.5, seed + 8.)));
            grow(ink, d, p, p.y + 9.);
        }
    }
    if (p.y > 4.95 && p.y < 6.35) {
        lay(ink, step(5.08, p.y) * step(p.y, 6.2), DEEP * (.9 + .4 * hash(pixel)), .72);
        inset(ink, p.y - 5.08, .125, PETROL * 1.25, p);
        inset(ink, p.y - 6.22, .125, PETROL * 1.25, p);
        float n = floor(p.x / 1.1875 + .5), one = sign_(vec2(p.x - n * 1.1875, p.y - 5.65), floor(hash(vec2(n, float(side) + 2.)) * 8.));
        float run = pow(fract(p.x * .045 - T * .11), 4.);
        lay(ink, one, bone(p, .2), 1.);
        shine(ink, one * (.05 + .20 * HEART + .55 * run), SOUL);
        lay(ink, step(length(vec2(abs(p.x - n * 1.1875) - .594, p.y - 5.65)), .07), PETROL * 1.5, 1.);
    }
    return ink;
}

// A spine with its ribs.
Ink onCeiling(vec2 p) {
    Ink ink = nothing();
    float x = abs(p.x), bow = p.y - x * x * .034;
    float n = floor(bow / 2.375 + .5), d = abs(bow - n * 2.375), wide = mix(.20, .07, smoothstep(0., 9.5, x));
    float whole = step(x, 6.3 + 3.4 * hash(vec2(n, step(0., p.x))));
    inset(ink, d + (1. - whole) * 9. - wide, bone(p, .15 + .6 * smoothstep(2., 9., x) + .3 * step(0., bow - n * 2.375)), p);
    shine(ink, halo(d - wide, .28) * whole * step(wide, d) * (.05 + .22 * HEART) * smoothstep(9., 1., x), SOUL);
    float v = floor(p.y / 1.1875 + .5), in_ = p.y - v * 1.1875;
    inset(ink, box(vec2(x, in_), vec2(.42, .40)), bone(p, .15 + .5 * step(in_, -.22)), p);
    inset(ink, box(vec2(x - .62, in_), vec2(.20, .12)), bone(p, .4), p);
    lay(ink, step(length(vec2(x, in_)), .16), DEEP, 1.);
    shine(ink, step(length(vec2(x, in_)), .16) * (.18 + .8 * HEART), SOUL);
    return ink;
}

Ink inlay(vec2 p, int side) {
    if (side == FLOOR) return onFloor(p);
    if (side == CEILING) return onCeiling(p);
    return onWall(p, side);
}
