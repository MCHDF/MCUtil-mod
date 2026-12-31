#version 330
#extension GL_ARB_separate_shader_objects : require

// 성채 투사: the arena of a bastion in heavy hammered gold, square and in steps like everything the piglins build. In its middle
// lies their coat of arms, a snout on a shield with two axes behind it, and molten gold runs in the grooves.

const vec3 ACCENT = vec3(1., .72, .28);

#include <mcutil:inlay.glsl>

const vec3 GOLD = vec3(1., .75, .28), OLD = vec3(.66, .46, .17), PALE = vec3(1., .90, .66), BLACK = vec3(.075, .065, .07);
const vec3 MOLTEN = vec3(1., .63, .25), EMBER = vec3(1., .58, .20); // running in a groove, and warmth in the metal itself

// Gold beaten with a hammer: dents two pixels wide, no two alike.
vec3 beaten(vec3 metal, vec2 p) {
    return metal * (.78 + .22 * hash(floor(p / PIXEL / 2.) + 11.) + .16 * hash(floor(p / PIXEL)));
}

// The metal at an edge that is turned to the light (1) or away from it (-1). It gets paler, not only brighter: gold that is
// too bright for the screen would look green.
vec3 rimmed(vec3 metal, float rim) {
    return rim > 0. ? mix(metal, vec3(1., .86, .56), .55 * rim) : metal * (1. + .45 * rim);
}

// Black where the gold has been cut away; nothing glows there.
void groove(inout Ink ink, float on, float cover) {
    lay(ink, on, BLACK, cover);
    ink.glow *= 1. - on;
}

// A thick bar, `half_` to each side of the line that d is the distance to. The light comes from the back of the room, so of
// its two edges one is bright and one is dark; `up` is 1 where d grows towards that light and -1 where it grows away from it.
void bar(inout Ink ink, float d, float half_, float up, vec3 metal, vec2 p) {
    groove(ink, step(abs(d), half_ + PIXEL), .9);
    float rim = step(half_ - PIXEL, abs(d)) * sign(d) * up;
    lay(ink, step(abs(d), half_), rimmed(beaten(metal, p), rim), 1.);
    shine(ink, step(abs(d), half_), EMBER * metal * (.07 + .07 * rim));
}

// The same for a whole plate, d being less than 0 inside.
void plate(inout Ink ink, float d, float up, vec3 metal, vec2 p) {
    groove(ink, step(d, PIXEL), .9);
    float rim = step(-PIXEL, d) * up;
    lay(ink, step(d, 0.), rimmed(beaten(metal, p), rim), 1.);
    shine(ink, step(d, 0.), EMBER * metal * (.07 + .07 * rim));
}

// How the nearest edge of a square lies to the light: 1 at its back, -1 at its front.
float lee(vec2 q) {
    return abs(q.y) > abs(q.x) ? -sign(q.y) : -.6 * sign(q.x);
}

float square(vec2 q) {
    return max(abs(q.x), abs(q.y));
}

// Gold that runs along a groove, s blocks from where it began.
float flow(float s) {
    return smoothstep(.62, 1., fract(s * .13 - T * .16));
}

// A square whose corners go in by steps; which side counts comes back in y, 1 for x and 0 for y.
vec2 stepped(vec2 a, float tread) {
    float side = max(a.x, a.y), one = min(a.x + tread, a.y + tread * 2.), two = min(a.x + tread * 2., a.y + tread);
    float d = max(side, max(one, two));
    bool x = d == side ? a.x > a.y : d == one ? a.x + tread < a.y + tread * 2. : a.x + tread * 2. < a.y + tread;
    return vec2(d, x ? 1. : 0.);
}

// A stepped pyramid that goes over into a hook; sixteen cells of two pixels long and nine high.
const int FRET[9] = int[9](0x00FE, 0x7EFE, 0x42F8, 0x5AF8, 0x52E0, 0x5EE0, 0x4080, 0x7F80, 0x0000);

