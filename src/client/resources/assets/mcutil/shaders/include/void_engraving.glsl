#ifndef MCUTIL_VOID_ENGRAVING_GLSL
#define MCUTIL_VOID_ENGRAVING_GLSL

#include <mcutil:noise.glsl>
#include <mcutil:queen.glsl>

// Tools to engrave lines of light into dark glass, texel by texel, and the faces of the cubes, which stand both on the sheet of the room
// and on hers. Every line has a moment from 0 to 1 at which it is drawn, so that light can run over an engraving in the order in which a
// hand would have made it.

const float TAU = 6.2831853;

/** The line on top in this texel: its light and its moment. */
vec2 ink = vec2(0.);
/** The shade of the glass: .1 is dark, .55 lighter, .8 the lightest. */
float glass = .1;

// Draws a line wherever on is true; of two lines the brighter one stays on top.
void draw(bool on, float light, float when) {
    if (on && light > ink.x) ink = vec2(light, when);
}

// Takes all lines away, for something that lies over them.
void wipe() {
    ink = vec2(0.);
}

// A place seen from the middle of a circle.
struct Dial {
    float r;
    float stretch; // keeps circles and spokes exactly so many texels wide
    float eighth;  // the turn folded into an eighth of a circle, 0 to 1
    float turn;    // the whole turn, 0 to 1
};

Dial dial(vec2 c) {
    vec2 a = abs(c);
    float r = length(c), m = max(a.x, a.y), f = atan(min(a.x, a.y), m) / TAU;
    float turn = a.y > a.x ? .25 - f : f;
    turn = c.x < 0. ? .5 - turn : turn;
    return Dial(r, r / m, f * 8., c.y < 0. ? 1. - turn : turn);
}

// Whether a circle runs here, or one of n spokes; w: how many texels to either side.
bool ring(Dial q, float radius, float w) {
    return abs(q.r - radius) * q.stretch < w;
}

bool spoke(Dial q, float turn, float n, float w) {
    return abs(fract(turn * n + .5) - .5) / n * TAU * q.r * q.stretch < w;
}

// The texel nearest to a point of a circle.
vec2 onCircle(float radius, float turn) {
    return floor(radius * vec2(cos(turn * TAU), sin(turn * TAU)) + .5);
}

// The hand of a clock: how far beside it, and how far along it.
vec2 pointer(vec2 c, float turn) {
    vec2 d = vec2(cos(turn * TAU), sin(turn * TAU));
    return vec2(abs(c.x * d.y - c.y * d.x) / max(abs(d.x), abs(d.y)), dot(c, d));
}

// A moon of a radius; phase 0 is new, .5 full.
void moon(vec2 m, float radius, float phase, float when) {
    Dial n = dial(m);
    if (n.r > radius + 1.5) return;
    float shadow = cos(phase * TAU) * 1.15 * sqrt(max(0., radius * radius + radius - m.y * m.y));
    bool lit = phase < .5 ? m.x > shadow : m.x < -shadow;
    glass = n.r < radius ? .8 : .1;
    wipe();
    draw(ring(n, radius, .5), lit ? .7 : .45, when + n.turn * .04);
    draw(lit && n.r < radius, .5, when + .05);
}

// The bright double edge of a face, w texels wide. e: texels to the edge; s: along it from its middle, with a rung for each block; from
// hot on to the corner it is white-hot.
void edge(float e, float w, float s, float hot, float when) {
    if (e > w + 1.5) return;
    float past = s - hot;
    wipe();
    glass = e < w + .4 ? .8 : .1;
    draw(e < 2., e < 1. && (past > 9. || abs(past - 5.5) < 1.6 || abs(past - 1.) < .6) ? .9 : .8, when);
    draw(abs(e - w) < .1, .62, when + .02);
    draw(e < w && w > 5. && abs(mod(s, 16.) - 8.) < 1., .4, when + .01);
}

// The faces of the cubes, 96 by 96 texels. c: from the middle; b: the same folded into an eighth, b.x the longer one; way: 1 or -1, how it
// turns. Each gives the moment of the glass between its lines.

