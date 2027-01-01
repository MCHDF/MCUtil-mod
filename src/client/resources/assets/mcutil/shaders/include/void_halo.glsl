#ifndef MCUTIL_VOID_HALO_GLSL
#define MCUTIL_VOID_HALO_GLSL

#include <mcutil:noise.glsl>
#include <mcutil:queen.glsl>
#include <mcutil:void_dots.glsl>

// Lights of the white void, drawn in texels of their own: the ring that holds the blades, the rings of the astrolabe, the disc of light
// round the black hole, and the wall of the blast. p is the place on its face, -1 to 1. Each gives light and light that keeps its teal,
// both as places on the ramp of colours, and how much of what is behind is hidden.

const float HALO_TAU = 6.2831853;

float dithered(float light, vec2 texel) {
    return floor(max(light, 0.) * 9. + dots(ivec2(texel))) / 9.;
}

// The ring that holds the blades, 224 by 224 texels: a thin circle, drawn by a point of light that then walks round it like the hand of a
// clock, and marks for the minutes. The blades themselves are of glass (see body.fsh). charge: how far the light has run outwards.
vec3 halo(vec2 p, float open, float turn, float charge) {
    vec2 texel = floor((p * .5 + .5) * 224.), q = texel + .5 - 112.;
    float r = length(q);
    if (r < 44. || r > 112. || open <= 0.) return vec3(0.);
    float a = atan(q.x, q.y), light = 0., front = mix(40., 118., charge), burning = charge * (1. - smoothstep(front - 3., front + 1., r));
    float run = clamp((open - .06) / .62, 0., 1.), behind = run - fract((a - turn) / HALO_TAU + 1.);
    if (behind > 0. || run >= 1.) {
        if (abs(r - 54.) < .7) light = .78 + burning * .12 + (run < 1. ? .3 * smoothstep(.16, 0., behind) : 0.);
        // How far beside the nearest of twelve blades, and of sixty minutes.
        float hours = (a - turn) * 12., minutes = (a - turn) * 60.;
        hours = (hours - HALO_TAU * floor(hours / HALO_TAU + .5)) / 12. * r;
        minutes = (minutes - HALO_TAU * floor(minutes / HALO_TAU + .5)) / 60. * r;
        if (abs(minutes) < .6 && abs(hours) > 1.2 && r > 51. && r < 54.) light = .50;
    }
    float hand = (run < 1. ? run : fract(uT * .05)) * HALO_TAU + turn;
    if (open > .06 && length(q - 54. * vec2(sin(hand), cos(hand))) < (run < 1. ? 3.2 : 1.6)) light = 1.05;
    // The sky behind the blades is darker, so that their edges stand out.
    float dark = clamp(open * 1.6, 0., 1.), cover = .62 * smoothstep(108., 64., r) * (dark * dark * (3. - 2. * dark));
    if (charge > .001 && charge < 1.) {
        float d = front - r;
        if (abs(d) < .8) {
            light = max(light, .889);
        } else if (d > 0. && d < 14.) {
            light = max(light, dithered(.70 - .045 * d, texel));
        }
    }
    return vec3(light, 0., cover);
}

