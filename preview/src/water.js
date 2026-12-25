/* The living background. The shaders are the very files the TV uses. The same as Water.java. */
const random = n => { const x = Math.sin(n * 127.1 + 311.7) * 43758.5453; return x - Math.floor(x); };
function grains() {
  const v = [];
  for (let i = 0; i < 46; i++) {
    const bubble = i < 13, size = bubble ? 5 + random(i + 40) ** 2.2 * 26 : 1.6 + random(i + 40) * 3.4, speed = bubble ? .014 + .020 * random(i + 80) + size * .0007 : .003 + .006 * random(i + 80);
    for (const [x, y] of [[-1, -1], [1, -1], [1, 1], [-1, -1], [1, 1], [-1, 1]]) v.push(random(i + 9), random(i + 21), x, y, speed, random(i + 3), bubble ? 1 : 0, size);
  }
  return new Float32Array(v);
}

const Water = {
  canvas: null, gl: null, ready: false, light: false, background: null, motion: null,
  async start(canvas) {
    this.canvas = canvas;
    const load = name => new Promise(done => { const i = new Image(); i.onload = () => done(i); i.onerror = () => done(null); i.src = FILES[name] || ''; });
    this.background = await load(CONFIG.background.image);
    this.motion = CONFIG.background.motionMap ? await load(CONFIG.background.motionMap) : null;
    const g = this.gl = canvas.getContext('webgl', { alpha: false, antialias: false });
    if (!g || !this.background) { this.ready = true; return; }
    const program = (v, f) => {
      const p = g.createProgram();
      for (const [kind, source] of [[g.VERTEX_SHADER, v], [g.FRAGMENT_SHADER, f]]) { const s = g.createShader(kind); g.shaderSource(s, source); g.compileShader(s); if (!g.getShaderParameter(s, g.COMPILE_STATUS)) console.error(g.getShaderInfoLog(s)); g.attachShader(p, s); }
      g.bindAttribLocation(p, 0, 'a'); g.bindAttribLocation(p, 1, 'b'); g.linkProgram(p);
      const at = {}; for (const n of ['size', 'shift', 'time', 'light', 'day', 'night', 'rays', 'picture', 'motion']) at[n] = g.getUniformLocation(p, n);
      return { p, at };
    };
    this.water = program('attribute vec2 a;void main(){gl_Position=vec4(a,0.,1.);}', SHADERS['water.frag']);
    this.grain = program(SHADERS['bubbles.vert'], SHADERS['bubbles.frag']);
    const buffer = data => { const b = g.createBuffer(); g.bindBuffer(g.ARRAY_BUFFER, b); g.bufferData(g.ARRAY_BUFFER, data, g.STATIC_DRAW); return b; };
    this.sheet = buffer(new Float32Array([-1, -1, 3, -1, -1, 3])); this.specks = buffer(grains());
    const texture = (unit, i) => {
      g.activeTexture(g.TEXTURE0 + unit); g.bindTexture(g.TEXTURE_2D, g.createTexture());
      for (const [k, v] of [[g.TEXTURE_MIN_FILTER, g.LINEAR], [g.TEXTURE_MAG_FILTER, g.LINEAR], [g.TEXTURE_WRAP_S, g.CLAMP_TO_EDGE], [g.TEXTURE_WRAP_T, g.CLAMP_TO_EDGE]]) g.texParameteri(g.TEXTURE_2D, k, v);
      if (i) g.texImage2D(g.TEXTURE_2D, 0, g.RGB, g.RGB, g.UNSIGNED_BYTE, i); else g.texImage2D(g.TEXTURE_2D, 0, g.RGBA, 1, 1, 0, g.RGBA, g.UNSIGNED_BYTE, new Uint8Array([0, 0, 0, 255]));
    };
    texture(0, this.background); texture(1, this.motion);
    this.ready = true;
  },
  frame(time, x, y, light, day, night) {
    const g = this.gl, { width: w, height: h } = this.canvas;
    if (!g || !this.water) return;
    if (this.light) time = 3;
    const use = (q, set) => { g.useProgram(q.p); const a = q.at; g.uniform2f(a.size, w, h); g.uniform2f(a.shift, x, y); g.uniform1f(a.time, time); g.uniform1f(a.light, light); g.uniform1i(a.motion, 1); set?.(a); };
    g.viewport(0, 0, w, h); g.disable(g.BLEND);
    use(this.water, a => { g.uniform1i(a.picture, 0); g.uniform1f(a.day, day); g.uniform1f(a.night, night); g.uniform1f(a.rays, CONFIG.background.rays ?? 1); });
    g.bindBuffer(g.ARRAY_BUFFER, this.sheet); g.enableVertexAttribArray(0); g.disableVertexAttribArray(1); g.vertexAttribPointer(0, 2, g.FLOAT, false, 0, 0); g.drawArrays(g.TRIANGLES, 0, 3);
    if (this.light || CONFIG.background.bubbles === false) return;
    use(this.grain); g.enable(g.BLEND); g.blendFunc(g.ONE, g.ONE_MINUS_SRC_ALPHA);
    g.bindBuffer(g.ARRAY_BUFFER, this.specks); g.enableVertexAttribArray(1); g.vertexAttribPointer(0, 4, g.FLOAT, false, 32, 0); g.vertexAttribPointer(1, 4, g.FLOAT, false, 32, 16); g.drawArrays(g.TRIANGLES, 0, 46 * 6);
  },
};
