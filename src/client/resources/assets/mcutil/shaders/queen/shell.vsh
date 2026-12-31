#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:queen.glsl>

// The room of 공허의 여왕 as it opens like a puzzle box, and what floats around it. What a corner belongs to: 0 stays; 1 wall; 2 ceiling;
// 3 hall; 4 floats above a pillar; 5 and 6 back and front of a far cube; 7 the key; 8 the edge that one cannot pass; 9 and 10 back and
// front of an hour round the black sun. Twenty times the number of the slab is added to it for the far cubes that turn in slabs.

layout(location = 0) in vec3 Position;
layout(location = 1) in vec3 Normal;
layout(location = 2) in vec3 Glyph;  // the place on the sheet, and which light draws it (see shell.fsh)
layout(location = 3) in vec4 Spot;   // the place on its face, and how large that is, in sixteenths of a block
layout(location = 4) in vec4 Piece;  // the middle of its piece, and what it belongs to
layout(location = 5) in vec4 Motion; // where a piece goes and when, or how a cube turns

layout(location = 0) out vec3 place;
layout(location = 1) out vec3 normal;
layout(location = 2) out vec3 glyph;
layout(location = 3) out vec4 spot;
layout(location = 4) flat out int what;
layout(location = 5) out float grown; // how far the light has drawn a far cube or an hour

const vec3 X = vec3(1., 0., 0.);
const vec3 Y = vec3(0., 1., 0.);

