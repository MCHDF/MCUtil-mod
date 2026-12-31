#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:queen.glsl>
#include <mcutil:void_dots.glsl>
#include <mcutil:void_vault.glsl>

// Paints the sky of the void once into its texture (see include/void_vault.glsl): clouds in eight colours, dithered from one to the next,
// and stars. All of it stands in the sky by direction, so nothing shows where two faces of the cube meet.

layout(location = 0) out vec4 fragColor;

// Three random numbers of a place, 0 to 1 (PCG 3D).
uvec3 pcg(uvec3 q) {
    q = q * 1664525u + 1013904223u;
    q.x += q.y * q.z;
    q.y += q.z * q.x;
    q.z += q.x * q.y;
    q ^= q >> 16u;
    q.x += q.y * q.z;
    q.y += q.z * q.x;
    q.z += q.x * q.y;
    return q;
}

vec3 random(vec3 c) {
    return vec3(pcg(uvec3(ivec3(c))) >> 8u) / 16777216.;
}

// Smooth noise in space, about -1 to 1, and four ways to lay finer and finer noise over it.
float grain(vec3 p) {
    vec3 i = floor(p), f = p - i, w = f * f * f * (f * (f * 6. - 15.) + 10.);
    float n = 0.;
    for (int k = 0; k < 8; k++) {
        vec3 c = vec3(k & 1, k >> 1 & 1, k >> 2), b = mix(1. - w, w, c);
        n += dot(random(i + c) * 2. - 1., f - c) * b.x * b.y * b.z;
    }
    return n * 1.5;
}

const mat3 FINER = mat3(0., 1.6, 1.2, -1.6, .72, -.96, -1.2, -.96, 1.28);

float soft(vec3 p, int n) {
    float s = 0., a = .5;
    for (int i = 0; i < n; i++) {
        s += a * grain(p);
        p = FINER * p + 7.3;
        a *= .5;
    }
    return s;
}

float puff(vec3 p, int n) {
    float s = 0., a = .5;
    for (int i = 0; i < n; i++) {
        s += a * abs(grain(p));
        p = FINER * p + 7.3;
        a *= .52;
    }
    return s;
}

float thread(vec3 p, int n) {
    float s = 0., a = .5, w = 1.;
    for (int i = 0; i < n; i++) {
        float r = 1. - abs(grain(p));
        r *= r;
        r *= r;
        s += a * r * w;
        w = clamp(r * 1.5, 0., 1.);
        p = FINER * p + 7.3;
        a *= .55;
    }
    return s;
}

// A nebula: gas on the arms of a whirl, dust in front of it, both lit from its heart.
struct Cloud {
    vec3 heart;   // the way to its middle
    float size;
    float arms;
    float wind;   // how tightly its arms are wound
    float turn;
    float squash;
    float plume;  // how far it reaches out to one side
    float warp;
    float bare;   // how wide the calm place in its middle is
    float seed;
};

const vec3 BED = vec3(.74319, .29237, .60182);
const Cloud GREAT = Cloud(VAULT_SUN, 1., 2., 2., .455, .66, .30, 24., 0., 0.);
const Cloud ROSE = Cloud(BED, 2.05, 4., .8, .3, .86, 0., 16., 12., 200.);

// Where in the whirl a direction lies.
struct Spot {
    float away; // from its heart, in degrees of a whirl of size 1
    float arm;  // 1 on an arm, -1 between two
    vec3 along; // a place for noise that runs along the arms
};

Spot whirl(Cloud c, vec3 d, int n) {
    vec3 right = normalize(vec3(-c.heart.z, 0., c.heart.x));
    vec2 g = vec2(dot(d, right), dot(d, cross(right, c.heart)));
    g = g / max(length(g), 1e-4) * degrees(acos(clamp(dot(d, c.heart), -1., 1.))) * c.size;
    vec3 q = d * 2.2 * c.size + c.seed;
    vec2 e = g + vec2(soft(q + 3., n), soft(q + 21., n)) * c.warp;
    float s = sin(c.turn), k = cos(c.turn);
    e = vec2(e.x * k + e.y * s, (e.y * k - e.x * s) / c.squash);
    float away = length(e);
    away *= 1. + .27 * c.plume - c.plume * ramp(-.2, 1., dot(e / max(away, 1e-3), vec2(.94, .34)));
    float r = log(max(away, 3.) / 50.), t = atan(e.y, e.x) - .35 - c.wind * r;
    return Spot(away, cos(c.arms * t), vec3(cos(t), sin(t), r * .55));
}

