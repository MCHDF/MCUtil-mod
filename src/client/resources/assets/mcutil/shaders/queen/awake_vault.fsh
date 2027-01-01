#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:noise.glsl>
#include <mcutil:queen.glsl>
#include <mcutil:void_colors.glsl>
#include <mcutil:void_dots.glsl>
#include <mcutil:void_vault.glsl>

// Paints the sky of the white void into a texture like that of the old one, but anew for every picture: a whirl of clouds, long arcs of
// stars and pictures of stars, and all of it turns round one pole. A place in it is counted from there: r is the angle from the pole, th
// the angle round it. Light is a place on the ramp of colours, 0 to 1.

layout(location = 0) out vec4 fragColor;

const float TAU = 6.28318;
/** The way up from the pole; east is to its right. */
const vec3 UP = vec3(0., .96543, .26067);
/** Half as wide as a line, as an angle. */
const float LINE = .0028;

// A light on one of the ten levels; dots only in a band, 0 to 1, between two of them.
float level(float light, float dither, float band) {
    return floor(max(light, 0.) * 9. + .5 + dither * band) / 9.;
}

float noise(vec3 p) {
    float i = floor(p.z), f = p.z - i;
    f = f * f * (3. - 2. * f);
    return mix(noise(p.xy + i * vec2(17.3, 9.1)), noise(p.xy + (i + 1.) * vec2(17.3, 9.1)), f);
}

// How far a turn is from none, either way round.
float turned(float a) {
    return abs(fract(a / TAU + .5) - .5) * TAU;
}

// The way to a place, seen from the pole.
vec3 fromPole(float r, float th) {
    return vec3(sin(th) * sin(r), cos(th) * sin(r), cos(r));
}

// The nebula on three arms wound round the pole; dark veins run along them. pull winds them tighter.
float cloud(float th, float r, float pull) {
    float a = th - (1.7 + 1.5 * pull) * log(tan(clamp(r, .15, 2.6) * .5));
    vec3 q = fromPole(r, a);
    float n = noise(q * 2.3 + 3.), m = noise(q * 5. + n * 2.6 + 20.), k = noise(q * 11. + m * 2.4 + 40.);
    float arm = .5 + .5 * cos(3. * a + n * 4.5), v = arm * 1.05 + (m - .5) * 1.3 + (k - .5) * .6 - .50;
    float vein = ramp(.075, .015, abs(m + .35 * k - .67)) + .8 * ramp(.07, .01, abs(k + .3 * n - .62));
    return v * (1. - .55 * min(1., vein)) * mix(.42, 1., ramp(2.3, .6, r)) * (.75 + .5 * ramp(1.1, .25, r));
}

// The corona round her: broad plumes that run out into threads.
float plumes(float r, float th, float open) {
    float v = 0.;
    if (open <= 0.) return v;
    for (int i = 0; i < 11; i++) {
        float n = float(i), a = hash(vec2(n, 31.)), b = hash(vec2(n, 36.));
        float len = (.25 + .50 * b * b) * (1. + .10 * sin(uAwT * (.35 + .3 * a) + b * 40.)) * open, x = max(r - .20, 0.) / max(len, .001);
        float u = turned(th - (n + a * .7) * .5712 - (b - .5) * 1.5 * (r - .2)) * sin(r) / (.075 + .07 * a);
        v = max(v, 1. - x - pow(u, .55));
    }
    return v;
}

// Its needles, one texel thin.
float needles(float r, float th, float open) {
    float c = (th / TAU + .5) * 84., i = floor(c), a = hash(vec2(i, 41.)), b = hash(vec2(i, 42.));
    float len = (.05 + .40 * a * a * a) * (1. + .2 * sin(uAwT * (.5 + .5 * b) + a * 50.)) * open, x = (r - .235) / max(len, .001);
    if (open <= 0. || b < .35 || x > 1. || x < 0. || abs(c - i - .3 - .4 * b) * TAU / 84. * sin(r) > LINE) return 0.;
    return (b > .93 ? .89 : .70) - .34 * x;
}

