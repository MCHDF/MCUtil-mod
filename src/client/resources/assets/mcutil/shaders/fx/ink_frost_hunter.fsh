#version 330
#extension GL_ARB_separate_shader_objects : require

// 서리 사냥꾼: one crystal of snow as large as the room, silver on black ice, and through it an arrow that points at the
// doorway. Ferns of frost creep in from the walls and climb them; under the ceiling stands the hunter of the winter's sky.

const vec3 ACCENT = vec3(.62, .86, 1.);

// The light leaves the burst ice along the arrow, and from the middle the crystal grows as crystals do: its arms first.
#define RAGGED(p, side) grown(p, side)
float grown(vec2 p, int side);

#include <mcutil:inlay.glsl>

// The ice of the crystal is grey as a frozen lake at night. Blue is the ice that the fight lays on the floor to hurt.
const vec3 SILVER = vec3(.88, .93, 1.), STEEL = vec3(.46, .50, .58), NIGHT = vec3(.12, .125, .18), DEEP = vec3(.25, .28, .36), COLD = vec3(.36, .70, 1.);

// How far the arms of the crystal reach, where their twigs begin, how far these are apart and how long each of them is.
const float LONG = 8.45, FIRST = 2.05, APART = 1.24;
const float TWIG[5] = float[5](1.00, 2.10, 2.45, 1.95, 1.00);

float grown(vec2 p, int side) {
    float rough = noise(p * 1.9 + 9.) * .9;
    if (side != FLOOR) return rough;
    vec3 q = fold(turn(TAU / 12.) * p, 6.);
    float arms = 2.2 + length(p) * .85 + abs(q.x) * 1.5, here = length(p - Front.zw);
    float arrow = abs(p.x) * 3. + (p.y > Front.w ? .2 : 1.) * abs(p.y - Front.w);
    return min(min(arms, arrow), here * 1.7 + .4) - here + rough;
}

// Clear dark ice that lies on top of all that has been drawn, with a dark rim; `facet` says how the light falls on it.
void plate(inout Ink ink, float d, float facet, vec2 p) {
    float on = step(d, 0.), in_ = step(d, -PIXEL * 1.4);
    ink.glow *= 1. - on;
    lay(ink, on, NIGHT * .8, .95);
    lay(ink, in_, DEEP * facet * (.86 + .28 * noise(p * 2.3 + 2.)), .95);
    shine(ink, in_, vec3(.012, .015, .028) * facet);
}

// A crystal small enough to be drawn with a few lines, r from its middle to its tips.
float flake(vec2 p, float r) {
    vec2 q = fold(p, 6.).xy;
    q.x = abs(q.x);
    float d = seg(q, vec2(0.), vec2(0., r));
    d = min(d, seg(q, vec2(0., r * .42), vec2(.2944, .59) * r));
    return min(d, seg(q, vec2(0., r * .70), vec2(.1732, .80) * r));
}

// ---- ferns of frost ----

// A frond that stands on y = 0, `high` up and bent to one side: the distance to its stem, and to its leaves.
vec2 frond(vec2 p, float high, float bend) {
    if (p.y < 0. || p.y > high) return vec2(9.);
    float u = p.y / high, x = p.x - bend * high * u * u, s = abs(x), gap = .44;
    // Its leaves curl up towards their ends.
    float f = p.y - s * (.35 + .45 * s) - .10, j = floor(f / gap + .5) * gap, wide = min(.40 * (high - j) + .03, .30 + .9 * j);
    return vec2(s, j < -.01 || s > wide ? 9. : abs(f - j) * .90);
}

