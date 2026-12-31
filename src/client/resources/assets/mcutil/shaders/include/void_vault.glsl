#ifndef MCUTIL_VOID_VAULT_GLSL
#define MCUTIL_VOID_VAULT_GLSL

// How the sky of the void lies in its texture: the six faces of a cube side by side. The alpha of a texel says which of the ten colours of
// uPal the cloud there has, and the rest of it is that colour itself. Where a star stands before the cloud 10 is added to the alpha, and
// then red says which colour the star has and green its own number, 0 to 24.

const int VAULT_FACE = 384;
/** Where the black sun stands: low in the north. */
const vec3 VAULT_SUN = vec3(0., .26067, -.96543);

// The way to a place on a face, -1 to 1 both ways.
vec3 vaultWay(vec2 u, int face) {
    vec3 way = face == 0 ? vec3(1., u.y, u.x)
            : face == 1 ? vec3(-1., u.y, u.x)
            : face == 2 ? vec3(u.x, 1., u.y)
            : face == 3 ? vec3(u.x, -1., u.y)
            : face == 4 ? vec3(u.x, u.y, 1.)
            : vec3(u.x, u.y, -1.);
    return normalize(way);
}

// The texel that lies in a direction: x and y in its face, and the face.
ivec3 vaultCell(vec3 way) {
    vec3 a = abs(way);
    bool upright = a.y >= max(a.x, a.z), aside = a.x >= a.z;
    // Two ways along the face, and the one that leads to it.
    vec3 v = upright ? way.xzy : aside ? way.zyx : way;
    int face = (upright ? 2 : aside ? 0 : 4) + (v.z > 0. ? 0 : 1);
    return ivec3(clamp((v.xy / abs(v.z) * .5 + .5) * float(VAULT_FACE), 0., float(VAULT_FACE - 1)), face);
}

// The white sky turns so that its pole, where the black sun stands in the old one, is where her eye is: her is the way there. From a way
// in the room to the one in that sky, and back.
vec3 turnTo(vec3 way, vec3 her) {
    vec3 half_ = normalize(her + VAULT_SUN), a = 2. * dot(way, her) * her - way;
    return 2. * dot(a, half_) * half_ - a;
}

vec3 turnBack(vec3 way, vec3 her) {
    vec3 half_ = normalize(her + VAULT_SUN), a = 2. * dot(way, half_) * half_ - way;
    return 2. * dot(a, her) * her - a;
}

// A smoothstep whose edges may also stand the other way round.
float ramp(float a, float b, float x) {
    x = clamp((x - a) / (b - a), 0., 1.);
    return x * x * (3. - 2. * x);
}

#endif
