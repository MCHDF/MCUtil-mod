#version 330
#extension GL_ARB_separate_shader_objects : require

// 검은 성의 기사: the window of a cathedral laid into the floor in black iron and old silver, with the knight's sword along the
// way it comes. The fire of souls burns in its lines.

const vec3 ACCENT = vec3(.36, .92, .96);

#include <mcutil:inlay.glsl>

const vec3 SILVER = vec3(.80, .85, .90), IRON = vec3(.30, .33, .38), STONE = vec3(.17, .18, .21), SOUL = vec3(.20, .72, .78);

// How the fire flickers at a place.
float fire(vec2 p) {
    return .55 + .45 * noise(p * .9 + vec2(T * .7, -T * .4));
}

// A pointed arch: `wide` from its middle to its foot, standing on y = 0 with `high` straight before it bends.
float arch(vec2 p, float wide, float high) {
    p.x = abs(p.x);
    float r = wide * 2.1;
    return p.y < high ? p.x - wide : length(vec2(p.x + r - wide, p.y - high)) - r;
}

// The sword, its point at y = 0 and its pommel at y = 1, `long_` blocks long; less than 0 inside.
float blade(vec2 p, float long_) {
    float y = p.y / long_, w = y < .10 ? mix(0., .30, y / .10) : .30 + .05 * y;
    return y < 0. || y > .72 ? 9. : abs(p.x) - w;
}

Ink onFloor(vec2 p) {
    Ink ink = nothing();
    vec2 a = polar(p);
    float r = a.y, out_ = edge(p), burn = fire(p);

    // The great rose: twelve pointed windows between two rings, a smaller one in each.
    inset(ink, r - 8.05, .25, IRON, p);
    inset(ink, r - 7.70, PIXEL * 2., SILVER, p);
    vec3 q = fold(p, 12.);
    if (r > 3.6 && r < 7.6) {
        vec2 w = vec2(q.x, q.y - 3.9);
        float d = arch(w, .92, 1.15);
        if (w.y > 0.) {
            lay(ink, step(d, -.10), STONE, .55);
            inset(ink, d, PIXEL * 2., SILVER, p);
            float in_ = arch(vec2(w.x, w.y - .25), .55, .95);
            if (w.y > .25) inset(ink, in_, PIXEL, IRON * 1.6, p);
            float eye = ring(w - vec2(0., 1.55), .26);
            inset(ink, eye, PIXEL, SILVER, p);
            shine(ink, step(in_, -.06) * step(.25, w.y) * (.05 + .10 * burn), SOUL);
            shine(ink, halo(d, .26) * (.10 + .34 * burn), SOUL);
            shine(ink, step(length(w - vec2(0., 1.55)), .18) * (.3 + .5 * burn), SOUL);
        }
        inset(ink, length(vec2(abs(q.x) - q.y * .268, 0.)), PIXEL, IRON * 1.4, p);
    }
    inset(ink, r - 3.62, .19, SILVER, p);
    inset(ink, r - 2.55, PIXEL * 2., IRON * 1.5, p);
    float sign_ = runes(p, 3.09, 20., .47, 0., 5.);
    lay(ink, sign_, SILVER, 1.);
    shine(ink, sign_ * (.25 + .75 * burn), SOUL);
    // Its middle, a flower of six leaves.
    vec3 f = fold(p, 6.);
    float leaf = length(vec2(abs(f.x) + .62, f.y - 1.22)) - 1.12;
    if (r < 2.5) {
        inset(ink, leaf, PIXEL * 2., SILVER, p);
        lay(ink, step(leaf, -.12), STONE, .6);
        shine(ink, step(leaf, -.12) * (.06 + .12 * burn), SOUL);
        shine(ink, halo(leaf, .22) * (.12 + .3 * burn), SOUL);
    }

    // The sword, from the gate to the middle, its point towards the party.
    vec2 s = vec2(p.x, 2.35 - p.y);
    float long_ = 9.6, d = blade(s, long_);
    if (abs(p.x) < 1.6 && p.y < 2.5) {
        inset(ink, d, IRON * .95, p);
        lay(ink, step(d, -.16) * step(s.x, 0.), SILVER * .92, 1.);
        lay(ink, step(d, -.16) * step(0., s.x), SILVER * .66, 1.);
        lay(ink, line(s.x, PIXEL * 2.) * step(.9, s.y) * step(s.y, long_ * .72), vec3(.05, .07, .09), 1.);
        shine(ink, line(s.x, PIXEL * 2.) * step(.9, s.y) * step(s.y, long_ * .72) * (.35 + .65 * smoothstep(.6, 1., fract(s.y * .13 + T * .25))), ACCENT);
        inset(ink, box(s - vec2(0., long_ * .735), vec2(1.12, .15)), SILVER * .8, p);
        inset(ink, box(s - vec2(0., long_ * .82), vec2(.13, .72)), IRON * .8, p);
        inset(ink, length(s - vec2(0., long_ * .915)) - .30, SILVER, p);
        shine(ink, step(length(s - vec2(0., long_ * .735)), .11), ACCENT * .8);
    }

    // Lancets all along the walls.
    if (out_ < 1.30) {
        vec2 m = abs(p - middle()), size = vec2(Room.z - Room.x, Room.w - Room.y) * .5;
        float along = size.x - m.x < size.y - m.y ? p.y : p.x;
        inset(ink, out_ - 1.22, PIXEL * 2., SILVER, p);
        float tooth = arch(vec2(abs(fract(along) - .5), out_ - .12), .34, .30);
        inset(ink, tooth, PIXEL, IRON * 1.7, p);
        shine(ink, step(tooth, -.08) * step(.12, out_) * (.04 + .14 * burn), SOUL);
    }
    return ink;
}

