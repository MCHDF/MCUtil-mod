#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:noise.glsl>
#include <mcutil:tone.glsl>

// Things with a picture on them. Texels that are partly clear glow by themselves.

uniform sampler2D Pictures;

layout(location = 0) in vec3 place;
layout(location = 1) in vec2 uv;
layout(location = 2) in vec4 color;
layout(location = 3) in vec4 wash;
layout(location = 4) in float gone;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 texel = texture(Pictures, uv);
    if (texel.a < .25) discard;
    float burn = 0.;
    if (gone > 0.) {
        float n = hash(floor(uv * vec2(textureSize(Pictures, 0)))) * .6 + noise(place.xy * 5. + place.z * 4.) * .4;
        if (n < gone) discard;
        burn = smoothstep(.16, 0., n - gone);
    }
    vec3 base = pow(texel.rgb, vec3(2.2));
    vec3 c = base * color.rgb + base * clamp((1. - texel.a) * 2., 0., 1.) * 1.7;
    c = mix(c, wash.rgb, wash.a);
    c = mix(c, wash.rgb * 3. + .4, burn);
    fragColor = vec4(toScreen(c), 1.);
}
