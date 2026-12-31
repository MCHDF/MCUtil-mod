#version 330
#extension GL_ARB_separate_shader_objects : require

// 화염 감시자: a sun wheel of blackened brass that is an eye. Its lids are flames, twelve rods stand round it like the hands of a
// clock, and wheels toothed with fire turn against each other. More eyes sit in the walls and in the ceiling, and all of them
// look at whoever looks at them. The lines are cold at first; what of them burns the scene says.

const vec3 ACCENT = vec3(1., .74, .36);

#include <mcutil:inlay.glsl>

const vec3 BRASS = vec3(.56, .44, .27), SOOTY = vec3(.27, .22, .17), WORN = vec3(.88, .69, .42), COAL = vec3(.055, .045, .045);
const vec3 OCHRE = vec3(.95, .52, .16), BLAZE = vec3(1., .67, .31), WHITE = vec3(1., .85, .62);

// The scene's numbers: how far the fire has come, how bright it is there, how far the eyes are open, how many turns the
// wheels have made, and how brightly the eyes shine.
#define BURNT CueA.x
#define HEAT CueA.y
#define OPEN CueA.z
#define TURNED CueA.w
#define GAZE CueB.x

// Brass that has gone black in the fire, worn bright here and there.
vec3 brass(vec2 p) {
    float worn = noise(p * .9 + 7.) + (hash(floor(p / PIXEL)) - .5) * .30;
    return mix(SOOTY, BRASS, smoothstep(.22, .62, worn)) + (WORN - BRASS) * smoothstep(.72, .86, worn);
}

// 1 where the fire has come already, brighter at its front.
float burning(vec2 p, int side) {
    float past = BURNT - reach(p, side) - noise(p * 1.7 + 9.) * .8;
    return past < 0. ? 0. : HEAT * (1. + .5 * exp(-past * .5));
}

// A smouldering that wanders through the lines.
float smoulder(vec2 p) {
    return .45 + .55 * noise(p * .7 + vec2(T * .35, -T * .25));
}

// A tongue of flame, `high` from its foot on y = 0 to its tip, that bends over to one side; less than 0 inside.
float tongue(vec2 p, float wide, float high, float bend) {
    float u = p.y / high;
    float x = p.x - bend * high * (u * u - .45 * sin(min(u, 1.) * 3.1416) * u), w = wide * (1. - u) * (1. + 1.1 * u);
    return u < 0. || u > 1. ? 9. : abs(x) - w;
}

// A flame of brass: a bright hem, inside it a dim body, and in that a smaller flame that burns brighter.
void flame(inout Ink ink, vec2 q, float wide, float high, float bend, float burn, vec2 p) {
    float d = tongue(q, wide, high, bend), k = clamp(q.y / high, 0., 1.);
    if (d > PIXEL * 2.) return;
    float glow = smoulder(p), in_ = tongue(q, wide * .56, high * .70, bend * .75), core = tongue(q, wide * .26, high * .42, bend * .5);
    lay(ink, step(d, PIXEL), COAL, .80);
    ink.glow *= step(PIXEL, d);
    float hem = step(abs(d + PIXEL * .75), PIXEL * .75);
    lay(ink, hem, brass(p) * 1.25, 1.);
    lay(ink, step(in_, 0.), brass(p) * .9, 1.);
    lay(ink, step(core, 0.), WORN * .9, 1.);
    shine(ink, hem * burn * (.24 + .36 * glow), mix(BLAZE, OCHRE, k));
    shine(ink, step(d, -PIXEL * 2.) * burn * (.03 + .08 * (1. - k) * glow), OCHRE);
    shine(ink, step(in_, 0.) * burn * (.10 + .18 * glow) * (1.1 - k), mix(BLAZE, OCHRE, min(1., k * 1.6)));
    shine(ink, step(core, 0.) * burn * (.10 + .22 * glow), mix(WHITE, BLAZE, min(1., k * 2.2)));
}

// How far an eye is open. In the fight each one blinks now and then, at a time of its own.
float lids(float seed) {
    float since = fract(T / 9. + seed) * 9.;
    return OPEN * (1. - step(60., BURNT) * smoothstep(0., .07, since) * (1. - smoothstep(.12, .26, since)));
}

