#ifndef MCUTIL_VOID_PILLARS_GLSL
#define MCUTIL_VOID_PILLARS_GLSL

// Whether one of the four pillars stands between a and b: 1 or 0.
float hides(vec3 a, vec3 b) {
    for (int i = 0; i < 4; i++) {
        vec3 low = vec3(i % 2 == 0 ? 3. : 15., 0., i < 2 ? 3. : 15.), high = low + vec3(1., 6.9, 1.);
        vec3 d = b - a, x = (low - a) / d, y = (high - a) / d, in_ = min(x, y), out_ = max(x, y);
        if (max(max(in_.x, in_.y), max(in_.z, 0.)) < min(min(out_.x, out_.y), min(out_.z, .999))) return 1.;
    }
    return 0.;
}

#endif
