#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:void_engraving.glsl>

// The engravings of the room of 공허의 여왕: floor, wall, pillar, ceiling and the faces of the far cubes. Red is the light of the line,
// green the shade of the glass, alpha the moment at which it is drawn.

layout(location = 0) flat in vec4 box;
layout(location = 1) flat in vec2 kind;

layout(location = 0) out vec4 fragColor;

// Time in small jerks.
float ticking(float t) {
    return floor(t) + smoothstep(0., .18, fract(t));
}

// A straight line from a to b.
bool trace(vec2 p, vec2 a, vec2 b) {
    vec2 d = abs(p - (a + b) * .5) - abs(b - a) * .5;
    return max(d.x, d.y) < .6;
}

// How many texels from a, counted along both axes.
float steps(vec2 p, vec2 a) {
    p = abs(p - a);
    return p.x + p.y;
}

// A node in a trace.
void node(vec2 p, vec2 a, float when) {
    float d = steps(p, a);
    if (d > 4.5) return;
    wipe();
    glass = .1;
    draw(abs(d - 3.) < .1, .45, when);
    draw(d < 1.1, d < .1 ? .9 : .7, when);
}

// Half a sun on the edge of a face; the next face carries the rest. along: 0 to 1 along the edge.
void halfSun(vec2 c, float along, float when) {
    Dial q = dial(c);
    if (q.r > 29.) return;
    wipe();
    glass = q.r < 9. ? .8 : q.r < 27. ? .55 : .1;
    draw(ring(q, 27., 1.), .55, when + along * .1);
    draw(ring(q, 21.5, .5), .3, when + .04 + along * .1);
    draw(q.r > 11. && q.r < 19. && spoke(q, q.turn, 24., .51), .4, when + .12 - q.r * .004);
    draw(ring(q, 9.5, .5), .5, when + .08 + along * .05);
}

// A quarter of one in a corner.
void cornerSun(vec2 c, float when) {
    Dial q = dial(c);
    if (q.r > 29.) return;
    wipe();
    glass = q.r < 14. ? .8 : q.r < 27. ? .55 : .1;
    when += (1. - q.eighth) * .06;
    draw(ring(q, 27., 1.), .55, when);
    draw(ring(q, 21.5, .5), .3, when + .02);
    draw(ring(q, 14.5, .5), .45, when + .03);
}

// The floor, 304 by 304 texels: a dial of the heavens. c: from its middle; b: the same folded into an eighth. Each part gives the moment
// of the glass between its lines.

// The small dials on the main ring; e: from the middle of one.
float smallDial(vec2 c, vec2 e) {
    Dial q = dial(e);
    float when = .46 + q.turn * .1;
    vec2 h = pointer(e, uT * (c.x * c.y > 0. ? .021 : -.013) * (c.x > 0. ? 1. : .4) + .1);
    draw(ring(q, 11.5, .5), .72, when);
    draw(q.r > 7.5 && q.r < 10. && spoke(q, q.turn, 12., .6), .4, when + .03);
    draw(h.x < .6 && h.y > -2. && h.y < 6.5, .62, when + .06);
    draw(q.r < 1.5, .9, when + .05);
    glass = q.r < 11. ? .8 : .1;
    return when + .04;
}

float rose(vec2 c, vec2 b, Dial q, float when) {
    float longSide = (36. - b.x) * .25, shortSide = 12. + (b.y - 6.) * .52;
    bool longRay = b.y < longSide, shortRay = !longRay && b.x < shortSide;
    draw(b.x < 36. && abs(b.y - longSide) < .5, .65, when);
    draw(b.y > 6. && abs(b.x - shortSide) < .5, .45, when + .03);
    if (!longRay && !shortRay) {
        draw(ring(q, 22.5, .5), .3, when + .05 * q.eighth);
        draw(q.r > 28. && q.r < 37. && spoke(q, q.turn, 24., .51) && b.y > 4., .3, when + .04);
    }
    draw(ring(q, 40., 1.), .75, when + q.eighth * .1);
    draw(q.r < 1.5, .9, 0.);
    bool light = (c.x * c.y > 0.) == (abs(c.x) > abs(c.y));
    glass = longRay || shortRay ? (light == longRay ? .8 : .1) : q.r < 22. ? .55 : .1;
    return when + q.eighth * .04;
}

