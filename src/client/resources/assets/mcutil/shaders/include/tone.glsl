#ifndef MCUTIL_TONE_GLSL
#define MCUTIL_TONE_GLSL

// The curve from light to screen, and its exact inverse, so the game's picture comes out as it went in.
vec3 toScreen(vec3 x) {
    x = max(x, 0.);
    return pow(clamp(x * (2.3 * x + .05) / (x * (2.1 * x + .62) + .10), 0., 1.), vec3(1. / 2.2));
}

vec3 toLight(vec3 screen) {
    vec3 y = pow(screen, vec3(2.2)), a = 2.3 - 2.1 * y, b = .05 - .62 * y;
    return (sqrt(b * b + .4 * a * y) - b) / (2. * a);
}

#endif
