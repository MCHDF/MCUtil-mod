#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:noise.glsl>
#include <mcutil:queen.glsl>
#include <mcutil:void_colors.glsl>
#include <mcutil:void_dots.glsl>
#include <mcutil:void_pillars.glsl>

// Light that lies on the floor, in texels: warnings, the gaze of 공허의 여왕 with the pillars' shadows in it, rings, the hand of the eclipse.

layout(location = 0) in vec2 spot;

layout(location = 0) out vec4 fragColor;

const float PI = 3.14159;
const float TAU = 6.28318;

/** What lies in this texel so far: the glow, bright lines, light that keeps its teal, and shadow. */
float glow = 0.;
float line = 0.;
float calm = 0.;
float shadow = 0.;

// Under her: a pool of light in twelve rays.
void under(vec2 p) {
    vec2 q = p - uUnder.xy;
    float r = length(q), ray = .5 + .5 * cos(atan(q.x, q.y) * 12.);
    glow = max(glow, uUnder.w * exp(-r * r / (uUnder.z * uUnder.z)) * (.35 + .65 * ray * smoothstep(.6, 2.2, r)));
}

float hidden(vec2 p) {
    return hides(uLamp, vec3(p.x, .02, p.y));
}

// Her gaze: a fan of light from her eye; where a pillar stands before it one is safe.
void gaze(vec2 p) {
    vec2 q = p - uLamp.xz;
    float a = mod(atan(q.x, q.y) - uGaze.x + PI, TAU) - PI, r = length(q), inside = (uGaze.y - abs(a)) * r, much = uGaze.z;
    if (inside <= 0.) return;
    float h = hidden(p), rim = max(abs(h - hidden(p + vec2(.0625, 0.))), abs(h - hidden(p + vec2(0., .0625))));
    float ray = noise(vec2(a * 46., uT * .7)) * .6 + noise(vec2(a * 120., 3. - uT)) * .4;
    if (h < .5) {
        glow = max(glow, much * (.46 + .46 * ray));
        line = max(line, much * step(inside, .13));
        line = max(line, much * .7 * step(abs(fract(r * .5 - uT * 1.6) - .5), .035) * step(.45, ray));
    }
    line = max(line, rim * much);
    shadow = max(shadow, h * much * .55);
}

void ringLight(vec2 p, vec4 ring) {
    float r = distance(p, ring.xy) - ring.z;
    line = max(line, ring.w * step(abs(r), .10));
    glow = max(glow, ring.w * .75 * exp(r * 1.5) * step(r, 0.));
    glow = max(glow, ring.w * .5 * exp(-r * 2.4) * step(0., r));
}

// Where a crystal comes down: a ring that fills as it comes near, and the glow that it leaves.
void warning(vec2 p, vec4 mark) {
    vec2 q = p - mark.xy;
    float r = length(q), near = mark.z, after = mark.w, before = 1. - after;
    if (r > 1.5) return;
    line = max(line, step(abs(r - 1.02), .045) * min(1., near * 4.) * before);
    glow = max(glow, (.25 + .45 * near) * step(r, near) * before);
    line = max(line, step(abs(r - near), .04) * .8 * before);
    line = max(line, step(r, .98) * step(.72, r) * step(abs(fract(atan(q.x, -q.y) * 1.90986) - .5) * r, .05) * .6 * before);
    if (after <= 0.) return;
    if (uAwake > .5) {
        calm = max(calm, after * (exp(-r * r * 2.6) * .8 + step(abs(r - 1.02), .04)));
    } else {
        glow = max(glow, after * exp(-r * r * 2.2) * 1.3);
    }
}

// One of the five steps of a glow.
vec3 level(int k) {
    return k <= 0 ? vec3(0.) : uPal[min(k, 5) + 3];
}

void main() {
    ivec2 texel = ivec2(floor(spot * 16.));
    vec2 p = (vec2(texel) + .5) / 16.;
    if (uUnder.w > 0.) under(p);
    if (uGaze.z > 0.) gaze(p);
    for (int i = 0; i < 3; i++) {
        if (uRing[i].w > 0.) ringLight(p, uRing[i]);
    }
    for (int i = 0; i < 12; i++) {
        if (uMark[i].z > 0.) warning(p, uMark[i]);
    }
    float d = (dots(texel) - .5) * .9;
    int bright = int(floor(glow * 5. + .5 + d)), still = int(floor(calm * 5. + .5 + d));
    if (bright <= 0 && still <= 0 && line <= .12 && shadow <= 0.) discard;
    vec3 c = level(bright);
    if (line > .12) c = max(c, line > .8 ? uPal[9] : line > .45 ? uPal[8] : uPal[7]);
    fragColor = vec4(c + calmed(level(still)), shadow);
}