// The escape wheel, a tooth every two seconds.
float escapeWheel(vec2 c, Dial q, float seconds, float when) {
    when += q.turn * .12;
    float u = (q.turn - seconds / 48.) * 24., tooth = 44.5 + 7. * fract(u), k = 26.7 / q.r;
    vec2 g = abs(c + k * vec2(c.y, -c.x)) / q.r;
    draw(abs(q.r - tooth) < .5 * max(g.x, g.y) || (q.r > 44. && q.r < 52. && spoke(q, u / 24., 24., .51)), .45, when);
    draw(ring(q, 56.5, .5), .45, when + .05);
    glass = q.r < tooth ? .55 : .1;
    return when;
}

// Twelve moons, each a little further than the one before, and a frame that moves on from one to the next.
float moons(vec2 c, Dial q, float when) {
    when += (1. - q.turn) * .12;
    float i = floor(q.turn * 12. + .5) / 12.;
    vec2 m = c - onCircle(66., i);
    draw(ring(q, 66.5, .5) && dot(m, m) > 81., .25, when);
    draw(ring(q, 76.5, .5), .5, when + .05);
    moon(m, 5.5, fract(i + uT * .004), when);
    Dial frame = dial(c - onCircle(66., -ticking(uT * .2) / 12. - .25));
    if (abs(frame.r - 8.5) < 1.5) {
        wipe();
        draw(ring(frame, 8.5, .5), .65, when + .05);
    }
    return when;
}

float hours(vec2 b, Dial q, float when) {
    when += (1. - q.eighth) * .14;
    glass = .55;
    // The hours at 30 and at 60 degrees: how far beside them and how far along.
    float beside = abs(b.x * .5 - b.y * .8660254), along = b.x * .8660254 + b.y * .5, d = steps(b, vec2(76.5, 44.5));
    draw(abs(b.y - 3.6 + abs(b.x - 88.5) * .39) < .5, .7, when);
    draw(b.y < 1. && b.x > 80. && b.x < 97., .35, when);
    draw(along > 81. && along < 97. && beside * 1.1547 < .5 && d > 3.5, .45, when);
    draw(abs(d - 3.) < .1 || d < 1.1, .65, when);
    draw(q.r > 95. && spoke(q, q.eighth * .125, 60., .51), .3, when + .02);
    return when;
}

// The main ring and the minutes, which creep against the pointer.
float minutes(Dial q, float when) {
    when += q.eighth * .16;
    draw(ring(q, 100., 1.), .55, when);
    draw(ring(q, 104.5, .5) || ring(q, 109.5, .5), .3, when + .02);
    draw(q.r > 104. && q.r < 110. && spoke(q, q.turn + uT * .0008, 60., .51), .4, when + .03);
    draw(ring(q, 113., 1.), .78, when);
    return when;
}

// From the main ring, and from the sun at the side, to the world of the pillar.
bool floorTraces(vec2 b) {
    return trace(b, vec2(111.5, 14.5), vec2(117.5, 14.5)) || trace(b, vec2(117.5, 14.5), vec2(117.5, 34.5))
            || trace(b, vec2(117.5, 34.5), vec2(124.5, 34.5)) || trace(b, vec2(124.5, 34.5), vec2(124.5, 56.5))
            || trace(b, vec2(130.5, 19.5), vec2(130.5, 42.5)) || trace(b, vec2(130.5, 42.5), vec2(136.5, 42.5))
            || trace(b, vec2(136.5, 42.5), vec2(136.5, 68.5));
}