// An eye, `size` half as long and half as high, and how far it has turned towards something.
void eye(inout Ink ink, vec2 q, vec2 size, vec2 look, float open, float burn, vec2 p) {
    float u = q.x / size.x;
    if (abs(u) >= 1.12) return;
    float lid = size.y * (1. - u * u), steep = sqrt(1. + 4. * size.y * size.y * u * u / size.x / size.x);
    float d = max((abs(q.y) - lid) / steep, abs(q.x) - size.x), gap = (abs(q.y) - lid * open) / steep;
    lay(ink, step(d, 0.), COAL, .92);
    // Lids, with a fold in them.
    if (d < 0. && gap > 0.) {
        lay(ink, 1., brass(p) * .62, 1.);
        lay(ink, max(line(abs(q.y) - lid * .55, PIXEL), line(gap, PIXEL * 1.5)), COAL, .9);
    }
    if (d < 0. && gap < 0.) {
        vec2 i = q - look;
        float round_ = size.y * .93, r = length(i) / round_, a = atan(i.x, i.y);
        // The iris: threads of fire that run together towards the pupil.
        float thread = noise(vec2(a * 9., r * 2.6 - T * .10)) * .6 + hash(vec2(floor(a * 24.), 3.)) * .4;
        if (r < 1.) {
            lay(ink, 1., mix(BRASS, SOOTY, r) * .8, 1.);
            float heat = (1. - .75 * r) * (.35 + .75 * thread) * step(r, .93);
            shine(ink, heat * GAZE, mix(WHITE, OCHRE, smoothstep(.15, .85, r)));
            shine(ink, line(r - .96, PIXEL * 2. / round_) * .5 * GAZE, OCHRE);
        }
        float slit = abs(i.x) - .27 * round_ * (1. - i.y * i.y / round_ / round_ / .77);
        if (slit < PIXEL) {
            ink.glow = vec3(0.);
            lay(ink, 1., vec3(.02), 1.);
            shine(ink, step(0., slit) * GAZE, WHITE * .8);
        }
    }
    inset(ink, d, PIXEL * (size.y > 1.5 ? 3. : 1.5), brass(p) * 1.25, p);
    shine(ink, halo(d, .22) * step(0., d) * (.22 * burn + .35 * open * GAZE), BLAZE);
}

// Which way the camera is from a place in the room, along two directions of the face that place is in; 1 at most.
vec2 watch(vec3 from, vec3 right, vec3 up) {
    vec3 way = Eye.xyz - from;
    vec2 q = vec2(dot(way, right), dot(way, up));
    return floor(q / max(length(way), 3.) / PIXEL + .5) * PIXEL;
}