// The band of an astrolabe ring, 11 texels wide, in n marks of eight; p.x goes once round. kind: 0 the signs, 1 the stones, 2 the comet.
vec3 astrolabe(vec2 p, float n, float scroll, float kind) {
    float y = floor((p.y * .5 + .5) * 11.) - 5., away = abs(y), many = n * 8.;
    if (away > 5.) return vec3(0.);
    // The column, the mark it belongs to, and the column in that mark.
    float c = floor(fract(p.x - scroll) * many), k = floor(c / 8.), x = c - k * 8., light = 0.;
    if (kind < .5) {
        // Marks between two lines, a taller one at the start of each group, and in the middle of the group one of six signs.
        float groups = max(1., floor(n / 5. + .5)), group = floor(k * groups / n + .0001);
        float first = ceil(group * n / groups - .0001), last = ceil((group + 1.) * n / groups - .0001);
        if (away == 4.) light = .83;
        if (x == 0. && away == 3.) light = .72;
        if (x == 4. && away == 3.) light = .45;
        if (k == first && x == 0.) light = away == 5. ? 1. : away > 1. ? .85 : away == 0. ? .95 : 0.;
        if (k == first && (x == 1. || x == 7.) && away == 5.) light = .70;
        vec2 s = vec2(c - floor((first + last) * 4.), y);
        float d = length(s), m = abs(s.x) + away, sign_ = mod(group, 6.);
        if (abs(s.x) <= 2. && away <= 2.) {
            bool drawn = sign_ < 1. ? abs(d - 2.) < .5 || m < .5
                    : sign_ < 2. ? m == 2.
                    : sign_ < 3. ? abs(d - 2.) < .5 && s.x < 1.
                    : sign_ < 4. ? abs(s.x) == away
                    : sign_ < 5. ? away == 2. || m < .5
                    : s.x == 0. || (away == 0. && abs(s.x) == 2.);
            light = drawn ? .80 : 0.;
        }
    } else if (kind < 1.5) {
        // A thread with stones on it: a large one, a ring, and small ones.
        float groups = max(1., floor(n / 4. + .5)), group = floor(k * groups / n + .0001), m = k - ceil(group * n / groups - .0001);
        float u = x - 4., d = abs(u) + away;
        if (away == 0.) light = .55;
        if (m < .5) {
            if (d <= 4.) light = d == 4. ? .76 : d == 0. ? 1. : d == 1. ? .80 : 0.;
            if (away == 5. && u == 0.) light = .70;
        } else if (m == 2.) {
            float l = length(vec2(u, y));
            if (l < 2.6) light = l > 1.6 ? .72 : l < .5 ? .85 : 0.;
        } else if (d <= 1.) {
            light = d < .5 ? .82 : .667;
        }
    } else {
        // A dotted line, and a comet that runs along it.
        float tail = floor(fract(scroll - p.x) * many) / many, wide = tail < 3. / many ? 2. : tail < .03 ? 1. : 0.;
        if (away == 0. && mod(c, 2.) < 1.) light = .50;
        if (tail < .30 && away <= wide && !(tail < 1. / many && away > 1.)) {
            light = max(light, dithered((tail < 4. / many ? 1.1 : .90 - tail * 2.1) - (away > 0. ? .12 : 0.), vec2(c, y)));
        }
    }
    return vec3(light, 0., 0.);
}

// The disc of light round a black hole, 160 by 160 texels: lanes, each a stiff ring with its own speed, so that nothing winds up however long
// it turns. inner: how large the hole is.
vec3 holeDisc(vec2 p, float power, float turn, float inner) {
    vec2 texel = floor((p * .5 + .5) * 160.), q = (texel + .5 - 80.) / 80.;
    float r = length(q);
    if (r < inner) return vec3(0., 0., 1.);
    if (r > 1. || power <= 0.) return vec3(0.);
    float s = (r - inner) / max(.001, (1. - inner) * mix(.10, 1., power));
    if (s > 1.) return vec3(0.);
    const float LANE = 2.4 / 80.;
    float u = (r - inner) / LANE, k = floor(u + .45 * sin(u * .9)), lane = inner + (k + .5) * LANE;
    float th = atan(q.y, q.x) - turn * pow(max(inner, .12) / lane, 1.1), h = hash(vec2(k, 3.7));
    vec2 e = vec2(cos(th), sin(th));
    // The side that comes towards us is brighter.
    float n = noise(e * (1.2 + 1.6 * h) + k * 7.3) * .6 + .4 * noise(e * 5. + k * 3.1), coming = -q.x / r, light = mix(.87, .36, pow(s, .80));
    light += coming * .075 + (n > .56 ? .07 : n < .40 ? -.12 : 0.);
    if (h < .30 && k > .5) {
        light -= .26 + .1 * s;
    } else if (h > .86) {
        light += .06;
    }
    float fade = smoothstep(1., .62, s + .12 * (.5 - n));
    if (fade < dots(ivec2(texel))) return vec3(0., 0., .25 * fade * power);
    if (r < inner + .0135) light = 1.02 + .08 * coming;
    return vec3(dithered(light - .12 * (1. - power), texel), 0., .5 * fade * power);
}