// Tracery between the pillars, as of windows long walled up.
Ink onWall(vec2 p, int side) {
    Ink ink = nothing();
    float u = fract((p.x + 2.) / 4. + .5) * 4. - 2.; // from pillar to pillar
    vec2 q = vec2(u, p.y - 1.2);
    if (q.y > 0. && abs(u) < 1.45) {
        float d = arch(q, 1.30, 2.05), low = arch(vec2(abs(u) - .62, q.y), .52, 1.45);
        inset(ink, d, PIXEL * 2., SILVER * .9, p);
        if (d < 0.) {
            if (q.y < 3.1) inset(ink, low, PIXEL, IRON * 1.7, p);
            float eye = ring(vec2(u, q.y - 3.05), .36);
            inset(ink, eye, PIXEL, SILVER * .8, p);
            shine(ink, step(length(vec2(u, q.y - 3.05)), .24) * (.12 + .25 * fire(p)), SOUL);
        }
        shine(ink, halo(d, .20) * .12 * fire(p), SOUL);
    }
    return ink;
}

// The ribs of a vault, crossing over the middle.
Ink onCeiling(vec2 p) {
    Ink ink = nothing();
    vec2 m = p - middle();
    float d = min(abs(m.x - m.y), abs(m.x + m.y)) * .7071;
    d = min(d, min(abs(m.x), abs(m.y)));
    inset(ink, d, .19, IRON * 1.2, p);
    vec3 q = fold(m, 8.);
    float r = length(m);
    inset(ink, r - 6.2, PIXEL * 2., SILVER * .8, p);
    inset(ink, r - 1.3, .19, SILVER, p);
    shine(ink, halo(d, .3) * .16 * fire(p) * smoothstep(8., 1., r), SOUL);
    shine(ink, step(star(m, 1.05, .45, 8.), 0.) * (.25 + .4 * fire(p)), SOUL);
    return ink;
}

Ink inlay(vec2 p, int side) {
    if (side == FLOOR) return onFloor(p);
    if (side == CEILING) return onCeiling(p);
    return onWall(p, side);
}
