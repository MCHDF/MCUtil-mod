#version 330
#extension GL_ARB_separate_shader_objects : require

// 회오리 술사: a storm seen from above, in weathered copper. Broad gusts turn out of a rose of the winds and curl up before the
// walls, and out of the four corners the spirits of the winds blow at it with full cheeks, as on old maps.

const vec3 ACCENT = vec3(.62, .82, 1.);

#include <mcutil:inlay.glsl>

const vec3 COPPER = vec3(.80, .56, .38), GREEN = vec3(.36, .70, .60), PALE = vec3(.86, .90, .88), WIND = vec3(.42, .66, 1.);
const vec3 DEEP = vec3(.10, .17, .18);

// Copper that has weathered here more and there less.
vec3 copper(vec2 p) {
    return mix(COPPER, GREEN, smoothstep(.30, .62, noise(p * .55 + 4.) + (hash(floor(p / PIXEL)) - .5) * .25));
}

// A plate of metal, d being less than 0 inside, with a bright rim where `up` is more than 0 and a dark one where it is less.
void plate(inout Ink ink, float d, float up, vec3 metal, vec2 p) {
    inset(ink, d, metal * (1. + .55 * up * step(-PIXEL * 1.01, d)), p);
}

// A wave that rolls over, sixteen pixels long and 11 high, standing on y = 0; 1 where it is drawn.
const int WAVE[11] = int[11](0x8007,0x60F0,0x2108,0x2204,0x2242,0x22A2,0x2222,0x21C2,0x1004,0x0C18,0x03E0);

float roller(vec2 p) {
    ivec2 q = ivec2(floor(p / PIXEL));
    return q.y < 0 || q.y >= 11 ? 0. : float((WAVE[q.y] >> (q.x & 15)) & 1);
}

// A frieze of them on a dark band, y from its foot.
void frieze(inout Ink ink, vec2 q, vec2 p) {
    lay(ink, step(0., q.y) * step(q.y, .75), DEEP, .94);
    float wave_ = roller(vec2(q.x, q.y - PIXEL));
    lay(ink, wave_, PALE, 1.);
    shine(ink, wave_ * (.10 + .7 * smoothstep(.75, 1., fract(q.x * .07 - T * .12))), WIND);
    inset(ink, q.y + PIXEL * 1.5, .125, copper(p + 5.), p);
    inset(ink, q.y - .75 - PIXEL * 1.5, .125, copper(p + 5.), p);
}

// A gust that rolls itself up: a band that runs in from -x along y = r and winds round the middle twice, thinner and thinner.
// How far it has run comes back in x, how far from its middle line, in halves of its width, in y; its half width in z.
vec3 curl(vec2 q, float r, float wide) {
    float a = fract(atan(q.x, q.y) / TAU + 1.), l = length(q);
    vec3 best = vec3(0., 9., 1.);
    if (q.x < 0.) best = vec3(q.x, (q.y - r) / wide, wide);
    for (int i = 0; i < 2; i++) {
        float s = a + float(i), at = r * (1. - s * .46), w = wide * (1. - s * .40);
        if (abs(l - at) / w < abs(best.y) && s < 1.75) best = vec3(s * r * 4., (l - at) / w, w);
    }
    return best;
}

// Lays such a gust: a pale rim, a body of copper that darkens towards its inner side, and lines the wind has drawn into it.
void gust(inout Ink ink, vec3 c, float at, vec2 p) {
    float d = (abs(c.y) - 1.) * c.z;
    if (d > PIXEL * 1.01) return;
    vec3 metal = mix(copper(p + 7.) * 1.02, GREEN * .42, smoothstep(.5, -1., c.y));
    inset(ink, d, metal, p);
    lay(ink, step(d, 0.) * step(1. - PIXEL * 1.6 / c.z, c.y), PALE, 1.);
    float strand = min(abs(c.y - .30), abs(c.y + .28)) * c.z;
    lay(ink, step(d, -PIXEL) * line(strand, PIXEL), DEEP, .95);
    float run = smoothstep(.62, 1., fract(c.x * .085 - T * .24 + at));
    shine(ink, step(d, 0.) * line(strand, PIXEL) * (.10 + run), WIND);
    shine(ink, step(d, 0.) * step(1. - PIXEL * 1.6 / c.z, c.y) * run * .6, WIND);
}

