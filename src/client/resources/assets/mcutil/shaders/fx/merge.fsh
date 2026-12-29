#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:frame.glsl>
#include <mcutil:tone.glsl>

// The game's finished picture as light, lit by the lamps and scans of the effects, with their light laid over it.

uniform sampler2D Scene;
uniform sampler2D WorldDepth;
uniform sampler2D HandDepth;
uniform sampler2D Light;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

vec3 worldAt(vec2 uv) {
    return placeAt(uv, textureLod(WorldDepth, uv, 0.).r);
}

// The way the surface faces, from its neighbours; of two neighbours the nearer one belongs to the same surface.
vec3 facing(vec3 p) {
    vec2 px = 1. / Screen.xy;
    vec3 l = p - worldAt(texCoord - vec2(px.x, 0)), r = worldAt(texCoord + vec2(px.x, 0)) - p;
    vec3 d = p - worldAt(texCoord - vec2(0, px.y)), u = worldAt(texCoord + vec2(0, px.y)) - p;
    vec3 n = cross(dot(l, l) < dot(r, r) ? l : r, dot(d, d) < dot(u, u) ? d : u);
    return dot(n, n) > 0. ? normalize(n) : -normalize(p);
}

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    vec3 c = toLight(texelFetch(Scene, at, 0).rgb);
    float world = texelFetch(WorldDepth, at, 0).r, near = texelFetch(HandDepth, at, 0).r;
    bool hand = near > 0. && near != world, lit = LampPlace[0].w > 0., scanned = Scan[0].w > 0.;
    if ((lit || scanned) && (world > 0. || hand)) {
        vec3 p = placeAt(texCoord, world);
        if (hand) p = normalize(p) * .6;
        vec3 n = hand ? -normalize(p) : facing(p);
        if (lit) {
            vec3 sum = vec3(0.);
            for (int i = 0; i < 8; i++) {
                if (LampPlace[i].w <= 0.) break;
                vec3 d = LampPlace[i].xyz - p;
                float fall = max(0., 1. - dot(d, d) / (LampPlace[i].w * LampPlace[i].w));
                sum += LampLight[i].rgb * fall * fall * (.35 + .65 * max(0., dot(normalize(d), n)));
            }
            // What the surface looks like by itself is not known here: its colour with most of its darkness taken out.
            float bright = dot(c, vec3(.3, .59, .11));
            c += c / max(bright, .0005) * .45 * pow(bright, .45) * sum * (hand ? .22 : 1.);
        }
        for (int i = 0; i < 3 && !hand; i++) {
            float d = distance(p, Scan[i].xyz) - Scan[i].w;
            if (Scan[i].w > 0. && d < 0. && d > -7.) {
                vec3 g = abs(fract(p + Camera.xyz + .001) - .5), an = abs(n);
                float k = an.y > .5 ? max(g.x, g.z) : an.x > .5 ? max(g.y, g.z) : max(g.x, g.y);
                float wave = exp(d * 1.15);
                c += ScanLight.rgb * (smoothstep(.455, .5, k) * wave * 1.6 + exp(-d * d * 9.) * 2.6 + wave * .10);
            }
        }
    }
    if (hand) {
        c = mix(c, HandWash.rgb, HandWash.a);
        vec2 k = gl_FragCoord.xy / Screen.y;
        float run = fract((k.x - k.y) * 1.6 - Time * .34);
        c += HandShine.rgb * HandShine.a * (exp(-pow((run - .5) * 13., 2.)) * (.25 + dot(c, vec3(.3, .6, .1)) * 1.4) + .03 * dot(c, vec3(.3, .6, .1)));
    }
    vec4 light = texelFetch(Light, at, 0);
    fragColor = vec4(c * (1. - light.a) + light.rgb, 1.);
}
