#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:queen.glsl>
#include <mcutil:void_vault.glsl>

// The white sky's texture in tiles, six corners each without a buffer. Only those are drawn of which something can be seen: a tile is left
// out if all of it lies outside the view, behind the floor of the room, or where the wave has not come yet.

const int TILE = 16;
const int ACROSS = VAULT_FACE / TILE;
/** So much more is painted on all sides, because no two sums are rounded alike. */
const float MORE = .02;

const vec2 CORNERS[6] = vec2[6](vec2(0., 0.), vec2(1., 0.), vec2(1., 1.), vec2(0., 0.), vec2(1., 1.), vec2(0., 1.));

// Whether anything of the face between these two places, -1 to 1, can be seen.
bool seen(vec2 low, vec2 high, int face) {
    vec3 her = normalize(uHer - uEye), toWave = uWave.xyz - uEye, middle = turnBack(vaultWay((low + high) * .5, face), her);
    float ahead = -1., wide = 1., away = length(toWave);
    vec4 beyond = vec4(9.);
    bool below = true;
    for (int i = 0; i < 4; i++) {
        vec3 way = turnBack(vaultWay(mix(low, high, vec2(i % 2, i / 2)), face), her);
        wide = min(wide, dot(way, middle));
        vec4 at = uVP * vec4(way, 0.);
        ahead = max(ahead, at.w);
        beyond = min(beyond, vec4(at.x, -at.x, at.y, -at.y) - at.w);
        vec2 floor_ = uEye.xz - way.xz * (uEye.y / min(way.y, -.001));
        below = below && way.y < -.001 && uEye.y > 0. && min(floor_.x, floor_.y) > MORE && max(floor_.x, floor_.y) < 19. - MORE;
    }
    if (ahead <= 0. || max(max(beyond.x, beyond.y), max(beyond.z, beyond.w)) > MORE || below) return false;
    return (acos(clamp(dot(middle, toWave) / away, -1., 1.)) - acos(wide)) * max(away, 14.) * 1.5 < uWave.w + 1.2 + MORE;
}

void main() {
    int tile = gl_VertexIndex / 6, face = tile / (ACROSS * ACROSS);
    vec2 low = vec2(tile % ACROSS, tile / ACROSS % ACROSS) * float(TILE), size = vec2(VAULT_FACE * 6, VAULT_FACE);
    vec2 corner = low + CORNERS[gl_VertexIndex % 6] * float(TILE) + vec2(face * VAULT_FACE, 0.);
    bool there = seen((low - 1.) / float(VAULT_FACE / 2) - 1., (low + float(TILE) + 1.) / float(VAULT_FACE / 2) - 1., face);
    gl_Position = there ? vec4(corner / size * 2. - 1., 0., 1.) : vec4(0., 0., -2., 1.);
}
