#ifndef MCUTIL_INLAY_GLSL
#define MCUTIL_INLAY_GLSL

#include <mcutil:stage.glsl>
#include <mcutil:noise.glsl>

// Lines let into floor, walls and ceiling of a boss's room, in pixels as large as those of the blocks. A light runs out
// from the middle, over the floor, up the walls and over the ceiling, and leaves them behind. A boss's own file says
//
//     const vec3 ACCENT = …;          the colour of that light, and of the cracks where a wall is about to break
//     Ink inlay(vec2 p, int side) { … }
//
// and includes this file first. p is x and z on FLOOR and CEILING, on LEFT and RIGHT z and the height, on BACK and FRONT
// x and the height. Colours are as on the screen.
//
// Whoever wants the light to run otherwise than evenly in all directions also says, before the include,
//
//     #define RAGGED(p, side) …       how many blocks later (or, less than 0, sooner) it gets to a place

const int FLOOR = 0, CEILING = 1, LEFT = 2, RIGHT = 3, BACK = 4, FRONT = 5;
const float TAU = 6.2831853, PIXEL = 1. / 16.;

struct Ink {
    vec3 metal;  // what is let in, lit like the blocks around it
    float cover; // how much of the block it hides
    vec3 glow;   // what shines by itself
};

uniform sampler2D Lightmap;

layout(location = 0) in vec3 place;
layout(location = 1) in vec2 spot;
layout(location = 2) in vec4 kind;

layout(location = 0) out vec4 fragColor;

Ink inlay(vec2 p, int side);
float line(float d, float wide);
#define T Eye.w
#ifndef RAGGED
#define RAGGED(p, side) (noise((p) * 1.7 + 9.) * .8)
#endif

// ---- putting it together ----

Ink nothing() {
    return Ink(vec3(0.), 0., vec3(0.));
}

// Lays a metal over what is there already, where `on` is 1.
void lay(inout Ink ink, float on, vec3 metal, float cover) {
    ink.metal = mix(ink.metal, metal, on);
    ink.cover = mix(ink.cover, cover, on);
}

void shine(inout Ink ink, float on, vec3 light) {
    ink.glow += light * on;
}

// A line of metal let into a groove: a dark pixel on both sides of it. No two pixels of it are quite alike.
void inset(inout Ink ink, float d, float wide, vec3 metal, vec2 p) {
    lay(ink, line(d, wide + PIXEL * 2.), vec3(.07, .07, .09), .62);
    lay(ink, line(d, wide), metal * (.84 + .32 * hash(floor(p / PIXEL) + 3.)), 1.);
}

// The same for a whole face, `d` being less than 0 inside.
void inset(inout Ink ink, float d, vec3 metal, vec2 p) {
    lay(ink, step(d, PIXEL * 1.01), vec3(.07, .07, .09), .62);
    lay(ink, step(d, 0.), metal * (.84 + .32 * hash(floor(p / PIXEL) + 3.)), 1.);
}

// ---- lines ----

// 1 within half of `wide` from the line that `d` is the distance to.
float line(float d, float wide) {
    return step(abs(d), wide * .5);
}

// Light around such a line, falling off over `wide` in four steps.
float halo(float d, float wide) {
    float k = max(0., 1. - abs(d) / wide);
    return floor(k * k * 4. + .5) / 4.;
}

float ring(vec2 p, float r) {
    return length(p) - r;
}

float seg(vec2 p, vec2 a, vec2 b) {
    vec2 u = p - a, v = b - a;
    return length(u - v * clamp(dot(u, v) / dot(v, v), 0., 1.));
}

float box(vec2 p, vec2 half_) {
    vec2 q = abs(p) - half_;
    return length(max(q, 0.)) + min(max(q.x, q.y), 0.);
}

mat2 turn(float a) {
    float c = cos(a), s = sin(a);
    return mat2(c, -s, s, c);
}

// The angle in turns from 0 to 1, beginning at the doorway's side, and the distance.
vec2 polar(vec2 p) {
    return vec2(fract(atan(p.x, p.y) / TAU + 1.), length(p));
}

// Folds the plane into n equal slices round the middle, each with its axis along +y; z is the number of the slice.
vec3 fold(vec2 p, float n) {
    float a = atan(p.x, p.y), slice = TAU / n, k = floor(a / slice + .5);
    a -= k * slice;
    return vec3(sin(a), cos(a), 0.) * length(p) + vec3(0., 0., mod(k + n, n));
}

// A corner of n sides, r from the middle to a corner.
float ngon(vec2 p, float r, float n) {
    vec3 q = fold(turn(TAU / n * .5) * p, n);
    return q.y - r * cos(TAU / n * .5);
}

// A star of n points, from r at the points to `in_` between them; less than 0 inside.
float star(vec2 p, float r, float in_, float n) {
    vec2 q = fold(p, n).xy;
    q.x = abs(q.x);
    float h = TAU / n * .5;
    vec2 a = vec2(0., r), b = vec2(sin(h), cos(h)) * in_, e = b - a, w = q - a;
    float d = length(w - e * clamp(dot(w, e) / dot(e, e), 0., 1.));
    return e.x * w.y - e.y * w.x > 0. ? d : -d;
}

// ---- signs, five pixels wide and high ----

const int RUNES[16] = int[16](
    0x0476DC4, 0x1151151, 0x0E8C62E, 0x04AFD44, 0x11F2A84, 0x1F0851F, 0x04D5644, 0x0A53E4A,
    0x1F2509F, 0x0421FC4, 0x118FE31, 0x15F5084, 0x04567D5, 0x0EAD6AE, 0x1084211, 0x0477DC4);

