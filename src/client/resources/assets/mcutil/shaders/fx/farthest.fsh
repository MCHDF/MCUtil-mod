#version 330
#extension GL_ARB_separate_shader_objects : require

// Every pixel gets the depth of the farthest one next to it, see Renderer.loosen.

uniform sampler2D From;

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy), end = textureSize(From, 0) - 1;
    float far = texelFetch(From, at, 0).r;
    far = min(far, min(texelFetch(From, ivec2(max(at.x - 1, 0), at.y), 0).r, texelFetch(From, ivec2(min(at.x + 1, end.x), at.y), 0).r));
    far = min(far, min(texelFetch(From, ivec2(at.x, max(at.y - 1, 0)), 0).r, texelFetch(From, ivec2(at.x, min(at.y + 1, end.y)), 0).r));
    gl_FragDepth = far;
}
