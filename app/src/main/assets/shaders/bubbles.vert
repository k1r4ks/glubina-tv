// Bubbles and drifting specks. The graphics chip works out where each one is, the processor stays idle.

attribute vec4 a;   // x, phase, corner x, corner y
attribute vec4 b;   // speed, random number, kind (1 bubble, 0 speck), size

uniform vec2 shift;
uniform float time;
varying vec2 corner;
varying vec3 look;  // kind, opacity, random number

void main() {
    float y = fract(a.y - time * b.x);
    vec2 centre = vec2(a.x + sin(time * (.35 + b.y * .5) + b.y * 40.) * (.004 + .006 * b.y), 1.06 - y * 1.12) + shift / vec2(1672., 941.) * (1. + b.y);
    corner = a.zw;
    look = vec3(b.z, smoothstep(0., .08, y) * smoothstep(1., .86, y), b.y);
    vec2 p = centre + corner * vec2(b.w / 1920., b.w / 1080.);
    gl_Position = vec4(p.x * 2. - 1., 1. - p.y * 2., 0., 1.);
}
