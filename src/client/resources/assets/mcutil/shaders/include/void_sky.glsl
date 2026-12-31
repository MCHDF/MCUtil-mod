#ifndef MCUTIL_VOID_SKY_GLSL
#define MCUTIL_VOID_SKY_GLSL

#include <mcutil:noise.glsl>
#include <mcutil:queen.glsl>
#include <mcutil:void_dots.glsl>
#include <mcutil:void_vault.glsl>

// The sky of the void as it is now: what queen/vault.fsh painted, with stars that twinkle, and before it the black sun.

uniform sampler2D Vault;

vec4 skyTexel(ivec3 cell) {
    return texelFetch(Vault, ivec2(cell.x + cell.z * VAULT_FACE, cell.y), 0);
}

// Which colour a texel has just now: the clouds grow from the black sun outwards, and every star twinkles at its own time.
int skyNow(vec4 texel, vec3 way, ivec2 at) {
    int code = int(texel.a + .5), cloud = code < 10 ? code : code - 10;
    if (uHole.z < 1.) {
        cloud = int(float(cloud) * min(1., uHole.z * (2.4 - .5 * distance(normalize(way), VAULT_SUN))) + .5 + (dots(at) - .5) * .35);
    }
    if (code < 10) return cloud;
    float star = texel.g / 25.;
    float dip = 1. - 9. * abs(fract(uT * (.06 + .13 * fract(star * 7.)) + star * 3.7) - .5);
    float bright = floor(texel.r + .5) - floor(max(0., dip) * 2.9);
    return max(cloud, int(bright * clamp(uHole.w * 1.5 - star * .5, 0., 1.) + .5));
}

vec3 skyShow(ivec3 cell, vec3 way) {
    vec4 texel = skyTexel(cell);
    if (texel.a < 9.5 && uHole.z >= 1.) return texel.rgb;
    return uPal[skyNow(texel, way, cell.xy)];
}

// The painted sky alone, without the black sun.
vec3 skyPlain(vec3 way) {
    return skyShow(vaultCell(way), way);
}

// Noise on a ring of n cells; x goes round once from 0 to 1.
float skyLane(float x, float n, float seed) {
    x = fract(x) * n;
    float i = floor(x), f = x - i;
    f = f * f * (3. - 2. * f);
    return mix(hash(vec2(i, seed)), hash(vec2(mod(i + 1., n), seed)), f);
}

/** Rocks that float before the sun: place in texels from its middle, and size. */
const vec3 SKY_ROCKS[12] = vec3[12](
        vec3(60., 50., 7.), vec3(24., 63., 3.6), vec3(-41., 53., 5.), vec3(-70., 33., 3.2), vec3(-92., 4., 4.6), vec3(-55., -47., 7.5),
        vec3(-20., -64., 3.4), vec3(33., -60., 5.), vec3(66., -30., 3.6), vec3(96., 6., 4.4), vec3(20., -4., 3.2), vec3(82., 58., 3.));

// The colour of the rock in this texel, its facets lit from the ring; -1 where there is none.
int skyRock(vec2 at, float open) {
    for (int k = 0; k < 12; k++) {
        vec3 rock = SKY_ROCKS[k] * vec3(vec2(.5 + .5 * open), open);
        float seed = float(k);
        vec2 p = at - rock.xy, side = vec2(0.);
        if (max(abs(p.x), abs(p.y)) > rock.z * 1.3 + 2.) continue;
        p -= floor(1.6 * vec2(sin(uT * .23 + seed * 2.), cos(uT * .19 + seed * 3.)));
        float reach = -9.;
        for (int j = 0; j < 6; j++) {
            float a = (float(j) + .8 * hash(vec2(seed, float(j)))) * 1.0472;
            vec2 n = vec2(cos(a), sin(a));
            float l = dot(p * vec2(1., 1.2), n) / (.62 + .45 * hash(vec2(float(j), seed + 7.)));
            if (l > reach) {
                reach = l;
                side = n;
            }
        }
        if (reach > rock.z) continue;
        float lit = dot(side, -normalize(rock.xy));
        if (reach > rock.z - 1.2) return lit > .35 ? 7 : lit > -.1 ? 4 : 0;
        if (reach > rock.z * .5) return lit > .35 ? 3 : lit > -.3 ? 1 : 0;
        return 1;
    }
    return -1;
}

// The black sun. q: the place in radii from its middle; index and hot: which colour it is so far, and how far beyond white it shines.

// It begins as a point, then flashes in the shape of a cross.
void sunFlash(vec2 l, float x, inout int index, inout float hot) {
    float n = min(l.x, l.y), f = max(l.x, l.y);
    float len = 5. + (l.x > l.y ? 130. : 80.) * smoothstep(.06, .15, x) * (1. - smoothstep(.17, .40, x));
    float wide = f < len * .25 ? 2. : .6;
    float v = 10.9 - f / len * 6. - n * 1.4 - 3. * (1. - smoothstep(0., .04, x));
    if (n < wide && v >= 4.) {
        index = max(index, min(int(v), 9));
        hot = 1.6;
    }
}

// The ring of light round it: how strong it is at an angle, and the rays that stand out of it.
float ringStrength(float angle) {
    return .5 + .22 * cos(angle - .21 * uT) + .17 * cos(2. * angle + .13 * uT + 1.) + .11 * cos(3. * angle - .34 * uT + 2.);
}

float ringRay(float angle) {
    return skyLane(angle * .15915 + uT * .003, 46., 5.) * skyLane(angle * .15915 - uT * .004, 19., 6.);
}

