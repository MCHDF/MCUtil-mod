#ifndef MCUTIL_VOID_DOTS_GLSL
#define MCUTIL_VOID_DOTS_GLSL

// A pattern of dots, 4 by 4 texels: a threshold from 0 to 1 for each of them. It hides the step from one level of light to the next.
float dots(ivec2 texel) {
    int x = texel.x & 3, y = texel.y & 3;
    int order = (((x ^ y) & 1) << 3) | ((y & 1) << 2) | ((x ^ y) & 2) | (y >> 1);
    return (float(order) + .5) / 16.;
}

#endif
