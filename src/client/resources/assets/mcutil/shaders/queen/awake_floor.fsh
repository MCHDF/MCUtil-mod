#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:noise.glsl>
#include <mcutil:queen.glsl>
#include <mcutil:void_colors.glsl>
#include <mcutil:void_dots.glsl>

// The floor of the white void: figures of light on 19 by 19 blocks, ornament and warning at once, in texels of a sixteenth of a block.
// Places are counted in blocks from its middle, x to the right and y towards the doorway; r is the distance from there and a the angle,
// clockwise from the north. Light is a place on the ramp of colours, 0 to 1.

layout(location = 0) in vec2 spot;

layout(location = 0) out vec4 fragColor;

const float TAU = 6.2831853;
/** Arm i of the flower lies at the angle turn + i * TAU / arms + TWIST * radius, and what flies along it takes the same line. */
const float TWIST = .17;

/** What lies in this texel so far: light, light that keeps its teal, and how much of what is below is hidden. */
vec3 lying = vec3(0.);
/** The threshold of the dots in this texel. */
float dither;
/** The step of a place from one pixel of the screen to the next; and 1 where that is wide: there ornament goes quiet and does not flicker. */
vec4 stride;
float distant;

// Lays something over what is there: light shines, cover hides.
void over(float light, float cover) {
    lying = vec3(max(lying.x * (1. - cover), light), lying.y * (1. - cover), max(lying.z, cover));
}

// Half as wide as a pixel is across a line that has this normal: far lines stay at least that wide.
float pixel(vec2 n) {
    return .5 * (abs(dot(stride.xy, n)) + abs(dot(stride.zw, n)));
}

// An angle folded into n sectors: the angle from the middle of its sector, and the number of the sector.
vec2 fold(float a, float n) {
    float u = a * n / TAU, i = floor(u + .5);
    return vec2((u - i) * TAU / n, mod(i, n));
}

vec2 polar(float r, float a) {
    return r * vec2(sin(a), cos(a));
}

// How far away a wavy ring is.
float wavy(float r, float a, float radius, float high, float n) {
    float s = high * n * sin(n * a) / max(r, .2);
    return abs(r - radius - high * cos(n * a)) / sqrt(1. + s * s);
}

// How deep inside a petal from u to v; w: half as wide at two thirds of it (round), or in its middle (pointed).
float petal(vec2 q, float u, float v, float w) {
    float s = (q.y - u) / (v - u);
    return s <= 0. || s >= 1. ? -9. : w * 2.6 * s * sqrt(1. - s) - abs(q.x);
}

float leaf(vec2 q, float u, float v, float w) {
    float s = (q.y - u) / (v - u);
    return s <= 0. || s >= 1. ? -9. : w * 4. * s * (1. - s) - abs(q.x);
}

// Where one may stand: small stars that breathe.
float safe(vec2 p) {
    if (distant > .6) return .5;
    vec2 c = floor(p * 16.), m = abs(mod(c + 4., 8.) - 4.), n = abs(mod(c, 8.) - 4.);
    return m.x + m.y < 1.5 ? .6 + .2 * step(.7, fract(hash(floor((c + 4.) / 8.)) + uAwT * .3)) : n.x + n.y < .5 ? .56 : 0.;
}

// Scales on a double spiral, all alike, growing with the radius; run draws them inwards. How far from the edge of one, 1 on it, and how
// near its eye.
float scales(float r, float a, float run) {
    float l = log(max(r, .1)) + run, u = (26. * a + 12. * l) / TAU, v = (26. * l - 12. * a) / TAU, j = floor(v);
    vec2 q = vec2(fract(u + .5 * mod(j, 2.)) - .5, 1. - fract(v));
    if (dot(q, q) > .5) q = vec2(abs(q.x) - .5, q.y - 1.);
    return length(q) * 1.4142;
}

// A light on one of the ten levels, two neighbours mixed as dots in a narrow band.
float level(float light, float mixed) {
    return floor(light * 9. + .3 + mixed * .4) / 9.;
}

// The ornament of the whole floor: rings of it one inside the other, each at its own pace. turn: how far it has turned. Each gives its
// light at r and a.

// Two braided rings.
float braids(float r, float a, float turn) {
    float e = min(wavy(r, a - turn, 1.7, .45, 6.), wavy(r, a - turn, 1.7, -.45, 6.));
    vec2 q = polar(r, fold(a - turn, 12.).x) - vec2(0., 1.7);
    float light = e < .035 ? .56 : abs(r - 1.7) < .45 * abs(cos(6. * (a - turn))) ? .22 : 0.;
    if (abs(r - .55) < .035 || abs(r - 2.55) < .035) light = .44;
    if (length(q) < .09) light = .89;
    if (r < .5) light = max(light, .33 * step(wavy(r, a + turn, .3, .12, 6.), .05));
    return light;
}