float cell(ivec2 q) {
    return q.y < 0 || q.y > 8 ? 0. : float((FRET[q.y] >> (q.x & 15)) & 1);
}

// `along` a wall and `y` up from the frieze's foot; the gold rises over the black behind it.
void fret(inout Ink ink, vec2 q, float up, vec2 p) {
    ivec2 c = ivec2(floor(q / PIXEL / 2.));
    float on = cell(c), high = fract(q.y / PIXEL / 2.);
    float rim = high > .5 ? 1. - cell(c + ivec2(0, 1)) : cell(c - ivec2(0, 1)) - 1.;
    lay(ink, on, rimmed(beaten(GOLD, p), rim * up), 1.);
    shine(ink, on * (.05 + .30 * flow(q.x * .8)), EMBER);
}

// The snout from its top to its chin, its right half: two bits for every cell of two pixels, 0 nothing, 1 a groove, 2 gold,
// 3 pale gold.
const int SNOUT[21] = int[21](
    0x0002AAAA, 0x055AAAAA, 0x1A9AAAAA, 0x2A9AAAAA, 0x2A956AAA, 0x2A97D6AA, 0x2A97FD6A, 0x2A99FF6A, 0x1A9A556A,
    0x069AAAAA, 0x019AA555, 0x0059DAAA, 0x0027DA5A, 0x0027DA5A, 0x0027DA5A, 0x0027DAAA, 0x0027DAAA, 0x0027D555,
    0x00295AAA, 0x000AAAAA, 0x0002AAA8);

int face(ivec2 c) {
    c.x = c.x < 0 ? -1 - c.x : c.x;
    return c.x > 14 || c.y < 0 || c.y > 20 ? 0 : (SNOUT[c.y] >> (c.x * 2)) & 3;
}

void shield(inout Ink ink, vec2 p) {
    vec2 a = abs(p);
    float d = max(square(p), min(a.x, a.y) + .5) - 2.45;
    if (d > PIXEL * 4.) return;
    plate(ink, d, lee(p), GOLD, p);
    groove(ink, step(d, -.38), .94);
    bar(ink, d + .52, PIXEL * .5, lee(p), OLD, p);
    // Nails along its rim.
    vec2 n = abs(fract(p * 1.6 + .5) - .5) / 1.6;
    if (d < -.10 && d > -.30) lay(ink, step(max(n.x, n.y), PIXEL * 1.01) * step(.5, max(a.x, a.y)), PALE, 1.);
    ivec2 c = ivec2(floor(p.x / PIXEL / 2.), floor(p.y / PIXEL / 2.) + 11.);
    int here = face(c);
    if (here > 0) {
        bool high = fract(p.y / PIXEL / 2.) < .5;
        int next = face(c + ivec2(0, high ? -1 : 1));
        float rim = next < 2 && here > 1 ? high ? 1. : -1. : 0.;
        vec3 metal = here == 1 ? BLACK : beaten(here == 2 ? GOLD : PALE, p) * (1. + .4 * rim);
        lay(ink, 1., metal, 1.);
        if (here == 1) ink.glow = vec3(0.);
        // Its eyes.
        if (here == 3 && c.y < 9) shine(ink, 1., MOLTEN * (.75 + .25 * noise(vec2(T * 1.3, 4.))));
    }
    shine(ink, step(abs(d + .52), .16) * .10 + halo(d - PIXEL, .30) * step(0., d) * .35, MOLTEN);
}

