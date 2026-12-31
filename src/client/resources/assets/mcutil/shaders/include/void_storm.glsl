#ifndef MCUTIL_VOID_STORM_GLSL
#define MCUTIL_VOID_STORM_GLSL

#include <mcutil:queen.glsl>
#include <mcutil:void_dots.glsl>

// Lights of the white void, drawn in texels of their own: a petal of the storm, a curtain of light, a falling star, and the flower where it
// has struck. p is the place on its face, -1 to 1 both ways or 0 to 1 along it; seed tells one from the next. Each gives light and light
// that keeps its teal, both as places on the ramp of colours, and how much of what is behind is hidden. Up to .82 nothing glows, at .86 a
// little, at .89 much: long gold lines stay at about .85, and only single texels are hotter.

const vec3 NOTHING = vec3(0.);

float randomOf(float s, float k) {
    return fract(sin(s * 127.1 + k * 311.7) * 43758.547);
}

// The seed as it was meant: on the way through the corners it may have lost its last digits.
float steady(float seed) {
    return floor(seed * 997. + .5) / 997.;
}

float levelOf(float light, float dither) {
    return floor(light * 9. + dither) / 9.;
}

// One petal of the storm, 10 by 20 texels, its tip at p.y = 1. hot: 1 burns whiter; calm: 1 is wholly teal, and between 0 and 1 the teal
// spreads from the eye.

// Half as wide at a height from 0 to 20; between 5 and 10 its edge is frayed.
float petalWidth(float y, float odd) {
    float s = y * .05;
    if (s >= .63) return 3.85 * (1. - pow((s - .63) / .385, 1.35));
    float k = clamp((s - .08) / .55, 0., 1.);
    k = k * k * (3. - 2. * k);
    return .55 + 3.25 * k * sqrt(k) + (y > 5. && y < 10. && mod(floor(y) + odd + .5, 2.) < 1. ? .75 : 0.);
}

vec3 petal(vec2 p, float seed, float hot, float calm) {
    seed = steady(seed);
    vec2 g = floor(clamp(p, -.999, .999) * vec2(5., 10.)) + .5;
    float y = g.y + 10., h1 = randomOf(seed, 1.), h2 = randomOf(seed, 2.), s = y * .05, bend = (s - .63) / (s < .63 ? .62 : .37), odd = floor(h2 * 2.);
    float x = g.x - floor((h1 * 2. - 1.) * 2.4 * bend * bend + .5), away = abs(x), w = petalWidth(y, odd);
    if (away > w || (y < 5. && (x > 0. || y == 1.5)) || (y > 19. && (x > 0.) == (h1 < .5))) return NOTHING;
    bool rim = away + 1. > w || away > petalWidth(y + 1., odd) || y > 19.;
    float light, cover = .84, side = x < 0. ? 0. : 1.;
    if (rim) {
        // Gold above, violet at the stem.
        light = y > 19. ? .95 : y > 18. ? .86 : y > 10. ? .84 : y > 7. ? .76 : .24 + .066 * y;
    } else {
        // Two panes of glass, barbs, the quill.
        light = y > 15.8 ? .74 - .18 * side : .60 - .08 * side - .14 * step(2., mod(y - away + odd + .5, 3.));
        if (x == -.5) light = .70;
    }
    // The eye.
    vec2 e = vec2(x, (y - 13.) * .75);
    float d = dot(e, e);
    if (d < 4.2) {
        light = .02;
        cover = .96;
    }
    if (d < .8) light = x < 0. && y > 13. ? 1. : .85;
    // A glint runs up.
    float glint = mod(uT * 26. + h2 * 70., 70.);
    if (abs(y - glint - x * .6) < 1. && d > 4.2) light += .09;
    light = mix(light, rim ? .98 : d < .8 ? 1.15 : d < 4.2 ? .40 : light * .35 + .56, hot * clamp(y * .13 - .2, 0., 1.));
    if (y < 5.) cover = .2 + .12 * y;
    return d < calm * 110. ? vec3(0., light + .03, cover) : vec3(light, 0., cover);
}

