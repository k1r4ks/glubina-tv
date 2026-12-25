/* The menu: movement and drawing. A port of Menu.java, the numbers are the same. */
const W = 1920, H = 1080, TILT = -8, SIZE = 110, IMPULSE = .34, WAVE = .31, MIDDLE = .15;
const COLORS = CONFIG.colors, upper = s => CONFIG.fonts.capitals ? s.toUpperCase() : s, rad = d => d * Math.PI / 180;

/* corners of each part of the selected plate for a word that is w wide */
const SHAPES = {
  shade: w => [-146, 32, w + 80, -122, w - 36, 94, -170, 142],
  red: w => [-164, 68, w - 72, 68 - 148 * (w + 92) / (w + 284), w + 120, -80, w - 2, 96, -86, 132],
  line: w => [-114, -4, w + 100, -140, w - 8, 2, -18, 122],
  shard: () => [-140, -24, -67, -50, -140, 40],
  blade: w => [-86, -74, w + 138, -126, w + 24, 57, -70, 94],
  edge: () => [-86, -74, -22, -78, -86, 72, -146, 82],
};
/* where a part comes from and where it goes: d 1 down the list, -1 up */
const SEEDS = {
  blade: (w, d) => d > 0 ? [-150, -112, w * .34, -140, w * .30, -130, -150, -104] : [w * .70, 104, w + 190, 62, w + 176, 72, w * .66, 118],
  red: (w, d) => d > 0 ? [-210, -70, w * .1, -104, w * .2, -110, w * .14, -98, -190, -62] : [w * .8, 120, w + 90, 84, w + 170, 70, w + 150, 82, w * .84, 128],
  shade: (w, d) => d > 0 ? [-170, -90, w * .3, -130, w * .26, -118, -170, -80] : [w * .7, 112, w + 160, 70, w + 150, 84, w * .66, 124],
  edge: (w, d) => d > 0 ? [-150, -112, -120, -114, -140, -100, -160, -98] : [w * .5, 104, w * .54, 102, w * .5, 112, w * .46, 114],
  shard: (w, d) => d > 0 ? [-210, -60, -190, -66, -210, -50] : [w + 190, 40, w + 210, 34, w + 190, 50],
  line: (w, d) => d > 0 ? [-160, -116, w * .3, -146, w * .26, -134, -160, -106] : [w * .7, 108, w + 196, 64, w + 180, 76, w * .66, 120],
};
const PARTS = Object.keys(SHAPES), OPENS = { blade: .16, red: .17, shade: .17, edge: .15, shard: .18, line: .20 }, WAITS = { blade: 0, red: .04, shade: .015, edge: .02, shard: .05, line: .03 };
const FULL = [-900, -190, 2700, -420, 2700, 170, -900, 330], FULL_RED = [-900, 120, 2700, -120, 2700, 300, 2700, 320, -900, 470], FULL_LINE = [-900, -220, 2700, -460, 2700, 200, -900, 360];
/* scale of the lettering, widest ordinary word, widest selected word */
const SIZES = { poster: [1, 640, 770], ports: [1.06, 540, 590], fan: [.80, 640, 700], wheel: [.86, 620, 690] };
/* place of a line: d from the selected one, m from the middle, n lines in all */
const PLACES = {
  poster: (d, m, n) => ({ x: 250 - 40 * m + (d ? 0 : -8 + 16 * m), y: (n > 5 ? 574 : 556) + (n > 5 ? 94 : 116) * m + (d < 0 ? -64 : d > 0 ? 102 : 0), r: TILT, a: 1 }),
  ports: (d, m, n) => n > 3 ? { x: 436 - 40 * m + (d ? 0 : 10), y: 538 + 148 * m + (d < 0 ? -34 : d > 0 ? 66 : 0), r: TILT, a: 1 } : { x: 436 - 62 * m + (d ? 0 : 10), y: 566 + 226 * m + (d < 0 ? -20 : d > 0 ? 26 : 0), r: TILT, a: 1 },
  fan: d => { const e = Math.abs(d), s = Math.sign(d); return { x: 262 - 24 * d - 3.2 * d * d, y: 552 + (d ? s * (d < 0 ? 146 : 212) + s * (e - 1) * 94 : 0) + (d < 0 ? -e * 2 : 0), r: TILT - d * 1.72, a: e > 4 ? 0 : 1 - .13 * Math.max(0, e - 1) }; },
  wheel: d => { const e = Math.abs(d), s = Math.sign(d); return { x: 226 + 27 * d, y: 552 + (d ? s * (d < 0 ? 150 : 216) + s * (e - 1) * 102 : 0), r: TILT + d * .69, a: e > 4 ? 0 : 1 - .10 * Math.max(0, e - 1) }; },
};

