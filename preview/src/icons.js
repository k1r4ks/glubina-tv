/* Icons on the headphone cup. The same as Icons.java: a disc with a radius of 50 around zero, t is the time since the line was selected. */
const INK = CONFIG.colors.iconInk, ACCENT = CONFIG.colors.iconAccent;
let paper = '#ffffff';
const at = (t, from, d) => clamp((t - from) / d);

const images = {};
const image = name => { if (!images[name]) { const i = new Image(); if (FILES[name]) i.src = FILES[name]; images[name] = i; } return images[name]; };
/** The sprites are drawn in two colours; swaps them for the ones from the config. */
const tinted = {};
const sprite = name => {
  const i = image('icons/' + name + '.webp');
  if (!i.naturalWidth) return null;
  if (INK.toLowerCase() === '#04105a' && ACCENT.toLowerCase() === '#00c8ff') return i;
  if (!tinted[name]) {
    const e = tinted[name] = document.createElement('canvas'), x = e.getContext('2d'); e.width = i.naturalWidth; e.height = i.naturalHeight; x.drawImage(i, 0, 0);
    const d = x.getImageData(0, 0, e.width, e.height), p = d.data;
    for (let k = 0; k < p.length; k += 4) if (p[k + 3] && p[k] <= 90) { const q = hex(mix(INK, ACCENT, clamp((p[k + 1] - 16) / 184))); p[k] = q[0]; p[k + 1] = q[1]; p[k + 2] = q[2]; }
    x.putImageData(d, 0, 0);
  }
  return tinted[name];
};
const S = (name, dx = 0, dy = 0, sx = 1, sy = 1, deg = 0, a = 1) => {
  const i = sprite(name); if (!i || a < .01) return;
  c.save(); c.globalAlpha = a; c.translate(dx, dy); c.rotate(deg * Math.PI / 180); c.scale(sx, sy); c.drawImage(i, -50, -50, 100, 100); c.restore();
};
/** A slanted mask from left to right. */
const wipe = (k, draw) => { if (k <= 0) return; if (k >= 1) return draw(); const x = -75 + k * 150; c.save(); trace([-80, -60, x + 28, -60, x - 28, 60, -80, 60]); c.clip(); draw(); c.restore(); };

const SOCKET = [-28.3, -14.6, 28.3, -14.6, 28.3, 5.2, 18.6, 14.8, -18.6, 14.8, -28.3, 5.2];
function run(p, k, len) {
  const n = p.length / 2, l = []; let sum = 0;
  for (let i = 0; i < n; i++) { const j = (i + 1) % n, q = Math.hypot(p[j * 2] - p[i * 2], p[j * 2 + 1] - p[i * 2 + 1]); l.push(q); sum += q; }
  const place = s => { s = ((s % 1) + 1) % 1 * sum; let i = 0; while (i < n - 1 && s > l[i]) s -= l[i++]; const j = (i + 1) % n, m = Math.min(1, s / l[i]); return [lerp(p[i * 2], p[j * 2], m), lerp(p[i * 2 + 1], p[j * 2 + 1], m)]; };
  c.lineCap = 'round'; c.lineJoin = 'round'; c.globalAlpha = 1;
  for (const [w, color] of [[6.4, CONFIG.colors.glow], [3, '#fff']]) { c.strokeStyle = color; c.lineWidth = w; c.beginPath(); for (let i = 0; i <= 14; i++) { const q = place(k - len + len * i / 14); i ? c.lineTo(...q) : c.moveTo(...q); } c.stroke(); }
}