// A standing curtain of light, 12 texels a block and 40 high. up: 0 to 1 it shoots up from the floor, 1 to 2 it thins out from below.
vec3 curtain(vec2 p, float len, float up, float seed) {
    if (up <= 0. || up >= 2.) return NOTHING;
    // A little more, because the seeds of the three hands lie just between two steady ones.
    seed = steady(seed + .0002);
    float wide = max(1., floor(len * 12. + .5)), x = floor(clamp(p.x, 0., .9999) * wide), y = floor(clamp(p.y * .5 + .5, 0., .9999) * 40.);
    float light = 0., gone = max(0., up - 1.), foot = 0.;
    // It hangs in bays of eighteen texels; l is the place in one, k the pipe.
    float inBays = x - floor(wide * .5) + 9., bay = floor((inBays + .5) / 18.), l = inBays - bay * 18. - 8.5, away = abs(l);
    // The pipes: two texels in the middle of each bay, then one, with two free between them.
    bool inPipe = abs(mod(away, 3.) - .5) < .1 && away < 7.;
    if (inPipe || gone > 0.) {
        float k = floor((away + 1.) / 3.), id = bay * 7. + k * sign(l), h = randomOf(id, seed + 3.), ends = smoothstep(0., 1.6, min(x + .5, wide - x - .5) / 12.);
        float high = (40. - k * 7.5 - randomOf(bay, seed + 7.) * 5. + 2.5 * sin(id * .8 + uT * 1.3 + seed * 9.)) * mix(.5, 1., ends);
        float u = clamp((up - .12) / .88 * 1.5 - .5 * h, 0., 1.), top = (1. - (1. - u) * (1. - u)) * high;
        foot = (gone * 1.7 - .6 * h) * high;
        if (inPipe && y < top && y >= foot) {
            float s = clamp(y / 38. + .05 * sin(id * 1.7 - uT * 1.9), 0., 1.), pipe = levelOf(mix(.88, .47, pow(s, .62)), .25 + .5 * dots(ivec2(x, y)));
            // Light runs up; the middle pipe has a shadow side.
            if (mod(y - floor(uT * 22.) + floor(h * 48.) + .5, 48.) < 4.) pipe += .10;
            if (l > 0. && k < 1.) pipe -= .08;
            if (u < 1.) {
                if (top - y < 3.) pipe = top - y < 1. ? 1. : .89;
            } else if (high - y < 7. && mod(y - floor(uT * 9.) + .5, 3.) < (high - y < 3. ? 2. : 1.)) {
                // The top goes off in dots.
                pipe = 0.;
            }
            light = max(0., pipe - gone * .3);
        }
    }
    // In the gaps between the bays diamonds rise, a large one and a small one.
    float b = inBays + 9., m = floor((b + .5) / 18.), z = floor(b - m * 18. - 8.);
    if (up > .5 && gone < .9 && abs(z) < 3.5) {
        float pace = randomOf(m, seed + 11.), a = fract(uT * (.20 + .10 * pace) + pace * 7.);
        for (int i = 0; i < 2; i++) {
            float size = i > 0 ? 1. : a < .45 ? 3. : a < .8 ? 2. : 1., d = abs(z) + abs(y - floor(a * 47.) + 3.);
            if (d <= size) {
                float stone = size < 2. ? (d < 1. ? .95 : .76) : d == size ? .85 : d < 1. ? 1. : d < 2. && size > 2. ? 0. : .45;
                light = max(0., stone - .22 * a - gone * .65);
            }
            a = fract(a + .45);
        }
    }
    // The line on the floor runs out from the middle, then breaks.
    if (y < 1. && abs(p.x - .5) * 2. <= up * 10.) {
        light = max(light, step(randomOf(x, seed), 1.4 - gone * 2.6) * mix(up < .5 ? 1. : .92, .62, min(1., gone * 2.)));
    }
    // Sparks stay behind and rise.
    if (gone > 0.) {
        float risen = floor(gone * 9.);
        vec2 c = floor(vec2(x + .5, y - risen + .5) / vec2(6., 7.)), f = vec2(x - c.x * 6., y - risen - c.y * 7.);
        float g = randomOf(c.x + c.y * 31., seed + 5.), a = gone - g * .55;
        if (f == floor(vec2(randomOf(g, 1.) * 6., randomOf(g, 2.) * 7.)) && a > 0. && a < .45 && y < foot + 6.) light = max(light, .92 - a * 1.1);
    }
    return vec3(light, 0., 0.);
}

