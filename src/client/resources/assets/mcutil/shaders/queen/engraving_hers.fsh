#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:void_engraving.glsl>

// The engravings of 공허의 여왕 herself: the plates of her dress, the fins of her collar, the stones of her crown, her heart, her hands and
// her veil, and the walls of the box that closes round someone. Red is the light of the line, green the shade of the glass, blue the
// moment at which it is drawn; alpha is 0 where there is no glass.

layout(location = 0) flat in vec4 box;
layout(location = 1) flat in vec2 kind;

layout(location = 0) out vec4 fragColor;

// No glass here.
void cut() {
    wipe();
    glass = -1.;
}

// A spark with four short arms.
void spark(vec2 d, float arm, float light, float when) {
    d = abs(d);
    float m = max(d.x, d.y), n = min(d.x, d.y);
    draw(n < .6 && m < arm, .45, when);
    draw(m < .6, light, when);
}

// A thread from a to b, one texel wide.
bool thread(vec2 p, vec2 a, vec2 b) {
    vec2 d = b - a, e = p - a;
    bool wide = abs(d.x) > abs(d.y);
    float k = wide ? e.x / d.x : e.y / d.y;
    return k >= 0. && k <= 1. && abs(wide ? e.y - d.y * k : e.x - d.x * k) < .5;
}

float twinkle(float seed) {
    return .5 + .5 * sin(uT * (.5 + fract(seed * 7.3)) + seed * 39.);
}

// The plates of the dress, 24 texels wide and 88 or 48 long. x: from the upright middle, y: down from the hinge, u: up from the tip of
// the hem; outline: how bright the edge is, weak at the waist where the plates crowd.

// A plume with an eye.
void plume(float x, float y, float len, float outline, float seed, float when) {
    float u = len - y, eye = mix(20., 34., step(60., len)), tip = eye - 3., w = 11.5;
    if (u < tip) w = 11.5 * (1. - pow(1. - u / tip, 1.7));
    Dial e = dial(vec2(x, eye - u));
    float barb = mod(y - x + .03 * x * x, 6.);
    bool low = u < eye && e.r > 9.;
    if (x > w + .5 || (!low && x > w - 3. && barb > 2. && barb < 5. && y > 5.)) {
        cut();
        return;
    }
    draw(abs(x - w) < .5, outline, when);
    draw(x < 1., .62, when - .05);
    if (low) {
        draw(spoke(e, e.turn, 24., .51), .36, when);
    } else {
        draw(barb < 1., x < 5. ? .45 : .32, when + x * .004);
    }
    if (e.r < 9.) {
        wipe();
        glass = e.r < 4. ? .8 : e.r < 7.5 ? .55 : .1;
        draw(ring(e, 7.5, .5), .75, when);
        draw(ring(e, 4.5, .5), .42, when + .02);
        draw(e.r > 5. && e.r < 7. && spoke(e, e.turn + uT * .006, 12., .6), .32, when + .02);
        draw(e.r < 2.4, .7, when + .03);
        draw(e.r < 1.5, .75 + .25 * twinkle(seed), when + .04);
    }
}

// A moon that waxes on its way down and stands before the sun in the hem; its rays are the fringe.
void waxingMoon(float x, float y, float len, float outline, float seed, float when) {
    float middle = len - 16.;
    Dial e = dial(vec2(x, y - middle));
    float beside = abs(fract(e.turn * 12. + .5) - .5);
    bool above = y <= middle;
    if (above ? x > 11. && mod(y, 4.) > 2. : e.r > (beside < .25 ? 15.6 : 13.6) || (e.r > 12. && !spoke(e, e.turn, 24., .51))) {
        cut();
        return;
    }
    if (above) {
        draw(abs(x - 10.5) < .1, outline, when);
        draw(x > 11., .36, when);
        draw(abs(x - 8.5) < .1 && mod(y, 3.) < 1., .3, when);
    } else {
        draw(ring(e, 11.5, .5), .65, when);
        draw(e.r > 12. && x < 11.5, beside < .25 && e.r > 14.5 ? .9 : .5, when + .04);
    }
    draw(x < 1. && y < middle, .36, when - .05);
    if (y < middle - 12.) {
        bool big = len >= 60.;
        float i = y < 14. ? 0. : !big || y < 27. ? 1. : y < 42. ? 2. : 3.;
        float at = i < 1. ? 8. : !big ? 18. : i < 2. ? 20. : i < 3. ? 34. : 50.;
        moon(vec2(y - at, x), 2.5 + i, big ? .12 + i * .075 : .16 + i * .12, when);
    } else if (e.r < 10.) {
        wipe();
        glass = .1;
        draw(ring(e, 8., 1.), .75, when);
        draw(ring(e, 5.5, .5), .3, when + .03);
        draw(e.r > 5. && e.r < 7. && spoke(e, e.turn + uT * .006, 16., .51), .3, when + .03);
        spark(vec2(x, y - middle), 2.6, .75 + .25 * twinkle(seed), when + .04);
    }
}