// Fronds side by side along a wall, `at` along it and up it, up to `high`.
void ferns(inout Ink ink, vec2 at, float high, float seed) {
    if (at.y > high) return;
    float k = floor(at.x / 1.35);
    vec2 best = vec2(9.);
    for (int i = -1; i <= 1; i++) {
        float n = k + float(i), one = high * (.35 + .65 * hash(vec2(n, seed)));
        vec2 d = frond(at - vec2((n + .5 + .6 * (hash(vec2(seed, n)) - .5)) * 1.35, 0.), one, (hash(vec2(n + 5., seed)) - .5) * .9);
        if (min(d.x, d.y) < min(best.x, best.y)) best = d;
    }
    float run = smoothstep(.72, 1., fract(at.y * .22 - T * .09 + hash(vec2(k, seed))));
    lay(ink, step(min(best.x - .06, best.y), PIXEL * 2.), DEEP * .55, .88);
    lay(ink, line(best.y, PIXEL * 1.3), mix(STEEL, SILVER, .7), 1.);
    lay(ink, line(best.x, PIXEL * 2.), SILVER, 1.);
    shine(ink, line(best.x, PIXEL * 2.) * (.12 + .60 * run) + line(best.y, PIXEL * 1.3) * (.05 + .40 * run), COLD);
}

// ---- the crystal ----

struct Crystal {
    float arm, twig, fine; // the distance to its arms, to what grows out of them, and to what grows out of that
    float knot, body;      // to the plates at the ends of the twigs, and to the ice all of it is made of
    float facet;           // how bright that ice is: every twig has a side towards the light
};

// q in one sixth of the plane, its arm along +y, x not less than 0.
Crystal crystal(vec2 q) {
    float arm = length(vec2(q.x, max(0., q.y - LONG)));
    Crystal c = Crystal(arm, 9., 9., 9., arm - mix(.44, .24, q.y / LONG), 1.);
    float n = floor((q.y - q.x * .577 - FIRST) / APART);
    for (int i = 0; i < 2; i++) {
        float k = n + float(i);
        if (k < -.5 || k > 4.5) continue;
        float long_ = TWIG[int(k + .5)];
        vec2 v = q - vec2(0., FIRST + k * APART);
        float u = v.x * .866 + v.y * .5, s = v.y * .866 - v.x * .5, side = s;
        s = abs(s);
        float twig = length(vec2(s, u - clamp(u, 0., long_)));
        if (twig < c.twig) c.facet = side > 0. ? 1.25 : .74;
        c.twig = min(c.twig, twig);
        c.knot = min(c.knot, max(abs(u - long_) * .866 + s * .5, s) - .16);
        // Feathers on both sides of it, shorter and shorter.
        float f = u - s * .577, j = clamp(floor(f / .5 + .5), 1., max(1., floor(long_ / .5 - .4))) * .5;
        float e = s * .866 + (u - j) * .5, across = s * .5 - (u - j) * .866, fine = length(vec2(across, e - clamp(e, 0., min(.44, .12 + .36 * (long_ - j)))));
        c.fine = min(c.fine, fine);
        c.body = min(c.body, min(twig - .19, fine - .25));
    }
    c.body = min(c.body, c.knot - .12);
    return c;
}

void snow(inout Ink ink, vec2 p) {
    vec3 f = fold(turn(TAU / 12.) * p, 6.);
    vec2 q = vec2(abs(f.x), f.y);
    float r = length(p);
    if (r > 9.3) return;
    Crystal c = crystal(q);
    float arm = mix(.30, .14, q.y / LONG), tip = max(q.x * .866 + abs(q.y - LONG) * .5, abs(q.y - LONG)) - .36;
    plate(ink, min(c.body, tip - .12), c.facet, p);
    // Light that runs out through it, through one arm after the other.
    float run = smoothstep(.72, 1., fract((q.y + q.x) * .085 - T * .11 + mod(f.z * 2., 6.) / 6.));
    lay(ink, line(c.fine, PIXEL * 1.5), mix(STEEL, SILVER, .50), 1.);
    lay(ink, line(c.twig, .125) * step(.12, q.x), SILVER * (.86 + .28 * hash(floor(p / PIXEL))), 1.);
    lay(ink, step(c.knot, 0.), SILVER, 1.);
    lay(ink, step(tip, 0.), STEEL * .8, 1.);
    lay(ink, line(tip + PIXEL * .5, PIXEL), SILVER, 1.);
    lay(ink, line(c.arm - arm + .02, PIXEL * 1.5) * step(q.y, LONG), SILVER, 1.);
    float spine = line(q.x, PIXEL * 2.) * step(q.y, LONG);
    lay(ink, spine, SILVER * .9, 1.);
    shine(ink, spine * (.20 + .80 * run), COLD);
    shine(ink, line(c.twig, .125) * (.15 + .55 * run) + step(c.knot, 0.) * (.25 + .6 * run), COLD);
    shine(ink, step(tip, -PIXEL) * (.22 + .5 * run), COLD);
    shine(ink, line(c.fine, PIXEL * 1.5) * (.06 + .35 * run), COLD);
}

