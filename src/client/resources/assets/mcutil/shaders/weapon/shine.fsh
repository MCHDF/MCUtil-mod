#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <mcutil:tone.glsl>

// An item as the game draws it (its core/item), with a band of light running over it from pixel to pixel.
// TextureMat brings the band: its first column is the colour and the strength, then how far it has run, from 0 to 1.

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec4 lightMapColor;
layout(location = 4) in vec4 overlayColor;
layout(location = 5) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < .1) {
        discard;
    }
    vec2 pixel = floor(texCoord0 * vec2(textureSize(Sampler0, 0)));
    float away = (fract((pixel.x - pixel.y) / 34. - TextureMat[1].x) - .5) * 13., bright = dot(color.rgb, vec3(.3, .6, .1));
    vec3 shine = TextureMat[0].rgb * TextureMat[0].a * (exp(-away * away) * (.25 + bright * 1.4) + .03 * bright);

    color *= vertexColor * ColorModulator;
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;
    color.rgb = toScreen(toLight(color.rgb) + shine);
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
