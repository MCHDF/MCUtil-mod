#include <mcutil:beyond.glsl>

// A forest without end in a pale night: a moon far too large hangs low behind the trees, torn clouds above, and row after row
// of trunks that are only shadows in the mist.

const vec3 MOON = vec3(.3311, .2504, -.9097);

float toMoon(vec3 way) {
    return acos(clamp(dot(way, MOON), -1., 1.));
}

// The mist itself: what everything far away turns into.
vec3 mist(vec3 way) {
    float up = way.y, near = exp(-toMoon(way) * 1.9);
    vec3 c = mix(vec3(.545, .585, .578), vec3(.235, .260, .280), smoothstep(-.02, .90, up));
    c = mix(c, vec3(.440, .470, .460), smoothstep(.02, -.30, up));
    return c + vec3(.29, .30, .27) * near * near + vec3(.10, .105, .10) * near;
}

// How much of the direction one row of trees hides: `many` of them all round, `high` where they are lost in the mist.
float row(float a, float h, float many, float wide, float high, float seed) {
    float x = a / TAU * many, on = 0.;
    for (int i = -1; i <= 1; i++) {
        float k = floor(x) + float(i), id = mod(k + many, many) + seed, n = hash(vec2(id, 1.7)), m = hash(vec2(id, 9.1));
        // Across the trunk and up it, both in the same measure.
        float u = (x - k - .15 - .7 * n) * TAU / many;
        u += sin(h * (5. + 6. * m) / (high * 2.) + id) * wide * .35 * h / high;
        float w = wide * (.55 + .75 * m), d = abs(u) - w * (1. - .30 * h / high) - w * 1.3 * exp(-max(h, 0.) / (w * 1.6));
        for (int j = 0; j < 3; j++) {
            float from = high * (.22 + .24 * float(j) + .16 * hash(vec2(id, float(j) + 3.))), way = hash(vec2(id, float(j) + 11.)) < .5 ? -1. : 1.;
            float v = u * way, long_ = w * (5.5 - float(j) + 3. * n);
            if (v > 0. && v < long_) {
                float t = v / long_;
                d = min(d, abs(h - from - long_ * (.75 * t + .35 * t * t * (m - .3))) - w * .34 * (1. - t) - .0012);
            }
        }
        on = max(on, step(d, 0.));
    }
    return on;
}

vec3 sky(vec3 way) {
    vec3 d = pixels(way, 520.);
    float up = d.y, near = toMoon(d);
    vec3 c = mist(d);

    // Clouds torn open: behind them it is night.
    vec2 q = d.xz / (abs(up) + .22);
    float n = fbm(q * .9 + vec2(T * .012, -T * .008)), m = fbm(q * 2.3 + 20. - vec2(T * .02, 0.));
    float torn = smoothstep(.50, .33, n * .7 + m * .3) * smoothstep(.10, .42, up);
    c = mix(c, vec3(.030, .038, .052) + stars(way, 60., .10, .13) * .5, torn * .85);
    c += vec3(.13, .135, .125) * smoothstep(.05, .0, abs(n * .7 + m * .3 - .47)) * smoothstep(.10, .5, up) * (.35 + 2. * exp(-near * 1.5));

    // The moon, with its seas and craters; the mist eats it from below.
    const float WIDE = .262;
    if (near < WIDE + .02) {
        vec3 side = normalize(cross(MOON, vec3(0., 1., 0.))), top = cross(side, MOON);
        vec2 p = vec2(dot(d, side), dot(d, top)) / sin(WIDE);
        float seas = smoothstep(.42, .62, fbm(p * 1.7 + 5.2)), r = length(p);
        vec3 body = mix(vec3(.93, .93, .87), vec3(.70, .72, .69), seas * .8);
        for (int i = 0; i < 7; i++) {
            vec2 at = (vec2(hash(vec2(i, 2.)), hash(vec2(i, 5.))) - .5) * 1.5;
            float wide = .05 + .11 * hash(vec2(i, 8.)), e = length(p - at) - wide;
            body *= 1. - .13 * step(e, 0.) + .05 * step(abs(e + .01), .012);
        }
        body *= 1. - .20 * smoothstep(.55, 1., r);
        c = mix(c, body, step(near, WIDE) * (.45 + .55 * smoothstep(.02, .32, up)) * (1. - .5 * (1. - torn) * smoothstep(.35, .7, m) * step(.1, up)));
    }

    // The trees nobody will ever get to, the farthest first.
    float a = atan(d.x, -d.z), h = d.y / length(d.xz);
    if (h > -.12 && h < 1.2) {
        vec3 fog = mist(normalize(vec3(d.x, .05 * length(d.xz), d.z)));
        for (int i = 0; i < 3; i++) {
            float k = float(i), high = .26 + .24 * k;
            float there = smoothstep(high, high * .35, h) * smoothstep(-.03, .035 + .02 * k, h);
            if (there > 0.) c = mix(c, mist(d) * (.84 - .15 * k), row(a, h, 84. - 26. * k, .010 + .007 * k, high, 30. * k) * there * (.62 + .15 * k) * mix(.45, 1., smoothstep(.20, .42, near)));
            // Mist drifts between one row and the next.
            float drift = cloud(vec3(d.xz * (4. - k) + vec2(T * .03, k * 9.), h * 9. - T * .02));
            c = mix(c, fog * 1.04, smoothstep(.16 + .05 * k, .0, h) * smoothstep(-.12, -.02, h) * (.25 + .55 * drift));
        }
    }
    return c;
}

vec4 air(vec3 way, float far, vec3 at) {
    // It lies on the ground, two or three blocks high, and is moving.
    float low = max(at.y, -1.), top = max(Eye.y, -1.), high = 2.4, dy = low - top;
    float lies = abs(dy) < .05 ? exp(-low / high) : high * (exp(-top / high) - exp(-low / high)) / dy;
    float drift = cloud(vec3(at.x * .13 + T * .07, at.y * .22, at.z * .13 - T * .04));
    float k = max(0., far - 9.) * .0125 + max(0., far - 5.) * .055 * lies * (.45 + 1.1 * drift);
    // None of it comes in over the stumps of the walls.
    vec2 past = max(Room.xy - at.xz, at.xz - Room.zw);
    k *= smoothstep(.9, 5., max(max(past.x, past.y), at.y - State.x));
    // And what is high up is lost in it.
    float above = smoothstep(15., 46., at.y + (drift - .5) * 9.);
    return vec4(mist(way) * mix(1., .97, above), 1. - exp(-k) * (1. - above));
}
