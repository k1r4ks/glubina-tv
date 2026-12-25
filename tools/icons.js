// Draws the built-in icons and saves them as sprites into app/src/main/assets/icons.
//   npm install playwright sharp && npx playwright install chromium && node tools/icons.js
// Flat shapes in two colours, no volume. White parts become holes unless the sprite is listed in SOLID.
// Artboard 1024 x 1024; the disc on the headphone cup has a radius of 512.
const { chromium } = require('playwright'), sharp = require('sharp'), path = require('path'), fs = require('fs');
const OUT = path.join(__dirname, '../app/src/main/assets/icons');
const INK = '#04105a', ACCENT = '#00c8ff', WHITE = '#ffffff', RED = '#ff1734';

const rect = (x, y, w, h, r, c) => `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="${c}"/>`;
const circle = (x, y, r, c) => `<circle cx="${x}" cy="${y}" r="${r}" fill="${c}"/>`;
const line = (d, c, w) => `<path d="${d}" fill="none" stroke="${c}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"/>`;
const solid = (d, c, w = 0) => `<path d="${d}" fill="${c}" stroke="${c}" stroke-width="${w}" stroke-linejoin="round"/>`;
const play = (x, y, s, c) => solid(`M${x - s * .4} ${y - s * .52}L${x + s * .52} ${y}L${x - s * .4} ${y + s * .52}Z`, c, s * .2);
const mountain = (x, y, w, h, c, o = 36) => solid(`M${x - w} ${y}L${x - w * .12} ${y - h * .86}Q${x} ${y - h * 1.06} ${x + w * .12} ${y - h * .86}L${x + w} ${y}Z`, c, o);
const socket = (x, y, w, h, cut, c, o) => solid(`M${x} ${y}H${x + w}V${y + h - cut}L${x + w - cut} ${y + h}H${x + cut}L${x} ${y + h - cut}Z`, c, o);
/* a pair of arcs, left and right */
const waves = (cy, r, half, c, w) => [0, Math.PI].map(o => { const p = t => `${512 + r * Math.cos(t)} ${cy + r * Math.sin(t)}`; return line(`M${p(o - half)}A${r} ${r} 0 0 1 ${p(o + half)}`, c, w); }).join('');
const gear = (n, R, r, w = .52) => {
  let d = ''; const P = (a, q) => `${(512 + q * Math.cos(a)).toFixed(1)} ${(512 + q * Math.sin(a)).toFixed(1)}`, st = 2 * Math.PI / n;
  for (let i = 0; i < n; i++) { const a = i * st - Math.PI / 2, h = st * w / 2, g = st * .1; d += (i ? 'L' : 'M') + P(a - h - g, r) + `L${P(a - h + g * .35, R)}A${R} ${R} 0 0 1 ${P(a + h - g * .35, R)}L${P(a + h + g, r)}A${r} ${r} 0 0 1 ${P(a + st - h - g, r)}`; }
  return solid(d + 'Z', INK, 26);
};
const awning = (pick, c) => { let s = ''; for (let i = 0; i < 5; i++) { if (!pick(i)) continue; const a = 212 + i * 120, t = j => 262 + j * 100; s += solid(`M${t(i)} 262H${t(i + 1)}L${a + 120} 456A60 60 0 0 1 ${a} 456Z`, c); } return s; };
const ROOF = 'M512 268L222 500M512 268L802 500';