// An axe lying across the arena, u along its haft and b across, the blade where b is more than 0.
void axe(inout Ink ink, vec2 q, float up, vec2 p) {
    float u = q.x, b = q.y, a = u - 5.30;
    // Its haft, bound with gold wire, and a cap at its end.
    if (abs(b) < .34 && u < 6.45 && u > -6.6) {
        float wire = fract(u * .9);
        bar(ink, b, .22, up, wire < .26 ? GOLD : OLD * .95, p);
        groove(ink, step(abs(b), .22) * line(abs(wire - .13) - .16, PIXEL), .8);
    }
    plate(ink, max(abs(u + 6.55) - .16, abs(b) - .34), up, GOLD, p);
    plate(ink, square(vec2(u - 6.45, b)) - .27, up, GOLD, p);
    if (u > 3. && b > -1.2) {
        float edge_ = 2.20 - .17 * a * a, tall = mix(.50, 1.72, smoothstep(.25, 2.05, b));
        float d = max(max(b - edge_, abs(a) - tall), .1 - b);
        plate(ink, max(abs(a) - .52 - b * .42, max(b, -1.12 - b)), up, OLD * 1.15, p);
        plate(ink, d, up, GOLD, p);
        // The edge, ground bright, and what is carved into the blade.
        lay(ink, step(d, -PIXEL) * step(edge_ - .34, b), beaten(PALE, p) * 1.1, 1.);
        groove(ink, step(d, -PIXEL) * line(b - edge_ + .40, PIXEL * 1.5), .8);
        float mark = square(vec2(a, b - .92));
        groove(ink, line(mark - .22, PIXEL * 1.5), .9);
        shine(ink, line(mark - .22, PIXEL * 1.5) * .5 + step(mark, .09) * .7, MOLTEN);
        plate(ink, max(abs(a) - .56, abs(b) - .30), up, OLD * 1.25, p);
        shine(ink, step(d, 0.) * step(edge_ - .20, b) * smoothstep(.93, 1., fract(a * .12 - T * .10)), PALE * .9);
    }
}

// Seen from above a pyramid of four steps, y on the way from the shield to the gate.
void pyramid(inout Ink ink, vec2 q, float up, vec2 p) {
    float x = abs(q.x), d = 9.;
    if (q.y < 0. || q.y > 3.6 || x > 2.2) return;
    for (int i = 0; i < 4; i++) d = min(d, max(x - 1.98 + float(i) * .56, q.y - float(i + 1) * .86));
    groove(ink, step(d, 0.), .70);
    bar(ink, d + PIXEL * 1.5, PIXEL * 1.5, up, GOLD, p);
    float run = line(d + PIXEL * 5.5, PIXEL * 2.);
    lay(ink, run, OLD * .8, .9);
    shine(ink, run * (.14 + .75 * flow(q.y + 2.5)), MOLTEN);
    bar(ink, d + PIXEL * 9.5, PIXEL * .5, up, OLD, p);
    plate(ink, d + PIXEL * 12.5, up, GOLD * .9, p);
}

// A coin as thick as a thumb with a square hole, its corners cut off.
void coin(inout Ink ink, vec2 q, float r, vec2 p) {
    vec2 a = abs(q);
    float d = max(max(a.x, a.y), (a.x + a.y) * .72) - r;
    plate(ink, d, lee(q), GOLD, p);
    lay(ink, line(d + r * .30, PIXEL), OLD * .7, 1.);
    plate(ink, square(q) - r * .26, -lee(q), BLACK, p);
}

