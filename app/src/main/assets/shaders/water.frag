precision highp float;

// The background picture comes to life here. The picture is not cut into layers: every point is shifted
// according to the motion map, so faces and hard shapes stay in place and there are no seams.
// Shifts are measured in pixels of a 1672 x 941 picture.

uniform vec2 size;       // canvas size in pixels
uniform vec2 shift;      // shift of the layers when the menu moves
uniform float time;      // seconds
uniform float light;     // 0..1, fades in when the launcher starts
uniform float day;       // 0..1
uniform float night;     // 0..1
uniform float rays;      // strength of the light rays
uniform sampler2D picture;
uniform sampler2D motion; // left half: R stands still, G hair, B cable; right half: water surface

void main() {
    vec2 p = vec2(gl_FragCoord.x, size.y - gl_FragCoord.y) / size;
    vec3 map = texture2D(motion, vec2(p.x * .4985 + .0005, p.y)).rgb;
    float surface = texture2D(motion, vec2(p.x * .4985 + .501, p.y)).r;
    float still = map.r, hair = map.g, cable = map.b;

    vec2 d = (1. - still) * shift * (1. + surface * .9);
    d += hair * vec2(sin(time * .80 + p.y * 9. + p.x * 5.) * 7. + sin(time * 1.70 + p.y * 17.) * 2.4,
                     sin(time * .62 + p.x * 11.) * 8. + sin(time * 1.30 + p.x * 23.) * 2.);
    d += cable * vec2(sin(time * .70 + 1.) * 10. + sin(time * 1.9) * 2., sin(time * .90 + p.x * 8.) * 3.5);
    d += surface * vec2(sin(p.y * 62. + time * 1.15) * 4.5 + sin(p.x * 24. - time * .70) * 6., sin(p.x * 38. + time * .90) * 3.6);
    vec3 c = texture2D(picture, clamp(p + d / vec2(1672., 941.), .001, .999)).rgb;

    // glints on the surface of the water
    float glint = smoothstep(.34, .85, c.g) * surface;
    c += glint * vec3(.10, .17, .16) * (sin(p.x * 31. + p.y * 47. + time * 1.3) * .55 + sin(p.x * 73. - time * .9) * .45);

    // light rays from above; each one brightens and fades on its own
    vec2 v = vec2((p.x - .735) * 1.777, p.y + .34);
    float angle = atan(v.x, v.y);
    float ray = sin(angle * 21. + time * .16) * .5 + sin(angle * 37. - time * .11 + 1.7) * .33 + sin(angle * 83. + time * .23 + .6) * .17;
    ray = smoothstep(.12, .92, ray) * smoothstep(1.55, .35, length(v)) * smoothstep(.34, -.02, angle) * smoothstep(-1.15, -.55, angle);
    c += vec3(.015, .115, .165) * ray * (1. - still * .86) * rays * (.80 + .20 * sin(time * .37));

    // time of day: turquoise by day, indigo at night; the character changes less than the water
    float w = 1. - still * .55;
    c = mix(c, c * vec3(1.25, 1.36, 1.10) + vec3(.0, .055, .045) * w, day * (.22 + .78 * w));
    c = mix(c, c * vec3(.50, .50, .80) + vec3(.022, .004, .040), night * (.50 + .50 * w));

    // darker on the left, where the menu is
    c *= 1. - .13 * smoothstep(.52, .0, p.x);
    gl_FragColor = vec4(c * light, 1.);
}