const ICONS = {
  play_back: circle(512, 512, 316, INK),
  play_front: play(520, 512, 216, WHITE),
  hdmi: socket(200, 349, 624, 326, 106, INK, 65) + socket(288, 422, 449, 180, 71, WHITE, 35) + rect(369, 475, 286, 53, 26, ACCENT),
  gamepad_back: solid('M336 340H688Q796 340 832 456L882 640Q902 738 822 750Q770 756 728 696L684 632H340L296 696Q254 756 202 750Q122 738 142 640L192 456Q228 340 336 340Z', INK) + rect(318, 416, 60, 156, 16, WHITE) + rect(270, 464, 156, 60, 16, WHITE),
  gamepad_front: circle(632, 538, 42, ACCENT) + circle(724, 460, 42, ACCENT),
  joystick_back: rect(212, 640, 600, 166, 60, INK) + rect(610, 696, 124, 54, 27, ACCENT),
  joystick_front: line('M470 690V400', INK, 72) + circle(470, 320, 118, ACCENT),
  gear: gear(8, 318, 248) + circle(512, 512, 128, WHITE) + circle(512, 512, 74, ACCENT),
  home_body: rect(312, 372, 400, 410, 54, INK) + solid('M200 200H824V520L512 270L200 520Z', WHITE) + line(ROOF, WHITE, 164) + solid('M448 784V650Q448 594 512 594Q576 594 576 650V784Z', WHITE),
  home_roof: line(ROOF, INK, 86),
  frame_back: rect(642, 286, 190, 190, 46, ACCENT) + rect(642, 506, 190, 232, 46, ACCENT),
  frame_front: rect(192, 286, 420, 452, 72, INK) + mountain(338, 646, 92, 170, WHITE) + mountain(470, 646, 86, 120, WHITE) + circle(492, 398, 38, ACCENT),
  photo: mountain(646, 716, 196, 300, ACCENT) + mountain(400, 716, 232, 420, WHITE, 92) + mountain(400, 716, 232, 420, INK) + circle(706, 318, 72, INK),
  record_back: rect(192, 286, 640, 452, 100, INK) + [[404, 216], [512, 216], [620, 140]].map(([y, w]) => rect(520, y - 22, w, 44, 22, WHITE)).join(''),
  record_front: circle(370, 512, 84, WHITE) + circle(370, 512, 62, RED),
  help_back: circle(512, 488, 296, INK) + solid('M300 640L262 806Q258 836 288 826L470 768Z', INK),
  help_front: line('M416 414Q420 322 514 322Q612 322 612 408Q612 466 556 498Q514 522 514 566', WHITE, 60) + circle(514, 668, 40, ACCENT),
  clock: rect(460, 150, 104, 120, 34, INK) + `<rect x="736" y="256" width="104" height="72" rx="30" transform="rotate(45 788 292)" fill="${INK}"/>` + circle(512, 546, 300, INK) + circle(512, 546, 222, WHITE),
  bell_back: circle(512, 752, 78, ACCENT),
  bell_front: solid('M512 232Q692 232 700 430Q704 560 772 636Q806 690 742 690H282Q218 690 252 636Q320 560 324 430Q332 232 512 232Z', INK) + rect(330, 596, 364, 36, 18, WHITE),
  antenna_back: line('M512 440L392 790M512 440L632 790M438 660H586', INK, 64) + circle(512, 430, 78, ACCENT),
  antenna_near: waves(430, 176, .7, INK, 56),
  antenna_far: waves(430, 296, .7, INK, 56),
  speaker: rect(360, 212, 304, 600, 96, INK) + circle(512, 628, 106, WHITE) + circle(512, 628, 56, ACCENT) + circle(512, 370, 58, WHITE) + waves(512, 262, .5, INK, 46) + waves(512, 358, .5, INK, 46),
  globe: circle(512, 512, 312, INK) + `<g fill="none" stroke="${WHITE}" stroke-width="34"><ellipse cx="512" cy="512" rx="128" ry="312"/><path d="M512 200V824M200 512H824M246 360H778M246 664H778"/></g><circle cx="512" cy="512" r="296" fill="none" stroke="${INK}" stroke-width="42"/>`,
  tv: line('M392 752L344 828M632 752L680 828', INK, 60) + rect(172, 226, 680, 506, 104, INK) + rect(240, 294, 544, 370, 56, WHITE) + play(516, 479, 150, ACCENT),
  bolt_back: circle(512, 512, 316, INK),
  bolt_front: solid('M566 246L352 556H496L458 778L672 468H528Z', ACCENT, 34),
  sliders: [330, 512, 694].map(y => rect(196, y - 34, 632, 68, 34, INK)).join(''),
  voice: solid('M314 250H710Q814 250 814 354V588Q814 692 710 692H520L372 806Q342 828 342 792V692H314Q210 692 210 588V354Q210 250 314 250Z', INK),
  shop_body: rect(262, 400, 500, 386, 54, INK) + solid('M436 788V640Q436 566 512 566Q588 566 588 640V788Z', WHITE) + solid('M262 262H762L812 456A60 60 0 0 1 692 456A60 60 0 0 1 572 456A60 60 0 0 1 452 456A60 60 0 0 1 332 456A60 60 0 0 1 212 456Z', WHITE, 60),
  shop_awning: awning(() => 1, INK) + awning(i => i % 2, ACCENT),
};
/* sprites whose white parts lie on top of dark ones and stay white */
const SOLID = ['play_front', 'help_front', 'record_front'];
const PALETTE = [[4, 16, 90], [0, 200, 255], [255, 23, 52], [255, 255, 255]];

(async () => {
  fs.mkdirSync(OUT, { recursive: true });
  const browser = await chromium.launch(), page = await browser.newPage({ viewport: { width: 768, height: 768 } });
  for (const [name, svg] of Object.entries(ICONS)) {
    await page.setContent(`<style>body{margin:0;background:transparent}</style><svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" width="768" height="768" style="display:block">${svg}</svg>`);
    const { data, info } = await sharp(await page.screenshot({ omitBackground: true })).ensureAlpha().raw().toBuffer({ resolveWithObject: true });
    for (let i = 0; i < data.length; i += 4) {
      if (!SOLID.includes(name)) { const w = Math.max(0, Math.min(1, (data[i] - 4) / 251)); if (w > 0) { data[i + 3] = Math.round(data[i + 3] * (1 - w)); for (let k = 0; k < 3; k++) data[i + k] = Math.max(0, Math.min(255, (data[i + k] - 255 * w) / Math.max(1 - w, .001))); } }
      /* take the colour of half-transparent edges from the palette, otherwise a rim shows around the shape */
      if (data[i + 3] < 250) { let best = 1e9, p; for (const q of PALETTE) { const e = (data[i] - q[0]) ** 2 + (data[i + 1] - q[1]) ** 2 + (data[i + 2] - q[2]) ** 2; if (e < best) { best = e; p = q; } } [data[i], data[i + 1], data[i + 2]] = p; }
    }
    await sharp(data, { raw: { width: info.width, height: info.height, channels: 4 } }).resize(384, 384).webp({ lossless: true }).toFile(path.join(OUT, name + '.webp'));
  }
  await browser.close();
  console.log(Object.keys(ICONS).length + ' sprites in ' + OUT);
})();