// The spirit of a wind, its face 2.4 blocks wide; it blows towards -y.
void spirit(inout Ink ink, vec2 q, float n, vec2 p) {
    vec2 a = vec2(abs(q.x), q.y);
    // What comes out of its mouth.
    if (q.y < -.75 && q.y > -3.3) {
        float s = -q.y - .75, w = .10 + s * .13;
        for (int i = -1; i <= 1; i++) {
            float x = q.x - float(i) * w * 1.25 - .10 * sin(s * 3.4 + float(i) * 1.3 - T * .8);
            float there = step(s, 2.45 - abs(float(i)) * .55);
            lay(ink, line(x, PIXEL * 3.) * there, DEEP, .8);
            lay(ink, line(x, PIXEL) * there, PALE, 1.);
            shine(ink, line(x, PIXEL) * there * (.15 + smoothstep(.5, 1., fract(s * .45 - T * .5 + n * .25))), WIND);
        }
    }
    if (length(q) > 1.75) return;
    // Hair of small curls, blown back.
    for (int i = 0; i < 5; i++) {
        float t = float(i) * .56, r = i == 0 ? .40 : .36;
        vec2 c = vec2(sin(t), cos(t)) * 1.10 + vec2(0., .05), u = vec2(a.x, a.y) - c;
        float d = length(u) - r;
        if (d < PIXEL * 1.01 && a.y > -.45) {
            plate(ink, d, 1., GREEN * .92, p);
            float s = fract(atan(u.x, u.y) / TAU - length(u) * 2.6 + .5);
            lay(ink, step(d, -PIXEL) * step(s, .36), DEEP, .95);
        }
    }
    // Its face, and two cheeks full of air.
    vec3 skin = mix(COPPER * 1.02, COPPER * .70, smoothstep(.5, -.9, q.y));
    plate(ink, min(length(vec2(q.x, q.y - .02)) - .95, length(vec2(q.x * 1.25, q.y + .55)) - .52), q.y > 0. ? 1. : -.6, skin, p);
    vec2 cheek = a - vec2(.50, -.30);
    plate(ink, length(cheek) - .40, cheek.y > -.05 ? .9 : -.5, COPPER * 1.12, p);
    float puff = fract(atan(cheek.x, cheek.y) / TAU + length(cheek) * 2.1);
    lay(ink, step(length(cheek), .29) * step(puff, .30), COPPER * .52, 1.);
    // Mouth, nose, eyes and brows.
    float lip = length(vec2(q.x, q.y + .60)) - .19;
    plate(ink, lip, .8, PALE, p);
    lay(ink, step(lip, -PIXEL), vec3(.03, .05, .07), 1.);
    shine(ink, step(lip, -PIXEL) * (.45 + .25 * sin(T * 2.1 + n * 1.7)), WIND);
    lay(ink, step(box(vec2(q.x, q.y + .10), vec2(.09, .26)), 0.), COPPER * (q.x > 0. ? .72 : 1.25), 1.);
    vec2 eye = a - vec2(.38, .22);
    lay(ink, step(max(abs(eye.x) - .20, abs(eye.y + eye.x * .30) - .085), 0.), vec3(.03, .05, .07), 1.);
    shine(ink, step(max(abs(eye.x) - .15, abs(eye.y + eye.x * .30) - PIXEL * .8), 0.), WIND * .95);
    lay(ink, step(max(abs(eye.x + .02) - .30, abs(eye.y - .20 - eye.x * .55) - .075), 0.), PALE, 1.);
}

