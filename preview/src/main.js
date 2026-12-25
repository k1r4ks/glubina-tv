/* The page around the menu: remote, keys, clock, sounds. */
const $ = id => document.getElementById(id);
let sounds = true, hour = -1, CLOCK = ['', '', ''], audio = null;
const loaded = {};

async function play(event, variant = 0) {
  if (!sounds) return;
  const list = [].concat(CONFIG.sounds[event] || []), name = list[variant % (list.length || 1)];
  if (!FILES[name]) return;
  try {
    audio ??= new AudioContext(); if (audio.state === 'suspended') audio.resume();
    loaded[name] ??= await audio.decodeAudioData(await (await fetch(FILES[name])).arrayBuffer());
    const s = audio.createBufferSource(), g = audio.createGain(); s.buffer = loaded[name]; g.gain.value = CONFIG.sounds.volume; s.connect(g).connect(audio.destination); s.start();
  } catch (e) { console.warn('No sound ' + name, e); }
}
function flip(it) {
  if (it.switch === 'sounds') sounds = !sounds; else Water.light = !Water.light;
  it.subtitle = CONFIG.text[(it.switch === 'sounds' ? sounds : Water.light) ? 'on' : 'off'];
}

/** The shares of day and night by the clock: day grows till nine, evening starts at five, night after ten. */
function daylight() {
  if (!CONFIG.background.daylight) return { day: 0, night: 0 };
  const d = new Date(), h = hour < 0 ? d.getHours() + d.getMinutes() / 60 : hour;
  return { day: smooth((h - 6.5) / 3) * (1 - smooth((h - 16) / 3)), night: Math.max(1 - smooth((h - 5) / 2.5), smooth((h - 21) / 2.2)) };
}
/** The part of SimpleDateFormat that a clock needs. */
function format(pattern, d) {
  const name = o => d.toLocaleDateString(CONFIG.language, o), two = n => String(n).padStart(2, '0'), h12 = d.getHours() % 12 || 12;
  const parts = { HH: two(d.getHours()), H: d.getHours(), hh: two(h12), h: h12, mm: two(d.getMinutes()), a: d.getHours() < 12 ? 'AM' : 'PM', EEEE: name({ weekday: 'long' }), EEE: name({ weekday: 'short' }), E: name({ weekday: 'short' }), dd: two(d.getDate()), d: d.getDate(), MMMM: name({ month: 'long' }), MMM: name({ month: 'short' }), MM: two(d.getMonth() + 1), M: d.getMonth() + 1, yyyy: d.getFullYear(), y: d.getFullYear(), yy: two(d.getFullYear() % 100) };
  return (pattern || '').replace(/'([^']*)'|([A-Za-z])\2*/g, (m, quoted) => quoted ?? parts[m] ?? m);
}
const tick = () => { if (CONFIG.clock) { const d = new Date(); CLOCK = [CONFIG.clock.time, CONFIG.clock.weekday, CONFIG.clock.date].map(p => format(p, d)); } };

const KEYS = { ArrowLeft: 'left', ArrowRight: 'ok', ArrowUp: 'up', ArrowDown: 'down', Enter: 'ok', ' ': 'ok', Backspace: 'back', Escape: 'back' };
let held = 0;
const press = k => { Menu.key(k); $('now').textContent = Menu.open ? Menu.open.note : [Menu.sec.row.it.title, Menu.sec.row.it.subtitle].filter(Boolean).join('. '); };
addEventListener('keydown', e => {
  const k = KEYS[e.key]; if (!k || e.ctrlKey || e.metaKey || e.altKey || k === 'ok' && document.activeElement?.tagName === 'BUTTON') return;
  e.preventDefault(); if (e.repeat && (k !== 'up' && k !== 'down' || e.timeStamp - held < 90)) return;
  held = e.timeStamp; press(k);
});
document.querySelectorAll('[data-key]').forEach(b => b.onclick = () => press(b.dataset.key));
document.querySelectorAll('[data-hour]').forEach(b => b.onclick = () => { hour = +b.dataset.hour; document.querySelectorAll('[data-hour]').forEach(q => q.setAttribute('aria-pressed', q === b)); });
$('full').onclick = () => $('tv').requestFullscreen?.();
$('tv').onclick = () => press('ok');

const menu = $('menu'), water = $('water');
let scale = 1, last = 0;
const resize = () => { const w = Math.round(Math.min(3840, $('tv').clientWidth * Math.min(2, devicePixelRatio || 1))) || 1; scale = w / W; menu.width = w; menu.height = Math.round(w * 9 / 16); water.width = Math.min(1920, w); water.height = Math.round(water.width * 9 / 16); };
new ResizeObserver(resize).observe($('tv'));

function frame(now) {
  const h = clamp((now - last) / 1000, 0, .05); last = now;
  if (Water.ready) {
    if (!Menu.sec) Menu.start();
    Menu.step(h); Menu.draw(menu.getContext('2d'), scale);
    Water.frame(now / 1000 % 6283.185, Menu.shiftX.x, Menu.shiftY.x, out(clamp(Menu.booted / .7)), Menu.day, Menu.night);
  }
  requestAnimationFrame(frame);
}
c = menu.getContext('2d'); resize(); tick(); setInterval(tick, 5000);
Promise.all([document.fonts.load('700 100px Title'), document.fonts.load('700 30px Text')]).then(() => Water.start(water)).then(() => requestAnimationFrame(frame));
