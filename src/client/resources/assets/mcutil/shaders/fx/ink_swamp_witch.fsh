#version 330
#extension GL_ARB_separate_shader_objects : require

// 늪지 마녀: an alchemist's figure of circle, triangle and square, drawn by hand and by somebody in a hurry, in tarnished brass
// and bone. A snake that bites its tail lies round the brew in its middle; moons, signs and what she cooks stand around.

const vec3 ACCENT = vec3(.72, .44, 1.);

// Spilled brew does not run evenly: it shoots ahead in tongues.
#define RAGGED(p, side) (noise((p) * .50 + 3.) * 4.4 + noise((p) * 1.8 + 9.) * 1.2)

#include <mcutil:inlay.glsl>

const vec3 BRASS = vec3(.84, .62, .27), DULL = vec3(.47, .33, .20), BONE = vec3(.93, .88, .74), SOOT = vec3(.09, .06, .11);
const vec3 BREW = vec3(.56, .26, 1.), AMBER = vec3(1., .70, .26);

// Brass that somebody has not polished for long.
vec3 brass(vec2 p) {
    return mix(BRASS, DULL, smoothstep(.38, .72, noise(p * .8 + 14.)));
}

// ---- pictures out of single pixels ----

// Signs of alchemy, twelve pixels wide and high, two rows in each number: mercury, sulphur, salt, copper, tin, lead,
// antimony, gold, vitriol, and then fire, air, water, earth.
const int SIGNS[78] = int[78](
    0x60060, 0x603FC, 0x30C1F8, 0x606606, 0x1F830C, 0x20430C,
    0x60060, 0x603FC, 0x7FE060, 0x30C606, 0x198198, 0x600F0,
    0x30C1F8, 0xC03606, 0xFFFC03, 0xC03FFF, 0x606C03, 0x1F830C,
    0x60060, 0x3FC3FC, 0x1F8060, 0x60630C, 0x606606, 0x1F830C,
    0xC00C00, 0xFFEFFF, 0xC18C0C, 0xC60C30, 0xCC3CC0, 0x3CC66,
    0xD98780, 0x318198, 0x618618, 0x1D83B8, 0x1FE018, 0x181FE,
    0x30C1F8, 0x606606, 0x30C606, 0x601F8, 0x3FC060, 0x60060,
    0x30C1F8, 0xC03606, 0xCF3C63, 0xC63CF3, 0x606C03, 0x1F830C,
    0x1F8060, 0x6663FC, 0xFFF462, 0x462FFF, 0x3FC666, 0x601F8,
    0xFFFFFF, 0x606606, 0x30C30C, 0x198198, 0xF00F0, 0x60060,
    0xFFFFFF, 0x606606, 0xFFFFFF, 0x198198, 0xF00F0, 0x60060,
    0x60060, 0xF00F0, 0x198198, 0x30C30C, 0x606606, 0xFFFFFF,
    0x60060, 0xF00F0, 0x198198, 0xFFFFFF, 0x606606, 0xFFFFFF);

// What grows along the walls, twelve pixels wide and ten high: 1 is bone, 2 brass, 3 shines.
const int PLANTS[50] = int[50](
    0x5550, 0x1540, 0x1500, 0x1500, 0x155554, 0xAAAAFA, 0xABEAFA, 0x2BEAA8, 0xAABA0, 0xAA00,
    0x150550, 0x140140, 0x550140, 0xAE0140, 0x285554, 0xAEA8, 0x2BA0, 0xA80, 0x0, 0x0,
    0xAA80, 0x2A2A0, 0x8A220, 0x8A208, 0x20A08C, 0x222080, 0x322080, 0x23020, 0x80030, 0xC0000,
    0x5500, 0x1400, 0x1400, 0x89620, 0x2AA80, 0x2EB80, 0x2AA80, 0xAE00, 0xAA00, 0x2800,
    0x55555, 0x156A94, 0x159560, 0x765658, 0x565B98, 0x125A98, 0x449560, 0x2A80, 0x0, 0x0);

// p from the middle of the sign, which has to lie on the corner of a pixel.
float sign_(vec2 p, int id) {
    ivec2 q = ivec2(floor(p / PIXEL)) + 6;
    if (q.x < 0 || q.y < 0 || q.x > 11 || q.y > 11) return 0.;
    return float((SIGNS[id * 6 + q.y / 2] >> ((q.y & 1) * 12 + q.x)) & 1);
}

