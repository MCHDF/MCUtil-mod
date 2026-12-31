#include <mcutil:beyond.glsl>

// A city in the deep dark, so large that the room was only a box between the ribs of what lies buried in it. There is no sky,
// only rock. What light there is comes up out of the depth and out of the great frame; every beat of the heart, and the roar
// before all, sends a shell of light through the dark that shows what it runs over, as an echo would.
//
//     CueA.x how hard the heart beats just now     CueA.y how far the shell has come     CueA.z how bright it is
//     CueA.w the light that presses in through the cracks while the walls still stand

#define LIVING
const vec3 PULSE = vec3(.10, .82, .76);
/** Where the great frame stands and how large it is inside: the middle, half its width, its foot, its height. */
const vec4 FRAME = vec4(-118., 47.95, 6.05, 38.95);

// The mist in a direction: light below, night above.
vec3 haze(vec3 way) {
    float up = way.y;
    vec3 c = mix(vec3(.060, .310, .415), vec3(.042, .172, .280), smoothstep(-.42, .03, up));
    c = mix(c, vec3(.010, .020, .050), smoothstep(.02, .70, up));
    vec3 d = way - vec3(0., .20, -.98);
    c += vec3(.022, .150, .165) * exp(-dot(d, d) * 6.);
    return c + vec3(.02, .13, .14) * CueA.x * smoothstep(.45, -.35, up);
}

vec3 pressing(vec3 way) {
    return vec3(.12, .80, .78) * CueA.w * (.8 + .4 * noise(way.xy * 9. + way.z * 7.));
}

// Whether there is something of the city's making at x, from -.5 to .5 across its plot, and y above the ground: halls full of
// pillars, frames that lead nowhere, stairs, and pillars that go up to the roof.
bool built(float x, float y, float id) {
    float kind_ = hash(vec2(id, 2.3)), high = .10 + .30 * hash(vec2(id, 5.1)), wide = .26 + .20 * hash(vec2(id, 7.7)), v = y / high;
    x = abs(x);
    if (kind_ < .34) {
        return v < 1. && (v < .22 ? x < wide * 1.1 : v > .80 ? x < wide * (v > .92 ? .9 : 1.06) : x < wide && fract(x / wide * 4. + .25) < .5);
    }
    if (kind_ < .52) return v < 1. && x < wide && (x > wide * .70 || v > .78);
    if (kind_ < .74) return v < 1. && x < wide * (1.15 - floor(v * 5.) * .19);
    if (kind_ < .84) return x < .055 + .07 * exp(-max(y, 0.) * 9.) + .10 * exp((y - 1.25) * 4.);
    return y < .03;
}

