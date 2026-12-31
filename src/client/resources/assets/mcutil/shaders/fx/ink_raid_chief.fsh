#version 330
#extension GL_ARB_separate_shader_objects : require

// 약탈단 두목: a war brand, burnt and hammered into the ground: the ravager's horned mask over four crossed axes, a chain
// along the walls. It is black iron and steel, and embers glow on in the grooves around it.

const vec3 ACCENT = vec3(1., .66, .26);

#include <mcutil:inlay.glsl>

const vec3 IRON = vec3(.27, .27, .30), STEEL = vec3(.56, .58, .62), BRIGHT = vec3(.90, .91, .90), BONE = vec3(.88, .80, .64);
const vec3 BURNT = vec3(.055, .045, .04), EMBER = vec3(1., .56, .16), PAINT = vec3(.80, .72, .58), CUT = vec3(.86, .64, .38);

// How hot the embers are at a place: they glow up and die down slowly, no two of them alike.
float heat(vec2 p) {
    float k = smoothstep(.22, .80, noise(p * .85 + vec2(T * .16, -T * .11)));
    return (.22 + .78 * k) * (.45 + .75 * hash(floor(p / PIXEL) + 11.));
}

// A plate hammered into the ground, `d` less than 0 on it: its rim is bright, the earth around it burnt, and in the groove
// between them the embers glow. It covers what lies below.
void plate(inout Ink ink, float d, vec3 metal, float hot, vec2 p) {
    if (d > PIXEL * 6.) return;
    float burnt = step(d, PIXEL * (2.2 + 3.6 * noise(p * 5.)));
    lay(ink, burnt, BURNT, .78);
    float on = step(d, 0.);
    ink.glow *= 1. - max(on, burnt * .7);
    shine(ink, line(d - PIXEL * .8, PIXEL * 1.6), EMBER * heat(p) * hot);
    float dent = .74 + .30 * noise(p * 7.) + .20 * hash(floor(p / PIXEL) + 3.);
    lay(ink, on, metal * dent * (d > -PIXEL ? 1.55 : 1.), 1.);
}

void plate(inout Ink ink, float d, vec3 metal, vec2 p) {
    plate(ink, d, metal, .80, p);
}

// Something cut or burnt into a plate.
void cut(inout Ink ink, float on) {
    lay(ink, on, BURNT, 1.);
}

void rivet(inout Ink ink, vec2 q) {
    float r = length(q);
    lay(ink, step(r, .17), BURNT, 1.);
    lay(ink, step(r, .115), q.x + q.y > 0. ? STEEL : BRIGHT, 1.);
}

// A limb that grows thinner from a to b: how far away it is, and how far along it the place is, 0 to 1.
vec2 limb(vec2 p, vec2 a, vec2 b, float from, float to) {
    vec2 u = p - a, v = b - a;
    float k = clamp(dot(u, v) / dot(v, v), 0., 1.);
    return vec2(length(u - v * k) - mix(from, to, k), k);
}

// ---- the axe ----

// q.x along the handle from its foot at 0 up to the head at `long_`, q.y across it. Both its blades are alike.
float blades(vec2 q, float long_) {
    float w = abs(q.y), u = q.x - long_, k = min(w / 2.2, 1.2);
    return max(abs(u) - .40 - 1.30 * k * k, length(vec2(w + .75, u)) - 3.0);
}

void axe(inout Ink ink, vec2 q, float long_, vec2 p) {
    float w = abs(q.y), u = q.x - long_;
    if (w > 2.8 || u > 2.6) return;
    // The handle, wound with straps, and the spike at its end.
    float spike = max(w - .30 * (1. - (u - .3) / 1.75), u - 2.05);
    float shaft = max(w - .20, u - .3);
    plate(ink, min(shaft, max(spike, .2 - u)), IRON * 1.15, p);
    float strap = fract((q.x + q.y) * 1.55);
    lay(ink, step(shaft, -PIXEL) * step(strap, .30), STEEL * .85, 1.);
    float d = blades(q, long_);
    plate(ink, d, STEEL * (u * sign(q.y) > 0. ? .92 : .70), p);
    if (d < 0.) {
        float edge_ = length(vec2(w + .75, u)) - 3.0;
        lay(ink, step(-.30, edge_), BRIGHT * (.86 + .14 * hash(floor(p / PIXEL))), 1.);
        cut(ink, line(edge_ + .34, PIXEL));
        // A line that follows its shape, and a hole.
        cut(ink, line(d + .24, PIXEL) * step(edge_, -.42) * step(.36, w));
        float hole = length(vec2(w - 1.22, u)) - .19;
        cut(ink, step(hole, 0.));
        shine(ink, step(hole, 0.), EMBER * (.25 + .55 * heat(p)));
    }
    if (w < .42 && abs(u) < .62) {
        lay(ink, 1., IRON * 1.25, 1.);
        cut(ink, step(.36, w));
        rivet(ink, vec2(w, abs(u) - .32));
    }
}