// Stars, below them a rose of clockwork, and a long tip.
void starsAndRose(float x, float y, float len, float outline, float seed, float when) {
    bool big = len >= 60.;
    float u = len - y, middle = big ? 37. : 23., tip = middle - 9., w = 11.5;
    if (u < tip) w = 11.5 * pow(u / tip, 1.25);
    if (x > w + .5) {
        cut();
        return;
    }
    Dial e = dial(vec2(x, middle - u));
    draw(abs(x - w) < .5, outline, when);
    draw(abs(x - w + 2.) < .5 && w > 4., .3, when);
    if (e.r < 11.5) {
        if (e.r < 10.) wipe();
        float turn = e.turn + uT * .008;
        glass = e.r < 3. ? .8 : e.r < 8.5 ? .55 : .1;
        draw(ring(e, 7.5, .5), .72, when);
        draw(e.r > 8. && e.r < 10. && spoke(e, turn, 16., 1.), .42, when);
        draw(e.r > 3.5 && e.r < 7. && spoke(e, turn, 8., .51), .4, when + .02);
        draw(ring(e, 3.5, .5), .5, when + .03);
        draw(e.r < 1.5, .75 + .25 * twinkle(seed), when + .03);
    } else if (u < middle) {
        if (w < 3.) glass = .8;
        draw(x < 1. && w > 3., .62, when);
        draw(abs(x - w * .5) < .5 && w > 5., .34, when);
        draw(u < 4. && x < 1., .9, when);
    } else {
        vec2 p = vec2(x, y), a = vec2(0., 5.), b = big ? vec2(6.5, 13.5) : vec2(6.5, 9.5), c = big ? vec2(2.5, 22.5) : vec2(0., 13.), d = vec2(7.5, 30.5);
        draw(thread(p, a, b) || thread(p, b, c) || (big && (thread(p, c, d) || thread(p, d, vec2(0., 38.)))), .32, when);
        spark(p - a, 2.6, .9, when);
        spark(p - b, 2.6, .6 + .4 * twinkle(seed + .3), when);
        spark(p - c, 2.6, .6 + .4 * twinkle(seed + .5), when);
        if (big) spark(p - d, 2.6, .6 + .4 * twinkle(seed + .7), when);
    }
}

void plate(float x, float y, float len, float seed) {
    float when = .05 + y / len * .86, outline = y < len * .3 ? .42 : .65;
    if (seed < .34) {
        plume(x, y, len, outline, seed, when);
    } else if (seed < .67) {
        waxingMoon(x, y, len, outline, seed, when);
    } else {
        starsAndRose(x, y, len, outline, seed, when);
    }
    // The hinge.
    if (y < 3. && glass >= 0.) {
        wipe();
        glass = .8;
        draw(y < 1. || y > 2., .5, when);
    }
}

// Everything else. y: down from the root; each gives the moment of the glass between its lines.

// A fin of the collar, 16 by 48 texels.
float fin(float x, float y, float when) {
    float s = y / 48., w = max(7.6 * pow(max(0., sin(3.14159 * pow(s, .6))), .85), 2.6 - y * .2);
    float slant = y - x + .04 * x * x, barb = mod(slant, 5.);
    if (x > w + .5 || (x > 2. && x < w - 1. && barb > 1. && barb < 4. && mod(floor(slant / 5.), 2.) < 1.)) {
        cut();
        return when;
    }
    glass = .55;
    draw(abs(x - w) < .5, s > .8 ? .9 : .65, when);
    draw(x < 1., s > .9 ? .95 : .62, when);
    draw(barb < 1., .4, when + x * .005);
    return when + .04;
}

// An hour of the crown, 8 by 48 texels: a cut stone with as many marks as hours, in threes.
float hour(vec2 c, float y, float seed, float when) {
    float x = abs(c.x), w = y < 9. ? y * .42 : (48. - y) * .096;
    if (x > w + .5) {
        cut();
        return when;
    }
    float many = floor(seed * 12.) + 1., q = y - 11., three = floor(q / 7.), mark = floor((q - three * 7.) / 2.);
    draw(abs(x - w) < .5 || w < .6, y > 38. ? .95 : (y > 26. ? .62 : .4) + (c.x < 0. ? .22 : 0.), when);
    draw(x < 1. && y > 34., .65, when);
    draw(abs(y - 9.5) < .1, .62, when);
    glass = y < 9. ? .55 : c.x < 0. ? .8 : .55;
    draw(q > 0. && x < 1. && mark < 3. && mod(q - three * 7., 2.) < 1. && three * 3. + mark < many, .9, when + .03);
    return when + .04;
}

