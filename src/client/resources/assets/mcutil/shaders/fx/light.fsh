#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:frame.glsl>
#include <mcutil:noise.glsl>

// Every light effect: style.x picks the look, the other three numbers steer it. See docs/effects.md for the list.

uniform sampler2D WorldDepth;
uniform sampler2D HandDepth;

layout(location = 0) in vec3 place;
layout(location = 1) in vec2 uv;
layout(location = 2) in vec4 color;
layout(location = 3) in vec4 style;
layout(location = 4) in vec4 normal; // w: 0 hidden by the world, 1 in front of everything, 2 only on the surface it lies on

layout(location = 0) out vec4 light;

float line(float d, float w) {
    return smoothstep(w, w * .35, abs(d)) + .35 * exp(-abs(d) / (w * 2.2));
}

float seg(vec2 p, vec2 a, vec2 b) {
    vec2 q = p - a, e = b - a;
    return length(q - e * clamp(dot(q, e) / dot(e, e), 0., 1.));
}

float glyph(vec2 p, float s) {
    p = (p - .5) * vec2(1.25, 1.);
    float d = seg(p, vec2(0, -.36), vec2(0, .36));
    float a = hash(vec2(s, 1.)), b = hash(vec2(s, 2.)), c = hash(vec2(s, 3.));
    d = min(d, seg(p, vec2(0, .36 - a * .3), vec2(a > .5 ? .3 : -.3, .1 - b * .3)));
    if (b > .35) d = min(d, seg(p, vec2(0, -.05 - b * .2), vec2(c > .5 ? .28 : -.28, -.34 + c * .2)));
    if (c > .55) d = min(d, abs(length(p - vec2(a > .5 ? -.16 : .16, .12)) - .11));
    return smoothstep(.09, .03, d);
}

float circle(vec2 p, float r, float full, float turn, int kind) {
    float th = atan(p.y, p.x), t1 = th + turn, t2 = th - turn * 1.4, w = .011;
    float m = line(r - .955, w) + line(r - .90, w * .6) + line(r - .70, w * .7);
    float q = fract(t1 * 30. / 6.28318);
    m += step(.90, r) * step(r, .955) * smoothstep(.2, .1, abs(q - .5)) * .7;
    if (r > .72 && r < .88) {
        float u = t2 * 22. / 6.28318;
        m += glyph(vec2(fract(u), (r - .72) / .16), floor(u) + float(kind) * 31.) * 1.1;
    }
    float n = kind == 2 ? 8. : kind == 3 ? 5. : 6., s = kind == 2 ? 3. : 2., R = .70, dl = 9.;
    if (kind == 0) {
        for (int i = 0; i < 12; i++) {
            float h = float(i) * .5236;
            vec2 e = vec2(cos(h), sin(h));
            bool hour = i % 3 == 0;
            dl = min(dl, seg(p, e * (hour ? .50 : .58), e * .66) - (hour ? .012 : .004));
        }
        m += smoothstep(.014, .003, dl) + line(r - .10, w);
    } else {
        for (float i = 0.; i < n; i++) {
            float h = (i + .5) * 6.28318 / n + (kind == 3 ? 0. : turn * .3);
            dl = min(dl, abs(dot(p, vec2(cos(h), sin(h))) - cos(3.14159 * s / n) * R));
        }
        if (r < R) m += line(dl, w * .8);
        m += line(r - R * cos(3.14159 * s / n), w * .6) * .6;
    }
    float ang = fract(th / 6.28318 + .5);
    m *= smoothstep(full * 1.15, full * 1.15 - .12, ang);
    m += exp(-abs(ang - full * 1.15) * 30.) * step(full, .98) * exp(-abs(r - .8) * 9.) * .8;
    m *= .55 + .45 * fbm(p * 5. + Time * .8) * 2.;
    return m + .05 * (1. - r);
}

float shield(vec2 p, float strength, float tiles, float rim) {
    vec2 h = p * vec2(tiles, tiles * .5);
    h.x *= 1.1547;
    vec2 g = vec2(h.x, h.y + h.x * .5), i = floor(g), q = fract(g);
    float v = mod(i.x + i.y, 3.), ca = step(1., v), cb = step(2., v);
    vec2 ma = step(q.xy, q.yx);
    float e = dot(ma, 1. - q.yx + ca * (q.x + q.y - 1.) + cb * (q.yx - 2. * q.xy));
    float id = hash(i + ca - cb * ma), pulse = .5 + .5 * sin(Time * 3. + id * 6.28);
    return (smoothstep(.09, .0, e) * (.5 + pulse * .5) + .05 + .16 * pulse * id) * (.35 + rim * 1.4) * strength + rim * .35 * strength;
}