// p from the left end of the ground it stands on.
int plant(vec2 p, int id) {
    ivec2 q = ivec2(floor(p / PIXEL));
    if (q.x < 0 || q.y < 0 || q.x > 11 || q.y > 9) return 0;
    return (PLANTS[id * 10 + q.y] >> (q.x * 2)) & 3;
}

vec2 snapped(vec2 p) {
    return floor(p / PIXEL + .5) * PIXEL;
}

// ---- strokes ----

// A stroke that is pressed down harder here and less there.
void stroke(inout Ink ink, float d, float wide, vec3 metal, vec2 p) {
    inset(ink, d, max(PIXEL, wide * (.55 + .9 * noise(p * 1.4 + 5.))), metal, p);
}

// Something that lies on top of all that has been drawn: no light comes through it.
void plate(inout Ink ink, float d, vec2 p) {
    float on = step(d, 0.);
    ink.glow *= 1. - on;
    lay(ink, on, SOOT * (.8 + .5 * noise(p * 3.)), .94);
}

// A wisp of vapour that rises from y = 0 and rolls up to the left once it is `high` up; `size` is how large the roll is.
// The distance to it, and how far along it is from 0 to 1.
vec2 wisp(vec2 p, float high, float size) {
    vec2 best = vec2(9., 0.);
    if (p.y < high && p.y > -.2) {
        float s = sin(3.14159 * (high - p.y) / high);
        best = vec2(abs(p.x - size * .55 * s), .45 * p.y / high);
    }
    vec2 q = p - vec2(-size, high);
    float a = fract(atan(q.y, q.x) / TAU + 1.), k = clamp(floor(log(size / max(length(q), .01)) / 1.05 - a + .5), 0., 1.);
    float d = abs(length(q) - size * exp(-1.05 * (k + a)));
    return d < best.x ? vec2(d, .45 + .55 * (k + a) * .5) : best;
}

// The moon at a time of its month from 0 to 1: how far a place is outside of it, and whether the sun is on it.
vec2 moon(vec2 p, float r, float month) {
    float half_ = sqrt(max(0., r * r - p.y * p.y)) * cos(month * TAU);
    return vec2(length(p) - r, month < .5 ? step(half_, p.x) : step(p.x, -half_));
}

// ---- the three pictures ----

void ground(inout Ink ink, vec2 l, vec2 p) {
    float r = length(l);
    plate(ink, r - 1.40, p);
    stroke(ink, r - 1.33, .20, brass(p), p);
    inset(ink, r - 1.14, PIXEL, BONE, p);
}

void bottle(inout Ink ink, vec2 l, vec2 p) {
    float belly = length(l - vec2(0., -.26)) - .62, neck = box(l - vec2(0., .42), vec2(.17, .40)), d = min(belly, neck);
    float high = -.06 + PIXEL * floor(1.4 * sin(l.x * 6. + T * .9) + .5);
    float in_ = step(d, -.10) * step(l.y, high);
    lay(ink, in_, vec3(.36, .18, .56) * (l.y > high - PIXEL * 1.5 ? 1.7 : 1.), 1.);
    shine(ink, in_ * (.26 + .22 * smoothstep(-.9, 0., l.y)), BREW);
    for (int i = 0; i < 5; i++) {
        float n = float(i), up = fract(T * (.10 + .05 * hash(vec2(n, 2.))) + hash(vec2(n, 5.)));
        vec2 at = vec2((hash(vec2(n, 8.)) - .5) * .6, -.74 + up * .66);
        shine(ink, line(length(l - at) - PIXEL * (1. + 1.5 * up), PIXEL) * in_, vec3(.7, .5, .9));
    }
    lay(ink, line(d + PIXEL * .5, PIXEL * 2.), BONE, 1.);
    lay(ink, max(step(length(l - vec2(-.30, -.12)), .10), step(box(l - vec2(-.38, -.30), vec2(PIXEL, .10)), 0.)), BONE, .9);
    lay(ink, step(box(l - vec2(0., .80), vec2(.26, .05)), 0.), BONE, 1.);
    lay(ink, step(box(l - vec2(0., .93), vec2(.13, .09)), 0.), DULL * 1.3, 1.);
}