float dust(Cloud c, vec3 d, int n) {
    Spot spot = whirl(c, d, 2);
    return .28 - ramp(38., 60., spot.away) * 1.5 + spot.arm * .40 * ramp(8., 24., spot.away) - ramp(27., 16., spot.away) * 1.1
            + (puff(spot.along * 1.6 + d * 2.6 * c.size + 9. + c.seed, n) - .30) * 4.2;
}

float nebula(Cloud c, vec3 d) {
    float an = acos(clamp(dot(d, c.heart), -1., 1.)) * c.size, tau = 0., s = 0., thick = dust(c, d, 6);
    // How much dust lies between here and the light of the heart.
    vec3 to = normalize(c.heart - d * dot(d, c.heart));
    for (int i = 0; i < 10; i++) {
        float stride = .004 * pow(1.42, float(i));
        s += stride;
        if (s > an) break;
        tau += stride * clamp(dust(c, normalize(d + to * s / c.size), 4) * 1.5, 0., 1.);
    }
    Spot spot = whirl(c, d, 4);
    float through = exp(-tau * 9.), light = exp(-pow(an / .70, 1.5));
    float inside = ramp(64., 16., spot.away) * mix(.25, 1., ramp(c.bare * .4, c.bare + .001, spot.away));
    float arm = .5 + .5 * spot.arm * ramp(6., 22., spot.away);
    float gas = inside * (.5 + 1.5 * light + arm * (.7 + 1.6 * light) + thread(spot.along * 3.2 + 5. + c.seed, 5) * (1. + arm * 1.2 + 2.6 * light)) * (.45 + .55 * through);
    float body = .2 + .9 * inside + through * (1. + 5.6 * light) * ramp(64., 44., spot.away);
    return mix(gas, body, ramp(0., .14, thick) * .92);
}

// The band of the galaxy, from the south-west over the north-west down into the north-east; many: how crowded its stars stand.
const vec3 POLE = vec3(.57923, .57358, .57923);

float band(vec3 d, out float many) {
    float y = degrees(asin(clamp(dot(d, POLE), -1., 1.))) + soft(d * 2. + 80., 3) * 10.;
    float heart = ramp(.35, 1., dot(d, normalize(vec3(-.62, .72, -.30))));
    vec3 q = d + POLE * dot(d, POLE) * 3.4, z = q * 2.3 + 30.;
    z += .6 * vec3(soft(z * 1.3, 3), soft(z * 1.3 + 9., 3), soft(z * 1.3 + 18., 3));
    float w = mix(6., 11., heart), b = exp(-y * y / w / w), wide = exp(-y * y / w / w / 5.);
    float beside = (y - 1.) / w * .9;
    float cut = min(1., ramp(.38, .60, thread(z, 6) + .10 * b) + .35 * ramp(.36, .60, thread(z * 2.3, 5))) * exp(-beside * beside);
    many = b * (1. - .9 * cut) * (.5 + .9 * heart);
    return (b * (1.5 + 2.9 * heart) * (.55 + 1.5 * puff(q * 5. + 3., 5)) + wide * (.75 + .6 * heart)) * (1. - .80 * cut);
}

// Flat coordinates round c: x to the right, y up, one unit is k.
vec2 flatten(vec3 d, vec3 c, float k) {
    vec3 right = normalize(vec3(-c.z, 0., c.x));
    return vec2(dot(d, right), dot(d, cross(right, c))) / max(dot(d, c), .05) / k;
}

// The faint one below the horizon in the west: old threads of light.
const vec3 BELOW = vec3(-.64240, -.76604, .02243);

float veil(vec2 p) {
    vec2 q = p + vec2(soft(vec3(p * 1.4, 50.), 4), soft(vec3(p * 1.4, 60.), 4)) * .8;
    float inside = 1. - ramp(.35, 1.25, length(p * vec2(.8, 1.2) + soft(vec3(p * 1.3, 70.), 3) * .6));
    return inside * (.9 + 3.4 * thread(vec3(q.x * 1.2 + q.y * .5, q.y * 2.6, 75.), 6));
}

// Far galaxies: where; radius in texels, how flat they look, turned by, how tightly wound.
const vec3 GALAXIES[4] = vec3[4](vec3(.85649, .45399, -.24559), vec3(-.60967, .13917, -.78034), vec3(-.23117, .54464, .80618), vec3(.80661, -.40674, .42888));
const vec4 GALAXY_LOOKS[4] = vec4[4](vec4(15., .52, .6, 2.6), vec4(11., .20, -.5, 0.), vec4(9., .85, 0., 2.2), vec4(8., .42, 1.1, 2.4));

