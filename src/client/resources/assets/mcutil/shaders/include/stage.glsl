#ifndef MCUTIL_STAGE_GLSL
#define MCUTIL_STAGE_GLSL

// What Stage says about a boss's room; places are counted from where the boss stands, x to the right as seen from the
// doorway, y up, z towards the doorway. The same fields in the same order as in Stage.close.
layout(std140) uniform Stage {
    mat4 Clip;
    vec4 Eye;   // xyz the camera with the bobbing of the view, w the seconds since the scene began
    vec4 Room;  // the inner sides of the walls: left (< 0), back (< 0), right, front
    vec4 State; // x the ceiling's height, y how much of it all is there (1, and to 0 when the room turns back), z how far it has opened, w 1 if it is to be calm
    vec4 Front; // the light that draws the ink: when it starts, how many blocks a second, and x and z of where it starts
    vec4 CueA;  // numbers of the scene's own
    vec4 CueB;  // two more of them, and a wave of light that runs through the ink: how far it has come, and how strong it is
};

#endif
