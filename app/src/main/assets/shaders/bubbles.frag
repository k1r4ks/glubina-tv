precision highp float;

uniform vec2 size;
uniform float light;
uniform sampler2D motion;
varying vec2 corner;
varying vec3 look;

void main() {
    vec2 p = vec2(gl_FragCoord.x, size.y - gl_FragCoord.y) / size;
    // bubbles pass behind the character
    float still = texture2D(motion, vec2(p.x * .4985 + .0005, p.y)).r;
    float r = length(corner), a;
    if (look.x > .5) {
        a = smoothstep(1., .93, r) * smoothstep(.74, .92, r) * .62 + smoothstep(.95, .2, r) * .05;
        a += smoothstep(.24, .10, length((corner - vec2(-.34, -.40)) * vec2(1., 1.5))) * .85;
    } else a = smoothstep(1., .0, r) * (.16 + .30 * look.z);
    a *= look.y * (1. - smoothstep(.25, .8, still)) * light;
    gl_FragColor = vec4(vec3(.72, .95, 1.) * a, a);
}