// One row of n pointed plumes round the wall. wide: how much of its share each fills; top: how high they stand; low: how much lower the lowest
// is. Gives how far up its plume a texel lies (0 floor, 1 tip), where across it (-1 to 1), how many columns inside (below 0: outside),
// and which plume it is.
vec4 plumeAt(float c, float y, float n, float wide, float top, float low, float seed, float t) {
    vec4 best = vec4(0., 0., -1., 0.);
    float w = 420. / n, nearest = floor(c / w);
    for (int i = -1; i <= 1; i++) {
        float j = mod(nearest + float(i), n), h = hash(vec2(j + n, floor(seed * 97.) + 1.)), h2 = hash(vec2(j * 3.1 + 7., floor(seed * 53.) + n));
        float middle = (nearest + float(i) + .5 + .36 * (h - .5)) * w;
        float s = y / (top * (low + (1. - low) * h2) * (1. + .05 * sin(t * (1.5 + h) + h2 * 40.)));
        if (s > 1.) continue;
        float half_ = wide * w * (.85 + .3 * h) * (1. - pow(s, 1.6)) + .5, x = c + .5 - middle, d = half_ - abs(x);
        if (d > best.z) best = vec4(s, x / half_, d, j);
    }
    return best;
}

// The round wall of light, 420 by 44 texels: brightest at its foot, a crown of uneven plumes, thin tall rays behind them, everything
// streaming up. p.x goes once round; the seed is a whole number.
vec3 wall(vec2 p, float power, float seed) {
    // On the way through the corners it may have lost its last digits.
    seed = floor(seed + .5);
    float c = floor(fract(p.x) * 420.), y = floor((p.y * .5 + .5) * 44.);
    if (y < 0. || y > 43. || power <= 0.) return vec3(0.);
    float t = mod(uT, 97.), a = (c + .5) / 420. * HALO_TAU, light = 0., top = 43. * mix(.25, 1., power);
    vec2 e = vec2(cos(a), sin(a));
    float streaming = dots(ivec2(c, floor((y - t * 10.) / 3. + hash(vec2(c, seed)) * 4.)));
    vec4 behind = plumeAt(c, y, 72., .27, top, .42, seed + .41, t), plume = plumeAt(c, y, 35., .60, top * .96, .38, seed, t);
    if (behind.z > 0. && (1. - behind.x) * 2.2 > streaming) light = floor((.92 - .52 * pow(behind.x, .8)) * 9. + streaming) / 9.;
    if (plume.z > 0.) {
        float vein = noise(vec2(plume.y * 3. + plume.w * 9.7, y * .09 - t * 2.6)), b = 1. - .60 * pow(plume.x, .75);
        if (plume.z < 1.4) {
            light = max(light, floor((b + .05) * 9. + .5) / 9.);
        } else if ((vein > .30 || plume.x < .2) && (1. - plume.x) * 2.6 > streaming) {
            light = max(light, floor((b - .18 + (vein > .58 ? .17 : 0.)) * 9. + streaming) / 9.);
        }
    }
    float foot = y - 1. - 2.5 * noise(e * 34. + t * .6);
    if (y < 1.) {
        light = max(light, 1.);
    } else if (foot < 0.) {
        light = max(light, .87);
    }
    return vec3(light * mix(.8, 1., power), 0., 0.);
}

#endif
