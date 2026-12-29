#ifndef MCUTIL_NOISE_GLSL
#define MCUTIL_NOISE_GLSL

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3. - 2. * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

float fbm(vec2 p) {
    float s = 0., a = .5;
    for (int i = 0; i < 4; i++) {
        s += a * noise(p);
        p = mat2(1.6, 1.2, -1.2, 1.6) * p;
        a *= .5;
    }
    return s;
}

// Broken glass: the distance to the nearest edge, the distance to the piece's middle, and a number of the piece.
vec3 cells(vec2 p) {
    vec2 n = floor(p), f = fract(p), mr = vec2(0.), mg = vec2(0.);
    float md = 8.;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            vec2 g = vec2(i, j), o = vec2(hash(n + g), hash(n + g + 17.)), r = g + o - f;
            float d = dot(r, r);
            if (d < md) {
                md = d;
                mr = r;
                mg = g;
            }
        }
    }
    float e = 8.;
    for (int j = -2; j <= 2; j++) {
        for (int i = -2; i <= 2; i++) {
            vec2 g = mg + vec2(i, j), o = vec2(hash(n + g), hash(n + g + 17.)), r = g + o - f;
            if (dot(mr - r, mr - r) > .00001) {
                e = min(e, dot(.5 * (mr + r), normalize(r - mr)));
            }
        }
    }
    return vec3(e, sqrt(md), hash(n + mg + 3.));
}

#endif