// Twelve lancets of dark glass, and what stands between them.
float lancets(float r, float a, float turn) {
    vec2 q = polar(r, fold(a + turn, 12.).x);
    float e = petal(q, 2.75, 4.85, .52);
    float light = e < 0. ? 0. : e < .065 ? .56 : e < .2 ? 0. : e < .25 ? .44 : q.y > 3.9 ? .33 : .22;
    if (length(q - vec2(0., 4.25)) < .09) light = .89;
    q = polar(r, fold(a + turn + .2618, 12.).x);
    if (leaf(q, 3.1, 4.9, .12) > 0.) light = max(light, .44);
    if (abs(r - 4.98) < .035) light = .44;
    return light;
}

// Two rows of eyes, like a peacock's fan.
float eyes(float r, float a, float turn) {
    float row = step(6.1, r), light = 0.;
    vec2 f = fold(a - turn * .6 + row * .1309, 24.), q = polar(r, f.x) - vec2(0., 5.2 + row * .95);
    float e = length(q * vec2(1., .9));
    bool gem = mod(f.y + row, 3.) < .5;
    if (q.y > 0.) light = abs(e - .78) < .035 ? .5 : abs(e - .45) < .03 ? .44 : e < .42 ? .22 : e < .75 && gem ? .16 : 0.;
    if (length(q - vec2(0., .22)) < .08) light = gem ? .89 : .56;
    if (abs(r - 7.28) < .035) light = .44;
    return light;
}

float rays(float r, float a, float turn) {
    vec2 f = fold(a + turn * .6, 48.), q = polar(r, f.x) - vec2(0., 8.3);
    float n = mod(f.y, 4.), len = n < .5 ? 1.1 : n > 1.5 && n < 2.5 ? .6 : .3, e = .16 * (1. - q.y / len) - abs(q.x), light = 0.;
    if (q.y > 0. && e > 0.) light = e < .065 ? .5 : .22;
    if (abs(r - 8.2) < .035) light = .44;
    if (abs(r - 7.75) < .18 && abs(q.x) < .035) light = .33;
    if (n < .5 && length(q - vec2(0., len)) < .07) light = .89;
    return light;
}

void ornament(float r, float a) {
    float inside = uBase.x * 17. - r, growing = step(uBase.x, .999), beat = uBase.z;
    if (inside < 0.) return;
    // Behind the edge of what has grown so far it still turns faster and shines.
    float wake = exp(-inside * .8) * growing, turn = uBase.y + wake * 1.2;
    float light = r < 2.7 ? braids(r, a, turn) : r < 5.1 ? lancets(r, a, turn) : r < 7.35 ? eyes(r, a, turn) : rays(r, a, turn);
    light = mix(light * (1. + .3 * beat), .16 + .25 * light, distant);
    light = max(light, .89 * beat * step(abs(r - (1. - beat) * 11.), .06));
    if (dither < wake) light = max(light, .78 * wake);
    if (inside < .09) light = max(light, growing);
    over(light, .6);
}

// Her flower: arms, long plumes with an eye, that lie in the storm, and the blossom in the middle.
void rose(float r, float a) {
    float arms = uRose.x, much = abs(uRose.w), len = max(uRose.z - 1.6, .01), s = (r - 1.6) / len, wide = 2.6 * much;
    if (r < uRose.z) over(0., .45 * much);
    if (s > 0. && s < 1.) {
        float slant = sqrt(1. + TWIST * TWIST * r * r);
        vec2 f = fold(a - uRose.y - TWIST * r, arms);
        float x = f.x * r / slant, y = abs(x), e = 1.24 * much * pow(s, .8) * sqrt(1. - s) - y;
        if (e > -.14) {
            vec2 side = (vec2(cos(a), sin(a)) - TWIST * r * vec2(sin(a), -cos(a))) / slant;
            float light = e < 0. ? 0. : e < max(.075, 1.5 * pixel(side)) ? .78 : y < .035 ? .5 : fract((r + y * 1.3) * 2.4 - uAwT * 1.1) < .3 ? .44 : .2;
            float d = length(vec2(x * 1.25, (r - 1.6 - len * .7) * .8)), g = min(1., len * .14);
            if (d < .42 * g && e > .07) light = d < .12 * g ? .89 : d < .2 * g ? .1 : d < .29 * g ? .67 : d < .36 * g ? .1 : .56;
            // Light runs out along it.
            float run = mod(r - uAwT * 2.6 + f.y * 1.7, 2.6) - 1.3;
            if (y < .11 * (1. - abs(run) / .4)) light = .89;
            over(light * much, much * .9);
        }
    }
    if (r < wide + .1) {
        for (int j = 0; j < 3; j++) {
            float n = float(j), size = wide * (1. - n * .3);
            vec2 f = fold(a - uRose.y * (j == 1 ? -1. : 1.) + n * TAU * .5 / arms + uAwT * .1 * (n - 1.), arms), c = polar(r, f.x);
            float e = min(petal(c, size * .1, size, size * 2.3 / arms), (TAU * .5 / arms - abs(f.x)) * r + .02);
            if (e < -.09) continue;
            float light = e < 0. ? .08
                    : e < .065 ? (j == 0 ? .89 : .78)
                    : e < .13 ? .2
                    : abs(c.x) < .035 && c.y < size * .8 ? .7
                    : fract((c.y - abs(c.x) * .9) * 2.6) < .22 ? .36
                    : level(.62 - .2 * c.y / size, dither);
            over(min(1., much * 1.6) * light, 1.);
        }
    }
    if (r < .3 * much) over(r < .2 * much ? 1.1 : .1, 1.);
}