// The long arcs of the stars. pull bends them inwards round their heads; gone: how many of them it has swallowed.
float arcs(float r, float th, float open, float pull, float gone) {
    const float LANE = .0185;
    float v = 0.;
    if (open <= 0.) return v;
    // Those that began further out may have been drawn in as far as here.
    int more = int(ceil(pull * .20 / LANE));
    for (int j = 0; j <= more; j++) {
        float k = floor(r / LANE) - float(j), a = hash(vec2(k, 1.)), b = hash(vec2(k, 2.));
        if (hash(vec2(k, 6.)) < .55 * ramp(.75, 1.4, r)) continue;
        float n = 2. + floor(b * 3.), x = fract(th / TAU + hash(vec2(k, 3.))) * n, i = floor(x);
        float h = hash(vec2(k * 7. + i, 4.)), e = hash(vec2(k * 7. + i, 5.)), len = (.15 + .78 * h) * open * (1. - .55 * pull);
        x = (x - i) / max(len, .001);
        if (x > 1. || fract(h * 37.) < gone) continue;
        float at = (k + .5 + (a - .5) * .5) * LANE + pull * .20 * x * (2. - x), slope = pull * .4 * (1. - x) * n / (TAU * len * max(sin(r), .1));
        if (abs(r - at) > LINE * sqrt(1. + slope * slope)) continue;
        float s = x * len / n * 36.;
        if (hash(vec2(floor(s), k)) < .16 && fract(s) < .3) continue;
        v = max(v, e > .97 ? (x * len / n < .004 ? 1.03 : .90 - .52 * x) : .34 + .46 * e * e - .24 * x);
    }
    return v;
}

// What falls into the black sun: lanes that wind inwards; their light runs faster the nearer it comes. here: how many of them there are.
float falling(float r, float th, float pull, float here) {
    float wind = mix(2.2, 1.05, pull), c = (th - wind * log(tan(r * .5) * 10.)) / TAU * 72., i = mod(floor(c), 72.), a = hash(vec2(i, 61.));
    float s = pow(r, 1.35) * (1.5 + a) + uAwT * (1.1 + .8 * a) + a * 17., h = hash(vec2(i, floor(s))), x = fract(s) / (.25 + .6 * h);
    float beside = abs(fract(c) - .5) * TAU / 72. * sin(r) * inversesqrt(1. + wind * wind);
    if (x > 1. || h < .25 || hash(vec2(i, floor(s) + .5)) > here || beside > LINE * (h > .8 && h < .95 ? 1.2 : .72)) return 0.;
    return (h > .95 ? .90 : .45 + .30 * h) - .34 * x;
}

// Rays of light, n of them: how far across one of them (0 in its middle), how far from its inner tip, and its own number.
vec3 ray(float th, float n, float seed, float away, float w) {
    float c = fract(th / TAU + .5) * n, i = floor(c);
    return vec3(abs(c - i - .5) / (.12 + .38 * hash(vec2(i, seed + 1.))), away - (1. - w) * (.1 + 1.5 * hash(vec2(i, seed))), hash(vec2(i, seed + 2.)));
}

// The great blast: rays to all sides; as it dies they tear off from the pole and fly out.
float blast(float r, float th, float w) {
    vec3 a = ray(th, 29., 71., r - .2, w), b = ray(th + .05, 131., 75., r - .2, w);
    float s = sqrt(w) * (.72 + .28 * ramp(2.9, 1.7, r)), v = w * (.40 + .16 * ramp(1.7, .2, r));
    float p = min(1., a.y * 1.6 + w * w) - a.x, q = min(1., b.y * 2. + w * w) - b.x;
    if (a.y > 0. && p > .25) v = max(v, (.40 + .44 * p) * s);
    if (b.y > 0. && q > .45) v = max(v, (.58 + .48 * b.z * b.z * b.z) * s);
    return v;
}