class Row {
  constructor(item, layout) {
    this.it = item; this.name = upper(item.title); this.layout = layout;
    this.y = new Spring(0, 560, 42); this.x = new Spring(0, 560, 42); this.r = new Spring(TILT, 420, 38); this.z = new Spring(0, 470, 25);
    this.a = new Tween(0); this.f = new Tween(0); this.d = new Tween(0); this.red = new Tween(0);
    this.measure();
  }
  measure() {
    const own = Math.max(1, width(this.name, SIZE, 'Title', this.it.spacing)), [z, plain, chosen] = SIZES[this.layout];
    this.sx0 = Math.min(.98, plain / own) * z; this.sy0 = .80 * z; this.sx1 = Math.min(1.5, chosen / own); this.sy1 = 1.34 * Math.min(1, .55 + .45 * this.sx1 / 1.1);
    this.w = own * this.sx1; this.p = {}; for (const k of PARTS) this.p[k] = new Shape(SEEDS[k](this.w, 1));
  }
  focus(dir) {
    for (const k of PARTS) { if (this.f.x < .02) this.p[k].set(SEEDS[k](this.w, dir)); this.p[k].to(SHAPES[k](this.w), OPENS[k], WAITS[k]); }
    this.f.to(1, .10); this.red.to(1, .05, .04); this.d.to(1, .15, .055); this.z.to = 1; this.z.v += 3.2;
  }
  blur(dir) { for (const k of PARTS) this.p[k].to(SEEDS[k](this.w, -dir), .08); this.f.to(0, .08); this.red.to(0, .06); this.d.to(0, .035); this.z.to = 0; }
  grow() { this.p.blade.to(FULL, .17); this.p.red.to(FULL_RED, .17, .02); this.p.line.to(FULL_LINE, .17); this.d.to(0, .05); this.z.to = 1.12; this.z.v += 2; }
  shrink() {
    this.p.blade.set(FULL); this.p.red.set(FULL_RED); for (const k of PARTS) this.p[k].to(SHAPES[k](this.w), .2, k === 'red' ? .03 : 0);
    this.f.set(1); this.red.set(1); this.z.set(1); this.d.set(0); this.d.to(1, .15, .12); this.x.set(this.x.to); this.a.set(this.a.b);
  }
  step(h) { for (const v of [this.y, this.x, this.r, this.z, this.a, this.f, this.d, this.red, ...Object.values(this.p)]) v.step(h); }
}

class Section {
  constructor(folder) { this.folder = folder; this.rows = folder.items.map(i => new Row(i, folder.layout)); this.g = new Spring(0, 150, 17); this.cur = 0; }
  get row() { return this.rows[this.cur]; }
  place(now) {
    const n = this.rows.length, k = this.folder.layout;
    this.rows.forEach((r, i) => {
      const p = PLACES[k](i - this.cur, i - (n - 1) / 2, n), a = k === 'poster' ? 1 : p.a * smooth((p.y - 196) / 60) * smooth((968 - p.y) / 70), q = p.r + r.it.tilt;
      if (now) { r.y.set(p.y); r.x.set(p.x); r.r.set(q); r.a.set(a); } else { r.y.to = p.y; r.x.to = p.x; r.r.to = q; if (r.a.b !== a) r.a.to(a, .14); }
    });
    this.g.to = this.cur; if (now) this.g.set(this.cur);
  }
}

