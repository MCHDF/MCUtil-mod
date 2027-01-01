#ifndef MCUTIL_VOID_COLORS_GLSL
#define MCUTIL_VOID_COLORS_GLSL

#include <mcutil:queen.glsl>

// The ten colours of the void as one ramp: 0 is nothing, 1 the brightest; beyond 1 it glows.
vec3 colorAt(float x) {
    if (x <= 0.) return vec3(0.);
    float y = min(x, 1.) * 9.;
    int i = int(min(8., floor(y)));
    return mix(uPal[i], uPal[i + 1], y - float(i)) * (x > 1. ? 1. + (x - 1.) * 3. : 1.);
}

// What keeps its teal when all else turns white: the last pass knows it by being pure red.
vec3 calmed(vec3 c) {
    return vec3(dot(c, vec3(.25, .6, .15)), 0., 0.);
}

// Two places on the ramp as light; calm is the one that keeps its teal.
vec3 shine(float light, float calm) {
    return colorAt(light) + calmed(colorAt(calm));
}

#endif