Ink onFloor(vec2 p) {
    Ink ink = nothing();
    vec2 a = polar(p), m = p - middle(), wall = vec2(min(p.x - Room.x, Room.z - p.x), min(p.y - Room.y, Room.w - p.y));
    float r = a.y, out_ = min(wall.x, wall.y), burn = burning(p, FLOOR);

    // The eye, its lids lined with flames instead of lashes.
    if (r < 4.6) {
        lay(ink, 1., COAL, .55);
        vec2 size = vec2(4.15, 2.20);
        for (int i = 0; i < 2; i++) {
            float n = 30., k = floor(a.x * n + float(i) * .5 + .5) - float(i) * .5, way = k / n * TAU;
            // How far it is from the middle to the lid that way.
            float s = sin(way) * size.y / size.x, c = abs(cos(way)), foot = 2. * size.y / (c + sqrt(c * c + 4. * s * s));
            vec2 q = turn(-way) * p;
            float high = (4.46 - foot) * (i == 0 ? .96 : .58) * (.86 + .16 * noise(vec2(k * 3.7, T * .55))) + .14;
            flame(ink, vec2(q.x, q.y - foot + .12), .06 + foot * (i == 0 ? .075 : .055), high, abs(sin(way)) < .01 ? 0. : .30 * sign(sin(way) * cos(way)), burn, p);
        }
        eye(ink, p, size, watch(vec3(0.), vec3(1., 0., 0.), vec3(0., 0., 1.)) * vec2(1.35, .45), lids(.35), burn, p);
    }

    // The clock: a ring with ticks, and the twelve rods round it.
    inset(ink, r - 4.62, .19, brass(p) * 1.15, p);
    shine(ink, halo(r - 4.62, .30) * burn * .16, BLAZE);
    if (r > 4.7 && r < 7.) {
        vec3 tick = fold(p, 60.);
        if (r < 4.98) lay(ink, line(tick.x, PIXEL), WORN * .9, 1.);
        vec3 q = fold(turn(-TURNED * TAU) * p, 12.);
        float d = box(vec2(q.x, q.y - 5.88), vec2(.20, .78));
        // A line on which they are strung.
        inset(ink, max(abs(r - 5.88), .30 - d), PIXEL, brass(p) * 1.2, p);
        if (d < PIXEL * 6.) {
            inset(ink, d, brass(p + q.z) * 1.3, p);
            float up = clamp((q.y - 5.1) / 1.56, 0., 1.);
            // Bright at the outer end, as a blaze's rods are.
            lay(ink, step(d, 0.) * step(q.x, 0.), mix(BRASS, WORN, up) * 1.15, .8);
            float hour = max(0., 1. - abs(mod(q.z - T * .5 + 6., 12.) - 6.));
            shine(ink, step(d, 0.) * burn * (.10 + .35 * up * up + .45 * hour), mix(OCHRE, WHITE, up));
            shine(ink, halo(d, .34) * step(0., d) * burn * (.16 + .3 * hour), BLAZE);
            lay(ink, step(d, 0.) * max(line(q.y - 5.42, PIXEL * 2.), line(q.y - 6.34, PIXEL * 2.)), COAL, .9);
        }
    }

    // The wheel of fire, which turns against it.
    inset(ink, r - 7.05, .25, brass(p) * 1.1, p);
    inset(ink, r - 6.82, PIXEL, WORN * .8, p);
    shine(ink, halo(r - 7.05, .32) * burn * .18, BLAZE);
    if (r > 7.1 && r < 8.9 && out_ > .4) {
        vec2 q = turn(TURNED * TAU) * p;
        for (int i = 0; i < 2; i++) {
            vec3 f = fold(turn(float(i) * TAU / 48.) * q, 24.);
            float high = (i == 0 ? 1.55 : .90) * (.88 + .20 * noise(vec2(f.z * 3.1, T * .5)));
            vec2 w = vec2(f.x, f.y - 7.12);
            flame(ink, w, i == 0 ? .50 : .30, high, .42, burn, p);
        }
    }

    // A small eye in every corner, a sun round it.
    vec2 c = wall - 2.30;
    if (length(c) < 1.75) {
        vec2 s = sign(m), q = -s * c, at = p - q; // from its middle, and where that is in the room
        float d = star(q, 1.62, .98, 12.);
        inset(ink, d, brass(p), p);
        lay(ink, step(d, -PIXEL * 1.5), COAL, .7);
        shine(ink, (line(d + PIXEL * .5, PIXEL) * .45 + step(d, -PIXEL * 1.5) * .10) * burn, BLAZE);
        lay(ink, step(length(q), .98), COAL, .95);
        ink.glow *= step(.98, length(q));
        inset(ink, length(q) - .98, .125, brass(p) * 1.2, p);
        eye(ink, q, vec2(.84, .46), watch(vec3(at.x, 0., at.y), vec3(1., 0., 0.), vec3(0., 0., 1.)) * vec2(.28, .10), lids(hash(s)), burn, p);
    }

    // Along the walls a band with rivets.
    inset(ink, out_ - 1.02, .125, brass(p + 3.), p);
    inset(ink, out_ - .12, .125, brass(p + 3.), p);
    if (out_ < .95 && out_ > .2) {
        float along = wall.x < wall.y ? m.y : m.x;
        vec2 q = vec2(abs(fract(along) - .5), out_ - .57);
        float d = q.x + abs(q.y) - .24;
        inset(ink, d, brass(p) * 1.2, p);
        shine(ink, step(d, -.12) * burn * (.25 + .5 * smoulder(p)), BLAZE);
        shine(ink, line(q.y, PIXEL) * step(.24, q.x) * burn * .25, OCHRE);
    }
    return ink;
}