const Menu = {
  sec: null, stack: [], wave: null, open: null, impulse: null, badge: { item: null, t: 9 }, shiftX: new Spring(0, 60, 13), shiftY: new Spring(0, 60, 13), booted: 9, day: -1, night: 0,

  start() { this.sec = new Section(CONFIG.root); this.sec.cur = CONFIG.start; this.sec.place(true); this.arrive(1, false); this.booted = 0; this.badge.t = -.75; },

  arrive(dir, returning) {
    const s = this.sec;
    s.rows.forEach((r, i) => { const d = Math.abs(i - s.cur), a = r.a.b; if (a <= 0) return; r.a.set(0); r.a.to(a, .16, .03 + d * .028); r.x.x = r.x.to - dir * (150 + d * 46); r.x.v = 0; });
    if (returning) s.row.shrink(); else s.row.focus(dir);
    this.badge = { item: s.row.it, t: -.06 };
  },

  key(k) {
    const s = this.sec, n = s.rows.length;
    if (this.booted < .5 || this.wave && !this.wave.done) return;
    if (this.open) { if (k === 'back' || k === 'left' || k === 'ok') { play('back'); this.go(-1, () => { this.open = null; this.sec.place(true); this.arrive(-1, true); }); } return; }
    if (k === 'back' || k === 'left') { if (!this.stack.length) return play('edge'); play('back'); return this.go(-1, () => { this.sec = this.stack.pop(); this.sec.place(true); this.arrive(-1, true); }); }
    if (k === 'up' || k === 'down') return n > 1 ? this.select((s.cur + (k === 'down' ? 1 : -1) + n) % n) : play('edge');
    const r = s.row, it = r.it;
    if (it.type === 'switch') { flip(it); r.d.set(0); r.d.to(1, .18); r.z.v += 4; this.pulse(r, 1); this.badge = { item: it, t: 0 }; return play('move', 0); }
    this.impulse = null; r.grow(); play(it.folder ? 'ok' : 'open');
    this.go(1, () => {
      if (it.folder) { this.stack.push(s); this.sec = new Section(it.folder); this.sec.place(true); this.arrive(1, false); }
      else this.open = { it, t: 0, note: it.type === 'hdmi' ? CONFIG.text.switching.replace('%d', it.port) : CONFIG.text.opening };
    });
  },

  select(i) {
    const s = this.sec, old = s.cur, dir = i > old ? 1 : -1;
    s.row.blur(dir); s.cur = i; s.place(false);
    if (Math.abs(i - old) > 1 && s.rows.length > 6) for (const q of s.rows) if (q.a.x < .05) { q.y.set(q.y.to); q.y.x -= dir * 60; q.x.set(q.x.to); }
    s.row.focus(dir); this.pulse(s.row, dir); this.badge = { item: s.row.it, t: 0 }; this.shiftX.v -= dir * 22; this.shiftY.v += dir * 64; play('move', i);
  },
  pulse(row, dir) { this.impulse = { row, dir, t: 0, n: (this.count = (this.count || 0) + 1) }; },
  go(dir, mid) { this.wave = { t: 0, dir, mid, done: false }; },

  step(h) {
    h *= CONFIG.speed; this.booted += h;
    for (const r of this.sec.rows) r.step(h);
    this.sec.g.step(h); this.badge.t += h; if (this.open) this.open.t += h;
    if (this.impulse && (this.impulse.t += h) >= IMPULSE) this.impulse = null;
    const n = this.sec.rows.length;
    this.shiftX.to = this.stack.length * -9 + (this.open ? -14 : 0); this.shiftY.to = -(this.sec.cur - (n - 1) / 2) * (n > 6 ? 1.6 : 3.5); this.shiftX.step(h); this.shiftY.step(h);
    const w = this.wave; if (w) { w.t += h; if (!w.done && w.t >= MIDDLE) { w.done = true; w.mid(); } if (w.t >= WAVE) this.wave = null; }
    const t = daylight(), k = 1 - Math.exp(-h * 2.4);
    if (this.day < 0) { this.day = t.day; this.night = t.night; }
    this.day += (t.day - this.day) * k; this.night += (t.night - this.night) * k;
  },

  draw(canvas, scale) {
    c = canvas; c.setTransform(scale, 0, 0, scale, 0, 0); c.clearRect(0, 0, W, H);
    const b = this.booted, k = out(clamp((b - .35) / .4)), sky = mix(mix(COLORS.sky, COLORS.skyDay, this.day), COLORS.skyNight, this.night), shade = mix(COLORS.shadow, COLORS.ink, this.night);
    paper = this.open || !CONFIG.background.daylight ? COLORS.white : mix(mix('#EBEDF3', '#FFFFFF', this.day), '#9896D6', this.night);
    if (this.open) this.splash();
    else {
      this.behind(sky);
      if (CONFIG.badge) this.disc();
      const s = this.sec;
      for (const last of [false, true]) s.rows.forEach((r, i) => { if ((i === s.cur) === last && !(b < 1.4 && b < .45 + Math.abs(i - s.cur) * .05)) this.row(r, sky, shade); });
      if (this.impulse) this.burst(this.impulse);
      if (CONFIG.clock) this.clock(k, sky);
      if (CONFIG.hints) this.hints(k);
    }
    if (this.wave) this.sweep(this.wave.t / WAVE, this.wave.dir);
    c.globalAlpha = 1;
  },

  row(r, sky, shade) {
    const a = r.a.x; if (a < .01) return;
    const f = r.f.x, z = r.z.x, sx = lerp(r.sx0, r.sx1, z), sy = lerp(r.sy0, r.sy1, z), p = r.p, it = r.it, white = COLORS.white, port = it.port && r.layout === 'ports';
    c.save(); c.translate(r.x.x, r.y.x); c.rotate(rad(r.r.x));
    if (port) {
      c.save(); c.transform(1, 0, -.22, 1, 0, 0); if (this.sec.rows.length > 3) { c.translate(-100, 0); c.scale(.64, .64); }
      text(String(it.port), -318, 0, 236, 'Title', mix(COLORS.deep, COLORS.electric, f), a * (.55 + .45 * f));
      c.lineWidth = 5; c.lineJoin = 'round'; c.strokeStyle = f > .5 ? white : sky; c.strokeText(it.port, -318, 236 * cap('Title') / 2); c.restore();
    }
    if (f > .01) { const v = a * Math.min(1, f * 2.5); fill(p.shade.x, COLORS.ink, v); fill(p.red.x, COLORS.red, v * r.red.x); line(p.line.x, COLORS.sky, 3.5, v * .9); fill(p.shard.x, white, v); fill(p.blade.x, white, v); fill(p.edge.x, COLORS.edge, v); }
    const d = r.d.x, note = it.subtitle;
    if (note && d > .01) { const w = width(note, 30, 'Text', -.3), x = 8 - 34 * (1 - d), y = 136; fill([x - 24, y - 26, x + w + 62, y - 26, x + w + 34, y + 26, x - 40, y + 26], COLORS.ink, a * d); text(note, x + 2, y, 30, 'Text', white, a * d, 'left', -.3); }
    else if (note && port && f < .5) text(note, 6, 74, 27, 'Text', white, a * .85 * (1 - f * 2), 'left', -.3);
    const word = (dy, color, alpha) => text(r.name, 0, dy, SIZE, 'Title', color, alpha, 'left', it.spacing);
    if (f < .98) { c.save(); c.transform(1, 0, it.slant, 1, 0, 0); c.scale(sx, sy); word(6 / sy, shade, a * (1 - f)); word(0, mix(sky, white, f), a); c.restore(); }
    if (f > .01) { c.save(); if (f < .98 || !p.blade.done) { trace(p.blade.x); c.clip(); } c.transform(1, 0, it.slant, 1, 0, 0); c.scale(sx, sy); word(0, COLORS.ink, a); c.restore(); }
    c.restore();
  },

  burst({ row, dir, t, n }) {
    const k = t / IMPULSE, w = row.w, e = out(k), white = COLORS.white, sky = COLORS.sky;
    c.save(); c.translate(row.x.x, row.y.x); c.rotate(rad(row.r.x));
    line(SHAPES.blade(w).map((v, i) => i % 2 ? -10 + (v + 10) * (1 + .62 * e) : w / 2 + (v - w / 2) * (1 + .05 * e)), k < .4 ? white : sky, 7 * (1 - k) + 1, (1 - k) * .9);
    for (let i = 0; i < 9; i++) {
      const a = random(n * 13 + i), b = random(n * 7 + i * 3 + 1), right = i < 6, q = (right ? -.5 + a * .95 : Math.PI - .4 + a * .8) + dir * .25, v = (70 + b * 210) * e, x = (right ? w + 96 : -120) + Math.cos(q) * v, y = (right ? -70 + a * 70 : 20 + a * 60) + Math.sin(q) * v, z = (7 + b * 19) * (1 - k), u = q + a * 2 + k * 2;
      fill([x + Math.cos(u) * z * 1.7, y + Math.sin(u) * z * 1.7, x + Math.cos(u + 2.3) * z, y + Math.sin(u + 2.3) * z, x + Math.cos(u - 2.3) * z, y + Math.sin(u - 2.3) * z], [white, sky, COLORS.red][i % 3]);
    }
    for (let i = 0; i < 3; i++) { const y = dir * (-120 - i * 26), x = -160 + e * (w * .7 + i * 120), l = (230 + i * 70) * (1 - k); fill([x - l, y, x, y - 3, x, y + 3], i === 1 ? white : sky, (1 - k) * .8); }
    c.restore();
  },

  /** Lays a circle with a radius of 50 onto the round badge of the picture. */
  onDisc(x, y, w, h, slope) { c.translate(x, y); c.transform(w / 100, slope * w / 100, 0, h / 100, 0, 0); },
  disc() {
    const { x, y, width: w, height: h, slope } = CONFIG.badge, { item, t } = this.badge;
    c.save(); this.onDisc(x, y, w, h, slope);
    if (t >= 0 && t < .42) { const k = t / .42, o = out(k); ring(54 + 36 * o, COLORS.glow, 5.6 * (1 - k) + .7, 1 - k); ring(54 + 64 * o, COLORS.white, 2, (1 - k) * .55); }
    if (t >= 0) icon(item, t);
    c.restore();
  },

  clock(k, sky) {
    const [time, week, date] = CLOCK, white = COLORS.white;
    c.save(); c.translate(92 - 60 * (1 - k), 106);
    if (CONFIG.clock.moon !== false) {
      c.save(); c.translate(52, 0); c.globalAlpha = k; c.strokeStyle = sky; c.lineWidth = 2.5;
      for (let i = 0; i < 48; i++) { const a = i / 48 * 6.2832, m = i % 12 ? 55 : 61; c.beginPath(); c.moveTo(Math.cos(a) * 51, Math.sin(a) * 51); c.lineTo(Math.cos(a) * m, Math.sin(a) * m); c.stroke(); }
      dot(0, 0, 43, COLORS.ink, k); ring(43, white, 3.5, k);
      const phase = (((Date.now() / 1000 - 947182440) / 2551442.9) % 1 + 1) % 1, q = Math.cos(phase * 6.2832), lit = [];
      for (let i = 0; i <= 20; i++) { const y = -1 + i / 10, l = Math.sqrt(Math.max(0, 1 - y * y)) * 38; lit.push(phase < .5 ? l : -l, y * 38); }
      for (let i = 20; i >= 0; i--) { const y = -1 + i / 10, l = Math.sqrt(Math.max(0, 1 - y * y)) * 38; lit.push((phase < .5 ? q : -q) * l, y * 38); }
      fill(lit, white, k);
      fill([...Array(8)].flatMap((_, i) => { const a = i * .7854 - 1.5708, m = i % 2 ? 7 : 26; return [-30 + Math.cos(a) * m, -30 + Math.sin(a) * m]; }), COLORS.glow, k);
      c.restore(); c.translate(142, 0);
    }
    c.transform(1, 0, -.20, 1, 0, 0); text(time, 0, 0, 122, 'Title', white, k, 'left', -4);
    if (week || date) { const w = width(time, 122, 'Title', -4) + 30; fill([w - 4, -49, w + 4, -49, w + 4, 49, w - 4, 49], COLORS.red, k); text(upper(week), w + 24, -26, 45, 'Title', white, k, 'left', .5); text(upper(date), w + 24, 28, 27, 'Text', sky, k, 'left', 1.2); }
    c.restore();
  },

  hints(k) {
    let x = 94; const y = 994;
    const key = (q, w) => { c.save(); c.translate(x, y); c.transform(1, 0, -.18, 1, 0, 0); fill([0, -21, w, -21, w, 21, 0, 21], COLORS.white, k); text(q, w / 2, 0, 25, 'Text', COLORS.ink, k, 'center'); c.restore(); x += w + 12; };
    const hint = q => { text(q, x + 2, y, 26, 'Text', COLORS.white, k); x += width(q, 26, 'Text') + 44; };
    key('↑', 46); x -= 2; key('↓', 46); hint(CONFIG.text.select); key('OK', 58); hint(CONFIG.text.ok); if (this.stack.length) { key('←', 46); hint(CONFIG.text.back); }
  },

  /** A quiet drawing behind the list. */
  behind(sky) {
    const g = this.sec.g.x, k = this.sec.folder.layout; if (k === 'poster') return;
    c.save();
    if (k === 'wheel') {
      c.translate(330, 1010); c.rotate(rad(g * 45)); const p = [];
      for (let i = 0; i < 8; i++) for (const [o, r] of [[-.27, 430], [-.19, 540], [.19, 540], [.27, 430]]) p.push(Math.cos(i / 8 * 6.2832 + o) * r, Math.sin(i / 8 * 6.2832 + o) * r);
      line(p, sky, 6, .2); ring(215, sky, 6, .2);
    } else if (k === 'fan') {
      const b = CONFIG.badge || { x: 1516, y: 672 };
      for (let i = 0; i < 5; i++) { const r = 385 + i * 175 + (g * 46 % 175 + 175) % 175, a = .2 * clamp((r - 430) / 220) * clamp((1320 - r) / 260); if (a < .01) continue; c.globalAlpha = a; c.strokeStyle = sky; c.lineWidth = 4; c.beginPath(); c.arc(b.x, b.y, r, 2.55, 3.95); c.stroke(); }
    } else { c.translate(560, 590); c.rotate(rad(TILT)); line([-523, -354, 407, -354, 384, 138, 282, 400, -397, 400, -551, 131], sky, 6, .2); }
    c.restore();
  },

  /** The wave between lists. */
  sweep(u, dir) {
    const edge = (y, amp, ph, q) => (540 - y) * .5 + Math.sin(y * .0105 + ph + q * 7) * amp + Math.sin(y * .0235 - ph - q * 9) * amp * .42, ease = v => v < .5 ? 2 * v * v : 1 - (2 - 2 * v) ** 2 / 2;
    const first = u < .5, x = -620 + 3160 * ease(clamp(first ? u * 2 : u * 2 - 1)), far = first ? -40 : W + 40;
    c.save(); if (dir < 0) { c.translate(W, 0); c.scale(-1, 1); }
    const layers = first ? [[158, 46, 2.2], [110, 46, 2], [57, 34, 1.3], [0, 30, .6]] : [[-948, 20, 1], [-379, 30, .4], [-316, 30, .2], [-237, 26, 0]];
    layers.forEach(([dx, amp, ph], i) => { const p = [far, -20]; for (let y = -20; y <= 1100; y += 20) p.push(x + dx + edge(y, amp, ph, first ? .3 : .7), y); p.push(far, 1100); fill(p, [COLORS.ink, COLORS.glow, COLORS.white, COLORS.electric][i]); });
    c.restore();
  },

  splash() {
    const { it, t, note } = this.open, k = out(clamp(t / .32)), n = upper(it.title), l = Math.max(1, width(n, SIZE, 'Title', -2)), z = Math.min(2.3, 1050 / l), w = l * z;
    c.globalAlpha = 1; c.fillStyle = COLORS.electric; c.fillRect(0, 0, W, H);
    fill([900, -20, 1960, -20, 1960, 1100, 420, 1100], COLORS.deep); fill([1180 + 80 * (1 - k), -20, 1960, -20, 1960, 1100, 700 + 80 * (1 - k), 1100], COLORS.ink);
    c.save(); c.translate(150 - 90 * (1 - k), 560); c.rotate(rad(TILT));
    fill([-400, -40, w + 150, -150, w + 20, 170, -400, 220], COLORS.red, k); fill([-400, -140, w + 210, -196, w + 50, 120, -400, 160], COLORS.white, k);
    c.save(); c.transform(1, 0, -.24, 1, 0, 0); c.scale(z, z); text(n, 0, 0, SIZE, 'Title', COLORS.ink, k, 'left', -2); c.restore();
    text(note, 10, 262, 32, 'Text', COLORS.white, clamp(t * 5 - .6)); c.restore();
    c.save(); const q = .86 + .14 * k; this.onDisc(1580, 470, 433 * q, 516 * q, .165); dot(0, 0, 55, COLORS.electric); dot(0, 0, 53, COLORS.ink); dot(0, 0, 50, COLORS.white); icon(it, Math.max(0, t - .05)); c.restore();
  },
};
