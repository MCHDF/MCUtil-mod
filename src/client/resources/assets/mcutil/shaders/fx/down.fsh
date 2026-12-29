#version 330
#extension GL_ARB_separate_shader_objects : require

// Half the size of the picture before; the first time (BRIGHT) only what shines stays.

uniform sampler2D From;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 px = 1. / vec2(textureSize(From, 0));
    vec3 s = texture(From, texCoord).rgb * .5;
    for (int i = 0; i < 4; i++) {
        s += texture(From, texCoord + (vec2(i & 1, i >> 1) * 2. - 1.) * px).rgb * .125;
    }
#ifdef BRIGHT
    s *= smoothstep(.54, 1.62, max(s.r, max(s.g, s.b)));
    s = min(s, 12.);
#endif
    fragColor = vec4(s, 1.);
}