void toadstool(inout Ink ink, vec2 l, vec2 p) {
    l.x += .10 * sin(l.y * 2.);
    float stem = abs(l.x) - .15 - .13 * smoothstep(-.3, -.85, l.y) - .05 * smoothstep(-.3, .1, l.y);
    if (l.y < .02 && l.y > -.86) {
        lay(ink, step(stem, 0.), BONE * (l.x > .05 ? .70 : .95), 1.);
    }
    lay(ink, step(box(l - vec2(0., -.24), vec2(.27, .06)), 0.), BONE * .85, 1.);
    float cap = length((l - vec2(0., -.05)) / vec2(.92, .88)) - 1.;
    if (l.y > -.08) {
        lay(ink, step(cap, 0.), brass(p) * (l.x > .3 ? .72 : 1.), 1.);
        lay(ink, step(cap, 0.) * step(l.y, .04), BONE * .7, 1.);
        float spots = min(min(length(l - vec2(-.42, .30)) - .15, length(l - vec2(.02, .52)) - .17), min(length(l - vec2(.42, .24)) - .12, length(l - vec2(-.02, .17)) - .08));
        lay(ink, step(spots, 0.), BONE, 1.);
        shine(ink, step(spots, 0.) * (.34 + .16 * sin(T * .8)), BREW);
    }
    // Its spores.
    for (int i = 0; i < 6; i++) {
        float n = float(i), down = fract(T * .07 + hash(vec2(n, 1.)));
        vec2 at = snapped(vec2((hash(vec2(n, 4.)) - .5) * 1.7 + .1 * sin(T * .6 + n), -.12 - down * .75));
        shine(ink, step(box(l - at, vec2(PIXEL * .8)), 0.) * step(length(l), 1.05) * (1. - down), AMBER * .8);
    }
}

void eye(inout Ink ink, vec2 l, vec2 p) {
    // Now and then it blinks, and it looks about.
    float shut = smoothstep(.12, .0, abs(fract(T * .115) * 8.7 - 4.)), low = mix(.62, 1.6, shut);
    float r = sqrt(.86 * .86 + low * low), d = max(length(l - vec2(0., -low)) - r, length(l - vec2(0., low)) - r);
    vec2 look = snapped(vec2(.17 * sin(T * .37) + .07 * sin(T * .9), -.05));
    float iris = length(l - look);
    lay(ink, step(d, 0.), BONE, 1.);
    lay(ink, step(d, 0.) * step(iris, .36), mix(BRASS, vec3(.42, .20, .10), smoothstep(.1, .36, iris)), 1.);
    shine(ink, step(d, 0.) * step(iris, .32) * smoothstep(.0, .3, iris) * .42, AMBER);
    lay(ink, step(d, 0.) * step(abs(l.x - look.x) * 3.6 + abs(l.y - look.y), .34), SOOT * .5, 1.);
    lay(ink, step(length(l - look - vec2(-.13, .13)), .07) * step(d, 0.), vec3(1.), 1.);
    lay(ink, line(d - PIXEL * .6, PIXEL * 2.), brass(p), 1.);
    // Lashes above, tears below.
    vec3 f = fold(l - vec2(0., -.55), 26.);
    lay(ink, line(f.x, PIXEL * 1.6) * step(1.13, f.y) * step(f.y, 1.36 + .10 * hash(vec2(f.z, 3.))) * step(.12, l.y) * step(abs(l.x), .78), BONE, 1.);
    float tear = length(vec2(l.x * (1. + 2. * smoothstep(-.80, -.60, l.y)), l.y + .80)) - .12;
    lay(ink, step(tear, 0.), vec3(.40, .20, .60), 1.);
    shine(ink, step(tear, 0.) * .5, BREW);
}

// ---- the floor ----

