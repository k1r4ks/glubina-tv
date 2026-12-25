/* Simple shapes and text on a 1920 x 1080 sheet. */
let c = null; // the canvas that is being drawn on
const hex = s => [1, 3, 5].map(i => parseInt(s.slice(i, i + 2), 16));
const mix = (a, b, k) => k <= 0 ? a : k >= 1 ? b : '#' + hex(a).map((v, i) => Math.round(lerp(v, hex(b)[i], k)).toString(16).padStart(2, '0')).join('');

const trace = p => { c.beginPath(); for (let i = 0; i < p.length; i += 2) i ? c.lineTo(p[i], p[i + 1]) : c.moveTo(p[i], p[i + 1]); c.closePath(); };
const fill = (p, color, a = 1) => { if (a < .01) return; c.globalAlpha = a; c.fillStyle = color; trace(p); c.fill(); };
const line = (p, color, width, a = 1) => { if (a < .01) return; c.globalAlpha = a; c.strokeStyle = color; c.lineWidth = width; c.lineJoin = 'miter'; trace(p); c.stroke(); };
const dot = (x, y, r, color, a = 1) => { if (a < .01 || r <= 0) return; c.globalAlpha = a; c.fillStyle = color; c.beginPath(); c.arc(x, y, r, 0, 7); c.fill(); };
const ring = (r, color, width, a) => { if (a < .01) return; c.globalAlpha = a; c.strokeStyle = color; c.lineWidth = width; c.beginPath(); c.arc(0, 0, r, 0, 7); c.stroke(); };
const block = (x, y, w, h, r, color, a = 1) => { if (a < .01 || w < .1 || h < .1) return; r = Math.min(r, w / 2, h / 2); c.globalAlpha = a; c.fillStyle = color; c.beginPath(); c.roundRect(x - w / 2, y - h / 2, w, h, r); c.fill(); };

/* The height of capital letters is measured, so any font can be used. */
const caps = {}, widths = {};
const font = (family, size) => `700 ${size}px ${family},"Arial Narrow",sans-serif`;
const cap = family => { if (!(family in caps)) { c.font = font(family, 200); caps[family] = c.measureText('H').actualBoundingBoxAscent / 200; } return caps[family]; };
const width = (s, size, family, spacing = 0) => { const k = family + s; if (!(k in widths)) { c.font = font(family, 100); widths[k] = c.measureText(s).width / 100; } return widths[k] * size + spacing * s.length; };
/** y: the middle of the capital letters. */
const text = (s, x, y, size, family, color, a = 1, align = 'left', spacing = 0) => {
  if (a < .01 || !s) return;
  const h = cap(family);
  c.globalAlpha = a; c.fillStyle = color; c.font = font(family, size); c.textAlign = align; c.letterSpacing = spacing + 'px';
  c.fillText(s, x, y + size * h / 2);
  c.letterSpacing = '0px';
};
