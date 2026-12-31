#ifndef MCUTIL_VOID_GLASS_GLSL
#define MCUTIL_VOID_GLASS_GLSL

#include <mcutil:queen.glsl>
#include <mcutil:void_pillars.glsl>

// The dark glass of the void: its lines, its panes, and what its floor mirrors.

// The colour of a line, from dark at 0 to white at 1.
vec3 wire(float light) {
    light = clamp(light, 0., 1.) * 4.;
    return light < 1. ? uPal[5] * light
            : light < 2. ? mix(uPal[5], uPal[7], light - 1.)
            : light < 3. ? mix(uPal[7], uPal[8], light - 2.)
            : mix(uPal[8], uPal[9], light - 3.);
}

// The colour of the glass itself, from the darkest at 0 to the lightest at 1.
vec3 pane(float shade) {
    shade = clamp(shade, 0., 1.) * 3.;
    return shade < 1. ? mix(uPal[0], uPal[1], shade) : shade < 2. ? mix(uPal[1], uPal[2], shade - 1.) : mix(uPal[2], uPal[3], shade - 2.);
}

// How flat a view runs along the floor: the flatter, the more the floor mirrors.
float glance(vec3 way) {
    return pow(max(0., 1. - max(0., -way.y)), 3.4);
}

float mirrors(vec3 way) {
    return .05 + .62 * glance(way);
}

// What the floor mirrors is drawn upside down below it. Whether one sees the floor in this direction, and no pillar before it.
bool inMirror(vec3 way) {
    vec3 at = uEye + way * (uEye.y / max(.001, -way.y));
    return way.y <= -.001 && at.x >= 0. && at.x <= 19. && at.z >= 0. && at.z <= 19. && hides(uEye, at) <= 0.;
}

#endif