// The star that is drawn between the crystals on their circle: every line leads from one to the k-th next, and burns once it stands.
void star(vec2 p, float r, float a) {
    float k = uStar.x, burn = uStar.w, grown = burn > 0. ? 0. : uStar.z, away = 8.4 * cos(k * .2617994), reach = 8.4 * sin(k * .2617994);
    // As many pens as it has pieces draw at once, each so many lines; endless: to a line without an end.
    float lines = mod(k, 2.) < .5 ? 3. : 4., endless = 99., near = 99., pen = 99., tip = 99., along = 0., number = 0., thin = .05;
    for (int i = 0; i < 12; i++) {
        float j = float(i), h = (j + k * .5) * .5235988 + uStar.y;
        vec2 n = vec2(sin(h), -cos(h));
        float s = abs(dot(p, n) - away), u = dot(p, vec2(-n.y, n.x)), d = length(vec2(s, max(abs(u) - reach, 0.)));
        float drawn = clamp(grown * lines * 1.25 - (k > 4.5 ? mod(j, 4.) : mod(floor(j / k), lines)), 0., 1.) * 2. * reach - reach;
        endless = min(endless, s);
        if (d < near) {
            near = d;
            along = u;
            number = j;
        }
        if (u < drawn && d < pen) {
            pen = d;
            thin = max(.05, pixel(n));
        }
        if (abs(drawn) < reach) tip = min(tip, s + abs(u - drawn));
    }
    float show = min(1., max(grown * 8., burn * 2.)), light = 0.;
    // The calm places are measured to the lines without an end, so teal never lies where one could be hit.
    if (endless > .55 + (1. - show) * 1.2) {
        over(0., .6 * show);
        lying.y = max(safe(p), endless < .62 && dither < .5 ? .67 : dither < .07 ? .5 : 0.);
    }
    if (grown > 0.) {
        if (near < .04 && fract(along * 2.) < .6) light = .44;
        if (pen < .35 * grown) light = max(light, dither < .5 ? .5 : .22);
        if (pen < thin) light = .89;
        if (tip < .24) light = 1.;
    }
    if (burn > 0.) {
        // Beads of white fire on every line; it breaks up into embers.
        float full = .52 + .53 * sqrt(burn), x = near / (.4 + .6 * min(1., burn * 1.4)), bead = abs(cos(along * 6.2832));
        float fire = x < .13 ? full : x < .2 + .03 * bead ? full - .13 : x < .28 + .04 * bead ? full - .25 : x < .34 + .16 * bead ? full - .4 : 0.;
        if (burn < .4 && hash(floor(p * 16.) + floor(uAwT * 5.)) > burn * 2.2 + .12) fire = 0.;
        light = max(light, fire);
        float ember = .56 + (1. - burn) * 1.3 * hash(vec2(floor(along * 3.), number));
        if (abs(near - ember) < .05 && abs(fract(along * 3.) - .5) < .11) light = max(light, .35 + .6 * burn);
    }
    // The crystals themselves.
    vec2 q = abs(polar(r, fold(a - uStar.y, 12.).x) - vec2(0., 8.4));
    float d = q.x * 1.5 + q.y;
    if (d < .52) {
        over(0., 1.);
        light = show * (d < .17 ? 1. : d > .38 ? .89 : d > .27 ? 0. : .56);
    }
    if (light > 0.) over(light, .85);
}