// A wheel with a moon for a hub, and a small dial in each corner.
float wheelFace(vec2 c, vec2 b, float seed, float way) {
    Dial q = dial(c);
    float when;
    if (q.r > 39.) {
        Dial g = dial(abs(c) - 36.);
        when = .15 + g.turn * .12;
        draw(b.y < 1., .5, .16);
        draw(ring(g, 5.5, .5), .65, when);
        draw(g.r < 1., .9, .25);
        draw(ring(g, 10.5, .5), .45, when + .03);
        draw(ring(g, 15.5, .5), .3, when + .06);
        if (g.r < 5.) glass = .8;
        return when + .05;
    }
    float n = 8. + floor(fract(seed * 7.) * 3.) * 2., turned = uT * .006 * way, u = q.turn + turned;
    float beside = abs(fract(u * n + .5) - .5) / n * TAU * q.r * q.stretch;
    vec2 stud = abs(c - onCircle(36., (floor(u * 32.) + .5) / 32. - turned) - .5);
    when = .32 + q.turn * .2;
    glass = q.r < 30. ? (beside < 1.5 && q.r > 11. ? .8 : .1) : q.r < 33. ? .55 : .1;
    draw(max(stud.x, stud.y) < 1.1, .5, when);
    draw(ring(q, 33., 1.), .78, when - .02);
    draw(ring(q, 29.5, .5), .45, when + .02);
    if (q.r < 29.) {
        when = .56 + (29. - q.r) * .01;
        draw(q.r > 12. && abs(beside - 1.5) < .5, .5, when);
        draw(beside > 2. && ring(q, 20.5, .5), .3, when + .03);
    }
    moon(c, 10.5, fract(seed * 5.3 + uT * .003), .8 + q.turn * .1);
    return when;
}

// An hourglass in a square, that in a quatrefoil or in a ring, and that in a diamond.
float hourglassFace(vec2 c, vec2 b, float seed, float way) {
    vec2 a = abs(c);
    float d = b.x + b.y, when;
    if (d > 41.5) {
        Dial g = dial(a - 43.);
        when = .17 + g.eighth * .1;
        if (d > 46.) {
            draw(ring(g, 14.5, .5) || ring(g, 26.5, .5), .45, when + g.r * .002);
            draw(ring(g, 8.5, .5), .62, when);
            draw(ring(g, 20.5, .5), .3, when + .04);
            if (g.r < 8.) glass = .8;
            // A bead runs round the corner.
            vec2 m = a - 43. - onCircle(20.5, .5 + .25 * fract(uT * .02 * way + seed * 9.));
            float n = dot(m, m);
            if (n < 14.) wipe();
            draw(n < 4.5, n < .5 ? .9 : .62, when + .05);
        }
        draw(abs(d - 43.) < 1.1, .78, .3 + b.y * .007);
        return when + .05;
    }
    if (b.x > 13.) {
        when = .36 + (43. - d) * .01;
        glass = d > 37. ? .55 : .1;
        draw(abs(d - 37.) < .1, .45, .53 - b.y * .007);
        if (way < 0.) {
            Dial h = dial(vec2(b.x - 11., b.y));
            if (h.r < 11.) glass = .55;
            draw(ring(h, 15.5, .5), .3, .5 + b.y * .007);
            draw(ring(h, 11.5, .5), .5, .58 + b.y * .007);
        } else {
            Dial h = dial(c);
            if (h.r < 22.) glass = h.r > 18. ? .55 : .1;
            draw(ring(h, 18.5, .5), .5, .6 + h.turn * .1);
            draw(ring(h, 22.5, .5), .45, .5 + h.turn * .1);
            draw(h.r > 18. && h.r < 23. && spoke(h, h.turn + uT * .004, 24., .51), .3, .56 + h.turn * .1);
        }
        return when;
    }
    when = .68 + (13. - b.x) * .012;
    glass = b.x < 12. ? .8 : .1;
    draw(abs(b.x - 11.) < 1., .72, .68 + (11. - b.y) * .008);
    float h = abs(c.y), wall = .5 + (h - .5) * .76, run = abs(fract(uT * .01 + seed * 3.) * 2. - 1.);
    if (h < 8.) {
        if (a.x < wall) glass = .1;
        draw(h > 7. && a.x < 7., .65, .8);
        draw(h < 7. && abs(a.x - wall) < .5, .5, .82 + h * .008);
        // The sand: what has run through, what is still above, and the grains that fall.
        draw(h < 7. && a.x < wall - .5 && (c.y > 0. ? h < 7. * run : h > 7. * run), .7, .92);
        draw(a.x < 1. && c.y < 1. && h < 6. && mod(c.y + .5 + floor(uT * 5.), 3.) < 1., .9, .95);
    }
    return when;
}