// A falling star with its tail, 72 by 9 texels; the middle of the star is at p.x = .0625. hot: 1 burns whiter.
vec3 fallingStar(vec2 p, float seed, float hot) {
    seed = steady(seed);
    float x = floor(clamp(p.x, 0., .9999) * 72.), y = floor(clamp(p.y * .5 + .5, 0., .9999) * 9.) - 4., away = abs(y), u = x / 72., light = 0.;
    float d = abs(x - 4.) + away;
    if (d < 4.5) {
        // A cut stone.
        light = d > 3.5 ? .86
                : y == 0. ? (x == 1. || x == 4. ? 1.02 : .89)
                : y > 0. ? (x < 4. ? .98 : x > 4. ? .74 : .90)
                : (x < 4. ? .78 : x > 4. ? .60 : .86);
        return vec3(light + hot * .12, 0., .92);
    }
    if (x < 6.) return NOTHING;
    // The hair behind the stone; then three strands that wave more and more and break up.
    if (away == 2. && x < 17.) light = .58;
    if (away == 1. && x < 27.) light = .72;
    float wave = smoothstep(.02, .80, u), w = u * 13. - uT * 7. + seed * 6.28, along = x - floor(uT * 36.), broken = smoothstep(.40, 1., u);
    float first = 1. + 1.5 * wave + sin(w) * 1.6 * wave, second = -1. - 1.5 * wave + sin(w + 2.4) * 1.6 * wave;
    float third = sin(u * 10. - uT * 5. + seed * 11.) * 3.6 * wave;
    if (floor(third + .5) == y && u < .88 && mod(along + 4.5, 8.) < 8. - 7. * broken) light = max(light, mix(.68, .48, u));
    if (floor(second + .5) == y && u < .93 && mod(along + .5, 9.) < 9. - 8. * broken) light = max(light, mix(.77, .54, u));
    if (floor(first + .5) == y && u < .98 && mod(along + 5.5, 7.) < 7. - 6. * broken) light = max(light, mix(.82, .60, u));
    if (y == 0. && u < .62 && mod(along + 2.5, 6.) < 6. - 5. * smoothstep(.26, .62, u)) light = max(light, mix(.96, .74, u / .62));
    // Sparks beside it.
    float moved = x - floor(uT * 24.), c = floor((moved + .5) / 11.), h = randomOf(c, seed + 1.);
    if (x > 9. && moved - c * 11. == floor(h * 11.) && away == 2. + floor(randomOf(c, seed + 2.) * 3.) && (y > 0.) == (fract(h * 7.) > .5)) {
        light = max(light, .95 - .5 * u);
    }
    if (light > 0.) light += hot * .10;
    if (hot > .3 && away < 2. && u < .34 * hot) light = max(light, .90);
    return vec3(light, 0., 0.);
}

