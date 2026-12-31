#ifndef MCUTIL_FAR_GLSL
#define MCUTIL_FAR_GLSL

// Blocks beyond a hole. The including file has a boss's sky and air. If it also defines LIVING, that space has light of its own
// that moves, and it says how much of that falls on something of this colour, `glow` being how much it shines by itself:
//
//     vec3 living(vec3 colour, float glow, vec3 at);

uniform sampler2D Blocks;
uniform sampler2D Lightmap;

layout(location = 0) in vec3 place;
layout(location = 1) in vec2 uv;
layout(location = 2) in vec4 color;
layout(location = 3) in vec4 indoors;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 texel = texture(Blocks, uv);
    if (texel.a < .5) discard;
    float burn = 0.;
    if (indoors.w > 0.) {
        vec3 grain = floor(place * 8. + .01);
        float n = hash(grain.xy + grain.z * 7.3) * .55 + cloud(place * 1.3) * .45;
        if (n < indoors.w) discard;
        burn = smoothstep(.10, 0., n - indoors.w);
    }
    vec3 light = color.rgb + indoors.x * texture(Lightmap, indoors.yz).rgb;
    vec3 c = texel.rgb * light;
#ifdef LIVING
    c += living(texel.rgb, color.a, place) * (1. - min(1., indoors.x));
#endif
    vec3 way = place - Eye.xyz;
    float far = length(way);
    vec4 mist = air(way / far, far, place);
    c = mix(c, mist.rgb, mist.a * (1. - .6 * min(1., color.a)) * (1. - min(1., indoors.x)));
    fragColor = vec4(mix(c, mist.rgb + .25, burn * .7), 1.);
}

#endif
