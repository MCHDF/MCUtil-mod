#include <mcutil:beyond.glsl>

// The black castle at the hour of an eclipse: a black sun over the gate the knight comes from, its light the colour of the
// fire of souls.

const vec3 SUN = vec3(0., .3987, -.9171);

vec3 horizon(vec3 way) {
    float toSun = max(0., dot(normalize(way * vec3(1., .2, 1.)), vec3(0., 0., -1.)));
    return mix(vec3(.115, .172, .205), vec3(.190, .345, .375), toSun * toSun * toSun);
}

vec3 sky(vec3 way) {
    vec3 d = pixels(way, 420.);
    float up = d.y;
    vec3 c = mix(horizon(d), vec3(.022, .032, .052), smoothstep(-.02, .75, up));
    c = mix(c, vec3(.018, .030, .038), smoothstep(.02, -.45, up));
    c += stars(way, 60., .10, .13) * smoothstep(.05, .4, up) * vec3(.75, .95, 1.) * .8;

    // Clouds that stream out of the sun.
    if (up > .02) {
        vec2 q = d.xz / (up + .16);
        float n = fbm(q * 1.15 + vec2(T * .010, T * .022)), m = fbm(q * 2.6 - vec2(T * .015, 0.));
        float cover = smoothstep(.40, .74, n * .75 + m * .25);
        float near = max(0., dot(d, SUN));
        vec3 lit = mix(vec3(.030, .045, .060), vec3(.17, .32, .36), pow(near, 9.) + .25 * smoothstep(.5, .72, m) * pow(near, 3.));
        c = mix(c, lit, cover * smoothstep(.02, .20, up) * .85);
    }

    // The sun, and what burns around it.
    float a = acos(clamp(dot(d, SUN), -1., 1.));
    vec3 side = normalize(cross(SUN, vec3(0., 1., 0.))), top = cross(side, SUN);
    float turn_ = atan(dot(d, top), dot(d, side));
    float rays = noise(vec2(turn_ * 5. + 40., T * .12)) * .6 + noise(vec2(turn_ * 13. + 90., 3. - T * .2)) * .4;
    float wide = .150, out_ = max(0., a - wide);
    c += vec3(.30, .80, .86) * exp(-out_ * (13. - 7. * rays)) * .85 * step(wide, a);
    c += vec3(.85, 1., 1.) * smoothstep(.022, .0, abs(a - wide - .006)) * (.75 + .4 * rays);
    c = mix(c, vec3(.004, .007, .012), step(a, wide));
    return c;
}

vec4 air(vec3 way, float far, vec3 at) {
    // Darker than the sky behind it, so that it stands out against that; mist fills the depth.
    float deep = smoothstep(-2., -30., at.y);
    vec3 c = horizon(way) * mix(.78, .85, deep);
    return vec4(c, 1. - exp(-far * .0085) * (1. - .92 * deep));
}
