#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:void_sky.glsl>
#include <mcutil:void_glass.glsl>

// The head of 공허의 여왕: the black sun, whose stream of light is the lid of an eye. It is painted in texels, twenty to a radius, each in
// one of the ten colours of the void; index is the colour so far, -1 where there is nothing.

layout(location = 0) in vec2 spot;
layout(location = 1) in vec3 place;

layout(location = 0) out vec4 fragColor;

/** The lashes: where each has its root, where its tip, how high that is, how it bends. A long wing, two above it, two below. */
const vec4 LASHES[5] = vec4[5](vec4(1., 1.98, .64, 1.6), vec4(.90, 1.62, .92, 1.6), vec4(.77, 1.25, 1.10, 1.7), vec4(1.05, 1.66, .10, 1.3), vec4(.90, 1.28, -.40, 1.3));

// The stream as round the black sun of the sky, but every texel takes it at four heights; behind: its far half. Gives a colour, 0 for none.
int stream(vec2 p, bool behind, float much) {
    float all_ = 0.;
    for (int j = 0; j < 4; j++) {
        vec2 s = onStream(p + vec2(0., (float(j) - 1.5) * .0125));
        float away = length(s);
        if (away < 1.2 || away > 2.6 || behind != (s.y >= 0.)) continue;
        all_ += max(0., streamLight(s, away) - max(0., away - 2.) * .22);
    }
    float v = all_ * .34 * much;
    return v > 1.15 ? 9 : v > .66 ? 8 : v > .38 ? 7 : v > .22 ? 6 : v > .12 ? 5 : 0;
}

// The iris, a clock: two fine rings, between them twelve jewels and a bead of light that passes one of them every second. w: in texels
// from its middle; slit: how narrow the pupil is.
int iris(vec2 w, float slit, float eclipse) {
    float charge = uMood.x, beam = uMood.w;
    float r = length(w), angle = atan(w.x, w.y), turn = floor(uT * 2.) * .05236;
    if (r > 9.95) return -1;
    float n = floor((angle - turn) / .5236 + .5), mark = abs(angle - turn - n * .5236) * r;
    float ray = skyLane(angle * .15915 - uT * .008, 24., 3.), bead = mod(floor(uT * 4.) * .1309 - angle, 6.2832) * r;
    int index = r > 8.95 ? (w.y - w.x > 2. ? 8 : 7) : r > 7.75 ? 0 : r > 6.85 ? 6 : r > 5.4 ? (ray > .55 ? 5 : 3) : ray > .45 ? 6 : 5;
    if (r > 7.7 && r < 8.95) {
        if (mark < .55) index = 8;
        if (bead < 3.4) index = bead < 1.2 ? 9 : bead < 2.3 ? 8 : 7;
    }
    if (mod(n, 3.) < .5 && mark < .7 && r > 8.9) index = 9;
    if (beam > 0.) {
        int burning = r > 8.95 ? 8 : r > 7.75 ? (mark < .7 ? 9 : 7) : 9;
        index = beam > .5 ? burning : max(index, min(9, index + int(beam * 8.)));
    }
    if (eclipse > .4) index = r > 8.95 ? 8 : r > 7.75 ? (mark < .6 ? 9 : 7) : 9;
    index = min(9, index + int(charge * 1.6));
    // The pupil and its hot rim; in the eclipse it is a square that turns.
    vec2 a = vec2(mix(3.1, .75, slit), mix(3.1, 6.6, slit)), b = a + vec2(1.15, 1.4);
    float pupil = mix(length(w / a), abs(w.x) / a.x + w.y * w.y / (a.y * a.y), slit);
    float rim = mix(length(w / b), abs(w.x) / b.x + w.y * w.y / (b.y * b.y), slit);
    if (eclipse > .4) {
        float s = sin(uT * .6), c = cos(uT * .6);
        vec2 z = abs(vec2(w.x * c + w.y * s, w.y * c - w.x * s));
        pupil = max(z.x, z.y) / 3.2;
        rim = 9.;
        if (pupil >= 1. && pupil < 1.32) index = 8;
    }
    if (rim < 1.) index = 9;
    if (pupil < 1.) index = beam > .7 ? 9 : 0;
    return index;
}