/** Eight pictures of eight stars each: x to the right, y towards the pole, how large the star is; below 0 where no line leads to it. */
const vec3 SIGNS[64] = vec3[64](
        vec3(-1.3, -.5, -1.), vec3(-1.45, .55, 2.), vec3(-.65, .02, 1.), vec3(0., 1.05, 3.), vec3(.65, .02, 1.), vec3(1.45, .55, 2.), vec3(1.3, -.5, 1.), vec3(-1.3, -.5, 1.),
        vec3(-1.5, 0., -2.), vec3(-.65, .6, 1.), vec3(.65, .6, 1.), vec3(1.5, 0., 2.), vec3(.65, -.6, 1.), vec3(-.65, -.6, 1.), vec3(-1.5, 0., 1.), vec3(0., 0., -3.),
        vec3(0., -1.7, -1.), vec3(0., -.45, 1.), vec3(.6, .25, 1.), vec3(.42, 1.05, 1.), vec3(0., 1.5, 2.), vec3(-.42, 1.05, 1.), vec3(-.6, .25, 1.), vec3(0., -.45, 1.),
        vec3(-.8, 1.1, -1.), vec3(.8, 1.1, 2.), vec3(0., 0., 3.), vec3(-.8, -1.1, 2.), vec3(.8, -1.1, 1.), vec3(0., 0., 1.), vec3(-.8, 1.1, 1.), vec3(0., 1.75, -1.),
        vec3(0., -1.3, -1.), vec3(0., .1, 2.), vec3(-1.5, .95, 1.), vec3(-1., -.25, 1.), vec3(0., .1, 1.), vec3(1., -.25, 1.), vec3(1.5, .95, 2.), vec3(0., .1, 1.),
        vec3(-1.7, -.2, -2.), vec3(-1.05, .45, 1.), vec3(-.35, .2, 1.), vec3(.1, -.55, 1.), vec3(.8, -.75, 1.), vec3(1.3, -.2, 2.), vec3(1., .4, 1.), vec3(.5, .2, 3.),
        vec3(0., 1.6, -3.), vec3(.35, .35, 1.), vec3(1.3, 0., 2.), vec3(.35, -.35, 1.), vec3(0., -1.3, 2.), vec3(-.35, -.35, 1.), vec3(-1.3, 0., 2.), vec3(-.35, .35, 1.),
        vec3(0., .5, -2.), vec3(.55, 1.1, 1.), vec3(0., 1.7, 2.), vec3(-.55, 1.1, 1.), vec3(0., .5, 1.), vec3(0., -1.5, 3.), vec3(.65, -1.5, 1.), vec3(.65, -1., 1.));
/** Where they stand: x to the right of the pole, y above it, z towards it. */
const vec3 SIGN_PLACES[8] = vec3[8](
        vec3(.4960, .8090, .3153), vec3(.9896, -.0785, .1205), vec3(.4705, -.7821, .4085), vec3(-.3507, -.9363, .0208),
        vec3(-.9306, -.2499, .2675), vec3(-.7398, .6722, -.0292), vec3(.2389, .7724, -.5885), vec3(-.1320, -.8264, -.5474));

// One star after the other lights up, and a line runs to it.
float signs(vec3 q, float open) {
    float v = 0., z = LINE / .13, reached = open * 8.;
    for (int i = 0; i < 8; i++) {
        vec3 n = SIGN_PLACES[i];
        if (dot(q, n) < .93) continue;
        vec3 right = normalize(vec3(n.y, -n.x, 0.));
        vec2 p = vec2(dot(q, right), dot(q, cross(right, n))) / dot(q, n) / .13, before = vec2(0.);
        for (int j = 0; j < 8; j++) {
            vec3 star = SIGNS[i * 8 + j];
            vec2 a = abs(p - star.xy), s = star.xy - before;
            float size = abs(star.z), away = a.x + a.y, arm = max(a.x, a.y);
            if (reached > float(j)) {
                if (away < z * (1. + 1.5 * size)) v = max(v, away < z * 1.5 * size ? 1.02 : .80);
                if (size > 2. && min(a.x, a.y) < z && arm < z * 11.) v = max(v, .86 - arm / z * .04);
            }
            if (star.z > 0.) {
                float l = length(s), x = dot(p - before, s) / l;
                bool drawn = x > z * 6. && x < l * clamp(reached - float(j) + 1., 0., 1.) - z * 6.;
                if (drawn && abs(dot(p - before, vec2(-s.y, s.x)) / l) < z) v = max(v, .80);
            }
            before = star.xy;
        }
    }
    return v;
}

/** Six bright stars that do not turn with the others. */
const vec3 STILL[6] = vec3[6](
        vec3(.5797, .4992, -.6441), vec3(-.8486, .1965, -.4913), vec3(.9279, .0998, .3592),
        vec3(-.3674, .8923, .2624), vec3(-.7301, .3833, .5658), vec3(.2775, .3568, .8920));