// ---- the ravager's mask ----

// The right halves of the mask and, from JAW on, of the lower jaw; each begins and ends at the middle line.
const vec2 PLATES[15] = vec2[15](vec2(0., 3.05), vec2(1.35, 3.35), vec2(2.45, 2.55), vec2(2.75, 1.0), vec2(2.15, -.35), vec2(2.45, -1.35), vec2(1.95, -2.35), vec2(0., -2.05),
        vec2(0., -3.75), vec2(1.15, -3.55), vec2(1.65, -2.75), vec2(2.35, -2.75), vec2(2.25, -4.15), vec2(1.35, -5.15), vec2(0., -5.45));
const int MASK = 0, JAW = 8;
const vec2 HORN[7] = vec2[7](vec2(2.1, 1.35), vec2(3.3, .42), vec2(4.6, -.02), vec2(5.8, .10), vec2(6.75, .75), vec2(7.35, 1.75), vec2(7.55, 3.0));

// The distance to one of them, `n` points from `first` on; the line in the middle does not count.
float half_(vec2 q, int first, int n) {
    float d = 99., s = 1.;
    for (int i = 0; i < n; i++) {
        vec2 a = PLATES[first + i], b = PLATES[first + (i + 1) % n], e = b - a, w = q - a;
        if (i < n - 1) {
            vec2 o = w - e * clamp(dot(w, e) / dot(e, e), 0., 1.);
            d = min(d, dot(o, o));
        }
        bvec3 c = bvec3(q.y >= a.y, q.y < b.y, e.x * w.y > e.y * w.x);
        if (all(c) || all(not(c))) s = -s;
    }
    return s * sqrt(d);
}