// The heart, 16 by 16 texels.
float heart(vec2 c) {
    vec2 a = abs(c);
    Dial q = dial(c);
    float m = max(a.x, a.y), n = min(a.x, a.y);
    glass = .8;
    draw(m > 7., n > 4. ? .95 : .75, .1);
    draw(abs(a.x + a.y - 7.) < .6, .75, .3);
    draw(a.x + a.y > 8. && abs(a.x - a.y) < .6, .6, .2);
    draw(n < (5.5 - m) * .4, .9, .6);
    draw(q.r < 2., 1., .8);
    draw(ring(q, 4.5, .5) && spoke(q, q.turn + uT * .02, 8., 1.), .7, .5);
    return .15 + (8. - m) * .08 + .04;
}

// A hand, 24 by 24 texels: four fields that part.
float palm(vec2 c) {
    vec2 a = abs(c), f = abs(a - 6.);
    Dial q = dial(c);
    float m = max(f.x, f.y);
    glass = m < 5. ? .55 : .1;
    if (m < 5.5) {
        draw(m > 4., max(a.x, a.y) > 10. ? .78 : .62, .1);
        draw(ring(q, 8.5, .5), .65, .3 + q.turn * .2);
        draw(ring(q, 5.5, .5), .4, .4 + q.turn * .2);
        draw(ring(dial(a - 12.), 4.5, .5), .4, .2);
        if (q.r < 5.) glass = .8;
    }
    draw(q.r < 2., .95, .7);
    return .15 + (6. - m) * .1 + .04;
}

// The veil, 32 by 96 texels: a net that frays into threads, some of its knots are stars. p: in texels from its corner.
float veil(vec2 p, float y, float seed, float when) {
    float len = 58. + hash(vec2(floor(p.x / 8.), floor(seed * 31.))) * 37.;
    if (y < 52.) {
        float frayed = hash(vec2(floor((p.x + p.y) / 8.) + floor((p.x + 3.) / 4.), floor((p.x - p.y) / 8.) + floor(seed * 17.)));
        draw((mod(p.x + p.y, 8.) < .5 || mod(p.x - p.y, 8.) < .5) && frayed > smoothstep(24., 52., y), .32, when);
    }
    draw(y > 30. && abs(mod(p.x, 8.) - 4.) < .5 && y < len, .3, when);
    vec2 n = abs(mod(p + 4., 8.) - 4.), m = abs(mod(p, 8.) - 4.);
    vec2 knot = n.x + n.y < m.x + m.y ? floor((p + 4.) / 8.) : floor(p / 8.) + .5;
    float away = min(n.x + n.y, m.x + m.y), s = hash(knot * 1.7 + floor(seed * 17.));
    bool star = s > .7 && knot.y * 8. < 38.;
    if (away < .5 && (ink.x > 0. || star)) ink = vec2(.6 + .4 * twinkle(s), when);
    draw(away < 1.5 && star, .45, when);
    if (ink.x <= 0.) {
        cut();
        return when;
    }
    glass = .1;
    return when + .04;
}

float engraveHers(vec2 p, vec2 size, int which, float seed) {
    vec2 c = p + .5 - size * .5;
    float x = abs(c.x), y = p.y + .5, when = y / size.y * .88;
    if (which == 2) return fin(x, y, when);
    if (which == 3) return hour(c, y, seed, when);
    if (which == 4) return heart(c);
    if (which == 5) return palm(c);
    if (which == 6) return veil(p, y, seed, when);
    plate(x, y, size.y, seed);
    return when + .04;
}

void main() {
    vec2 p = inBox(box);
    int which = int(kind.x + .5);
    // From 10 on stand the faces of the cubes, for the walls of the box.
    if (which > 9) {
        shimmer(engraveFace(p + .5 - box.zw * .5, which - 10, kind.y), kind.y);
    } else {
        float rest = engraveHers(p, box.zw, which, kind.y);
        if (ink.x <= 0.) ink.y = rest;
    }
    fragColor = vec4(inkOnSheet(), glassOnSheet(), clamp(ink.y, 0., .99), glass < 0. ? 0. : 1.);
}