// p from the middle of the sign, `size` from side to side; 1 where it is drawn.
float rune(vec2 p, float id, float size) {
    vec2 q = floor((p / size + .5) * 5.);
    if (q.x < 0. || q.y < 0. || q.x > 4. || q.y > 4.) return 0.;
    return float((RUNES[int(mod(id, 16.))] >> int(q.y * 5. + q.x)) & 1);
}

// n signs standing in a circle at r, `size` large, turned round by `turned` turns; the signs differ with `seed`.
float runes(vec2 p, float r, float n, float size, float turned, float seed) {
    vec3 q = fold(turn(-turned * TAU) * p, n);
    return rune(vec2(q.x, q.y - r), floor(hash(vec2(q.z, seed)) * 16.), size);
}

// ---- the room ----

vec2 middle() {
    return vec2(Room.x + Room.z, Room.y + Room.w) * .5;
}

// How far a place on the floor or ceiling is from the nearest wall.
float edge(vec2 p) {
    return min(min(p.x - Room.x, Room.z - p.x), min(p.y - Room.y, Room.w - p.y));
}

// How far a place on a wall is from the nearer end of that wall.
float corner(vec2 p, int side) {
    return side < BACK ? min(p.x - Room.y, Room.w - p.x) : min(p.x - Room.x, Room.z - p.x);
}

// How far the light has to run to get here.
float reach(vec2 p, int side) {
    if (side == FLOOR) return length(p - Front.zw);
    vec2 far = side == LEFT ? vec2(Room.x, p.x) : side == RIGHT ? vec2(Room.z, p.x) : side == BACK ? vec2(p.x, Room.y) : vec2(p.x, Room.w);
    if (side == CEILING) {
        float out_ = edge(p);
        return length(max(abs(p - Front.zw), 1.) + out_) * .8 + State.x + out_;
    }
    return length(far - Front.zw) + p.y;
}

// Two of the scene's numbers mean the same for every boss: a wave of light in the lines, CueB.z blocks from the middle and
// CueB.w strong.
float wave(float far) {
    float d = far - CueB.z;
    return CueB.w * exp(-d * d * (d > 0. ? 6. : .35));
}

vec4 draw(vec2 at, int side) {
    vec2 pixel = floor(at / PIXEL), p = (pixel + .5) * PIXEL;
    float ragged = hash(pixel) * .35 + RAGGED(p, side);
    float far = reach(p, side), past = (T - Front.x) * Front.y - far - ragged;
    if (past < 0.) return vec4(0.);
    Ink ink = inlay(p, side);
    // Bright where the light has just been, then calmer.
    float fresh = exp(-past / Front.y * 1.5);
    float there = State.y * kind.y;
    vec3 lit = texture(Lightmap, kind.zw).rgb;
    float cover = clamp(ink.cover, 0., 1.) * there;
    vec3 c = ink.metal * lit * cover + ink.glow * there * (1. + 2.4 * fresh + 2.5 * wave(far)) + ACCENT * cover * wave(far) * .30;
    // The light itself: a hem of bright pixels.
    float hem = smoothstep(1.1, 0., past) * step(.45, hash(pixel + 7.) + smoothstep(.6, 0., past) * .5);
    c += ACCENT * hem * .55 * there;
    return vec4(c, cover);
}

// Where a wall is about to break: light in the cracks. spot.x runs along the crack, spot.y from -1 to 1 across it.
vec4 crack() {
    float along = floor(spot.x / PIXEL) * PIXEL, k = kind.y;
    float wide = k * (.45 + .55 * noise(vec2(along * 3.1, place.y * .7)));
    float on = step(abs(spot.y), wide);
    float core = step(abs(spot.y), wide * .45);
    return vec4((ACCENT * .8 * on + vec3(.7) * core * k) * k, on * .6);
}

// Where a wall is gone but nobody can pass: a glimmer in the air, only close by.
vec4 pane() {
    float near = 1. - smoothstep(1.2, 3.4, length(place - Eye.xyz));
    if (near <= 0.) return vec4(0.);
    vec2 pixel = floor(spot / PIXEL), f = abs(fract(spot + .5) - .5);
    float net = step(min(f.x, f.y), PIXEL * .5) * step(.35, noise(pixel * .13 + T * .9));
    float spark = step(.985, hash(pixel + floor(T * 5.) * 3.7));
    return vec4(ACCENT * near * State.z * (net * .20 + spark * .4), 0.);
}

void main() {
    if (kind.x > 19.5) {
        fragColor = pane();
        return;
    }
    if (kind.x > 9.5) {
        fragColor = crack();
        return;
    }
    int side = int(kind.x + .5);
    vec2 dx = dFdx(spot), dy = dFdy(spot);
    float covers = max(length(dx), length(dy)) / PIXEL;
    // Farther away a pixel of the screen covers several of these, and single ones would flicker.
    if (covers < .8) {
        fragColor = draw(spot, side);
    } else if (covers < 1.7) {
        fragColor = (draw(spot + dx * .25 + dy * .25, side) + draw(spot - dx * .25 - dy * .25, side)) * .5;
    } else {
        fragColor = (draw(spot + dx * .125 + dy * .375, side) + draw(spot - dx * .125 - dy * .375, side)
                + draw(spot + dx * .375 - dy * .125, side) + draw(spot - dx * .375 + dy * .125, side)) * .25;
    }
}

#endif
