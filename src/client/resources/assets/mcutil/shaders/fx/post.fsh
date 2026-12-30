#version 330
#extension GL_ARB_separate_shader_objects : require

#include <mcutil:frame.glsl>
#include <mcutil:noise.glsl>
#include <mcutil:tone.glsl>

// Bends and colours the finished picture, adds the bloom and brings it back to the screen.

uniform sampler2D Picture;
uniform sampler2D Bloom;
uniform sampler2D Far;  // light on the other side, seen only through the lens
uniform sampler2D Kept; // the picture from before the tear
uniform sampler2D WorldDepth;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

vec3 picture(vec2 s) {
    return texture(Picture, clamp(s, .001, .999)).rgb;
}

float almond(vec2 p, float k) {
    p = abs(p);
    float R = (1. + k * k) / (2. * k);
    return length(p + vec2(0, R - k)) - R;
}

void main() {
    vec2 v = texCoord, wide = vec2(Screen.z, 1.), z = (v - .5) * wide, q = z;
    float grey = Mood.x, speed = Mood.y, rewind = Mood.z, vein = Mood.w, ice = Mind.x, chroma = Mind.y, slow = Mind.z, tunnel = Mind.w;
    vec3 extra = vec3(0.);
    for (int i = 0; i < 3; i++) {
        if (Shock[i].w == 0.) continue;
        vec2 d = z - Shock[i].xy;
        float l = length(d) + 1e-4, w = (l - Shock[i].z) / .055;
        q -= d / l * exp(-w * w) * Shock[i].w;
    }
    float hole = 1.;
    if (Hole.w > 0.) {
        vec2 d = z - Hole.xy;
        float l = length(d) + 1e-4, R = Hole.z, e = l / R;
        // From behind, the player's own body stands before it.
        float world = texture(WorldDepth, v).r, seen = world > 0. ? smoothstep(.45, .65, distanceAt(world) / Away.x) : 1.;
        q = z - d / l * min(R * R / l * 1.5 * Hole.w, l * .98) * seen;
        q += vec2(-d.y, d.x) / l * R * R / (l + R) * .5 * Hole.w * seen;
        hole = smoothstep(.94, 1.02, e);
        extra += (vec3(1., .72, .45) * exp(-pow((e - 1.06) * 16., 2.)) * 4. * Hole.w + vec3(.6, .25, 1.) * exp(-max(0., e - 1.) * 3.5) * .4 * Hole.w * hole) * seen;
        hole = mix(1., hole, seen);
    }
    if (rewind > 0.) {
        float row = floor(v.y * 90.), n = hash(vec2(row, floor(Time * 30.)));
        q.x += (n - .5) * .10 * rewind * step(.72, n) + sin(v.y * 40. + Time * 60.) * .004 * rewind;
        q.x += smoothstep(.06, 0., abs(fract(v.y * 1.3 + Time * 1.9) - .5)) * .05 * rewind;
    }
    if (slow > 0.) q += vec2(fbm(z * 5. + Time * .5) - .47, fbm(z * 5. + 9. - Time * .4) - .47) * .012 * slow;

    vec2 s = q / wide + .5;
    vec3 c;
    float inside = 0.;
    if (Tear.y > 0.) {
        float g = Tear.x, y = v.y * 7. + Tear.z, e = (fbm(vec2(y, Tear.z)) - .47) * .30 + (noise(vec2(y * 5., 3.)) - .5) * .035;
        float x = q.x - e, h = g * 1.25 * Screen.z, fibre = (noise(vec2(v.y * 70., x * 9.)) - .5) * .02, left = -h - x - fibre, right = x - h - fibre;
        float open = min(-left, -right);
        if (left > 0.) s.x += h / Screen.z;
        else if (right > 0.) s.x -= h / Screen.z;
        if (open > 0.) {
            c = picture(v);
            float n = fbm(vec2(v.y * 14. - Time * 2., open * 20.));
            c += TearLight.rgb * exp(-open * (9. + g * 8.)) * (1. + n * 2.) * 3.5 * (1. - g * .55);
            inside = 1.;
        } else {
            c = Screen.w > .5 ? toLight(texture(Kept, clamp(s, .001, .999)).rgb) : picture(s);
            vec3 paper = vec3(1.1, .92, .66) * (.75 + noise(vec2(v.y * 160., -open * 220.)) * .5);
            c = mix(paper, c, smoothstep(.012, .020, -open + fibre * .6)) * (.45 + .55 * smoothstep(0., .10, -open));
        }
    } else if (speed > 0.) {
        c = vec3(0.);
        for (int i = 0; i < 9; i++) {
            c += picture(q * (1. - float(i) / 8. * .16 * speed * smoothstep(.05, .7, length(q))) / wide + .5) / 9.;
        }
    } else if (chroma > 0.) {
        vec2 k = vec2(chroma * (.3 + dot(z, z) * 2.), 0.);
        c = vec3(picture(s + k).r, picture(s).g, picture(s - k).b);
    } else {
        c = picture(s);
    }
    if (Lens.w > 0.) {
        vec2 d = z - Lens.xy;
        float R = Lens.z, k = max(.02, Lens.w), l = almond(d / R, k) * R * mix(.55, 1., k), th = atan(d.y, d.x), rr = length(d) / R;
        if (l < 0.) {
            vec2 through = clamp((z - d * .10 * smoothstep(.55, 1., rr)) / wide + .5, .001, .999);
            vec4 far = texture(Far, through);
            float iris = fbm(vec2(th * 9., rr * 3. - Time * .6));
            c = (texture(Picture, through).rgb * (1. - far.a) + far.rgb) * 1.15 + LensLight.rgb * pow(smoothstep(.70, 1.02, rr), 2.4) * (.2 + iris * 1.3);
        }
        float w = fbm(vec2(th * 6. + Time * .4, Time * .7));
        c += LensLight.rgb * (exp(-abs(l) * 130.) * 2.6 + exp(-max(l, 0.) * (16. - w * 9.)) * .55 * step(0., l));
        if (l > 0.) c *= mix(1., .42, Lens.w);
        float rays = pow(max(0., cos(th * 8.)), 40.) * smoothstep(R * 1.42, R * 1.12, length(d)) * step(R * 1.08, length(d));
        c += LensLight.rgb * rays * 1.4 * Lens.w;
    }
    c += texture(Bloom, mix(s, v, inside)).rgb * .62;
    c = c * hole + extra;

    float g = dot(c, vec3(.25, .6, .15)), edge = length(z * vec2(.72, 1.05));
    c = mix(c, vec3(g) * vec3(.86, .94, 1.12), grey);
    if (ice > 0.) {
        vec3 k = cells(z * 4.2 + 3.);
        float m = smoothstep(.36, .80, edge) * ice;
        c = mix(c, c * .7 + vec3(.35, .5, .8) * (.15 + k.z * .35), m * .8);
        c += vec3(.7, .9, 1.3) * smoothstep(.045, .0, k.x) * m * 1.4;
    }
    if (vein > 0.) {
        float n = abs(fbm(z * 3.4 + vec2(0, Time * .05)) - .47), fine = abs(fbm(z * 7.5 + 4.) - .47), m = smoothstep(.34, .86, edge);
        c = mix(c, c * vec3(.55, .06, .09), m * vein * .85);
        c += vec3(1.3, .05, .10) * (smoothstep(.045, .0, n) * 1.1 + smoothstep(.03, .0, fine) * .5) * m * vein;
    }
    if (rewind > 0.) {
        c *= 1. - .28 * rewind * step(.5, fract(v.y * 202.5));
        c += vec3(.16, .06, .30) * rewind * (.2 + noise(vec2(v.y * 300., Time * 50.)) * .25);
    }
    c = mix(c, c * Tint.rgb, Tint.a);
    c = mix(c, Vignette.rgb, smoothstep(.28, .95, edge) * Vignette.a);
    c = mix(c, Flash.rgb, Flash.a);
    c *= 1. - tunnel * smoothstep(.20, .60, edge);
    fragColor = vec4(toScreen(c) + (hash(v * 917. + Time) - .5) / 255., 1.);
}
