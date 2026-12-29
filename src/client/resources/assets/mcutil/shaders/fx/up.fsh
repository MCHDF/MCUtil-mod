#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D From;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 px = 1. / vec2(textureSize(From, 0)), x = vec2(px.x, 0), y = vec2(0, px.y);
    vec3 s = texture(From, texCoord).rgb * 4.;
    s += (texture(From, texCoord + x).rgb + texture(From, texCoord - x).rgb + texture(From, texCoord + y).rgb + texture(From, texCoord - y).rgb) * 2.;
    s += texture(From, texCoord + px).rgb + texture(From, texCoord - px).rgb + texture(From, texCoord + x - y).rgb + texture(From, texCoord - x + y).rgb;
    fragColor = vec4(s / 16. * .86, 1.);
}