void ravager(inout Ink ink, vec2 s, vec2 p) {
    vec2 q = vec2(abs(s.x), s.y);
    float side = s.x < 0. ? 1.14 : .86;
    float roar = CueA.x;

    // The horns, out to the sides and up, with rings around them.
    if (q.y > -1.4 && q.y < 3.4 && q.x > 1.8) {
        float d = 9., along = 0.;
        for (int i = 0; i < 6; i++) {
            float a = float(i) / 6., b = a + 1. / 6.;
            vec2 part = limb(q, HORN[i], HORN[i + 1], .88 - .86 * a * a, .88 - .86 * b * b);
            if (part.x < d) {
                d = part.x;
                along = float(i) + part.y;
            }
        }
        plate(ink, d, BONE * (.60 + .42 * clamp(-d / .5, 0., 1.)) * (.72 + .06 * along), p);
        cut(ink, step(d, -PIXEL) * step(fract(along * 1.3), .13) * step(along, 4.4) * step(1.5, along));
        if (along > 5.) lay(ink, step(d, 0.), BRIGHT, 1.);
        if (abs(along - 1.2) < .24) {
            lay(ink, step(d, .06), STEEL * .8, 1.);
            cut(ink, step(.17, abs(along - 1.2)) * step(d, .06));
        }
    }
    if (q.x > 3.4 || abs(q.y + 1.) > 5.) return;

    // Its throat: what glows there flares up when it roars.
    float gape = max(q.x - 1.75, max(q.y + 1.9, -4.3 - q.y));
    if (gape < 0.) {
        lay(ink, 1., BURNT, .95);
        float deep = smoothstep(1.7, .1, length(vec2(q.x, (q.y + 3.0) * 1.5)));
        ink.glow = EMBER * (floor(deep * 5. + .5) / 5.) * (.16 + .34 * heat(p) + 1.1 * roar);
    }
    float d = half_(q, JAW, 7);
    plate(ink, d, IRON * 1.25 * side, p);
    cut(ink, line(d + .27, PIXEL));
    if (d < -.2) rivet(ink, vec2(abs(q.x - 1.12) - .62, q.y + 4.42 - (q.x - 1.12) * .42));
    // Teeth from below and two tusks.
    float tooth = q.x < 1.1 ? max(abs(fract(q.x / .46 + .5) - .5) * .46 - .19 * (1. - (q.y + 3.72) / .52), -3.80 - q.y) : 9.;
    plate(ink, tooth, BONE * .88, p);

    d = half_(q, MASK, 8);
    plate(ink, d, IRON * 1.45 * side, p);
    cut(ink, line(d + .27, PIXEL));
    // Teeth from above.
    tooth = q.x < 1.60 ? max(abs(fract(q.x / .52) - .5) * .52 - .22 * (1. - (-2.0 - q.x * .15 - q.y) / .72), q.y + 2.02 + q.x * .15) : 9.;
    plate(ink, tooth, BONE, p);
    vec2 tusk = limb(q, vec2(1.98, -3.3), vec2(1.62, -1.55), .33, .02);
    plate(ink, tusk.x, BONE * 1.06, p);
    cut(ink, step(tusk.x, 0.) * step(tusk.y, .10));
    if (d < 0.) {
        // Ridges on its forehead, the eyes, the brows over them, and the long nose.
        cut(ink, line(q.x - .55 - (q.y - 2.) * .32, PIXEL) * step(2.0, q.y) * step(q.y, 2.85));
        cut(ink, line(q.x - 1.15 - (q.y - 2.) * .28, PIXEL) * step(2.25, q.y) * step(q.y, 2.85));
        float eye = limb(q, vec2(.95, .42), vec2(1.85, .86), .20, .12).x;
        cut(ink, step(eye, PIXEL * 2.));
        ink.glow *= 1. - step(eye, PIXEL * 2.);
        shine(ink, step(eye, 0.), mix(EMBER, ACCENT, .5) * (.60 + .25 * heat(p) + .4 * roar) + vec3(.4) * roar);
        plate(ink, limb(q, vec2(.30, .92), vec2(2.35, 1.86), .30, .24).x, IRON * .95, p);
        float nose = max(q.x - .40 - .30 * smoothstep(1.2, -1.5, q.y), max(q.y - 1.5, -1.62 - q.y));
        plate(ink, nose, STEEL * (s.x < 0. ? 1.12 : .82), p);
        cut(ink, step(limb(q, vec2(.38, -1.36), vec2(.42, -1.24), .10, .10).x, 0.));
        rivet(ink, q - vec2(2.22, .55));
        rivet(ink, q - vec2(2.02, -1.55));
        rivet(ink, q - vec2(1.62, 2.72));
    }
}

// Three claws that raked over the ground from `a` to `b`, `apart` from each other.
void claws(inout Ink ink, vec2 p, vec2 a, vec2 b, float apart, float wide) {
    vec2 v = b - a, n = normalize(v), w = p - a;
    float k = dot(w, n) / length(v), across = dot(w, vec2(-n.y, n.x));
    for (int i = -1; i <= 1; i++) {
        float c = float(i), u = k * (1. + .16 * abs(c)) - .05 * c;
        if (u < 0. || u > 1.) continue;
        // Deep where they strike, then thinner and thinner.
        float d = abs(across - c * apart - .55 * u * u) - wide * smoothstep(0., .22, u) * sqrt(1. - u);
        lay(ink, step(d, PIXEL * (1.2 + 2.2 * noise(p * 5.))), BURNT, .75);
        shine(ink, step(d, -PIXEL * 1.5), EMBER * (.26 + .55 * heat(p)) * (1. - .5 * u));
    }
}

// ---- chains ----

// One link of it. Here and there the ground is still hot below.
void link(inout Ink ink, float d, vec3 metal, float hot, vec2 p) {
    lay(ink, step(d, PIXEL * 1.5), BURNT, .85);
    ink.glow *= step(PIXEL * 1.5, d);
    lay(ink, step(d, 0.), metal * (.80 + .30 * hash(floor(p / PIXEL) + 3.)), 1.);
    shine(ink, step(d, 0.), EMBER * hot);
}