float galaxies(vec3 d) {
    float s = 0.;
    for (int i = 0; i < 4; i++) {
        vec3 c = GALAXIES[i];
        vec4 g = GALAXY_LOOKS[i];
        if (dot(d, c) < .99) continue;
        vec2 p = flatten(d, c, g.x / float(VAULT_FACE / 2));
        float k = cos(g.z), t = sin(g.z);
        p = vec2(p.x * k + p.y * t, (p.y * k - p.x * t) / g.y);
        float l = length(p);
        if (l > 1.) continue;
        float arms = g.w > 0. ? cos(2. * (atan(p.y, p.x) + g.w * log(l + .02))) : .3;
        s = max(s, 8.6 * exp(-l * l * 42.) + (1. - l) * (3.6 + 3. * arms * ramp(.1, .3, l)) * step(l, .96));
    }
    return s;
}

// How crowded the stars stand in a direction, and the young groups of bright ones.
float crowd(vec3 d) {
    return exp(3.4 * soft(d * 2.3 + 60., 2) + 2.6 * soft(d * 8. + 70., 2));
}

const vec3 GROUPS[3] = vec3[3](BED, vec3(-.35459, .74314, .56745), vec3(.76781, -.22495, -.59988));
const vec3 GROUP_SIZES = vec3(1700., 2600., 2200.);

float group(vec3 d) {
    float s = 0.;
    for (int i = 0; i < 3; i++) {
        s += exp(-(1. - dot(d, GROUPS[i])) * GROUP_SIZES[i]);
    }
    return s;
}

// How much of the sky a texel covers, against one in the middle of its face.
float share(vec2 u) {
    return pow(1. + dot(u, u), -1.5);
}

vec2 onFace(ivec2 texel) {
    return (vec2(texel) + .5) / float(VAULT_FACE / 2) - 1.;
}

// A brilliant star in this texel: how long the arms of its cross are, 0 where there is none.
int gleam(ivec2 p, int face) {
    if (min(p.x, p.y) < 5 || max(p.x, p.y) > VAULT_FACE - 6) return 0;
    vec3 r = random(vec3(p, 900 + face));
    if (r.x > .022) return 0;
    vec2 u = onFace(p);
    vec3 d = vaultWay(u, face);
    float many;
    band(d, many);
    return r.x < share(u) * (.00010 * crowd(d) * (1. + many) + .020 * group(d)) ? 2 + int(r.y * r.y * 2.99) : 0;
}

const ivec2 SIDES[4] = ivec2[4](ivec2(1, 0), ivec2(-1, 0), ivec2(0, 1), ivec2(0, -1));

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    int face = at.x / VAULT_FACE;
    ivec2 texel = at - ivec2(face * VAULT_FACE, 0);
    vec2 u = onFace(texel);
    vec3 d = vaultWay(u, face), r = random(vec3(texel, face));

    float many, an = acos(clamp(dot(d, VAULT_SUN), -1., 1.)), low = ramp(-.35, .02, d.y);
    float val = .12 + soft(d * 1.7 + 50., 4) * 1.6;
    val = max(val, band(d, many));
    if (an < 1.25) val = max(val, nebula(GREAT, d));
    if (dot(d, BED) > .80) val = max(val, nebula(ROSE, d) * .92);
    if (dot(d, BELOW) > .50) val = max(val, veil(flatten(d, BELOW, .62)));
    val = max(val, galaxies(d));
    val *= mix(.80, 1., low);

    int cloud = int(clamp(floor(val + .5 + (dots(texel) - .5) * .35), 0., 7.)), star = -1;
    float seed = r.z, p = share(u) * mix(.65, 1., low);
    if (r.x < p * (.006 * crowd(d) + .11 * many)) {
        star = max(r.y < .62 ? 4 : 5, min(cloud + (r.y < .8 ? 1 : 2), 6));
    }
    if (r.x < p * (.0008 * crowd(d) + .0035 * many + .09 * group(d))) {
        star = 7;
    }
    // A brilliant star, here or as far away as the arms of its cross reach.
    for (int k = 0; k < 17; k++) {
        int n = (k + 3) / 4;
        ivec2 c = k == 0 ? ivec2(0) : SIDES[k % 4] * n;
        int len = gleam(texel + c, face);
        if (len >= max(n, 1)) {
            int i = n == 0 ? 9 : n == 1 ? 8 : n == 2 ? (len > 2 ? 7 : 6) : n == 3 ? (len > 3 ? 6 : 5) : 5;
            if (i > star) {
                star = i;
                seed = random(vec3(texel + c, 900 + face)).z;
            }
        }
    }
    if (star <= cloud) star = -1;
    fragColor = star < 0 ? vec4(uPal[cloud], float(cloud)) : vec4(float(star), floor(seed * 25.), 0., float(cloud + 10));
}