// e: how many texels from the edge of the black; drawn: up to which angle the ring is there already.
void sunRing(vec2 q, ivec2 at, float e, float drawn, inout int index, inout float hot) {
    float angle = atan(q.x, q.y), flash = uHole.y;
    if (abs(angle) >= drawn) return;
    float strength = ringStrength(angle), wide = 1.15 + 1.5 * strength + 2. * flash;
    index = max(index, int(floor(8.1 - e / (1.3 + 2.3 * strength + 3.2 * ringRay(angle) + 3. * flash) + (dots(at) - .5) * .4)));
    if (e < wide) {
        index = e < wide - 1. && strength + flash > .40 ? 9 : 8;
        hot = 1. + strength * .8;
    }
}

// The bright points in which the ring is being drawn, one on either side.
void sunPens(vec2 g, float a, float drawn, float x, inout int index) {
    vec2 h = abs(vec2(abs(g.x), g.y) - vec2(sin(drawn), cos(drawn)) * (a * 46. + .5));
    float size = x < .5 ? 4. : 40. * (.6 - x), n = min(h.x, h.y), f = max(h.x, h.y);
    if (n < .7 && f < size * 2.) {
        index = max(index, f < size * .5 ? 9 : f < size ? 8 : 7);
    } else if (h.x + h.y < size * .8) {
        index = max(index, 8);
    }
}

// The stream round it: a flat disc, seen at a slant. Where on the disc a place in the picture lies, in radii of the sun.
vec2 onStream(vec2 p) {
    return vec2(p.x * .95106 + p.y * .30902, (p.y * .95106 - p.x * .30902) / .115);
}

// Its light at s, away from the middle: lanes, each with its own pace; finer ones come in where the slant leaves room for them.
float streamLight(vec2 s, float away) {
    float turn = atan(s.y, s.x) * .15915, space = length(vec2(s.x, s.y / .115)) / away, m = 0., sum = 0.;
    for (int o = 0; o < 3; o++) {
        float n = 6. * exp2(float(o)), k = floor(away * n);
        float much = o == 0 ? .4 + .6 * smoothstep(1., 1.6, n * space / 23.) : (1. + .4 * float(o)) * (1. - smoothstep(1., 1.6, n * space / 46.));
        m += much * (skyLane(turn + .095 * uT * pow((k + .5) / n, -1.5) + hash(vec2(k, n)), 7. + 4. * float(o), k + n * 9.) - .5);
        sum += much * much;
    }
    return (.42 + m / sqrt(sum) * 1.05) * smoothstep(1.2, 1.3, away) * exp(-(away - 1.3) * 1.15) * (1. + .3 * s.x / away) * 2.1;
}

// First its far half, of which one sees what arrives bent round the sun, at b; then the near half at q.
void sunStream(vec2 q, vec2 b, float r, float a, float open, inout int index, inout float hot) {
    float end = 1.2 + 1.4 * open;
    for (int half_ = 0; half_ < 2; half_++) {
        bool behind = half_ == 0;
        vec2 s = onStream(behind ? b : q);
        float away = length(s);
        if (away < 1.2 || away > end || (behind ? s.y < 0. || r < a : s.y >= 0.)) continue;
        float v = streamLight(s, away) * (1. + uHole.y * .7) - max(0., away - 2.) * .22 + (1. - smoothstep(0., .12, end - away)) * .5 * (1. - open);
        int color = v > 1.22 ? 9 : v > .70 ? 8 : v > .40 ? 7 : v > .24 ? 6 : v > .13 ? 5 : 0;
        if (color > index || (!behind && r < a + .03 && color > 0)) {
            index = color;
            hot = color > 8 ? 1.5 : 1.;
        }
    }
}

vec3 skySun(vec2 q, ivec2 at) {
    float r = length(q), x = uHole.x, hot = 1.;
    float a = smoothstep(.09, .5, x), open = smoothstep(.5, 1., x), e = (r - a) * 46.;
    vec2 g = q * 46.;
    // The light from behind it arrives bent.
    float w = 1. - r * r / 6.;
    vec2 b = q * (1. - a * a * (.78 + .16 * open) * w * w / (r * r));
    vec3 behind = vec3(b.x * .2309, .26067 + b.y * .22292, -.96543 + b.y * .06019);
    int index = 0;
    if (e >= 0.) {
        ivec3 cell = vaultCell(behind);
        index = skyNow(skyTexel(cell), behind, at);
    }
    if (x < .5) {
        sunFlash(abs(g), x, index, hot);
    }
    // The ring draws itself from the top round both sides.
    float drawn = clamp((x - .1) / .4, 0., 1.) * 3.1416;
    if (e >= 0. && e < 60.) {
        sunRing(q, at, e, drawn, index, hot);
    }
    if (r < a) index = 0;
    if (x > .1 && x < .6) {
        sunPens(g, a, drawn, x, index);
    }
    sunStream(q, b, r, a, open, index, hot);
    if (open > 0.) {
        int rock = skyRock(g, open);
        if (rock >= 0) index = rock;
    }
    return uPal[index] * (index > 8 ? hot : 1.);
}

vec3 skyAt(vec3 way) {
    ivec3 cell = vaultCell(way);
    if (cell.z == 5 && uHole.x > 0.) {
        vec2 u = (vec2(cell.xy) + .5) / (float(VAULT_FACE) / 2.) - 1.;
        vec2 q = vec2(u.x, u.y * .96543 - .26067) / (u.y * .26067 + .96543) / .2309;
        if (dot(q, q) < 6.) return skySun(q, cell.xy);
    }
    return skyShow(cell, way);
}

#endif