// One chain along x: links that lie flat, and between them others that stand on edge.
void chain(inout Ink ink, vec2 q, vec2 p) {
    float u = (fract(q.x / 2. + .5) - .5) * 2., v = abs(q.y), hot = .5 * smoothstep(.60, .85, noise(p * .55 + T * .07)) * hash(floor(p / PIXEL));
    lay(ink, step(v, .42 + .12 * noise(p * 5.)), BURNT, .55);
    float ring_ = length(vec2(max(abs(u) - .42, 0.), v)) - .27;
    link(ink, abs(ring_) - .10, ring_ * (q.y > 0. ? 1. : -1.) > 0. ? BRIGHT * .82 : STEEL * .72, hot, p);
    float bar = length(vec2(max(abs(1. - abs(u)) - .36, 0.), v)) - .13;
    link(ink, bar, q.y > .04 ? STEEL : IRON * 1.35, hot, p);
}

Ink onFloor(vec2 p) {
    Ink ink = nothing();
    float out_ = edge(p);
    vec2 s = vec2(p.x, -p.y), a = abs(p);
    if (out_ < 1.45) {
        // The chain along the walls, held by a plate in every corner.
        vec2 m = p - middle(), size = vec2(Room.z - Room.x, Room.w - Room.y) * .5;
        vec2 c = size - abs(m);
        bool side = c.x < c.y;
        if (max(c.x, c.y) > 1.4) chain(ink, vec2(side ? m.y : m.x, out_ - .72), p);
        float d = box(c - .72, vec2(.50));
        plate(ink, d, IRON * 1.3, p);
        cut(ink, line(d + .20, PIXEL));
        rivet(ink, c - .72);
        inset(ink, out_ - 1.36, PIXEL, IRON, p);
        return ink;
    }
    if (a.x > 3. && abs(p.y - 2.) < 2.6) claws(ink, vec2(a.x, p.y), vec2(7.6, .95), vec2(4.0, 2.75), .62, .27);
    // Four axes under the mask, their heads in the corners.
    axe(ink, vec2(a.x + a.y, a.x - a.y) * .7071, 7.9, p);
    // Where it has trodden on its way from the gate: cloven hoofs.
    if (s.y > 3.5) {
        float n = floor(s.y / 1.12);
        vec2 h = vec2(s.x - (mod(n, 2.) * 2. - 1.) * .60, (fract(s.y / 1.12) - .5) * 1.12);
        float hoof = max(length(h * vec2(1., .84 + .3 * step(0., h.y))) - .37, h.y - .24);
        hoof = max(hoof, .055 + .05 * step(h.y, -.12) - abs(h.x));
        lay(ink, step(hoof, PIXEL * (1.2 + 2. * noise(p * 5.))), BURNT, .75);
        shine(ink, step(hoof, -PIXEL), EMBER * (.16 + .55 * heat(p)));
    }
    ravager(ink, s, p);
    // Its band with the raiders' signs.
    float bow = s.y + 6.75 - .045 * s.x * s.x, long_ = abs(s.x);
    float band = max(abs(bow) - .46, long_ - 3.55 + abs(abs(bow) - .23) * 1.1);
    if (band < .5) {
        plate(ink, band, IRON * 1.15, p);
        cut(ink, line(abs(bow) - .36, PIXEL) * step(long_, 3.0));
        float n = floor(s.x / .72 + .5), sign_ = abs(n) > 3.5 ? 0. : rune(vec2(s.x - n * .72, bow), n * 3. + 25., .47);
        lay(ink, sign_, STEEL, 1.);
        shine(ink, sign_, EMBER * (.12 + .40 * noise(vec2(n * 1.7, T * .35))));
        rivet(ink, vec2(long_ - 3.0, bow));
    }
    return ink;
}

// ---- the palisade ----

// Something carved into the logs: the pale wood below the bark shows.
void carve(inout Ink ink, float d, float wide) {
    lay(ink, line(d, wide + PIXEL * 2.), BURNT, .6);
    lay(ink, line(d, wide), CUT, .85);
}