const ICONS = {
  play: t => { const k = at(t, .07, .34), z = 1 + .12 * bump(k), b = .6 + .4 * over(at(t, 0, .2)); S('play_back', 0, 0, b, b, 0, at(t, 0, .05)); S('play_front', 9 * bump(k * 1.25) * (1 - k * .4) - 3 * bump((k - .7) / .3), 0, z, z, 0, at(t, .03, .06)); },
  hdmi: t => { wipe(out(at(t, 0, .15)), () => S('hdmi')); const k = at(t, .10, .62); if (k > 0 && k < 1) run(SOCKET, .55 + k * 1.25, .24 * bump(k) + .02); },
  gamepad: t => { const k = out(at(t, 0, .17)), b = bump(at(t, .15, .16)), q = 1 - .16 * bump(at(t, .30, .16)) - .10 * bump(at(t, .50, .14)), y = -46 * (1 - k) + 4 * b; S('gamepad_back', 0, y, 1 + .08 * b, 1 - .10 * b, 0, at(t, 0, .05)); c.save(); c.translate(16.2, -1.2); S('gamepad_front', -16.2 * q, 1.2 * q + y, q, q, 0, at(t, 0, .05)); c.restore(); },
  joystick: t => { const w = Math.sin(t * 19) * .45 * Math.exp(-t * 4.6) * at(t, 0, .05), a = at(t, 0, .05); c.save(); c.translate(-4.1, 16); c.rotate(w); S('joystick_front', 4.1, -16, 1, 1, 0, a); c.restore(); S('joystick_back', 0, 0, 1, 1, 0, a); },
  grid: t => { for (let i = 0; i < 9; i++) { const k = over(at(t, i * .026, .17)); if (k <= 0) continue; const q = 19.6 * (1 + (1 - k) * 1.7); block((i % 3 - 1) * q, ((i / 3 | 0) - 1) * q, 15.6 * k, 15.6 * k, 3.6, [1, 3, 8].includes(i) ? ACCENT : INK); } },
  gear: t => S('gear', 0, 0, 1, 1, -45 * (1 - over(at(t, 0, .30))), at(t, 0, .05)),
  home: t => { const b = bump(at(t, .13, .14)), k = out(at(t, .02, .14)); S('home_body', 0, 2 * b, 1, 1 - .05 * b, 0, at(t, 0, .07)); S('home_roof', 0, -44 * (1 - k) + 2 * b, 1, 1, -9 * (1 - k), at(t, .02, .05)); },
  frame: t => { S('frame_back', 26 * (1 - out(at(t, 0, .2))), 0, 1, 1, 0, at(t, 0, .06)); S('frame_front', -52 * (1 - over(at(t, .04, .24))), 0, 1, 1, 0, at(t, .04, .05)); },
  photo: t => { c.save(); trace([-60, -60, 60, -60, 60, 26, -60, 26]); c.clip(); S('photo', 0, 60 * (1 - out(at(t, 0, .24)))); c.restore(); },
  music: t => { for (let i = 0; i < 5; i++) { const k = over(at(t, i * .03, .18)), w = t < 1.05 ? bump(at(t, .15, .9)) * Math.sin(t * 19 + i * 1.7) * 11 : 0; block((i - 2) * 13.4, 0, 8.6, Math.max(6, ([26, 42, 56, 36, 22][i] + w) * k), 4.3, i % 2 ? ACCENT : INK, at(t, i * .03, .04)); } },
  record: t => { wipe(out(at(t, 0, .16)), () => S('record_back')); const on = t < .10 ? 0 : t < .5 && Math.sin((t - .10) * 31) <= -.2 ? .15 : 1, b = 1 + .1 * bump(at(t, .08, .2)); S('record_front', 0, 0, b, b, 0, on); },
  help: t => { const b = .6 + .4 * over(at(t, 0, .2)), k = over(at(t, .08, .26)); S('help_back', 0, 0, b, b, 0, at(t, 0, .05)); S('help_front', 0, -16 * (1 - k), 1, 1, 46 * (1 - k), at(t, .08, .05)); },
  clock: t => {
    const b = .7 + .3 * over(at(t, 0, .18)), k = out(at(t, .03, .52)), d = new Date(), m = d.getMinutes() / 60, h = (d.getHours() % 12 + m) / 12;
    S('clock', 0, 0, b, b, 0, at(t, 0, .05)); c.save(); c.translate(0, 3.3); c.lineCap = 'round'; c.globalAlpha = at(t, .02, .06);
    for (const [a, l, w, color] of [[m - 2 + 2 * k, 15.5, 3.6, ACCENT], [h - 1 + k, 10, 4.6, INK]]) { c.strokeStyle = color; c.lineWidth = w; c.beginPath(); c.moveTo(0, 0); c.lineTo(Math.sin(a * 6.2832) * l, -Math.cos(a * 6.2832) * l); c.stroke(); }
    c.restore();
  },
  bell: t => { const w = Math.sin(t * 21) * .42 * Math.exp(-t * 4.2) * at(t, 0, .05); for (const [n, a] of [['bell_back', -w * .9], ['bell_front', w]]) { c.save(); c.translate(0, -27); c.rotate(a); S(n, 0, 27, 1, 1, 0, at(t, 0, .05)); c.restore(); } },
  antenna: t => { wipe(out(at(t, 0, .14)), () => S('antenna_back')); for (const [n, a] of [['antenna_near', .10], ['antenna_far', .20]]) { const k = .5 + .5 * over(at(t, a, .2)); c.save(); c.translate(0, -8); c.scale(k, k); S(n, 0, 8, 1, 1, 0, at(t, a, .07) * (t < .75 ? .55 + .45 * Math.cos((t - a) * 17) ** 2 : 1)); c.restore(); } },
  speaker: t => { const k = (.6 + .4 * over(at(t, 0, .2))) * (1 + .09 * (bump(at(t, .16, .13)) + .7 * bump(at(t, .33, .13)))); S('speaker', 0, 0, k, k, 0, at(t, 0, .05)); },
  globe: t => { const k = out(at(t, 0, .34)); S('globe', 0, 0, Math.max(.04, Math.abs(Math.cos((1 - k) * Math.PI * 1.5))), 1, 0, at(t, 0, .04)); },
  tv: t => { const k = out(at(t, .05, .16)), w = out(at(t, 0, .09)); S('tv', 0, 0, .2 + .8 * w, .05 + .95 * k); if (k < 1) fill([-34 * w, -2, 34 * w, -2, 34 * w, 2, -34 * w, 2], CONFIG.colors.glow, 1 - k); },
  bolt: t => { const k = out(at(t, .02, .11)); S('bolt_back', 0, 0, 1, 1, 0, at(t, 0, .05)); S('bolt_front', 0, -54 * (1 - k), 1, 1 + .5 * (1 - k), 0, t > .12 && t < .17 ? 0 : k); },
  sliders: t => { wipe(out(at(t, 0, .14)), () => S('sliders')); [[-17.8, -17, 14], [0, 15, -14], [17.8, -19, 5]].forEach(([y, a, b], i) => { const x = lerp(a, b, over(at(t, .05 + i * .045, .26))), q = at(t, .03 + i * .03, .05); dot(x, y, 9.6, paper, q); dot(x, y, 6.8, i === 1 ? ACCENT : INK, q); }); },
  voice: t => { const b = .3 + .7 * over(at(t, 0, .2)); c.save(); c.translate(-18, 28); c.scale(b, b); S('voice', 18, -28, 1, 1, 0, at(t, 0, .05)); c.restore(); for (let i = 0; i < 5; i++) { const k = over(at(t, .10 + i * .025, .18)), w = t < 1.1 ? bump(at(t, .2, .9)) * Math.sin(t * 17 + i * 1.4) * 7 : 0; block((i - 2) * 8.4, -4, 4.6, Math.max(4.6, ([10, 20, 28, 17, 9][i] + w) * k), 2.3, i === 2 ? ACCENT : '#fff', at(t, .1 + i * .025, .04)); } },
  shop: t => { const b = bump(at(t, .14, .13)), k = out(at(t, .02, .15)); S('shop_body', 0, 1.5 * b, 1, 1 - .04 * b, 0, at(t, 0, .06)); S('shop_awning', 0, -40 * (1 - k) + 1.5 * b, 1, 1, 0, at(t, .02, .05)); },
};

