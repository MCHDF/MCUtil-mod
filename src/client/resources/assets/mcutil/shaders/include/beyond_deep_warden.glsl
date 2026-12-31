#include <mcutil:beyond.glsl>

vec3 sky(vec3 way) {
    return mix(vec3(.10, .12, .16), vec3(.02, .02, .05), clamp(way.y, 0., 1.)) + stars(way, 40., .1, .14);
}

vec4 air(vec3 way, float far, vec3 at) {
    return vec4(.10, .12, .16, 1. - exp(-far * .02));
}