Ink onFloor(vec2 p) {
    Ink ink = nothing();
    vec2 a = polar(p);
    float r = a.y, out_ = edge(p);
    // Two hands that went the same way and did not meet.
    vec2 off = (vec2(noise(p * .42 + 3.), noise(p * .42 + 43.)) - .5) * .60, p1 = p + off, p2 = p - off * .8 + vec2(.06, -.05);
    float r1 = length(p1), r2 = length(p2);
    // Light that creeps round, as if somebody were still stirring.
    float around = smoothstep(.62, 1., fract(a.x - T * .045)), stirred = .10 + .55 * around;

    // Vapour that rolls up into the corners.
    if (r > 7.5) {
        vec2 m = p - middle(), to = normalize(middle() + sign(m) * vec2(Room.z - Room.x, Room.w - Room.y) * .5);
        float seed = dot(sign(m), vec2(1., 2.));
        vec2 v = vec2(dot(p1, vec2(-to.y, to.x)), dot(p1, to) - 7.6);
        if (hash(vec2(seed, 6.)) < .5) v.x = -v.x;
        vec2 w = wisp(v - vec2(.35, 0.), 2.15, .74), w2 = wisp(turn(.42) * (v - vec2(1.50, -.1)), 1.30, .40);
        vec2 w3 = wisp(turn(-.45) * ((v + vec2(1.35, .1)) * vec2(-1., 1.)), 1.15, .46);
        w = w2.x < w.x ? w2 : w;
        w = w3.x < w.x ? w3 : w;
        inset(ink, w.x, mix(.25, PIXEL, w.y), mix(BONE, brass(p), .35 + .3 * sin(w.y * 5.)), p);
        shine(ink, halo(w.x, .34) * (.07 + .55 * smoothstep(.7, 1., fract(w.y - T * .13 + seed * .3))), BREW);
    }

    // What grows along the walls.
    if (out_ < 1.0) {
        vec2 m = abs(p - middle()), size = vec2(Room.z - Room.x, Room.w - Room.y) * .5;
        bool side = size.x - m.x < size.y - m.y;
        float along = side ? p.y : p.x, k = floor(along), n = hash(vec2(k, (side ? sign(p.x) : 3. * sign(p.y)) + 7.));
        lay(ink, step(out_, .90 + .10 * noise(vec2(along * 2., 1.))), SOOT, .55);
        int on = plant(vec2(along - k - .125, out_ - PIXEL * (2. + floor(n * 2.99))), int(n * 60.) % 5);
        if (on > 0) lay(ink, 1., on == 1 ? BONE : on == 2 ? brass(p) : vec3(.75, .6, .95), 1.);
        if (on == 3) shine(ink, .22 + .30 * smoothstep(.4, 1., sin(T * .7 + k * 2.)), BREW);
        stroke(ink, out_ - .10 - .05 * noise(vec2(along * .9, 4.)), PIXEL * 1.6, BONE, p);
        stroke(ink, out_ - .98 - .10 * (noise(vec2(along * 1.1, 2.)) - .5), .10, brass(p), p);
    }

    // The great circle, drawn twice, and between its rings the moons and the signs of what she has cooked with.
    if (r > 6.0 && r < 8.3) {
        lay(ink, step(abs(r1 - 7.12), .62), SOOT, .60);
        stroke(ink, r1 - 7.76, .20, brass(p), p);
        stroke(ink, r2 - 7.80, PIXEL * 1.5, BONE, p);
        stroke(ink, r1 - 6.48, .12, brass(p + 8.), p);
        stroke(ink, r2 - 6.42, PIXEL, BONE, p);
        shine(ink, halo(r1 - 7.76, .36) * stirred, BREW);
        float j = floor((a.x - 1. / 6.) * 21. + .5), at = (j / 21. + 1. / 6.) * TAU;
        vec2 l = p - snapped(vec2(sin(at), cos(at)) * (7.12 + .10 * sin(j * 5.)));
        l.y = -l.y;
        j = mod(j + 21., 21.);
        if (mod(mod(j, 7.), 2.) > .5) {
            vec2 b = moon(l, .43, fract(at / TAU + .5));
            inset(ink, b.x, b.y > .5 ? BONE : vec3(.24, .19, .30), p);
            lay(ink, step(b.x, 0.) * b.y * step(.66, noise(l * 7. + j)), BONE * .74, 1.);
            shine(ink, step(b.x, 0.) * b.y * (.10 + .35 * around), vec3(.85, .72, 1.));
        } else if (mod(j, 7.) > .5) {
            float on = sign_(l, int(floor(j / 7.) * 3. + mod(j, 7.) * .5 - .5));
            lay(ink, on, BONE, 1.);
            shine(ink, on * (.16 + .75 * around), BREW);
        }
    }

    // Dried sprigs between the circle and the triangle.
    vec3 f = fold(p1, 3.);
    if (r > 4.3 && r < 6.2) {
        float s = atan(f.x, f.y) * 5.55, k = floor(s / .40), way = mod(k, 2.) < .5 ? 1. : -1., wide = 1. - abs(s) / 2.9;
        if (wide > 0.) {
            float bend = length(f.xy) - 5.30 - .10 * sin(s * 1.6);
            vec2 leaf = turn(.75 * way * sign(s)) * vec2((fract(s / .40) - .5) * .40, bend - way * .22);
            inset(ink, length(leaf / vec2(.10, .25 * (.5 + .7 * wide))) * .12 - .12, mix(brass(p), BONE, .30 * step(0., leaf.x)), p);
            inset(ink, bend, PIXEL * 1.5, DULL, p);
            vec2 berry = vec2((fract(s / 1.2) - .5) * 1.2, bend + .34);
            float d = length(berry) - .085;
            inset(ink, d, vec3(.80, .52, .20), p);
            shine(ink, step(d, 0.) * .45, AMBER);
        }
    }

    // The triangle, the square askew in it, the circle in that.
    if (r < 7.2) {
        float three = ngon(-p1, 7.0, 3.), three2 = ngon(-p2, 6.3, 3.);
        stroke(ink, three2, PIXEL, BONE, p);
        stroke(ink, three, .19, brass(p + 3.), p);
        shine(ink, halo(three, .32) * (.08 + .50 * smoothstep(.62, 1., fract(a.x * 3. + T * .06))), BREW);
        mat2 askew = turn(TAU / 8. + .17);
        float four = ngon(askew * p1, 4.65, 4.);
        stroke(ink, four, .13, BONE, p);
        stroke(ink, ngon(askew * p2, 4.40, 4.), PIXEL, brass(p), p);
        shine(ink, halo(four, .26) * .12, BREW);
        // Fire, air, water and earth stand at its corners.
        vec3 c = fold(askew * p1, 4.);
        if (c.y > 3.4) {
            float h = (c.z / 4. - .125) * TAU - .17;
            vec2 l = p - snapped(vec2(sin(h), cos(h)) * 4.65);
            float d = length(l) - .70;
            plate(ink, d, p);
            stroke(ink, d, .13, brass(p), p);
            float on = sign_(vec2(l.x, -l.y), 9 + int(c.z));
            lay(ink, on, BONE, 1.);
            shine(ink, on * (.30 + .20 * sin(T * .9 + c.z * 1.6)), mod(c.z, 2.) < .5 ? AMBER * .8 : BREW);
        }
    }

    // The snake. It begins at its tail and ends with it.
    if (r > 1.9 && r < 3.3) {
        float h0 = .905, u = fract(a.x - h0 + 1.), calm_ = smoothstep(0., .10, u) * smoothstep(1., .90, u);
        float ring_ = 2.60 + .13 * calm_ * sin(u * TAU * 10.), wide = mix(.03, .31, smoothstep(0., .45, u)) - .11 * smoothstep(.88, .96, u), v = r - ring_;
        vec3 skin = mix(BRASS * 1.1, DULL, .45 * noise(p * 2.) + .35 * step(0., v));
        inset(ink, abs(v) - wide, skin, p);
        float s = u * 30., in_ = step(abs(v), wide - PIXEL * .5);
        float scale = abs(fract(s) - .5) * 1.5 + abs(v) / wide * .75;
        lay(ink, in_ * step(scale, .58), vec3(.26, .15, .24), 1.);
        lay(ink, in_ * step(abs(scale - .66), .09), BONE, 1.);
        shine(ink, in_ * step(scale, .30) * (.25 + .75 * smoothstep(.75, 1., fract(u * 2. - T * .10))), BREW);
        vec2 at = vec2(sin(h0 * TAU), cos(h0 * TAU)), l = p - at * 2.60;
        l = vec2(dot(l, vec2(at.y, -at.x)), dot(l, at));
        float jaw = max(.18, .40 * smoothstep(-.62, -.22, l.x) * (1. - .55 * smoothstep(-.05, .60, l.x)));
        if (l.x > -.52 && l.x < .60) {
            float d = abs(l.y) - jaw, look = box(vec2(l.x - .10, abs(l.y) - .20), vec2(.10, .06));
            inset(ink, d, BRASS * (l.y > 0. ? .80 : 1.1), p);
            lay(ink, max(line(d + PIXEL, PIXEL), step(abs(l.y) * 1.4 + abs(l.x + .20), .17)), BONE, 1.);
            lay(ink, step(look, PIXEL), SOOT, 1.);
            lay(ink, step(look, 0.), AMBER, 1.);
            shine(ink, step(look, 0.) * .6, AMBER);
        }
    }

    // The cauldron from above, and what still boils in it.
    if (r < 1.95) {
        inset(ink, r1 - 1.66, SOOT, p);
        float s = noise(p * 1.3 + vec2(T * .11, 5.)) + noise(p * 1.9 - vec2(3., T * .14)), skin = step(abs(fract(s * 2.2) - .5), .10);
        lay(ink, step(r1, 1.60), mix(vec3(.17, .09, .27), vec3(.30, .15, .46), step(1., s)), 1.);
        lay(ink, step(r1, 1.60) * skin, vec3(.46, .25, .68), 1.);
        shine(ink, step(r1, 1.60) * (.06 + .10 * step(1., s) + .16 * skin), BREW);
        for (int i = 0; i < 8; i++) {
            float n = float(i), life = T * (.22 + .13 * hash(vec2(n, 1.))) + hash(vec2(n, 2.)), k = floor(life), h = hash(vec2(n, k)) * TAU;
            life -= k;
            vec2 l = p - vec2(sin(h), cos(h)) * sqrt(hash(vec2(k, n + 3.))) * 1.25;
            float big = .06 + life * (.12 + .28 * hash(vec2(k + 4., n))), d = length(l) - big, on = step(life, .93);
            lay(ink, step(d, 0.) * on, vec3(.44, .24, .66), 1.);
            shine(ink, line(d + PIXEL * .5, PIXEL) * on * .75, vec3(.72, .48, 1.));
            shine(ink, step(length(l - vec2(-big, -big) * .4), PIXEL * 1.1) * on * .6, vec3(1.));
        }
        stroke(ink, r1 - 1.68, .24, vec3(.34, .31, .36), p);
        inset(ink, r1 - 1.86, PIXEL, BONE, p);
        shine(ink, halo(r1 - 1.55, .20) * .30 * step(r1, 1.56), BREW);
    }

    // The bottle, the toadstool and the eye at the corners of the triangle.
    float three = mod(floor(fract(a.x) * 3.), 3.), h = (three + .5) / 3. * TAU;
    vec2 l = p - snapped(vec2(sin(h), cos(h)) * 7.0);
    l.y = -l.y;
    if (length(l) < 1.6) {
        ground(ink, l, p);
        if (length(l) < 1.12) {
            if (three < .5) toadstool(ink, l, p);
            else if (three < 1.5) bottle(ink, l, p);
            else eye(ink, l, p);
        }
        shine(ink, halo(length(l) - 1.33, .30) * .22, BREW);
    }
    return ink;
}