float stillStars(vec3 d) {
    float v = 0.;
    for (int i = 0; i < 6; i++) {
        vec3 c = STILL[i];
        if (dot(d, c) < .999) continue;
        vec3 right = normalize(vec3(-c.z, 0., c.x));
        vec2 a = abs(vec2(dot(d, right), dot(d, cross(right, c)))) / .0052;
        float arm = 5. + 1.6 * sin(uAwT * .9 + float(i) * 2.);
        if (a.x + a.y < 1.2) {
            v = 1.05;
        } else if (min(a.x, a.y) < .52 && max(a.x, a.y) < arm) {
            v = max(v, .92 - .40 * max(a.x, a.y) / arm);
        }
    }
    return v;
}

// The ring far out with its twelve stones and the scale of marks round it; y: how far beyond it, open: how much of it is drawn.
float farRing(float th, float y, float open) {
    const float RING = .576;
    if (open <= 0. || abs(y) >= .04 || turned(th) >= open * 3.1416) return 0.;
    float k = th / TAU * 12. + uAwT * .02, x = abs(fract(k) - .5) / 12. * TAU * sin(RING), z = abs(fract(k * 6.) - .5) / 72. * TAU * sin(RING), v = 0.;
    if (abs(y - .0235) < LINE || (y > 0. && y < .0235 && z < LINE)) v = .44;
    y = abs(y);
    if (y < LINE && x > .02) v = max(v, .67);
    if (x + y < .0125) v = max(v, x + y < .006 ? 1. : .80);
    return v;
}

float whiteSky(ivec3 cell) {
    vec3 d = vaultWay((vec2(cell.xy) + .5) / float(VAULT_FACE / 2) - 1., cell.z);
    float dither = dots(cell.xy) - .5, r = clamp(acos(clamp(dot(d, VAULT_SUN), -1., 1.)), .002, 3.139), th = atan(d.x, dot(d, UP));
    float turn = th + uM.y, pull = uM.z, blasting = uM.w;
    // How far the night has opened, how much of it there is here; and what is drawn into the black sun moves inwards and is gone.
    float front = pow(max(0., uM.x), 1.3) * 3.8, here = clamp((front - r) / .6, 0., 1.), rim = ramp(.19, .27, r);
    float drawn = r + pull * .14 * ramp(2.4, .3, r), gone = pull > 0. ? ramp(.3 + 2.6 * pull, 2.4 * pull - .3, r) * min(1., pull * 3.) : 0.;

    float light = level(clamp(cloud(turn, r, pull) * .62, .02, .50) * here * rim, dither, .45);
    float plume = r < 1.05 ? plumes(r, th, here) : 0.;
    if (plume > 0.) light = max(light, level((.12 + .68 * plume) * ramp(.17, .22, r), dither, .5));
    float beyond = drawn - .576;
    light = max(light, farRing(th, beyond, ramp(.576, .576 + .6, front)));
    float arc = arcs(r, turn, here, pull, gone * .8) * ramp(.23, .32, r) * (r > 1.2 ? .92 : 1.) * (.72 + .5 * noise(vec2(r * 11., 3.)));
    arc *= ramp(.020, .030, abs(beyond - .012)) * ramp(2.82, 2.70, r);
    light = max(light, level(max(arc, needles(r, th, here)), 0., 0.));
    if (gone > 0. && r > .2) light = max(light, level(falling(r, turn, pull, gone), 0., 0.));
    light = max(light, signs(fromPole(drawn, turn), clamp((front - r) / .8, 0., 1.)));
    // The edge of the night that is opening.
    float edge = front - r;
    if (edge > 0. && edge < .3 && uM.x < 1.) {
        light = max(light, edge < .006 ? .89 : level(.50 * (1. - edge / .3) * (1. - edge / .3) * rim, dither, .8));
    }
    if (blasting > 0.) light = max(light, level(blast(r, th, blasting) * rim, dither, .4));
    if (front > r + .2) light = max(light, stillStars(d));
    return light;
}

void main() {
    ivec2 texel = ivec2(gl_FragCoord.xy);
    int face = texel.x / VAULT_FACE;
    fragColor = vec4(colorAt(whiteSky(ivec3(texel.x - face * VAULT_FACE, texel.y, face))), 1.);
}
