#ifndef MCUTIL_BEYOND_GLSL
#define MCUTIL_BEYOND_GLSL

#include <mcutil:stage.glsl>
#include <mcutil:noise.glsl>

// What a room opens into. A boss's own include/beyond_….glsl, which includes this one, says what is behind everything, and
// what the air does to things far away:
//
//     vec3 sky(vec3 way);                       the colour in a direction, as on the screen
//     vec4 air(vec3 way, float far, vec3 at);   a colour, and how much of it lies over something at `at`, `far` blocks away
//
// `way` is a direction of length 1, counted like the room: x to the right, y up, z towards the doorway.

#define T Eye.w
const float TAU = 6.2831853;

// Noise all round, without a seam.
float cloud(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3. - 2. * f);
    vec2 a = i.xy + i.z * vec2(37., 17.), b = a + vec2(37., 17.);
    float x = mix(mix(hash(a), hash(a + vec2(1, 0)), f.x), mix(hash(a + vec2(0, 1)), hash(a + vec2(1, 1)), f.x), f.y);
    float y = mix(mix(hash(b), hash(b + vec2(1, 0)), f.x), mix(hash(b + vec2(0, 1)), hash(b + vec2(1, 1)), f.x), f.y);
    return mix(x, y, f.z);
}

float clouds(vec3 p) {
    return cloud(p) * .5 + cloud(p * 2.03 + 7.) * .3 + cloud(p * 4.1 + 3.) * .2;
}

// The direction as a place on a cube around the eye: xy from -1 to 1 on that side, z its number. For things made of squares.
vec3 cube(vec3 way) {
    vec3 a = abs(way);
    if (a.x >= a.y && a.x >= a.z) return vec3(way.zy / a.x, way.x > 0. ? 0. : 1.);
    if (a.y >= a.z) return vec3(way.xz / a.y, way.y > 0. ? 2. : 3.);
    return vec3(way.xy / a.z, way.z > 0. ? 4. : 5.);
}

// The same direction, but in squares of which `many` stand side by side in a quarter turn: a sky as if painted with pixels.
vec3 pixels(vec3 way, float many) {
    vec3 a = abs(way);
    float m = max(a.x, max(a.y, a.z));
    vec3 q = (floor(way / m * many * .5) + .5) / (many * .5);
    return normalize(a.x == m ? vec3(sign(way.x), q.yz) : a.y == m ? vec3(q.x, sign(way.y), q.z) : vec3(q.xy, sign(way.z)));
}

// Square stars, `many` to a side of that cube, of which the part `share` is there; they glimmer.
float stars(vec3 way, float many, float share, float size) {
    vec3 q = cube(way);
    vec2 g = q.xy * many, n = floor(g), f = fract(g) - .5;
    float id = hash(n + q.z * 71.3);
    if (id > share) return 0.;
    vec2 off = vec2(hash(n + 3.1 + q.z), hash(n + 8.7 + q.z)) - .5;
    f -= off * (1. - size);
    float on = step(max(abs(f.x), abs(f.y)), size * .5);
    return on * (.55 + .45 * sin(T * (1. + id / share * 2.) + id * 900.)) * (.4 + .6 * hash(n + 5.5));
}

#endif