// Lashes hang on the lids and unfold from the ends of the stream. l: the place, level with the lids.
void lashes(vec2 l, float open, float corner, inout int index) {
    for (int k = 0; k < 5; k++) {
        vec4 lash = LASHES[k];
        float len = (lash.y - lash.x) * open, t = (abs(l.x) - lash.x) / len;
        if (t < 0. || t > 1.) continue;
        float v = lash.x / corner;
        v *= v;
        float shut = -.115 * sqrt(2.25 - lash.x * lash.x) * (1. - open), root = .09 * v * v + (k < 3 ? .50 : -.42) * (1. - v);
        float rise = (lash.z - root) * open, y = shut + root * open + rise * pow(t, lash.w);
        float steep = abs(rise) / len * lash.w * pow(t, lash.w - 1.), away = abs(l.y - y) * 20.;
        if (away < .5 * max(1., steep) + .02 || (k == 0 && t < .35 && l.y < y && away < 1.4)) {
            index = max(index, k == 0 ? (t < .4 ? 9 : t < .75 ? 8 : 7) : t < .55 ? 8 : 7);
        }
    }
}

// size: how much the view turns from one radius of her eye to the next. hot: how far beyond white the brightest colour shines.
int paint(vec2 q, vec3 way, float size, out float hot) {
    float charge = uMood.x, hurt = uMood.y, beam = uMood.w;
    // A narrowness beyond 1 is the hole that she becomes: then nothing of her is left but its ring.
    float narrow = uLook.w, left = 1. - clamp(narrow - 1., 0., 1.), eclipse = uMood.z * left;
    vec2 g = floor(q * 20.);
    // Where she is hurt, rows of it slip aside.
    float beat = floor(uT * 22.), row = floor(g.y / 2.);
    if (hurt > 0.) {
        g.x += step(1. - .75 * hurt, hash(vec2(row, beat))) * floor((hash(vec2(beat, row)) - .5) * 16. * hurt);
    }
    vec2 p = (g + .5) / 20.;
    float r = length(p), open = smoothstep(0., 1., uLook.x), e = (r - 1.) * 20., dither = dots(ivec2(g)) - .5;
    float angle = atan(p.x, p.y), strength = ringStrength(angle), wide = 1. + .6 * strength + 1.3 * charge;
    // How much there is of the stream, and the place level with the lids, which lie at the slant of the stream until they open.
    float much = (1. - .86 * eclipse) * left;
    float slant = .31416 * (1. - open), cs = cos(slant), sn = sin(slant);
    vec2 l = vec2(p.x * cs + p.y * sn, p.y * cs - p.x * sn);
    int index = -1;
    hot = 1.;

    if (r >= 1.) {
        // The sky behind it, bent; the glow, the ring, and the far half of the stream.
        if (r < 1.45 + .5 * dither) {
            float w = 1. - r * r / 2.9;
            vec2 off = p * (1. - 1.86 * w * w / (r * r)) - q;
            vec3 x = normalize(vec3(-way.z, 0., way.x));
            vec3 bent = way + size * (x * off.x + cross(x, way) * off.y);
            ivec3 cell = vaultCell(bent);
            index = skyNow(skyTexel(cell), bent, cell.xy);
        }
        int halo = int(floor(8.1 - e * 2.3 / (1.3 + 2.3 * strength + 3.2 * ringRay(angle) + 3. * charge) + dither * .4));
        if (halo > max(index, r < 1.2 ? 0 : 4)) index = halo;
        if (e < wide) {
            index = e < min(wide - .9, 1.) || (strength > .62 && e < 1.5) ? 9 : 8;
            hot = 1. + .7 * strength;
        }
        if (open < 1.) {
            float w = 1. - r * r / 6.;
            int color = stream(p * (1. - .94 * w * w / (r * r)), true, (1. - open) * much);
            if (color > max(index, 0)) index = color;
        }
    }

    // The lids: two curves that part from the line of the stream, from corner to corner.
    float corner = mix(1.5, 1.16, open), u = min(abs(l.x) / corner, 1.), shut = -.115 * sqrt(max(0., 2.25 - l.x * l.x));
    float middle = shut * (1. - open) + .09 * open * u * u * u;
    float upper = middle + open * .50 * (1. - u * u), lower = middle - open * .42 * (1. - u * u);
    if (r < 1.) {
        index = 0;
        // While she gathers light, it runs inwards along twenty-four rays.
        if (charge > 0.) {
            float beside = abs(mod(angle + .1309, .2618) - .1309) * r * 20.;
            float f = fract(r * 1.5 + uT * 1.3 + mod(floor((angle + .1309) / .2618), 2.) * .5);
            if (beside < .55 && f < .62 * charge) index = f < .10 ? 9 : f < .26 ? 8 : f < .44 ? 7 : 6;
        }
        if (open > .02 && l.y < upper && l.y > lower) {
            // The ball of the eye, turned to where it looks.
            float z = sqrt(1. - r * r), ax = uLook.y * .52, ay = uLook.z * .34, z2 = p.x * sin(ax) + z * cos(ax);
            vec2 w = vec2(p.x * cos(ax) - z * sin(ax), p.y * cos(ay) - z2 * sin(ay)) * 20.;
            index = length(w) < 13. + dither * 3. ? 2 : 1;
            int color = iris(w, narrow, eclipse);
            if (color >= 0) index = color;
            // The light that mirrors in it, and the shadow of the lid.
            vec2 t = vec2(p.x - sin(ax), p.y - sin(ay) * cos(ax)) * 20.;
            if (abs(t.x + 5.) < 1. && abs(t.y - 4.) < 1.) index = 9;
            if ((upper - l.y) * 20. < 2.4 && beam < .5) index = max(0, index - 2);
        }
    }
    if (abs(l.x) < corner + .4 || open < 1.) {
        // The near half of the stream parts with the lids.
        bool top = l.y > (upper + lower) * .5;
        vec2 c = vec2(l.x, l.y - (top ? upper : lower) + shut);
        if (open < 1. && (top ? c.y >= shut - .03 : c.y < shut + .03)) {
            vec2 back = vec2(c.x * .95106 - c.y * .30902, c.y * .95106 + c.x * .30902);
            int color = stream(back, false, (1. - smoothstep(.3, 1., open)) * much);
            if (color > 0 && (color > index || r < 1.03)) index = color;
        }
        if (open > 0. && abs(l.x) < corner) {
            float a = (l.y - upper) * 20., b = (lower - l.y) * 20., flow = skyLane(l.x * .12 + uT * .05, 9., 2.), thick = .9 + .9 * (1. - u);
            if (a > -.5 && a < thick) index = max(index, u > .93 ? 7 : flow > .45 ? 9 : 8);
            if (b > -.5 && b < .6) index = max(index, u > .8 ? 6 : flow > .6 ? 8 : 7);
            if (abs(a - 3.2 * open - .5) < .5 && u < .86 && open > .5 && r < .97) index = max(index, flow > .5 ? 5 : 4);
        }
    }
    if (open > .1) {
        lashes(l, open, corner, index);
    }

    // The last form: eight straight needles of light stand on the ring, long and short in turn, each on the ridge of one of the blades
    // behind it.
    if (eclipse > 0. && r > .94) {
        float turn = angle - uSpin, k = floor(turn / .7854 + .5), a = turn - k * .7854;
        float len = (mod(k, 2.) < .5 ? 1.12 : .66) * (1. + .04 * sin(uT * 2.3 + k * 2.1)) * eclipse, t = (r - .94) / len;
        if (r >= 1. && e < wide && eclipse > .35) index = min(index, 6);
        if (t < 1.) {
            float w = max(.026, .080 * pow(1. - t, 1.5)), v = 1. - abs(a) * r / w;
            if (v > 0.) {
                index = max(index, t < .40 && v > .35 ? 9 : t < .75 ? 8 : 7);
                hot = 1.1;
            }
        }
    }

    // Her gaze: rays from the iris to the ring, and one long line of light.
    if (beam > 0.) {
        vec2 t = vec2(p.x - sin(uLook.y * .52), p.y - sin(uLook.z * .34) * cos(uLook.y * .52)) * 20.;
        float away = length(t), a = atan(t.x, t.y), n = floor(a / .2618 + .5), beside = abs(a - n * .2618) * away;
        float end = (mod(n, 2.) < .5 ? 21. : 15.) * beam * (.85 + .15 * sin(uT * 17. + n * 2.));
        if (away > 9.9 && r < 1.) {
            if (beside < .62 && away < end) {
                index = away < end * .72 ? 9 : away < end * .88 ? 8 : 7;
            } else if (away < 11. + 2.5 * beam + dither * 2.) {
                index = max(index, away < 11.4 ? 8 : 7);
            }
        }
        float line = abs(t.x) / 20.;
        if (abs(t.y) < 1. && line < 1.9 * beam) index = max(index, line < 1.1 ? 9 : line < 1.45 ? 8 : line < 1.7 ? 7 : 6);
        hot = 1. + beam;
    }
    if (hurt > 0. && index >= 0 && hash(vec2(row, beat + 5.)) < .4 * hurt) index = min(9, index < 2 ? index + 5 : index + 2);
    return index;
}

void main() {
    vec3 way = normalize(place - uEye);
    float size = length(dFdx(way) + dFdy(way)) / max(length(dFdx(spot) + dFdy(spot)), 1e-6), hot;
#ifdef MIRROR
    if (!inMirror(way)) discard;
#endif
    int index = paint(spot, way, size, hot);
    if (index < 0) discard;
    vec3 c = min(uPal[index] * (index > 8 ? hot : 1.) * uGain, vec3(1.35));
#ifdef MIRROR
    fragColor = vec4(c * mirrors(way), .25);
#else
    fragColor = vec4(c, 1.);
#endif
}