// How deep inside a hand of the clock; q: beside it and along it.
float handShape(int i, vec2 q, float len, float wide) {
    float x = abs(q.x), s = q.y / len;
    if (i == 0) {
        // A moon on a stem, a spade before it.
        float c = len * .6, u = (q.y - c - wide * .7) / (len * .4 - wide * .7);
        float stem = s > 0. && q.y < c ? wide * (.42 - .2 * s) - x : -9.;
        float crescent = min(wide - length(vec2(x, q.y - c)), length(vec2(x, q.y - c - wide * .2)) - wide * .42);
        return max(max(stem, crescent), u > 0. && u < 1. ? wide * .8 * (1. - u) * (1. - u * .5) - x : -9.);
    }
    if (i == 1) {
        // A lancet.
        float w = s < .66 ? .2 + .8 * pow(max(0., s / .66), 1.6) : pow(max(0., (1. - s) / .34), .8);
        return s < 0. || s > 1. ? -9. : wide * w - x;
    }
    // A needle with a star, a sickle at its other end.
    float needle = s > -.14 && s < 1. ? max(wide * .3 * (1. - s * .5), .06) - x : -9.;
    float sickle = min(wide - length(vec2(x, q.y + len * .14)), length(vec2(x, q.y + len * .14 - wide * .45)) - wide * .7);
    return max(max(needle, sickle), wide - (x + abs(q.y - len * .8) * .6));
}

void clockHands(float r, float a) {
    for (int i = 0; i < 3; i++) {
        vec4 hand = uClock[i];
        float at = hand.x, wide = hand.y, much = hand.z, len = hand.w;
        if (much <= 0. || r > len) continue;
        // Behind it a fan of light, and hands as it was before.
        float fan = .8 + .2 * float(i), gap = max(.11, 2.3 * wide / len), back = mod(at - a, TAU), m = floor(back / gap + .5), fade = 1. - back / fan;
        if (fade > 0. && r > .5) {
            if (dither < fade * .6) lying.x = max(lying.x, .38 * much);
            if (m > .5 && m * gap < fan) {
                float e = handShape(i, polar(r, m * gap - back), len, wide);
                if (e > 0. && e < .075) lying.x = max(lying.x, (.75 - .4 * m * gap / fan) * much);
            }
        }
        vec2 q = polar(r, a - at);
        float e = handShape(i, q, len, wide);
        if (e < -.08) continue;
        float light = e < 0. ? 0. : e < max(.07, 1.5 * pixel(vec2(cos(at), sin(at)))) ? .89 : e < .13 ? .2 : .56;
        if (i == 1 && e > .22) light = abs(fract(q.y * 1.5) - .5) / 1.5 + abs(q.x) < .1 ? .89 : .08;
        if (i == 0 && q.y < len * .6 - wide && e > .13 && abs(q.x) < .035) light = .78;
        over(light * much, much);
    }
    float most = max(uClock[0].z, max(uClock[1].z, uClock[2].z));
    if (r < .42) over(most * (r < .15 ? 1.1 : r < .25 ? 0. : r < .33 ? .89 : 0.), most);
}

// Where a star comes down: a rose of eight leaves that fills, and the blossom that opens where it has struck.
void falling(vec2 p) {
    for (int i = 0; i < 24; i++) {
        float soon = uFall[i].z, since = uFall[i].w;
        if (soon <= 0. && since <= 0.) continue;
        vec2 q = p - uFall[i].xy;
        if (max(abs(q.x), abs(q.y)) > 1.7) continue;
        float r = length(q), a = atan(q.x, -q.y);
        if (since <= 0.) {
            if (r > 1.13) continue;
            float e = leaf(polar(r, fold(a + uAwT * .4, 8.).x), 0., 1., .17), light = 0.;
            if (e > 0.) {
                light = r < soon ? (e < .055 ? .8 : .6) : e < .055 ? .36 : 0.;
            } else if (r > .62 && length(polar(r, fold(a + uAwT * .4 + TAU / 16., 8.).x) - vec2(0., .8)) < .07) {
                light = r < soon ? .89 : .44;
            }
            if (abs(r - 1.06) < max(.045, pixel(q / r))) light = soon > .8 && fract(uAwT * 6.) < .5 ? 1. : .89;
            if (r < .11) light = 1.;
            over(light, .95);
        } else if (since < 1.2) {
            float u = since / 1.2, k = 1. - (1. - u) * (1. - u) * (1. - u), n = hash(uFall[i].xy) < .5 ? 8. : 12.;
            float size = .8 + .85 * k, light = level(1.12 - .82 * pow(u, .6), .5);
            float e = leaf(polar(r, fold(a, n).x), size * max(0., k * 1.5 - .75), size, (1. - u * .45) * 2.4 * size / n);
            if (e > -.07) over(e < 0. ? 0. : e < .07 ? light + .11 : light, 1.);
            if (u < .35 && leaf(polar(r, fold(a + TAU * .5 / n, n).x), 0., size * .6, 1.3 * size / n * (1. - u * 2.)) > 0.) over(light + .11, 1.);
        }
    }
}