Ink onFloor(vec2 p) {
    Ink ink = nothing();
    vec2 m = p - middle(), wall = vec2(min(p.x - Room.x, Room.z - p.x), min(p.y - Room.y, Room.w - p.y));
    float out_ = min(wall.x, wall.y);
    vec2 a = abs(p);

    // Along the walls a frieze of stepped pyramids that end in hooks.
    if (out_ < 1.60) {
        bool side = wall.x < wall.y;
        float along = side ? m.y : m.x, up = side ? .6 * sign(m.x) : sign(m.y);
        groove(ink, step(out_, 1.5), .86);
        bar(ink, out_ - 1.44, PIXEL * 1.5, up, GOLD, p);
        lay(ink, line(out_ - .06, PIXEL * 2.), OLD, 1.);
        if (max(wall.x, wall.y) > 1.5) fret(ink, vec2(max(wall.x, wall.y) - 1.5, out_ - .18), up, p);
        else coin(ink, wall - .72, .54, p);
        return ink;
    }

    // The ring of the arena: bars as thick as an arm with steps at the corners and a gate in the middle of every side.
    vec2 f = stepped(-wall, 1.25);
    float d = f.x + 2.45, up = f.y > .5 ? -.6 * sign(m.x) : -sign(m.y), gate = abs(f.y > .5 ? m.y : m.x), from = f.y > .5 ? wall.x : wall.y;
    if (abs(d) < .72) {
        bool open = gate < 1.45 && from < 3.4;
        if (!open) {
            bar(ink, d - .02, .22, up, GOLD, p);
            bar(ink, d + .42, PIXEL * 1.5, up, OLD * 1.2, p);
            float run = line(d + .295, PIXEL * 1.2);
            shine(ink, run * (.20 + .8 * flow(gate)), MOLTEN);
            // Rings around the bars, one in every block.
            float band = abs(fract(gate * .8 + .3) - .5) / .8;
            lay(ink, step(abs(d - .02), .22) * line(band, PIXEL * 4.), beaten(PALE, p) * (1. + .4 * up * step(.16, abs(d - .02)) * sign(d)), 1.);
            groove(ink, step(abs(d - .02), .22) * line(band - PIXEL * 2.5, PIXEL), .8);
        } else {
            // Arrows in the gate that point into the arena.
            float v = -d + floor(gate / .1875) * .1875 * .75, k = v + .30;
            float arrow = step(gate, 1.10) * max(line(k, PIXEL * 3.), line(k - .42, PIXEL * 3.));
            groove(ink, step(gate, 1.16) * max(line(k, PIXEL * 5.), line(k - .42, PIXEL * 5.)), .85);
            lay(ink, arrow, beaten(OLD, p) * 1.2, 1.);
            shine(ink, arrow * (.10 + .40 * smoothstep(.6, 1., fract(-v * .35 - T * .30))), EMBER);
        }
        float post = square(vec2(gate - 1.72, d + .08)) - .46;
        if (from < 3.4) {
            vec2 q = vec2(gate - 1.72, -(d + .08)) * sign(f.y > .5 ? m.yx : m);
            plate(ink, post, lee(f.y > .5 ? q.yx : q), GOLD, p);
            groove(ink, line(post + .17, PIXEL * 1.5), .9);
            groove(ink, step(post, -.34), 1.);
            shine(ink, step(post, -.34) * .75, MOLTEN);
        }
    }
    // Coins that have come to lie in the corners outside.
    if (d > .4 && max(wall.x, wall.y) < 5.) {
        coin(ink, wall - 2.38, .60, p);
        coin(ink, wall - vec2(2.10, 3.95), .36, p);
        coin(ink, wall - vec2(3.95, 2.10), .36, p);
    }
    if (d > -.8) return ink;

    // From the shield to each gate a pyramid, along which the gold runs out.
    bool side = a.x > a.y;
    vec2 q = side ? p.yx : p;
    pyramid(ink, vec2(q.x, abs(q.y) - 2.62), side ? -.6 * sign(p.x) : -sign(p.y), p);

    // The two axes, their blades at the back. They cross under the shield, so half of one and half of the other will do.
    if (p.y < 0.) axe(ink, vec2(a.x - p.y, a.x + p.y) * .7071, p.y + a.x > 0. ? -1. : 1., p);
    else axe(ink, vec2(-a.x - p.y, a.x - p.y) * .7071, a.x > p.y ? 1. : -1., p);
    shield(ink, p);
    return ink;
}