// Outside the dial: a small world round each pillar.
float worlds(vec2 c, vec2 b, float r) {
    float when = .44 + (b.x - 112. + b.y) * .0035;
    vec2 f = abs(c) - 96.;
    Dial g = dial(f);
    float d = max(abs(f.x), abs(f.y)), v = .5 + (f.x + f.y) * .35355 / g.r;
    draw(b.y < 1. && b.x < 125., .5, .48 + (b.x - 114.) * .004);
    draw(abs(b.y - 3.5) < .1 && b.x < 126., .3, .48 + (b.x - 114.) * .004);
    draw(floorTraces(b) || trace(b, vec2(142.5, 27.5), vec2(142.5, 124.5)), .45, when);
    draw(floorTraces(b + vec2(-3., 3.)), .3, when + .02);
    if (g.r < 21.) {
        glass = d < 8. ? .8 : g.r < 19. ? .55 : .1;
        draw(ring(g, 19., 1.), .55, .5 + v * .2);
        draw(abs(d - 8.5) < .1, .75, .62 + v * .08);
        draw(abs(d - 11.5) < .1 && min(abs(f.x), abs(f.y)) > 5., .45, .6 + v * .08);
        when = d < 12. ? .62 + v * .1 : .54 + v * .2;
    } else if (g.r < 46. && r > 117.) {
        // Four orbits with a planet each.
        float i = clamp(floor((g.r - 22.5) / 6.), 0., 3.), orbit = 25.5 + i * 6.;
        float turn = uT * .005 / (1. + i) * (i == 1. ? -1. : 1.) + i * .27 + (c.x > 0. ? .16 : 0.) + (c.y > 0. ? .35 : 0.);
        vec2 m = f * sign(c) - onCircle(orbit, turn) - .5;
        float n = dot(m, m);
        draw(ring(g, orbit, .5) && n > 14., i == 1. || i == 3. ? .45 : .3, .56 + i * .03 + v * .2);
        draw(n < 4.5, n < .5 ? .9 : .62, .6 + i * .03 + v * .2);
    }
    node(b, vec2(124.5, 58.5), .68);
    node(b, vec2(136.5, 71.5), .77);
    node(b, vec2(142.5, 96.5), .89);
    vec2 e = vec2(b.x - 152., b.y);
    halfSun(e, 1. + e.x / length(e), .5);
    cornerSun(b - 152., .86);
    edge(152. - b.x, 5.5, b.y, 88., .6 + b.y * .0025);
    return when + .04;
}

float engraveFloor(vec2 c) {
    vec2 a = abs(c), b = a.x > a.y ? a : a.yx, e = (a - 71.) * sign(c);
    if (dot(e, e) < 196.) return smallDial(c, e);
    Dial q = dial(c);
    if (q.r >= 114.6) return worlds(c, b, q.r);
    float when = q.r / 113. * .36, seconds = ticking(uT);
    // The long pointer, with a small ring on it.
    vec2 h = pointer(c, seconds / 60. - .25);
    Dial n = dial(c - onCircle(87., seconds / 60. - .25));
    if ((h.y > 41. && h.y < 98. && h.x < 2.6) || n.r < 7.) {
        draw((n.r > 4. && h.x < 1. && h.y < 96.) || ring(n, 4.5, .5), .7, when + .06);
        return when + .06;
    }
    when = q.r < 42. ? rose(c, b, q, when)
            : q.r < 58. ? escapeWheel(c, q, seconds, when)
            : q.r < 78. ? moons(c, q, when)
            : q.r < 98. ? hours(b, q, when)
            : minutes(q, when);
    return when + .04;
}

// The walls, 304 by 112 texels, all four alike.