// Tongues of flame that rise from the floor, and over them, between the pillars, eyes.
Ink onWall(vec2 p, int side) {
    Ink ink = nothing();
    float burn = burning(p, side);
    if (p.y < 3.) {
        for (int i = 0; i < 2; i++) {
            float wide = 1.5, k = floor(p.x / wide + (i == 0 ? .5 : 0.)), x = (k + (i == 0 ? 0. : .5)) * wide;
            float seed = hash(vec2(k, float(side) + float(i) * 7.)), high = i == 0 ? 1.60 + seed * 1.15 : .75 + seed * .55;
            high *= .90 + .12 * noise(vec2(k * 2.3, T * .6));
            flame(ink, vec2(p.x - x, p.y - .02), i == 0 ? .58 : .40, high, seed > .5 ? .24 : -.24, burn, p);
        }
        return ink;
    }
    // So high that the cracks the scene draws up the walls end under them.
    float bay = fract(p.x / 5.) * 5. - 2.5, mid = p.x - bay, high = min(5.25, State.x - 1.5);
    if (corner(vec2(mid, 0.), side) > 1.6) {
        vec2 q = vec2(bay, p.y - high), at = vec2(mid, high);
        vec3 from = side == LEFT ? vec3(Room.x, at.y, at.x) : side == RIGHT ? vec3(Room.z, at.y, at.x) : side == BACK ? vec3(at.x, at.y, Room.y) : vec3(at.x, at.y, Room.w);
        eye(ink, q, vec2(1.15, .56), watch(from, side < BACK ? vec3(0., 0., 1.) : vec3(1., 0., 0.), vec3(0., 1., 0.)) * vec2(.46, .16), lids(hash(vec2(mid, float(side)))), burn, p);
        // Three rays over it and three under it.
        float a = atan(q.x, abs(q.y)), k = clamp(floor(a / .42 + .5), -1., 1.);
        vec2 ray = turn(-k * .42) * vec2(q.x, abs(q.y));
        float d = max(abs(ray.x) - .05, abs(ray.y - .92) - (k == 0. ? .20 : .13));
        inset(ink, d, brass(p) * 1.2, p);
        shine(ink, step(d, 0.) * burn * .35, BLAZE);
    }
    return ink;
}

// A sun, straight rays and wavy ones by turns, round an eye whose pupil is the lamp in the middle.
Ink onCeiling(vec2 p) {
    Ink ink = nothing();
    float r = length(p), burn = burning(p, CEILING);
    if (r > 7.6 || edge(p) < .3) return ink;
    if (r > 2.9) {
        vec3 f = fold(turn(TURNED * TAU) * p, 24.);
        bool wavy = mod(f.z, 2.) > .5;
        float k = (r - 3.) / (wavy ? 4.4 : 3.2), x = f.x - (wavy ? .16 * sin(r * 3.2) * (1. - k * .5) : 0.);
        float d = k < 0. || k > 1. ? 9. : abs(x) - .26 * (1. - k) - PIXEL * .5;
        inset(ink, d, brass(p) * (x < 0. ? 1.25 : .8), p);
        shine(ink, step(d, 0.) * burn * (.06 + .22 * (1. - k) + .5 * smoothstep(.75, 1., fract(r * .12 - T * .12 + f.z * .5))), mix(BLAZE, OCHRE, k));
    }
    inset(ink, r - 2.85, .19, brass(p) * 1.2, p);
    inset(ink, r - 2.55, PIXEL, WORN * .8, p);
    shine(ink, halo(r - 2.85, .3) * burn * .22, BLAZE);
    if (r < 2.5) eye(ink, p, vec2(2.35, 1.25), vec2(0.), lids(.8), burn, p);
    return ink;
}

Ink inlay(vec2 p, int side) {
    if (side == FLOOR) return onFloor(p);
    if (side == CEILING) return onCeiling(p);
    return onWall(p, side);
}