// Under the black hole: outside of the calm place the floor is scales with eyes that run in, and so does everything else; then the blast.
void pit(vec2 p, float r, float a) {
    float hole = uPit.x, still = uPit.y, draws = uPit.z, wall = uPit.w, scale = scales(r, a, uAwT * .22);
    bool calm = still > 0. && r < still;
    if (calm) {
        over(0., .8);
        lying.y = safe(p);
    } else if (still > 0. && (wall <= 0. || r > wall)) {
        float light = scale > .9 ? .76 : scale > .82 ? .08 : scale < .17 ? .89 : scale < .3 ? .08 : scale > .46 && scale < .56 ? .6 : scale < .46 ? .4 : .22;
        over((.75 + .25 * draws) * light, 1.);
    }
    if (draws > 0. && !calm) {
        // The nearer the faster.
        float u = (a + 2.2 * log(max(r, .2))) * 40. / TAU, h = hash(vec2(mod(floor(u), 40.), 3.));
        float g = fract(r * r * .045 + uAwT * (1. + h) + h * 9.), beside = abs(fract(u) - .5) * r * TAU / 40.;
        if (beside < .04 + .05 * step(r, hole + 3.) && g < .55) {
            lying.x = max(lying.x, min(1., draws * 1.5) * (mix(.89, .62, clamp((r - hole) / 6., 0., 1.)) - g * .4));
        }
        lying.z = max(lying.z, .6 * draws);
    }
    if (wall > 0. && !calm) {
        // A wreath of petals; behind it the scales cool down and give the floor back.
        float x = abs(fract(a * 24. / TAU) - .5), k = wall + .5 * sqrt(1. - 2. * x) - r, h = 1. - (k - 1.6) / 7.;
        if (k > 0. && h > 0.) {
            float light = k < .25 ? 1.15
                    : k < .5 ? .92
                    : k < 1.6 && x > .46 ? .36
                    : k < 1.3 && x < .03 ? .95
                    : k < .95 ? .78
                    : k < 1.6 ? .62
                    : level(h * (scale > .9 ? .85 : scale < .18 ? .92 : scale > .46 && scale < .56 ? .75 : .6), dither);
            over(light, min(1., h * 2.5));
        }
    }
    if (still > 0. && abs(r - still) < max(.05, pixel(p / r))) {
        over(0., 1.);
        lying.y = .92;
    }
    // The hole itself and its ring.
    if (hole > 0. && r < hole + .4) {
        float c = .5 + .5 * sin(a * 3. - uAwT * 1.7) * sin(a * 5. + uAwT);
        if (r < hole) {
            lying = vec3(0., 0., 1.);
        } else if (r < hole + max(.075, 1.4 * pixel(p / r))) {
            over(c > .6 ? 1.15 : .89, 1.);
        } else if (r < hole + .2) {
            over(c > .72 && r < hole + .15 ? 1. : 0., 1.);
        } else if (r < hole + .27) {
            over(.62, 1.);
        }
    }
}

void main() {
    vec2 texel = floor(spot * 16.), p = (texel + .5) / 16. - 9.5;
    stride = vec4(dFdx(p), dFdy(p));
    distant = smoothstep(.1, .32, max(length(stride.xy), length(stride.zw)));
    // Only where the wave has been.
    if (distance(vec3(spot.x, 0., spot.y), uWave.xyz) > uWave.w) discard;
    float r = length(p), a = atan(p.x, -p.y);
    dither = dots(ivec2(floor(p * 16.)));
    if (uBase.x > 0.) ornament(r, a);
    if (uRose.w != 0.) rose(r, a * sign(uRose.w));
    if (uStar.x > 0. && uStar.z + uStar.w > 0.) star(p, r, a);
    if (uClock[0].z + uClock[1].z + uClock[2].z > 0.) clockHands(r, a);
    falling(p);
    if (uPit.x + uPit.y + uPit.z + uPit.w > 0.) pit(p, r, a);
    if (lying.x <= 0. && lying.y <= 0. && lying.z <= 0.) discard;
    fragColor = vec4(shine(lying.x, lying.y), clamp(lying.z, 0., 1.));
}
