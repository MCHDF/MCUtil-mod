#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:queen.glsl>
#include <mcutil:void_vault.glsl>

// The sky of the white void, which queen/awake_vault.fsh has painted. It turns round the eye of 공허의 여왕, from wherever one looks. With
// COMING the wave is still bringing it, and the old sky is to be seen where it has not come yet.

layout(location = 0) in vec3 way;
layout(location = 1) in vec3 turned;

layout(location = 0) out vec4 fragColor;

uniform sampler2D Vault;

void main() {
    float come = 1.;
#ifdef COMING
    vec3 toWave = uWave.xyz - uEye;
    float away = length(toWave), beside = max(away, 14.) * acos(clamp(dot(normalize(way), toWave) / away, -1., 1.)) * 1.5;
    come = smoothstep(uWave.w + 1.2, uWave.w - 1.2, beside);
    if (come <= 0.) discard;
#endif
    ivec3 cell = vaultCell(turned);
    fragColor = vec4(texelFetch(Vault, ivec2(cell.x + cell.z * VAULT_FACE, cell.y), 0).rgb * come, come);
}
