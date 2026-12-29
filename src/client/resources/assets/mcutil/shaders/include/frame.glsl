#ifndef MCUTIL_FRAME_GLSL
#define MCUTIL_FRAME_GLSL

// Everything the effect shaders share for one picture; Uniforms.java writes it in this order.
layout(std140) uniform Frame {
    mat4 ViewProj;     // from places relative to the camera to the screen, with the game's own view bobbing
    mat4 InvViewProj;
    vec4 Camera;       // where the camera stands (x and z only modulo 1024), and the seconds
    vec4 Screen;       // width, height, width / height, 1 if the screen is torn over a kept picture
    vec4 Depth;        // see distanceAt
    vec4 LampPlace[8]; // place relative to the camera, reach
    vec4 LampLight[8];
    vec4 Scan[3];      // place relative to the camera, radius
    vec4 ScanLight;
    vec4 HandWash;     // colour laid over what the player holds
    vec4 HandShine;    // light running over it
    vec4 Shock[3];     // on the screen: x, y, radius, strength
    vec4 Hole;         // x, y, radius, strength
    vec4 Lens;         // x, y, radius, how far it is open
    vec4 LensLight;
    vec4 Tear;         // how far it is open, on or off, seed
    vec4 TearLight;
    vec4 Tint;
    vec4 Vignette;
    vec4 Flash;
    vec4 Mood;         // grey, speed, rewind, veins
    vec4 Mind;         // ice, chroma, slow, tunnel
    vec4 Away;         // how far away the hole is, along the view
    vec4 Wall;         // the wall before the room in the lens: the way it faces, how far that way from the camera
};

#define Time Camera.w

// How far away something with this value in the depth texture is, along the view.
float distanceAt(float depth) {
    return Depth.y / (depth * Depth.z + Depth.w + Depth.x);
}

vec3 placeAt(vec2 uv, float depth) {
    vec4 p = InvViewProj * vec4(uv * 2. - 1., depth * Depth.z + Depth.w, 1.);
    return p.xyz / p.w;
}

#endif