/** An image from the config, fitted into the disc. */
function picture(i, motion, t) {
  if (!i.naturalWidth) return;
  const k = 64 / Math.max(i.naturalWidth, i.naturalHeight), w = i.naturalWidth * k, h = i.naturalHeight * k;
  const draw = (y = 0, sx = 1, sy = 1, r = 0, a = 1) => { c.save(); c.globalAlpha = a; c.translate(0, y); c.rotate(r); c.scale(sx, sy); c.drawImage(i, -w / 2, -h / 2, w, h); c.restore(); };
  const a = at(t, 0, .05);
  if (motion === 'drop') { const b = bump(at(t, .15, .16)); draw(-46 * (1 - out(at(t, 0, .17))) + 4 * b, 1 + .08 * b, 1 - .10 * b, 0, a); }
  else if (motion === 'spin') { const z = over(at(t, 0, .28)); draw(0, .55 + .45 * z, .55 + .45 * z, -Math.PI / 2 * (1 - z), a); }
  else if (motion === 'pop') { const z = (.6 + .4 * over(at(t, 0, .2))) * (1 + .09 * bump(at(t, .16, .16))); draw(0, z, z, 0, a); }
  else wipe(out(at(t, 0, .26)), () => draw());
}

function icon(item, t) {
  if (t < 1.2) { c.beginPath(); c.arc(0, 0, 50, 0, 7); c.clip(); }
  c.scale(1.12, 1.12);
  if (item.icon && item.icon.includes('.')) picture(image(item.icon), item.motion, t);
  else if (ICONS[item.icon]) ICONS[item.icon](t);
  else wipe(out(at(t, 0, .22)), () => { dot(0, 0, 40, INK); dot(0, 0, 12, ACCENT); });
}