// ---- walls and ceiling ----

// Cords from post to post with moons and signs hanging from them, and brew that has boiled over runs down from above.
Ink onWall(vec2 p, int side) {
    Ink ink = nothing();
    float u = fract(p.x / 5.) * 5., k = floor(p.x / 5.) * 7. + float(side), sag = (u - 2.5) / 2.5;
    float y = 4.45 + 1.15 * sag * sag + .08 * sin(p.x * 3.);
    float n = floor(p.x / .5), long_ = hash(vec2(n, float(side))), end = State.x - .15 - 1.5 * long_ * long_ - .06 * sin(T * .5 + n);
    vec2 drip = vec2((fract(p.x / .5) - .5) * .5, p.y);
    float d = drip.y > end ? abs(drip.x) - .10 - .09 * smoothstep(end + .5, State.x, p.y) : length(drip - vec2(0., end)) - .13;
    inset(ink, d, vec3(.30, .16, .46), p);
    lay(ink, step(d, 0.) * step(abs(drip.x + .04), PIXEL * .6), vec3(.62, .46, .82), 1.);
    shine(ink, step(d, 0.) * (.10 + .20 * smoothstep(end + .8, end, p.y)), BREW);
    // One drop that has come loose.
    float fall = fract(T * .16 + long_ * 7.), at = end - .2 - 5. * fall * fall;
    if (hash(vec2(n, 9.)) < .3) shine(ink, step(length(drip - vec2(0., at)), .075) * step(.3, p.y) * .7, BREW);

    inset(ink, p.y - y, PIXEL * 1.5, BONE * .8, p);
    float j = clamp(floor((u - .4) / .7), 0., 5.), x = .75 + j * .7;
    sag = (x - 2.5) / 2.5;
    float hung = 4.45 + 1.15 * sag * sag - .28 - .30 * hash(vec2(j, k));
    vec2 l = vec2(u, p.y + .30) - snapped(vec2(x, hung));
    if (l.y > .3 && p.y < y) lay(ink, line(l.x, PIXEL), BONE * .7, 1.);
    if (hash(vec2(j, k + 3.)) < .45) {
        vec2 b = moon(l, .31, fract(hash(vec2(k, j)) * .7 + .15));
        inset(ink, b.x, b.y > .5 ? BONE : vec3(.24, .19, .30), p);
        shine(ink, step(b.x, 0.) * b.y * .16, vec3(.8, .66, 1.));
    } else {
        // Seen from inside the room, right is left on two of the walls.
        float on = sign_(side == LEFT || side == FRONT ? vec2(-l.x, l.y) : l, int(hash(vec2(j + 2., k)) * 12.99));
        lay(ink, on, brass(p), 1.);
        shine(ink, on * (.10 + .50 * smoothstep(.75, 1., fract(p.x * .06 - T * .10))), BREW);
    }
    return ink;
}