// The flower of light where a star has struck, 48 by 48 texels, from age 0 to 1. n = 8: two layers of eight petals; n = 12: twelve, and six
// broad ones before them.
vec3 flower(vec2 p, float age, float n, float seed) {
    if (age <= 0. || age >= 1.) return NOTHING;
    vec2 c = floor(clamp(p, -.9999, .9999) * 24.) + .5;
    float r = length(c);
    if (r > 24.6) return NOTHING;
    float a = atan(c.x, c.y), light = 0., cover = 0., dither = dots(ivec2(c + 24.));
    // It opens, moves outwards, turns; its glass goes, and at last its outlines thin out into single texels.
    float k = clamp((age - .04) / .36, 0., 1.), open = 1. - (1. - k) * (1. - k) * (1. - k), go = smoothstep(.38, 1., age), turn = .34 * (1. - (1. - age) * (1. - age));
    float fill = 1. - smoothstep(.36, .60, age - .10 * (1. - r / 16.)), thin = smoothstep(.72, 1., age);
    // Night between the petals.
    if (r < 12. * open && fill > dither) cover = .6;
    for (int i = 0; i < 2; i++) {
        bool back = i == 0;
        float many = !back && n > 10. ? n * .5 : n, sector = 6.28318 / many, from = (back ? turn + sector * .5 : -turn) + seed * 6.28;
        float middle = floor((a + from) / sector + .5) * sector, inside = a + from - middle, at = middle - from;
        // q: along the petal and across it; along, across: its axes.
        vec2 q = r * vec2(cos(inside), sin(inside)), along = vec2(sin(at), cos(at)), across = vec2(along.y, -along.x);
        // Pollen flies ahead.
        if (!back && age > .1 && age < .62) {
            float flown = (age - .1) / .52;
            if (floor(along * (7. + 16. * sqrt(flown))) + .5 == c) light = .95 - .4 * flown;
        }
        // The petal is what two circles have in common: from root to tip, half as long, half as wide, the circle and how far beside its middle lies.
        float tip = back ? 16.5 * open + 7. * go : 9.5 * open + 9. * go, root = 1. + (back ? 14. : 10.) * go, h = (tip - root) * .5;
        float w = min(min((root + tip) * .5 * tan(sector * .5) * .98, back ? 4.2 : 3.6) * (.35 + .65 * open), h * .95);
        if (h < .8 || w < .4) continue;
        float circle = (h * h + w * w) / (2. * w), beside = circle - w, center = (root + tip) * .5;
        vec2 m = vec2(abs(q.y), q.x - center);
        float line = (back ? .80 : .84) - .34 * smoothstep(.25, .9, go);
        if (thin > 0.) {
            // Single texels run on, evenly along the outline.
            float top = asin(min(1., h / circle)), st = top / floor(clamp(circle * top / 2.3, 2., 5.)), f = floor(atan(m.y, m.x + beside) / st + .5) * st;
            if (f < -top * .3) continue;
            vec2 e = vec2(circle * cos(f) - beside, center + circle * sin(f));
            if (q.y < 0.) e.x = -e.x;
            if (floor(e.y * along + e.x * across) + .5 == c && (thin < .55 || mod(floor(f / st + 8.5) + .5, 2.) < 1.)) {
                light = (line - .16 * thin) * (1. - .7 * smoothstep(.9, 1., age));
            }
            continue;
        }
        float d = (abs(m.y) - h) * beside > m.x * h ? length(vec2(m.x, abs(m.y) - h)) : length(m + vec2(beside, 0.)) - circle, z = q.x / tip;
        if (d >= 0.) continue;
        if (d > -1. && (z > .6 || go > .02 || sqrt(max(0., circle * circle - m.y * m.y)) - beside > 1.8)) {
            if (go <= .02 || z > .30) {
                light = z > .92 && go < .4 ? .93 : line;
            } else if (fill > dither) {
                light = .4;
            }
        } else if (fill > dither) {
            cover = .7;
            light = levelOf((back ? .28 : .30) + (back ? .34 : .40) * z, .25 + .5 * dither);
            if (back && abs(q.y) < .6 && z < .55) light = .72;
            if (w > 3.) {
                float e = length(q - vec2(tip - (back ? 4.6 : 3.9), 0.));
                if (e < 1.9) light = .03;
                if (e < .75) light = .93;
            }
        }
    }
    // The spark in its middle and a cross of rays at the beginning.
    float begun = smoothstep(0., .05, age), size = 2.6 * begun * (1. - smoothstep(.10, .45, age)) + .3 * begun;
    vec2 m = abs(c);
    if (age < .5 && m.x + m.y < size + .7) light = 1.08;
    float ray = 11. * smoothstep(0., .06, age) * (1. - smoothstep(.06, .20, age));
    if (min(m.x, m.y) < 1. && max(m.x, m.y) < ray) light = max(light, mix(1.03, .7, max(m.x, m.y) / 11.));
    return vec3(light, 0., cover);
}

#endif