vec3 sky(vec3 way) {
    vec3 d = pixels(way, 420.);
    float flat_ = max(.001, length(d.xz)), rise = d.y / flat_, turn_ = atan(d.x, d.z) / TAU + .5;
    vec3 c = haze(d);
    // The roof: rock that comes out of the dark here and there, with sculk in its cracks.
    if (d.y > .15) {
        vec2 q = d.xz / d.y;
        float rock = fbm(q * 2.3 + 5.), vein = abs(noise(q * 3.1 + 20.) + .5 * noise(q * 7. + 3.) - .75);
        c = mix(c, vec3(.018, .034, .058) * (.3 + 1.7 * floor(rock * 6.) / 6.), smoothstep(.35, .85, d.y));
        c += vec3(.02, .16, .17) * floor(smoothstep(.05, .0, vein) * smoothstep(.45, .65, rock) * 3. + .5) / 3. * smoothstep(.3, .6, d.y) * (.4 + CueA.x);
    }
    // Mist drifts over the depth.
    vec2 below = d.xz / max(.05, -d.y);
    vec3 depth = haze(d) * (.62 + .60 * noise(below * 1.3 + vec2(T * .05, T * .03)) * noise(below * 2.9 - vec2(T * .06, 0.)) + .20 * CueA.x);
    // Four rows of it, one behind the other, and between them stones as long as towers that hang from the roof.
    for (int i = 0; i < 4; i++) {
        float n = float(i), many = 64. - n * 13., near = n / 3.;
        float a = turn_ * floor(many * .62) + n * 9.1 + 40., id = floor(a);
        float h = hash(vec2(id, n + 21.)), x = abs(fract(a) - .5 + (hash(vec2(id, n + 4.)) - .5) * .5), tip = .30 + .62 * h + floor(x * 18.) / 18. * (2.0 + 4. * h);
        if (h > .30 && rise > tip) {
            // Light from below just reaches their ends.
            vec3 stone = mix(vec3(.014, .030, .050), vec3(.040, .125, .160), exp((tip - rise) * 5.));
            c = mix(stone, c, .62 - .40 * near);
        }
        a = turn_ * floor(many) + n * 3.7;
        id = floor(a) + n * 131.;
        x = fract(a) - .5;
        float ground = -.055 - .035 * n;
        if (built(x, rise - ground, id) || rise < ground + .02 * hash(vec2(floor(a * 6.), n + 8.))) {
            vec3 stone = mix(vec3(.010, .022, .040), haze(d), .76 - .48 * near);
            // Lanterns in rows, few and far between.
            vec2 g = vec2(x * (12. + 4. * n), (rise - ground) * many * .55), cell = floor(g), f = abs(fract(g) - .5);
            float lit = step(hash(vec2(cell.y, id)), .30) * step(hash(cell + id), .55) * step(max(f.x, f.y), .13) * step(ground, rise) * step(rise, ground + .42);
            stone += PULSE * lit * (.40 + .45 * near);
            // The light of the depth rises before their feet.
            c = mix(stone, depth, smoothstep(ground + .03, ground - .34, rise));
        }
    }
    return c + pressing(way);
}

// How bright the shell of light is at a place.
float shell(vec3 at) {
    float d = length(at - vec3(0., 2., 0.)) - CueA.y;
    return CueA.z * (d > 0. ? exp(-d * d * .5) : exp(d * .085));
}

vec4 air(vec3 way, float far, vec3 at) {
    // What shimmers in the great frame: a skin of light that trembles with every beat.
    if (at.z < FRAME.x + 1.6 && at.z > FRAME.x - 1.6 && abs(at.x) < FRAME.y && at.y > FRAME.z && at.y < FRAME.w) {
        vec2 p = floor(at.xy * 1.6) / 1.6, m = p - vec2(0., 21.);
        float folds = noise(vec2(p.x * .16 + sin(p.y * .13 + T * .35) * .7, p.y * .05 - T * .22)), fine = noise(vec2(p.x * .55, p.y * .16 + T * .5));
        float r = length(m * vec2(.5, 1.)), ring = .5 + .5 * sin(r * .42 - T * .8);
        float v = folds * .62 + fine * .38 + .20 * ring * ring * ring;
        vec3 c = mix(vec3(.016, .135, .20), vec3(.10, .74, .78), v * v * 1.4);
        c += vec3(.25, .60, .55) * smoothstep(.62, .95, v) * .55;
        c *= .78 + .55 * CueA.x + 1.1 * shell(at);
        return vec4(c + pressing(way), 1.);
    }
    float deep = smoothstep(-6., -46., at.y), high = smoothstep(46., 96., at.y);
    vec3 c = mix(haze(way) * mix(.74, 1., deep), haze(vec3(way.xz * .3, .95).xzy) * .8, high);
    float a = max(1. - exp(-far * .0072) * (1. - .93 * deep), high);
    return vec4(c + (pressing(way) + vec3(.03, .22, .22) * shell(at)) / max(a, .3), a);
}

// The shell shows what it runs over, and sculk (which shines by itself only just so much that one can tell it from the rest)
// has lights in it that answer the heart.
vec3 living(vec3 colour, float glow, vec3 at) {
    vec3 c = colour * vec3(.30, .78, .82) * shell(at);
    if (glow > .005 && glow < .05) {
        float far = length(at), run = noise(at.xz * .11 + at.y * .09 - T * vec2(.35, .25));
        c += colour * smoothstep(.16, .5, colour.g) * PULSE * (1.0 + 2.2 * CueA.x + 2.6 * smoothstep(.62, .85, run) + 3. * shell(at));
        c += vec3(.004, .030, .032) * (.6 + CueA.x + 1.5 * smoothstep(.6, .85, run));
    }
    return c;
}
