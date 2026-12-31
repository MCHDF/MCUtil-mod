#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:shone.glsl>
#include <mcutil:room.glsl>
#include <mcutil:tone.glsl>

// Puts the picture together while her room is open: the void, whoever stands in it in the void's light, and all lights with their glow.
//
// Once she has awakened a sphere of new colours runs out from her eye, uWave. Until here everything is drawn in the calm colours. Inside
// the sphere every pixel gets the colour that stands in the other ramp at the same place, and so light becomes dark. Two things are left out: what is
// drawn in pure red, which says that it is on the players' side and stays teal, and whatever is not of the void: the players, what they
// hold, and everything else the game has drawn.

uniform sampler2D Scene;
uniform sampler2D PlaceDepth;
uniform sampler2D Light;
uniform sampler2D Bloom;
#ifdef APART
uniform sampler2D Apart; // the light of everybody else's effects
#endif

layout(location = 0) out vec4 fragColor;

// The light on whoever stands in the void, and in the white one; and the colour its glow has.
const vec3 LIT = vec3(.16, .52, .60), LIT_AWAKE = vec3(.62, .66, .67), GLOW = vec3(.28, .72, .84);
const float BLOOM = .62;
/** Once the wave has run so far, it has left everything behind. */
const float PAST = 300.;

float bright(vec3 c) {
    return dot(c, vec3(.25, .6, .15));
}

// How far a brightness has come on each step of the calm ramp, 0 to 1, and at last how far beyond its brightest colour, up to 3.
mat3x4 stepsTo(float light) {
    return mat3x4(clamp((light - uBright[0]) * uSteep[0], 0., 1.), clamp((light - uBright[1]) * uSteep[1], 0., 1.),
            clamp((light - uBright[2]) * uSteep[2], vec4(0.), vec4(1., 3., 0., 0.)));
}

// All of these steps together: a place on the ramp, 0 to 9, and a little further for what is brighter than its last colour.
float placeOf(mat3x4 steps) {
    vec3 sums = vec4(1.) * steps;
    return sums.x + sums.y + sums.z;
}

// The colour that stands there on the white ramp.
vec3 whiteOf(mat3x4 steps) {
    return uPalB[0] + uWhiten[0] * steps[0] + uWhiten[1] * steps[1] + uWhiten[2] * steps[2];
}

vec3 whiteAt(float place) {
    int i = int(min(8., floor(place)));
    return mix(uPalB[i], uPalB[i + 1], min(1., place - float(i))) * (place > 9. ? 1. + (place - 9.) * .25 : 1.);
}

vec3 calmAt(float place) {
    int i = int(min(8., floor(place)));
    return mix(uPal[i], uPal[i + 1], min(1., place - float(i))) * (place > 9. ? 1. + (place - 9.) * .25 : 1.);
}

// How far the wave has run when it comes to something so far away along the view: over the sky and over herself it is a circle that grows round her eye.
float runTo(vec3 way, float away) {
    vec3 to = uWave.xyz - uEye;
    float straight = distance(way * away, to), far = length(to), c = dot(way, to) / (length(way) * far), a = acos(clamp(c, -1., 1.)), round = max(far, 14.) * a * 1.5;
    if (away >= 85.) return round;
    return c > 0. && far * sin(a) < 4.6 && away * length(way) > far * c - 1.5 ? min(straight, round) : straight;
}

// Whether it counts how far away something is. After the wave has passed it does only while lights go out or change places.
bool farCounts() {
    return uWave.w <= PAST || uTone.y > 0. || uFlip.z > 0.;
}