Ink onFloor(vec2 p) {
    Ink ink = nothing();
    vec2 a = polar(p), m = p - middle();
    float r = a.y, out_ = edge(p);

    if (out_ < 1.22) {
        vec2 h = abs(m), size = vec2(Room.z - Room.x, Room.w - Room.y) * .5;
        frieze(ink, vec2(size.x - h.x < size.y - h.y ? p.y : p.x, out_ - .30), p);
        return ink;
    }

    // Gusts that turn round the dial and roll up in the middle of the sides, a small one after each large one.
    if (r > 5.9) {
        for (int i = 0; i < 8; i++) {
            bool large = i % 2 == 0;
            vec2 q = turn(float(i / 2) * TAU / 4. + (large ? 0. : -.50)) * p, u = q - (large ? vec2(.30, 6.92) : vec2(.10, 6.62));
            // Its way bends round the dial.
            u.y += u.x < 0. ? u.x * u.x * .080 : 0.;
            float long_ = large ? 5.2 : 2.6;
            if (q.y > 0. && u.x > -long_) {
                gust(ink, curl(u, large ? .84 : .46, (large ? .37 : .19) * smoothstep(-long_, -long_ * .25, u.x)), float(i) * .37, p);
            }
        }
    }
    vec2 k = sign(m), corner_ = vec2(6.52) * k;
    vec2 q = turn(-atan(corner_.x, corner_.y)) * (m - corner_) / 1.22;
    spirit(ink, q, (k.x + 1.) + (k.y + 1.) * .5, p);

    // The dial: a ring of copper with the signs cut out of it.
    float d = abs(r - 5.22) - .56;
    plate(ink, d, r > 5.22 ? .8 : -.6, copper(p) * .92, p);
    lay(ink, line(abs(r - 5.22) - .43, PIXEL) * step(d, 0.), DEEP, .9);
    float sign_ = runes(p, 5.22, 24., .52, 0., 2.), around = smoothstep(.80, 1., fract(a.x * 2. - T * .07));
    lay(ink, sign_, DEEP * .5, 1.);
    shine(ink, sign_ * (.30 + .9 * around), WIND);
    shine(ink, halo(r - 5.85, .30) * step(5.78, r) * (.12 + .5 * around), WIND);
    vec3 tick = fold(p, 48.);
    if (r < 4.58 && r > (mod(tick.z, 4.) < .5 ? 4.18 : 4.36)) lay(ink, line(tick.x, PIXEL * (mod(tick.z, 4.) < .5 ? 2. : 1.)), PALE, 1.);

    // The rose itself: sixteen points, each with a bright and a dark side.
    for (int i = 2; i >= 0; i--) {
        float n = i == 2 ? 8. : 4.;
        vec2 s = turn(i == 0 ? 0. : i == 1 ? TAU / 8. : TAU / 16.) * p;
        float e = star(s, i == 0 ? 4.45 : i == 1 ? 3.55 : 2.75, i == 0 ? 1.15 : i == 1 ? 1.45 : 1.75, n);
        vec3 f = fold(s, n);
        bool lit = f.x > 0.;
        inset(ink, e, i == 2 ? COPPER * (lit ? .80 : .48) : i == 1 ? GREEN * (lit ? 1.05 : .58) : lit ? PALE : copper(p) * .66, p);
        lay(ink, step(e, -.12) * line(e + .16, PIXEL) * (i == 0 ? 1. : 0.), DEEP, .8);
        shine(ink, halo(e, .26) * step(0., e) * (i == 0 ? .26 : .12), WIND);
    }

    // Its heart, three winds that chase each other.
    inset(ink, r - 1.62, copper(p + 20.) * .85, p);
    inset(ink, r - 1.44, .125, PALE, p);
    if (r < 1.34) {
        float s = fract(a.x * 3. - sqrt(r) * 1.45);
        lay(ink, 1., DEEP, 1.);
        lay(ink, step(s, .50), PALE * (.62 + .5 * s), 1.);
        shine(ink, step(s, .50) * (.16 + .55 * smoothstep(.55, 1., fract(s - T * .35))), WIND);
    }
    return ink;
}

// Gusts that sweep along the walls and roll up, two rows of them, and a frieze above.
Ink onWall(vec2 p, int side) {
    Ink ink = nothing();
    if (p.y > 4.9 && p.y < 6.1) {
        frieze(ink, vec2(p.x, p.y - 5.12), p);
        return ink;
    }
    if (p.y > .9 && p.y < 4.8) {
        for (int i = 0; i < 2; i++) {
            float n = float(i), cell = floor((p.x + n * 2.5) / 5.), x = p.x + n * 2.5 - cell * 5. - 3.5;
            float y = p.y - (i == 0 ? 3.25 : 1.75) - .16 * sin(x * 1.1) * step(x, 0.);
            vec3 c = curl(vec2(x, y), i == 0 ? .74 : .58, (i == 0 ? .20 : .16) * smoothstep(-3.6, -.8, x));
            if (x > -3.4) gust(ink, c, hash(vec2(cell, n)), p);
        }
    }
    return ink;
}

// The eye of the storm: broad blades, the lamp in their middle.
Ink onCeiling(vec2 p) {
    Ink ink = nothing();
    vec2 a = polar(p);
    float r = a.y;
    if (r < 7.4 && r > 1.05) {
        float s = fract(a.x * 7. - log(r) * 2.1 + T * .012), blade = (abs(s - .5) - .24) * r * TAU / 7. * .72;
        inset(ink, blade, s > .5 ? copper(p) * .88 : GREEN * .45, p);
        lay(ink, step(blade, 0.) * step(-PIXEL * 1.01, blade) * step(.5, s), PALE, 1.);
        shine(ink, halo(blade, .24) * step(.5, s) * smoothstep(.6, 1., fract(r * .2 + T * .16)) * .8, WIND);
    }
    if (r > 7.2 && r < 8.) {
        inset(ink, r - 7.5, .30, copper(p + 3.), p);
        vec3 nail = fold(p, 28.);
        lay(ink, step(length(nail.xy - vec2(0., 7.5)), .075), PALE, 1.);
    }
    inset(ink, r - .95, .25, PALE, p);
    return ink;
}

Ink inlay(vec2 p, int side) {
    if (side == FLOOR) return onFloor(p);
    if (side == CEILING) return onCeiling(p);
    return onWall(p, side);
}
