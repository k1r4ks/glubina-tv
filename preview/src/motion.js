/* Movements that can be interrupted at any moment. The same as Motion.java. */
const clamp = (x, a = 0, b = 1) => Math.min(b, Math.max(a, x));
const lerp = (a, b, k) => a + (b - a) * k;
const smooth = x => { x = clamp(x); return x * x * (3 - 2 * x); };
const out = k => 1 - (1 - k) ** 3;
const over = k => { const q = k - 1; return 1 + 2.2 * q ** 3 + 1.2 * q * q; };
const bump = k => Math.sin(Math.PI * clamp(k));

class Tween {
  constructor(x) { this.x = this.a = this.b = x; this.t = 9; this.d = 1; this.w = 0; }
  to(v, duration, wait = 0) { this.a = this.x; this.b = v; this.t = 0; this.d = duration; this.w = wait; }
  set(v) { this.x = this.a = this.b = v; this.t = 9; }
  get done() { return this.t >= this.w + this.d; }
  step(h) { if (this.done) { this.x = this.b; return; } this.t += h; const k = clamp((this.t - this.w) / this.d); this.x = k >= 1 ? this.b : lerp(this.a, this.b, out(k)); }
}

class Shape {
  constructor(p) { this.x = p.slice(); this.a = p.slice(); this.b = p; this.t = 9; this.d = 1; this.w = 0; }
  to(p, duration, wait = 0) { this.a = this.x.slice(); this.b = p; this.t = 0; this.d = duration; this.w = wait; }
  set(p) { this.x = p.slice(); this.b = p; this.t = 9; }
  get done() { return this.t >= this.w + this.d; }
  step(h) { if (this.done) return; this.t += h; const k = out(clamp((this.t - this.w) / this.d)); this.x = this.a.map((a, i) => lerp(a, this.b[i], k)); }
}

class Spring {
  constructor(x, stiffness, damping) { this.x = this.to = x; this.v = 0; this.k = stiffness; this.d = damping; }
  set(x) { this.x = this.to = x; this.v = 0; }
  step(h) { const n = Math.max(2, Math.ceil(h * 120)), q = h / n; for (let i = 0; i < n; i++) { this.v += (this.k * (this.to - this.x) - this.d * this.v) * q; this.x += this.v * q; } }
}