// Everything in the new colours as far as they have come. c is light, body what of the game is to be seen through it, mine whether there is any.
vec3 turned(vec3 c, vec3 body, bool mine, vec3 glow, vec3 way, float away) {
    vec3 her = uWave.xyz - uEye;
    if (uDisc.y > 0. && dot(way, her) > 0.) {
        vec3 look = normalize(way);
        glow *= mix(1., smoothstep(uDisc.x * .80, uDisc.x * 1.04, length(her - look * dot(look, her))), uDisc.y);
    }
    bool past = uWave.w > PAST;
    float d = farCounts() ? runTo(way, away) : 0., soft = .12 + .012 * max(0., uWave.w);
    float k = past ? 1. : smoothstep(uWave.w + soft, uWave.w - soft, d);
    float glows = mix(1., mine ? 0. : uTone.z, k), red = max(0., c.r - max(c.g, c.b)), redGlow = max(0., glow.r - max(glow.g, glow.b));
    vec3 before = c - vec3(red, 0., 0.) + (glow - vec3(redGlow, 0., 0.)) * GLOW * BLOOM * glows;
    float dark = uTone.y * mix(1. - k, 1., uDisc.z) * smoothstep(uTone.x - 1., uTone.x + 3.5, d);
    before *= 1. - dark;
    float side = red + redGlow * .5 * glows, light = bright(before);
    mat3x4 steps = stepsTo(light);
    vec3 calm = vec3(0.), after;
    if (side > .0008) {
        calm = calmAt(placeOf(stepsTo(side)));
    }
    if (mine) {
        // The light before them lies over them like a veil of ink, because light and dark have changed places.
        float place = placeOf(steps);
        after = mix(body, whiteAt(max(5.6, place)), smoothstep(.8, 6., place) * .85) * (1. - smoothstep(.02, .40, side));
        before += body * (1. - dark);
    } else {
        after = whiteOf(steps);
        if (uFlip.z > 0.) {
            float e = uFlip.w, within = smoothstep(uFlip.x - e, uFlip.x + e, d) * (1. - smoothstep(uFlip.y - e, uFlip.y + e, d)), place = placeOf(steps);
            after = whiteAt(max(0., mix(place, max(0., 8.8 - place * 1.1), within * uFlip.z)));
        }
        after *= 1. - clamp(side / (side + light + .02) * 1.6, 0., 1.);
    }
    if (past) return after + calm;
    float f = (d - uWave.w) / (.30 + .035 * max(0., uWave.w));
    vec3 front = uFront * (exp(-f * f * 3.) * 2.2 + exp(-max(0., -f) * 1.1) * step(f, 0.) * .30) * step(.01, uWave.w);
    return mix(before, after, k) + calm + front;
}

// Light that belongs to nobody of the void. Where it is white all round it cannot shine, so there it lies like coloured ink.
vec3 laid(vec3 c, vec4 light) {
    float strong = max(light.r, max(light.g, light.b)), white = smoothstep(.35, 1.2, bright(c));
    vec3 shining = c * (1. - light.a) + light.rgb, ink = light.rgb / max(strong, .0001) * min(1., .25 + strong * .35);
    return mix(shining, mix(c * (1. - light.a), ink, 1. - exp(-strong * 1.5)), white);
}

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    vec4 light = texelFetch(Light, at, 0);
    vec3 way = wayTo(texCoord * 2. - 1.), c = vec3(0.), scan = vec3(0.);
    float away = 90.;
    bool mine = false;
    // More than 1 says that nothing is to be seen but the void and what shines before it (see queen/fill.fsh).
    if (light.a <= 1. || Scan[0].w > 0.) {
        float world = texelFetch(WorldDepth, at, 0).r, near = texelFetch(HandDepth, at, 0).r;
        bool hand = near > 0. && near != world;
        mine = hand || world != texelFetch(PlaceDepth, at, 0).r;
        away = hand ? 0. : min(90., distanceAt(world));
        vec3 scene = texelFetch(Scene, at, 0).rgb, p = uEye + way * away;
        c = toLight(scene);
        if (mine && all(greaterThan(p, vec3(-.1))) && all(lessThan(p, vec3(19.1, 7.1, 19.1)))) {
            // The game has lit them with the lamps of the room. In the void its own light falls on them, and on a body more of it is grey than on what one holds.
            vec3 lit = mix(LIT, LIT_AWAKE, uTurns * smoothstep(-.3, 2.4, uWave.w - distance(p, uWave.xyz)));
            c = mix(c, pow(scene, vec3(2.2)) * (hand ? lit * 2. : mix(lit, vec3((lit.r + lit.g + lit.b) / 3.), .55) * 1.12), uRoom.w);
        }
        c = shone(c, world, hand, scan);
        if (hand) c = washed(c);
        c *= 1. - min(light.a, 1.);
    } else if (uTurns > .5 && farCounts()) {
        away = min(90., distanceAt(texelFetch(WorldDepth, at, 0).r));
    }
    vec3 glow = texture(Bloom, texCoord).rgb;
    if (uTurns > .5) {
        c = turned(mine ? light.rgb : c + light.rgb, c, mine, glow, way, away);
    } else {
        c += light.rgb + glow * mix(vec3(1.), GLOW, clamp((uRoom.w - .625) / .375, 0., 1.)) * BLOOM;
    }
#ifdef APART
    vec4 apart = texelFetch(Apart, at, 0);
    c = laid(c, vec4(apart.rgb + scan, apart.a));
#else
    c += scan;
#endif
    fragColor = vec4(c, 1.);
}