// The middle: traces that climb round a black sun.
void blackSun(vec2 b) {
    draw(b.y < 85. && (abs(b.x - 38.5) < .1 || abs(b.x - 41.5) < .1), b.x < 39. ? .45 : .3, .12 + b.y * .004);
    draw(b.x < 1., .5, .1 + (b.y - 27.) * .006);
    float when = (b.x + b.y) * .004 - .04;
    draw(trace(b, vec2(12.5, 20.), vec2(12.5, 34.5)) || trace(b, vec2(12.5, 34.5), vec2(30.5, 34.5)) || trace(b, vec2(30.5, 34.5), vec2(30.5, 85.5)), .45, when);
    draw(trace(b, vec2(20.5, 15.), vec2(20.5, 28.5)) || trace(b, vec2(20.5, 28.5), vec2(34.5, 28.5)) || trace(b, vec2(34.5, 28.5), vec2(34.5, 48.5)), .45, when);
    node(b, vec2(34.5, 50.5), .3);
    vec2 e = vec2(b.x, b.y - 60.);
    if (dot(e, e) >= 729.) return;
    Dial q = dial(e);
    when = .2 + (.5 + .5 * e.y / q.r) * .15;
    draw(q.r > 21. && q.r < (fract(q.turn * 12. + .25) < .5 ? 26. : 24.) && spoke(q, q.turn, 24., .51), .4, when + .08);
    if (q.r < 20.5) {
        wipe();
        draw(ring(q, 15., 1.), .75, when);
        draw(ring(q, 19.5, .5), .3, when + .05);
    }
}

// An astrolabe on each side, its inner ring rolls round. side: 1 or -1; when: the moment of the wall round it.
float astrolabe(vec2 b, float side, float when) {
    vec2 e = vec2(b.x - 86., b.y - 46.);
    if (dot(e, e) >= 1560.) {
        float d = steps(abs(e), vec2(35.5, 31.5));
        draw(d < 1.1 || abs(d - 3.) < .1, d < 1.1 ? .45 : .3, .2 + b.y * .004);
        return when;
    }
    Dial g = dial(e);
    float drawn = .14 + (.5 + .5 * e.y / g.r) * .3;
    if (g.r >= 36.) {
        draw(ring(g, 38.5, .5), .3, drawn);
        return when;
    }
    wipe();
    glass = g.r > 28. && g.r < 34. ? .55 : .1;
    draw(ring(g, 33., 1.), .75, drawn);
    draw(ring(g, 28.5, .5), .3, drawn + .03);
    draw(g.r > 28. && g.r < 32. && spoke(g, g.turn + uT * .002 * side, 48., .51), .4, drawn + .04);
    Dial n = dial(e - onCircle(10., uT * .008));
    when = .34 + n.turn * .12;
    if (n.r < 17.) glass = .55;
    draw(ring(n, 17., 1.), .62, when);
    draw(n.r > 17.5 && n.r < 20. && spoke(n, n.turn, 36., .51), .4, when + .02);
    draw(ring(g, 5.5, .5), .5, .46 + g.turn * .06);
    draw(g.r < 1.5, .9, .5);
    draw(abs(e.y) < 1. && g.r < 28. && g.r > 7., .3, .52 - g.r * .004);
    return when;
}

float engraveWall(vec2 p) {
    vec2 b = vec2(abs(p.x - 151.5), p.y + .5);
    blackSun(b);
    float when = astrolabe(b, sign(p.x - 151.5), b.y * .005 + b.x * .0012);
    // The outer panels.
    draw(abs(b.x - 130.5) < .1 && b.y < 85., .45, .2 + b.y * .004);
    draw(trace(b, vec2(141.5, 24.), vec2(141.5, 46.5)) || trace(b, vec2(141.5, 46.5), vec2(136.5, 46.5)) || trace(b, vec2(136.5, 46.5), vec2(136.5, 70.5)), .45,
            .3 + (b.y + 141.5 - b.x - 24.) * .004);
    node(b, vec2(136.5, 72.5), .52);
    // The band under the ceiling, and what hangs and stands on it.
    if (b.y > 85.) {
        wipe();
        when = .46 + b.x * .0016;
        float h = floor(b.x / 8. + .5);
        glass = b.y < 98. ? .55 : .1;
        draw(abs(b.y - 85.5) < .1 || abs(b.y - 97.5) < .1, .5, when);
        draw(abs(b.x - h * 8.) < 1. && b.y < (mod(h, 4.) < .5 ? 95. : mod(h, 2.) < .5 ? 92. : 89.), .4, when + .03);
        draw(b.y > 98. && abs(mod(b.x, 16.) - 8.) < 1., .3, when + .06 + (b.y - 98.) * .004);
    }
    halfSun(b, b.y / length(b), 0.);
    cornerSun(vec2(b.x - 152., b.y), .18);
    float w = 152. - b.x, h = min(b.y, 112. - b.y);
    edge(min(w, h), 5.5, w < h ? b.y + 8. : b.x, 999., w < h ? .2 + b.y * .004 : b.y < 9. ? b.x * .0013 : .65 + w * .0018);
    return when + .06;
}

