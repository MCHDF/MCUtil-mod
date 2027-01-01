#ifndef MCUTIL_QUEEN_GLSL
#define MCUTIL_QUEEN_GLSL

// Everything the shaders of 공허의 여왕 share for one picture; queen/Block.java writes it in this order. The names are those of her
// design. Places are those of her room, as in net/QueenActs: x to the right and z towards the doorway, 0 to 19, y up from the floor.
layout(std140) uniform Queen {
    mat4 uVP;        // from the room to the screen, with the game's own view bobbing
    vec3 uEye;       // where the camera stands
    float uT;        // seconds
    vec3 uR;         // a place on the screen, -1 to 1, looks along uFw + uR * x + uU * y
    float uAwT;      // seconds of the white void, for its sky and its floor
    vec3 uU;
    float uCalm;     // 1 with 흔들림 제거: far pieces turn less
    vec3 uFw;
    float uEnd;      // the end of the world on the screen: z of what lies behind everything
    vec3 uPal[10];   // the void's ramp of colours, darkest first
    vec4 uHole;      // the black sun: how much of it, how strongly it flashes, how much of the light round it, how much of the space at all

    // The room. How far the light has run over floor, walls, ceiling and pillars.
    vec4 uGrow;
    vec4 uPulse;     // a ring of light over all lines: x, z, how far, how bright
    vec4 uFar;       // far cubes, edge of the field, hours round the sun, how far the cubes have turned round the room
    vec4 uKey;       // the small cube: place and size
    vec2 uKeyTurn;
    vec2 uMe;        // x and z of whoever looks
    float uOpen;     // seconds since the pieces came loose
    float uHall;     // how far the light has run through the doorway
    float uSeam;     // how bright the seams are
    float uFlash;    // light on all lines at once

    // Her. Her heart: place and light.
    vec4 uHeart;
    vec4 uBand;      // the band of light that runs down her: height, how wide, how bright
    vec4 uBlade;     // the light that runs out over the blades: how far from her middle, how bright
    vec4 uLook;      // the eye: how far open, where it looks to the side and up, how narrow
    vec4 uMood;      // charge, hurt, eclipse, beam
    vec3 uC;         // the eye's middle, and from there to its right and its upper edge
    float uSpin;     // how far the ring round it has turned
    vec3 uX;
    float uGain;
    vec3 uY;
    float uHerFlash; // light on all of her lines at once

    // Light on the floor. Where it comes from.
    vec3 uLamp;
    float uAwake;    // 1 once the white void has come out of her
    vec4 uGaze;      // her gaze: where to, half as wide, how strong
    vec4 uUnder;     // under her: x, z, how wide, how strong
    vec4 uRing[3];   // rings: x, z, how far, how strong
    vec4 uMark[12];  // where crystals come down: x, z, how soon, how much of the glow is left

    // The white void. The wave that brings it: its middle and how far it has run.
    vec4 uWave;
    vec4 uM;         // its sky: how much, how far turned, how strongly drawn in, how bright it beats
    vec3 uHer;       // her eye, round which the sky turns
    vec4 uBase;      // its floor: how much, how far turned, how strongly it beats
    vec4 uStar;      // the star between the crystals: step, turned by, how far drawn, how it burns
    vec4 uRose;      // her flower: arms, turned by, how far out, which way and how strong
    vec4 uPit;       // under the black hole: how much, the calm place, how strongly it draws, the wall of the burst
    vec4 uFall[24];  // where stars come down: x and z from the middle, how soon, how long ago
    vec4 uClock[3];  // the hands: where to, half as wide, how much, how long

    // The last pass, where the colours turn. The other ramp.
    vec3 uPalB[10];
    mat4x3 uWhiten[3]; // from each of these colours to the next, and what is added beyond the last
    vec4 uBright[3]; // how bright each of the ten calm colours is, and how much of a step 1 more of it is there
    vec4 uSteep[3];
    vec3 uTone;      // how far there still is light, how dark it is beyond, how strong the glow is where all has turned
    float uTurns;    // 1 if anything turns at all
    vec4 uDisc;      // a disc round her eye on which no glow falls: how large, how much; and 1 if it grows dark inside the wave too
    vec4 uFlip;      // between these two distances light and dark change places: from, to, how much, how soft
    vec3 uFront;     // the light on the front of the wave
    vec4 uRoom;      // the direction to the doorway in the world, x and z; how bright the room's own lamps still are; how far the void's light has taken their place
};

#endif