// A moon with a crooked nose, and rings of smoke around it.
Ink onCeiling(vec2 p) {
    Ink ink = nothing();
    p -= vec2(.2, 0.);
    float r = length(p);
    vec2 way = p / max(r, .01);
    for (int i = 0; i < 3; i++) {
        float n = float(i), at = 3.3 + n * 1.55 + .75 * (noise(way * 1.7 + n * 7. + T * .05) - .5), there = noise(way * 2.3 + n * 5. - T * .03);
        if (there > .22) {
            inset(ink, r - at, .06 + .20 * (there - .22), mix(BONE, vec3(.60, .50, .68), .5), p);
            inset(ink, r - at - .24 * there, PIXEL, vec3(.52, .42, .62), p);
        }
        shine(ink, halo(r - at, .5) * .16 * smoothstep(.25, .6, there), BREW);
    }
    vec2 l = p + vec2(1.1, 0.), in_ = l - vec2(.85, .18);
    float a = atan(in_.y, -in_.x), face = 1.72 - .46 * exp(-pow((a - .02) * 9., 2.)) * smoothstep(.22, .0, a) - .14 * exp(-pow((a + .30) * 13., 2.)) - .11 * exp(-pow((a + .47) * 13., 2.)) - .24 * exp(-pow((a + .74) * 8., 2.));
    float d = max(length(l) - 2.05, face - length(in_));
    inset(ink, d, mix(BONE, BRASS, .18) * (noise(p * 3.) > .62 ? .82 : 1.), p);
    shine(ink, step(d, 0.) * .14, vec3(.95, .82, 1.));
    shine(ink, halo(max(d, 0.), .5) * .14 * step(0., d), BREW);
    lay(ink, step(abs(length(l - vec2(-1.12, .52)) - .16), PIXEL * .8) * step(l.y, .50), SOOT, 1.);
    return ink;
}

Ink inlay(vec2 p, int side) {
    if (side == CEILING) return onCeiling(p);
    Ink ink;
    if (side == FLOOR) ink = onFloor(p);
    else ink = onWall(p, side);
    // The bottle that she dashes to the floor before her makes everything flare up from there: CueA.x how far, CueA.y how much.
    vec2 foot = side == FLOOR ? p : side < BACK ? vec2(side == LEFT ? Room.x : Room.z, p.x) : vec2(p.x, side == BACK ? Room.y : Room.w);
    float d = length(foot - vec2(0., CueA.z)) + (side == FLOOR ? 0. : p.y) - CueA.x, flare = CueA.y * exp(-d * d * (d > 0. ? 6. : .35));
    ink.glow = ink.glow * (1. + 2.5 * flare) + ACCENT * ink.cover * flare * .30;
    return ink;
}