// The arrow, from its feathers at the back to its head before the doorway. It goes through under the crystal's middle.
void arrow(inout Ink ink, vec2 p) {
    float x = abs(p.x), z = p.y;
    if (x > 1.1 || abs(z) > 8.9) return;
    // How the shot runs along it.
    float d = z - CueA.x, shot = CueA.y * (d > 0. ? exp(-d * d * 3.) : .35 + .65 * exp(d * .45));
    if (abs(z) < 7.4) {
        inset(ink, x - .13, SILVER * (p.x < 0. ? .92 : .60), p);
        float band = min(abs(abs(z) - 5.75), min(abs(z + 2.9), abs(z - 3.3)));
        lay(ink, step(x, .13) * step(band, .26) * step(.5, fract(z * 4.)), NIGHT, 1.);
        shine(ink, line(p.x, PIXEL * 2.) * (.10 + .30 * smoothstep(.85, 1., fract(z * .05 - T * .16)) + 1.1 * shot), COLD);
    }
    // A broad head with its bright and its dark side.
    float head = max((x - .84 * (8.45 - z) / 2.45) * .946, (6.65 - .74 * x - z) * .80);
    if (z > 5.6) {
        lay(ink, step(head, .14), NIGHT, .9);
        lay(ink, step(head, 0.), p.x < 0. ? SILVER : STEEL * .85, 1.);
        lay(ink, line(head + PIXEL, PIXEL * 1.3), SILVER, 1.);
        float etched = line(max((x - .84 * (7.95 - z) / 2.45) * .946, (6.95 - .74 * x - z) * .80), PIXEL);
        lay(ink, etched, NIGHT * 2., 1.);
        shine(ink, etched * (.55 + .8 * shot), COLD);
        shine(ink, halo(max(head, 0.), .34) * step(0., head) * (.16 + .7 * shot) + step(head, 0.) * .35 * shot, COLD);
    }
    // Its feathers, every barb of them.
    if (z < -5.6) {
        float s = z + 6.05 + x * 1.15, vane = max(max(abs(s + .95) - .98, x - .62), .13 - x);
        lay(ink, step(vane, .10), NIGHT, .9);
        lay(ink, step(vane, 0.) * step(.34, fract(s * 4.)), mix(SILVER, STEEL, step(0., p.x) * .7), 1.);
        shine(ink, step(vane, 0.) * step(.34, fract(s * 4.)) * (.05 + .45 * shot), COLD);
    }
}