// A number of a piece, 0 to 1.
float random(vec3 c, float seed) {
    vec2 p = fract((c.xz + c.y * 3.17 + seed) * vec2(.12334, .45621));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

// Turns q round an axis.
vec3 roll(vec3 q, vec3 axis, float angle) {
    float c = cos(angle), s = sin(angle);
    return q * c + cross(axis, q) * s + axis * dot(axis, q) * (1. - c);
}

float ease(float x) {
    x = clamp(x, 0., 1.);
    return x * x * (3. - 2. * x);
}

// All that follow set place and normal; h: the numbers of the piece. They give false where nothing is left of it.

// A piece of a wall, of the ceiling or of the hall. First it moves like the piece of a lock, a step out and a step aside; then it is free.
bool comeLoose(vec4 h) {
    float q = uOpen - Motion.w;
    if (q <= 0.) return true;
    vec3 c = Piece.xyz, away = Motion.xyz, side = what == 1 ? vec3(0., h.z > .45 ? 1. : -1., 0.) : Y;
    float first = ease(q / .26), second = ease((q - .36) / .42), f = max(0., q - .80);
    vec3 go = away * ((what == 2 ? .55 : .28 + .62 * h.x) * first + (what == 2 ? 1.6 + 2.2 * h.y : .5 * h.y) * second)
            + side * (.25 + 1.1 * h.y) * second * (what == 2 ? .5 : 1.);
    bool stays = what != 3 && h.w > .80;
    float angle = (stays ? (1. - exp(-f * .5)) * 2.4 + f * .035 : f * f * .34) * (h.x < .5 ? -1. : 1.) * (.4 + h.y) * (1. - uCalm * .8);
    vec3 axis = normalize(h.xyz - .5 + .001), l = Position - c;
    if (stays) {
        // It comes to rest somewhere round the room and drifts there.
        float to = atan(c.x - 9.5, 9.5 - c.z) + (h.x - .5) * 1.1, far_ = 17. + 12. * h.y;
        to = (to < 0. ? -1. : 1.) * max(abs(to), .55 + .3 * h.z);
        go = mix(go, vec3(9.5 + sin(to) * far_, h.z * 17. - 4., 9.5 - cos(to) * far_) - c, 1. - exp(-f * (.35 + .3 * h.x)));
        go += vec3(cos(uT * .10 + h.x * 9.), sin(uT * .17 + h.y * 9.), sin(uT * .12 + h.z * 9.)) * .7 * min(1., f * .3);
    } else {
        // It flies off, grows long and thin, and is gone.
        go += (away * (.85 + .3 * h.x) + vec3(h.y - .5, (h.z - .32) * 1.1, h.w * 2. - 1.) * .75) * (f * (1.1 + 1.5 * h.x) + f * f * (1.3 + 1.6 * h.y));
        float t = .35 + h.z * .9, thin = ease((f - t) / .9), left = 1. - ease((f - t - .8) / 1.1);
        if (left <= .004) return false;
        l *= vec3(mix(1., .10, thin), mix(1., 1.9, thin), mix(1., .10, thin)) * left;
    }
    place = c + go + roll(l, axis, angle);
    normal = roll(Normal, axis, angle);
    return true;
}

// A block of a pillar that floats above it.
void hover(vec4 h) {
    vec3 c = Piece.xyz;
    float a = ease(max(0., uOpen - Motion.w) / 1.6), angle = a * (Motion.x + uT * Motion.y * (1. - uCalm));
    place = c + roll(Position - c, Y, angle) + vec3(0., a * (Motion.z + sin(uT * .8 + h.x * 20. + c.y) * .06), 0.);
    normal = roll(Normal, Y, angle);
}

// A far cube: it leans and turns; its slabs, if it has any, turn by a quarter now and then.
bool turnFar(int slab, vec4 h) {
    vec3 c = Piece.xyz, lean = normalize(vec3(cos(Motion.y), 0., sin(Motion.y)));
    float angle = Motion.w + uT * Motion.z * (1. - uCalm * .7);
    if (slab > 0) {
        float k = uT / (9. + 5. * h.y) + h.x * 7. + float(slab) * .31;
        angle += (floor(k) + ease(fract(k) * 7.)) * 1.5708 * (slab == 2 ? -1. : 1.);
    }
    place = roll(roll(Position - c, Y, angle), lean, Motion.x) + (c + vec3(0., sin(uT * .21 + h.z * 20.) * .7, 0.));
    normal = roll(roll(Normal, Y, angle), lean, Motion.x);
    if (uFar.w != 0.) {
        float round_ = uFar.w * (.6 + .8 * h.y) * (h.x < .5 ? -1. : 1.);
        vec3 m = vec3(9.5, 0., 9.5);
        place = roll(place - m, Y, round_) + m;
        normal = roll(normal, Y, round_);
    }
    grown = uFar.x * 1.6 - h.w * .55;
    return grown > 0.;
}

// Twelve hours round the black sun, as far away as it is wherever one stands; they move on by one now and then, as the hand of a clock does.
bool strike() {
    vec3 c = Piece.xyz, to = normalize(vec3(0., .27, -1.));
    float tick = uT / 5.2, angle = -(floor(tick) + ease(fract(tick) * 9.)) * .5236, near = ease(uFar.z * 2.2 - Motion.x * .10);
    place = c + roll(Position - c, to, angle) * mix(1.7, 1., near) + to * (1. - near) * 22. + uEye - vec3(9.5, 1.6, 9.5);
    normal = roll(Normal, to, angle);
    grown = uFar.z * 2.6 - Motion.x * .10 - .15;
    return near > 0.;
}

bool turnKey() {
    place = uKey.xyz + roll(roll(Position, X, uKeyTurn.y), Y, uKeyTurn.x) * uKey.w;
    normal = roll(roll(Normal, X, uKeyTurn.y), Y, uKeyTurn.x);
    return uKey.w > 0.;
}

void main() {
    int code = int(Piece.w + .5), slab = code / 20;
    vec4 h = vec4(random(Piece.xyz, 1.), random(Piece.xyz, 5.), random(Piece.xyz, 9.), random(Piece.xyz, 13.));
    what = code - slab * 20;
    place = Position;
    normal = Normal;
    glyph = Glyph;
    spot = Spot;
    grown = 1.;
    bool there = true;
    if (what >= 1 && what <= 3) {
        there = comeLoose(h);
    } else if (what == 4) {
        hover(h);
    } else if (what == 5 || what == 6) {
        there = turnFar(slab, h);
    } else if (what == 7) {
        there = turnKey();
    } else if (what == 8) {
        there = uFar.y > 0.;
    } else if (what >= 9) {
        there = strike();
    }
    // The back of a cube is seen where it faces away, everything else where it faces whoever looks, and the edge of the field from both sides.
    float facing = dot(normal, uEye - place);
    if (what == 5 || what == 9 ? facing > 0. : facing < 0. && what != 8) there = false;
    gl_Position = there ? uVP * vec4(place, 1.) : vec4(0., 0., -2., 1.);
}