// A labyrinth round a clock.
float labyrinthFace(vec2 c, vec2 b, float seed, float way) {
    float when = (48. - b.x) * .018;
    if (dot(c, c) < 256.) {
        Dial q = dial(c);
        when = .68 + q.turn * .1;
        glass = q.r < 14. ? .8 : .1;
        vec2 slow = pointer(c, uT * .004 * way + seed), quick = pointer(c, uT * .02 * way);
        draw(ring(q, 14., 1.), .75, when);
        draw(q.r > 10. && spoke(q, q.turn, 12., .6), .45, when + .04);
        draw((slow.x < .6 && slow.y > 0. && slow.y < 6.) || (quick.x < .6 && quick.y > 0. && quick.y < 10.), .65, .84 + q.r * .01);
        draw(q.r < 1.5, .9, .84);
    } else if (b.x > 16. && b.x < 40.) {
        // Walls round the middle, each with a gap somewhere and a step to the next beside it.
        vec2 l = abs(c.x) > abs(c.y) ? vec2(b.x, c.y * sign(c.x)) : vec2(b.x, -c.x * sign(c.y));
        float i = floor((l.x - 16.) / 5.), gap = floor((hash(vec2(i, floor(seed * 9.))) - .5) * (5.6 + i * 1.6)) * 5. + 2.5;
        when = .16 + (4. - i) * .1 + (.5 + .5 * l.y / l.x) * .14;
        draw((abs(l.x - 18.5 - i * 5.) < .1 && abs(l.y - gap) > 2.6) || (i > 0. && abs(l.y - gap - 3.) < .1), .45, when);
    }
    return when;
}

// kind: 2 the wheel, 3 the hourglass, 4 the labyrinth.
float engraveFace(vec2 c, int kind, float seed) {
    vec2 a = abs(c), b = a.x > a.y ? a : a.yx;
    float way = seed > .5 ? 1. : -1., when = .16;
    if (b.x <= 42.) {
        when = kind == 2 ? wheelFace(c, b, seed, way) : kind == 3 ? hourglassFace(c, b, seed, way) : labyrinthFace(c, b, seed, way);
    }
    edge(48. - b.x, 4.5, b.y, 24., (48. - b.y) * .003);
    return when + .04;
}

// Where in its engraving this texel lies; the border round it repeats what stands at the edge.
vec2 inBox(vec4 box) {
    return clamp(floor(gl_FragCoord.xy) - box.xy, vec2(0.), box.zw - 1.);
}

// Now and then a light runs along the lines, the way they were drawn. rest: the moment of glass without a line.
void shimmer(float rest, float seed) {
    if (ink.x <= 0.) ink.y = rest;
    float d = fract(uT * .08 + seed * 3.) * 2.4 - ink.y;
    if (ink.x > .34 && d > 0. && d < .1) ink.x = min(1., ink.x + .35 * (1. - d * 10.));
}

// As they stand on the sheets: the light of a line in quarters, the shade of the glass in thirds.
float inkOnSheet() {
    return ink.x < .08 ? 0. : ink.x < .34 ? .25 : ink.x < .60 ? .5 : ink.x < .85 ? .75 : 1.;
}

float glassOnSheet() {
    return floor(clamp(glass, 0., .99) * 4.) / 3.;
}

#endif