Ink onWall(vec2 p, int side) {
    Ink ink = nothing();
    float high = min(5., floor(State.x) - 1.); // so high it is palisade, above it is night
    if (p.y > high) {
        // Hills far away, and the fires of the others on them.
        float y = p.y - high, ridge = .62 + .55 * noise(vec2(p.x * .32 + float(side) * 7., 2.)) + .16 * noise(vec2(p.x * 1.5, 5.));
        vec2 cell = floor(p / (PIXEL * 9.)), at = floor(fract(p / (PIXEL * 9.)) * 9.);
        float id = hash(cell + float(side) * 13.);
        lay(ink, step(y, ridge), vec3(.085, .085, .11), 1.);
        lay(ink, line(y - ridge, PIXEL), vec3(.24, .23, .27), 1.);
        if (y > ridge) shine(ink, step(id, .30) * step(length(at - floor(hash(cell + 5.) * 9.)), .5), vec3(.42, .45, .55) * (.5 + .5 * noise(vec2(T * .8, id * 90.))));
        else if (y > ridge - .5) shine(ink, step(id, .16) * step(length(at - 4.), 1.), EMBER * (.35 + .5 * noise(vec2(T * 1.3, id * 90.))));
        return ink;
    }
    // Two iron bands hold the logs together.
    for (int i = 0; i < 2; i++) {
        float y = p.y - (i == 0 ? 1.42 : high - 1.02);
        if (abs(y) < .3) {
            inset(ink, abs(y) - .15, IRON * 1.1, p);
            rivet(ink, vec2(fract(p.x) - .5, y));
        }
    }
    // What the raiders have cut into it: how many days, how many foes; and where the ravager has whetted its claws.
    float n = floor(p.x / 3.2), what = hash(vec2(n, float(side) + 3.));
    vec2 q = vec2(p.x - (n + .5) * 3.2, p.y - 2.72 - .25 * hash(vec2(n, 8.)));
    if (abs(q.x) < 1.5 && abs(q.y) < .85) {
        if (what < .38) {
            float u = q.x + 1.05, k = floor(u / .27 + .5), group = floor(k / 5.);
            float lean = (hash(vec2(k, n)) - .5) * .16 * q.y;
            if (k >= 0. && k < 9. && mod(k, 5.) < 3.5 && abs(q.y) < .42 + .10 * hash(vec2(n, k))) carve(ink, u - k * .27 - lean, PIXEL * 1.2);
            if (k >= 0. && k < 9. && group < .5 + step(.19, what)) carve(ink, seg(q, vec2(group * 1.35 - 1.20, -.30), vec2(group * 1.35 - .10, .34)), PIXEL * 1.2);
        } else if (what < .72) {
            for (int i = -1; i <= 1; i++) {
                float u = (q.y + .80 - .10 * float(i)) / 1.5;
                if (u > 0. && u < 1.) {
                    float d = abs(q.x - float(i) * .42 - .55 * (u - .5) - .25 * u * u) - .11 * u * (1. - u) * 4.;
                    lay(ink, step(d, PIXEL), BURNT, .6);
                    lay(ink, step(d, 0.), CUT * (.75 + .4 * hash(floor(p / PIXEL))), .9);
                }
            }
        }
    }
    return ink;
}

// ---- the roof ----

Ink onCeiling(vec2 p) {
    Ink ink = nothing();
    // The raiders' axes, painted right across canvas and beams, and worn.
    vec2 q = abs(vec2(p.x + p.y, p.x - p.y)) * .7071 / .74;
    if (q.x < q.y) q = q.yx;
    float d = min(blades(q, 6.4), max(q.y - .24, q.x - 8.2));
    float worn = step(.27, noise(p * 3.1)) * step(.10, hash(floor(p / PIXEL)));
    lay(ink, step(d, 0.) * step(PIXEL, abs(blades(q, 6.4) + .30)) * worn, PAINT, .62);
    // Iron round the beams.
    float beam = abs(mod(p.y - Room.y, 4.) - .5), u = mod(p.x, 4.) - 2.;
    if (beam < .5) {
        inset(ink, abs(u) - .20, IRON * 1.2, p);
        rivet(ink, vec2(u, beam - .27));
    }
    return ink;
}

// Where the light has just been or a wave of it runs, the embers would burn out to a glaring yellow: this holds them back,
// so that they stay the colour of hot iron.
void temper(inout Ink ink, vec2 p, int side) {
    float far = reach(p, side), past = max(0., (T - Front.x) * Front.y - far);
    float times = 1. + 2.4 * exp(-past / Front.y * 1.5) + 2.5 * wave(far);
    ink.glow /= 1. + .55 * max(0., ink.glow.r * times - .7);
}

Ink inlay(vec2 p, int side) {
    if (side == FLOOR) {
        Ink ink = onFloor(p);
        temper(ink, p, side);
        return ink;
    }
    if (side == CEILING) return onCeiling(p);
    return onWall(p, side);
}