// The pillars, 16 by 112 texels.
float engravePillar(vec2 p) {
    vec2 b = vec2(abs(p.x - 7.5), p.y + .5);
    float when = b.y / 118., m = mod(b.y, 16.) - 8., h = min(b.y, 112. - b.y), d = b.x + abs(m);
    draw(b.x > 7., .65, when);
    draw(abs(b.x - 5.5) < .1 || (b.x > 4. && b.x < 5. && mod(b.y, 4.) < 1.), .3, when);
    draw(abs(d - 3.) < .1 || (b.x < 1. && d > 5.), .45, when);
    draw(d < 1.1, .7, when);
    if (h < 5.) {
        wipe();
        draw(h < 2. || abs(h - 4.5) < .1, h < 2. ? .8 : .45, when);
    }
    glass = h < 5. ? .8 : b.x < 5. ? .55 : .1;
    return when;
}

// The ceiling, 304 by 304 texels: a rose inside two rings, and rays out to its edges.
float engraveCeiling(vec2 c) {
    vec2 a = abs(c), b = a.x > a.y ? a : a.yx, f = a - 96.;
    Dial q = dial(c);
    float when, d = max(abs(f.x), abs(f.y));
    if (q.r > 106.) {
        when = .15 + (215. - q.r) * .0018;
        draw(spoke(q, q.turn, 24., .51), .3, when);
        // Where a pillar meets it.
        if (d < 14.) {
            when = .2 - (f.x + f.y) * .003;
            wipe();
            glass = d < 13. ? .55 : .1;
            draw(abs(d - 8.5) < .1, .7, when);
            draw(abs(d - 12.5) < .1, .45, when);
        }
    } else if (q.r > 25.5) {
        when = .46 + (98. - q.r) * .004;
        glass = q.r < 104. ? .55 : .1;
        draw(ring(q, 104., 1.), .7, .34 + q.eighth * .12);
        draw(ring(q, 98.5, .5), .3, .52 - q.eighth * .12);
        draw(q.r < 98. && spoke(q, q.turn, 24., .51), .3, when);
        draw(ring(q, 60.5, .5), .45, when + q.eighth * .06);
        draw(min(steps(b, vec2(52.5, 30.5)), steps(b, vec2(60.5, 0.))) < 2.1, .65, when + .05);
    } else {
        when = .76 + q.turn * .1;
        float side = (19. - b.x) * .25;
        draw(ring(q, 24., 1.), .65, when);
        draw(b.x < 19. && abs(b.y - side) < .5, .5, .98 - b.x * .006);
        glass = b.y < side && (c.x * c.y > 0.) == (a.x > a.y) ? .8 : .1;
        when += .06;
    }
    edge(152. - b.x, 5.5, b.y, 999., (152. - b.y) * .001);
    return when + .04;
}

void main() {
    vec2 p = inBox(box), c = p + .5 - box.zw * .5;
    int which = int(kind.x + .5);
    float rest = which == 0 ? engraveFloor(c)
            : which == 1 ? engraveWall(p)
            : which < 5 ? engraveFace(c, which, kind.y)
            : which == 5 ? engravePillar(p)
            : engraveCeiling(c);
    shimmer(rest, kind.y);
    fragColor = vec4(inkOnSheet(), glassOnSheet(), 0., clamp(ink.y, 0., .99));
}