// The frieze again under the ceiling; below the course of gold stepped teeth between the pillars, and chains down the pillars
// themselves with an ingot at the end.
Ink onWall(vec2 p, int side) {
    Ink ink = nothing();
    float course = min(4., State.x - 2.), y = p.y - course; // the scene lays the gold there
    float bay = fract((p.x - 2.) / 5. + .5) * 5. - 2.5, mid = 2.5 - abs(bay); // from the nearest pillar, and from the bay's middle
    if (y > 1.) {
        vec2 q = vec2(2.5 - mid - .5, y - 1.28);
        if (q.x > 0. && q.y > -.12) {
            groove(ink, step(q.y, 1.24), .72);
            lay(ink, max(line(q.y + .06, PIXEL * 2.), line(q.y - 1.18, PIXEL * 2.)), OLD, 1.);
            if (q.y > 0. && q.x < 2.) fret(ink, q, 1., p);
        }
        return ink;
    }
    if (y > 0.) return ink;
    // Teeth, but not where a corner would cut them off.
    float x = mid, d = 9.;
    if (corner(vec2(p.x - fract((p.x - 2.) / 5.) * 5. + 2.5, 0.), side) < 1.9) x = 9.;
    for (int i = 0; i < 4; i++) d = min(d, max(x - 1.72 + float(i) * .50, -y - float(i + 1) * .28));
    if (d < PIXEL * 2.) {
        groove(ink, step(d, 0.), .70);
        bar(ink, d + PIXEL * 1.5, PIXEL * 1.5, -.6, GOLD, p);
        plate(ink, d + PIXEL * 6.5, -.6, OLD * 1.2, p);
        shine(ink, line(d + PIXEL * 4.5, PIXEL * 2.) * (.10 + .5 * flow(-y * 2. + x)), MOLTEN);
    }
    // Chains: links seen from the front and from the side by turns.
    if (abs(bay) < .5 && p.y > .9) {
        float down = -y, low = course - 1.75;
        if (down < low) {
            float link = fract(down * 1.6), flat_ = step(.5, fract(down * .8));
            float on = flat_ > .5 ? step(abs(max(abs(bay) - .02, (abs(link - .5) - .30) * .625) - .09), PIXEL * .8) : step(abs(bay), PIXEL);
            groove(ink, step(abs(bay), .20), .6);
            lay(ink, on, beaten(GOLD, p), 1.);
        }
        vec2 q = vec2(bay, down - low - .30);
        float ingot = max(abs(q.x) - .22 - q.y * .18, abs(q.y) - .34);
        plate(ink, ingot, lee(q), GOLD, p);
        float mark = square(q - vec2(0., .02));
        groove(ink, line(mark - .13, PIXEL), .8);
        shine(ink, step(mark, .06) * .5, MOLTEN);
    }
    return ink;
}

// Squares with steps at their corners, one in the other, round the lamp in the middle.
Ink onCeiling(vec2 p) {
    Ink ink = nothing();
    vec2 a = abs(p), f = stepped(a, .80);
    float d = f.x, up = f.y > .5 ? -.6 * sign(p.x) : -sign(p.y);
    if (edge(p) < .8 || d > 7.6) return ink;
    bar(ink, d - 1.95, PIXEL * 1.5, up, GOLD, p);
    bar(ink, d - 2.95, .19, up, GOLD, p);
    bar(ink, d - 5.80, .16, up, OLD * 1.3, p);
    bar(ink, d - 6.25, PIXEL, up, GOLD, p);
    shine(ink, line(d - 2.45, PIXEL * 2.) * (.14 + .5 * flow(a.x + a.y)), MOLTEN);
    lay(ink, line(d - 2.45, PIXEL * 2.), OLD, .9);
    // From one to the other rays of three bars, the middle one alight.
    float across = min(a.x, a.y);
    if (d > 3.25 && d < 5.55) {
        bar(ink, across - .66, PIXEL * 1.5, 0., OLD * 1.2, p);
        groove(ink, step(across, PIXEL * 4.), .8);
        lay(ink, step(across, PIXEL * 2.), OLD, 1.);
        shine(ink, step(across, PIXEL * 2.) * (.12 + .5 * flow(max(a.x, a.y))), MOLTEN);
    }
    return ink;
}

Ink inlay(vec2 p, int side) {
    if (side == FLOOR) return onFloor(p);
    if (side == CEILING) return onCeiling(p);
    return onWall(p, side);
}