// Leaves out what the world or the hand hides, and gives how much of the rest to keep.
float seen(int st) {
    ivec2 at = ivec2(gl_FragCoord.xy);
    float world = texelFetch(WorldDepth, at, 0).r, hand = texelFetch(HandDepth, at, 0).r;
    if (hand > 0. && hand != world) discard;
    if (normal.w > 1.5) {
        if (dot(normal.xyz, place) > 0. || abs(distanceAt(world) - distanceAt(gl_FragCoord.z)) > .015) discard;
        return 1.;
    }
    if (gl_FragCoord.z < world) discard;
    // A spark that all but touches the eye would fill the screen with white.
    float close = smoothstep(.15, .7, length(place));
    return st == 6 ? clamp((distanceAt(world) - distanceAt(gl_FragCoord.z)) / .3, 0., 1.) * close : close;
}

void main() {
    int st = int(style.x + .5);
    float keep = normal.w > .5 && normal.w < 1.5 ? 1. : seen(st);
    float a = style.y, b = style.z, c = style.w;
    vec2 p = uv;
    float r = length(p), m = 0., dark = 0.;
    vec3 col = color.rgb;
    if (st == 0) { // glow
        if (r > 1.) discard;
        m = exp(-r * r * 6.) * (1. - r) * 1.3 + exp(-r * r * 60.) * 1.4 * a;
    } else if (st == 1) { // energy
        float e = abs(p.y), n = fbm(vec2(p.x * a - Time * b, p.y * 1.4 + c));
        m = exp(-e * e * 7.) * (.15 + n * n * 2.6) + exp(-e * e * 80.) * (1.1 + n);
        col = mix(col, vec3(dot(col, vec3(.16))) + col * .95, exp(-e * e * 90.));
    } else if (st == 2) { // lightning
        float e = p.y + (fbm(vec2(p.x * a * 2. - Time * 7., c + floor(Time * 24.) * 3.1)) - .47) * b * (1. - pow(abs(p.x * 2. - 1.), 4.)) * 2.;
        m = .9 * exp(-abs(e) * 26.) * 3. + exp(-abs(e) * 7.) * .8;
    } else if (st == 3) { // wave
        float n = fbm(vec2(atan(p.y, p.x) * 3., r * 4. - Time * 1.5 + c)), d = r - a;
        m = exp(-d * d / (b * b)) * (.5 + n) + exp(-d * d / (b * b * .05)) * 1.3;
        m *= smoothstep(1., .93, r);
        if (d < 0.) m += exp(d * 6.) * .25 * n;
    } else if (st == 4) { // magic circle
        if (r > 1.) discard;
        m = circle(p, r, a, b, int(c + .5));
    } else if (st == 5) { // shield
        float f = pow(1. - abs(dot(normalize(normal.xyz), normalize(place))), 2.);
        m = shield(p, a, b, f);
    } else if (st == 6) { // smoke
        float n = fbm(p * 1.5 + vec2(c * 7.3, c * 3.1 - Time * 1.1));
        float k = n + .75 * (1. - r) - .55 - a * .7;
        m = smoothstep(0., .28, k) * (1. - a) * 1.3;
        dark = b * smoothstep(0., .2, k) * (1. - a) * color.a;
        col *= .35 + smoothstep(.0, .4, k) * 1.6;
    } else if (st == 7) { // streak
        float e = abs(p.y);
        m = exp(-e * e * 18.) * pow(max(0., 1. - abs(p.x)), 1.4) * 2.;
    } else if (st == 8) { // disc of a black hole
        float th = atan(p.y, p.x);
        if (r > 1. || r < .18) discard;
        float n = fbm(vec2(th * 2.5 + 7. / (r + .12) - Time * 3.5, r * 7.)) * .6
                + fbm(vec2(-th * 4. + 9. / (r + .2) - Time * 5., r * 16. + 4.)) * .6;
        m = pow(n, 2.4) * 3.2 * smoothstep(1., .45, r) * smoothstep(.18, .34, r) * a;
        col = mix(vec3(1., .85, .6), col, smoothstep(.22, .7, r));
    } else if (st == 9) { // cracks
        if (r > 1.) discard;
        vec3 v = cells(p * 3.2 + c);
        float e = 1. - smoothstep(.0, .085 * (1. - r * .7), v.x), n = fbm(p * 4. + c);
        m = (e * 2.2 + exp(-v.x * 14.) * .35) * smoothstep(a, a - .3, r + n * .25) * b;
    } else if (st == 10) { // shadow
        dark = color.a * exp(-r * r * 4.) * smoothstep(1., .5, r);
    } else if (st == 11) { // aura
        float f = 1. - abs(dot(normalize(normal.xyz), normalize(place)));
        m = pow(f, 2.) * 1.5 + .10 + a * .5;
        m *= .75 + .25 * sin((place.y + Camera.y) * 40. - Time * 9.) * b;
    } else if (st == 12) { // mist
        float e = abs(p.y), k = smoothstep(0., .25, p.x) * smoothstep(1., .75, p.x), n = fbm(vec2(p.x * 5. - Time * 3., p.y * 3. + c));
        m = k * exp(-e * e * 3.) * n * 1.1;
    } else if (st == 13) { // sweep of a blade
        float n = fbm(vec2(p.x * a + c, p.y * 1.2)), body = smoothstep(1., .55, abs(p.y) + n * .3);
        m = body * (.3 + 1.4 * pow(max(0., p.y * .5 + .5), 3.)) * (1. - b);
        col *= .6 + n;
    } else if (st == 14) { // black disc
        dark = color.a * smoothstep(1.02, .98, r);
    } else if (st == 15) { // frame
        float d = abs(max(abs(p.x), abs(p.y)) - .92);
        m = smoothstep(.09, .02, d) * 1.2 + .12;
    } else if (st == 16) { // ink
        float e = abs(p.y), n = noise(vec2(p.x * a, c));
        dark = color.a * smoothstep(1., .72, e + n * .25);
        m = smoothstep(.35, .0, abs(e - .45 - n * .15)) * .45 * (1. - b);
    } else if (st == 18) { // water lying flat: a murky, b how much it glimmers, c seed
        // In the game's own pixels, and thicker the further one looks through it; paler where something stands in it.
        vec2 w = floor((place.xz + Camera.xz) * 16.) / 16.;
        float world = texelFetch(WorldDepth, ivec2(gl_FragCoord.xy), 0).r, here = distanceAt(gl_FragCoord.z);
        float deep = (distanceAt(world) - here) * length(place) / max(here, .01);
        float flat_ = abs(normalize(place).y), n = fbm(w * .55 + vec2(Time * .16, -Time * .11) + c);
        float ridge = 1. - abs(2. * fbm(w * .9 + n * 1.6 + vec2(-Time * .13, Time * .19) + c * 1.7) - .94);
        float glint = pow(clamp(ridge, 0., 1.), 14.) * smoothstep(.36, .62, n);
        float cover = 1. - exp(-deep * a);
        dark = cover * color.a;
        m = cover * (.30 + .75 * n + 1.1 * pow(1. - flat_, 3.)) + glint * b * min(1., deep * 4.) + .9 * exp(-deep * 9.) * (.35 + n);
    } else if (st == 21) { // soft band, only for 공허의 여왕, as are the next two
        float e = max(abs(p.x), abs(p.y));
        m = smoothstep(1., .2, e) * a;
        dark = color.a * smoothstep(1., .75, e);
    } else if (st == 22) { // curtain of light
        float e = 1. - abs(p.y), n = fbm(vec2(p.y * 3.5 + c, Time * .22 + c * 3.)) * .75 + noise(vec2(p.y * 9. + c * 5., Time * .5)) * .25;
        m = e * e * pow(n, 1.7) * 1.5 * pow(max(0., 1. - p.x), 1.5) * smoothstep(0., .22, p.x) * a;
    } else if (st == 23) { // square mote
        float e = max(abs(p.x), abs(p.y));
        m = step(e, .20) * a + exp(-r * r * 7.) * (1. - min(1., r)) * .34 * b;
    } else { // wash: a colour laid over a surface
        m = 1.;
        dark = color.a;
    }
    light = vec4(col * m * color.a, dark) * keep;
}