Ink onFloor(vec2 p) {
    Ink ink = nothing();
    float out_ = edge(p);

    // Flakes that lie about where the crystal has left the snow white.
    vec2 k = floor(p / 1.9), h = vec2(hash(k), hash(k + 31.)), at = (k + .5 + (h - .5) * .46) * 1.9;
    float big = .30 + .20 * hash(k + 11.);
    if (length(at) > 3.4 && edge(at) > 2. && abs(at.x) > 1.5) {
        vec2 q = fold(h.x < .5 ? p - at : (p - at).yx, 6.).xy;
        float branch = line(abs(q.x) - (q.y - big * .55) * .8, PIXEL * 1.4) * step(big * .55, q.y) * step(q.y, big * .8);
        lay(ink, max(line(q.x, PIXEL * 1.1) * step(q.y, big), branch), STEEL * .72, .9);
    }

    // Frost along the walls, half a flake beside another.
    vec2 m = p - middle(), size = vec2(Room.z - Room.x, Room.w - Room.y) * .5, c = size - abs(m);
    bool side = c.x < c.y;
    float along = side ? p.y : p.x, seed = side ? 3. + sign(m.x) : 7. + sign(m.y);
    vec2 w = vec2((fract((along - (side ? middle().y : middle().x)) / 1.9 + .5) - .5) * 1.9, out_);
    if (out_ < 1.1) {
        float d = min(flake(w, .92), length(vec2(abs(w.x) - .95, max(out_ - .34, 0.))));
        lay(ink, step(d, PIXEL * 2.6), DEEP * .55, .94);
        lay(ink, line(d, PIXEL * 1.6), SILVER, 1.);
        lay(ink, line(out_ - .10, PIXEL * 2.), STEEL, 1.);
        shine(ink, line(d, PIXEL * 1.6) * (.06 + .45 * smoothstep(.75, 1., fract(along * .06 + seed * .13 - T * .08))), COLD);
    }
    // Out of every corner grows an arm of another crystal.
    vec2 v = vec2(abs(c.x - c.y), c.x + c.y) * .7071;
    if (v.y < 5.1 && v.x < 2.2) {
        const float SMALL = .56;
        Crystal b = crystal(v / SMALL);
        float d = (min(b.body, b.twig - .26) - .06) * SMALL, run = smoothstep(.75, 1., fract(v.y * .12 - T * .10 + dot(sign(m), vec2(.23, .46))));
        plate(ink, d, b.facet, p);
        lay(ink, line(b.twig * SMALL, PIXEL * 1.5), mix(STEEL, SILVER, .8), 1.);
        lay(ink, step(b.knot * SMALL, 0.), SILVER, 1.);
        lay(ink, line(v.x, .125) * step(v.y, LONG * SMALL), SILVER, 1.);
        shine(ink, line(v.x, .125) * step(v.y, LONG * SMALL) * (.15 + .7 * run) + line(b.twig * SMALL, PIXEL * 1.5) * .4 * run, COLD);
    }

    arrow(ink, p);
    snow(ink, p);

    // The plate the arms have grown out of, cut like a jewel.
    vec3 f = fold(turn(TAU / 12.) * p, 6.);
    vec2 q = vec2(abs(f.x), f.y);
    float hex = q.x * .5 + q.y * .866 - 1.88;
    plate(ink, hex - .10, mod(f.z, 2.) < .5 ? 1.15 : .80, p);
    if (hex < .1) {
        float inner = q.y - 1.22;
        lay(ink, step(hex, -.14) * step(0., inner) * step(.5, fract((q.y - q.x * .577) * 4.)), STEEL * .70, 1.);
        lay(ink, step(inner, 0.) * step(0., f.x), STEEL * .62, 1.);
        inset(ink, hex, .125, SILVER, p);
        inset(ink, hex + .17, PIXEL, STEEL, p);
        inset(ink, inner, PIXEL * 1.6, SILVER, p);
        lay(ink, line(q.x, PIXEL * 1.6), SILVER, 1.);
        shine(ink, line(q.x, PIXEL * 1.6) * .20 + halo(hex, .22) * .22, COLD);
        float heart = star(turn(TAU / 12.) * p, .78, .30, 6.);
        inset(ink, heart, f.x > 0. ? SILVER : STEEL, p);
        shine(ink, step(heart, 0.) * .20 + halo(max(heart, 0.), .2) * .15, COLD);
    }
    return ink;
}

