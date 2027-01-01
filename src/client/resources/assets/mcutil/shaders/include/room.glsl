#ifndef MCUTIL_ROOM_GLSL
#define MCUTIL_ROOM_GLSL

#include <mcutil:queen.glsl>

// How the void lies in the world: her room is a window into it. A little before the inner sides of its walls the window ends; nothing
// of the world behind that is to be seen.

const vec3 WINDOW_LOW = vec3(.003), WINDOW_HIGH = vec3(19., 7., 19.) - .003;

// The way from the eye through a place on the screen, -1 to 1; along the view it is 1 long.
vec3 wayTo(vec2 spot) {
    return uFw + uR * spot.x + uU * spot.y;
}

// The depth of something so far away along the view, as it stands in a depth texture: nearer is more, and 0 is the end of the world.
float depthAt(float away) {
    vec4 p = uVP * vec4(uEye + uFw * away, 1.);
    return (p.z / p.w - uEnd) / (1. - uEnd);
}

// Where the way through a place on the screen comes into her room and where it leaves it, as depths; from inside it comes in at 1. If it
// passes the room by, both are -1.
vec2 window(vec2 spot) {
    vec3 way = wayTo(spot), a = (WINDOW_LOW - uEye) / way, b = (WINDOW_HIGH - uEye) / way, near = min(a, b), far = max(a, b);
    float in_ = max(near.x, max(near.y, near.z)), out_ = min(far.x, min(far.y, far.z));
    if (out_ <= max(in_, 0.)) return vec2(-1.);
    return vec2(in_ > 0. ? depthAt(in_) : 1., depthAt(out_));
}

// The depth of the void as the world has to take it: nothing of it lies behind the window, nor before it.
float depthIn(float own, vec2 window) {
    return min(max(own, window.y), window.x);
}

#endif