Ink onWall(vec2 p, int side) {
    Ink ink = nothing();
    ferns(ink, p, 1.9 + 2.6 * noise(vec2(p.x * .33 + float(side) * 7., 2.)), 11. + float(side));
    // Round the star of ice that its arrow leaves above the doorway the wall has cracked.
    if (side == FRONT && CueB.y > 0.) {
        vec2 l = p - vec2(0., CueB.x);
        float r = length(l), hex = ngon(turn(TAU / 12.) * l, 2.02 * CueB.y, 6.);
        if (r < 3.2) {
            vec3 ray = fold(l + .10 * (noise(l * 3.) - .5), 18.);
            float d = r > 1.75 && r < (1.9 + 1.2 * hash(vec2(ray.z, 5.))) * CueB.y ? ray.x : 9.;
            inset(ink, d, PIXEL * 1.5, SILVER, p);
            inset(ink, hex, PIXEL * 2., SILVER, p);
            shine(ink, line(hex, PIXEL * 2.) * .35 + line(d, PIXEL * 1.5) * .25 + halo(hex, .3) * .12, COLD);
        }
    }
    return ink;
}

// ---- the ceiling ----

// The hunter among the stars, as one sees him in winter: x, y and how bright; then which of them are joined.
const vec3 STARS[18] = vec3[18](
    vec3(-1.95, 3.0, 1.), vec3(1.55, 2.7, .7), vec3(-.72, -.12, .75), vec3(0., .10, .8), vec3(.72, .32, .7), vec3(-1.35, -3.3, .6), vec3(2.0, -2.9, 1.),
    vec3(-.25, 4.1, .4), vec3(3.6, 5.0, .35), vec3(4.2, 4.0, .4), vec3(4.4, 2.9, .5), vec3(4.25, 1.9, .4), vec3(3.7, 1.0, .35),
    vec3(-2.75, 4.4, .4), vec3(-2.3, 6.0, .4), vec3(-3.3, 5.8, .35), vec3(-.10, -.95, .3), vec3(.05, -1.45, .4));
const ivec2 JOINED[19] = ivec2[19](
    ivec2(0, 1), ivec2(0, 2), ivec2(1, 4), ivec2(2, 3), ivec2(3, 4), ivec2(2, 5), ivec2(4, 6), ivec2(5, 6), ivec2(0, 7), ivec2(1, 7),
    ivec2(8, 9), ivec2(9, 10), ivec2(10, 11), ivec2(11, 12), ivec2(1, 10), ivec2(0, 13), ivec2(13, 14), ivec2(13, 15), ivec2(16, 17));

Ink onCeiling(vec2 p) {
    Ink ink = nothing();
    vec2 l = (p - vec2(-.6, -1.2)) / 1.15;
    if (max(abs(l.x) - 1.2, abs(l.y - 1.4)) > 6.) return ink;
    float d = 9.;
    for (int i = 0; i < 19; i++) d = min(d, seg(l, STARS[JOINED[i].x].xy, STARS[JOINED[i].y].xy));
    inset(ink, d * 1.15, PIXEL * 2., SILVER, p);
    for (int i = 0; i < 18; i++) {
        vec3 s = STARS[i];
        vec2 v = (l - s.xy) * 1.15;
        float r = .22 + .38 * s.z;
        if (length(v) > r + .3) continue;
        float d = star(v, r, r * .30, 6.), on = step(d, 0.);
        plate(ink, d - .13, .8, p);
        lay(ink, on, SILVER, 1.);
        shine(ink, on * (.25 + .25 * s.z * (.6 + .4 * sin(T * .9 + float(i) * 2.4))) + halo(max(d, 0.), .3) * .25, i == 0 ? vec3(1., .80, .62) : COLD);
    }
    return ink;
}

Ink inlay(vec2 p, int side) {
    if (side == CEILING) return onCeiling(p);
    Ink ink;
    if (side == FLOOR) ink = onFloor(p);
    else ink = onWall(p, side);
    // The shot makes all of it flare up from where the hunter stands: CueA.z how far, CueA.w how much.
    vec2 foot = side == FLOOR ? p : side < BACK ? vec2(side == LEFT ? Room.x : Room.z, p.x) : vec2(p.x, side == BACK ? Room.y : Room.w);
    float d = length(foot) + (side == FLOOR ? 0. : p.y) - CueA.z, flare = CueA.w * exp(-d * d * (d > 0. ? 6. : .35));
    ink.glow = ink.glow * (1. + 2.5 * flare) + ACCENT * ink.cover * flare * .25;
    return ink;
}
