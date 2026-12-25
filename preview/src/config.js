/* Fills in everything that config.json leaves out. The same defaults as in Config.java. */
const CONFIG = (() => {
  const o = USER, d = {
    colors: { ink: '#030E35', deep: '#002689', electric: '#0055FF', sky: '#60DDFF', red: '#FF1734', white: '#FFFFFF', edge: '#56EDFF', glow: '#00E0FF', shadow: '#001C66', iconInk: '#04105A', iconAccent: '#00C8FF' },
    background: { image: 'background/background.webp', daylight: true, bubbles: true, rays: 1 },
    badge: { x: 1516.1, y: 671.8, width: 131.2, height: 156.4, slope: .165 },
    fonts: { title: 'fonts/title.ttf', text: 'fonts/text.ttf', capitals: true },
    clock: { time: 'HH:mm', weekday: 'EEEE', date: 'd MMMM', moon: true },
    text: { select: 'Select', ok: 'Open', back: 'Back', opening: 'Opening', switching: 'Switching to HDMI %d', on: 'On', off: 'Off' },
    sounds: { volume: .7, boot: 'sounds/boot.ogg', move: [0, 1, 2, 3, 4, 5, 6, 7].map(i => `sounds/move${i}.ogg`), ok: 'sounds/ok.ogg', open: 'sounds/open.ogg', back: 'sounds/back.ogg', edge: 'sounds/edge.ogg' },
  };
  const n = { language: 'en', hints: true, speed: 1, start: 1, apps: {}, ...o };
  for (const k in d) n[k] = o[k] === null ? null : { ...d[k], ...o[k] };
  const own = o.colors || {};
  n.colors.skyDay = own.skyDay || own.sky || '#A6EEFF'; n.colors.skyNight = own.skyNight || own.sky || '#7CC4FF';
  if (!('motionMap' in (o.background || {}))) n.background.motionMap = o.background?.image ? null : 'background/motion.webp';

  const installed = Object.entries(n.apps).filter(([, a]) => !a.hidden && a.title).map(([, a]) => ({ type: 'app', motion: 'wipe', subtitle: '', ...a })).sort((a, b) => a.title.localeCompare(b.title));
  const line = i => {
    const q = { subtitle: i.type === 'hdmi' ? 'HDMI ' + i.port : '', motion: 'wipe', slant: -.24, spacing: -2, tilt: 0, ...i };
    if (i.type === 'hdmi') q.icon ??= 'hdmi';
    if (i.type === 'switch') q.subtitle = n.text[i.switch === 'sounds' ? 'on' : 'off'];
    if (i.type === 'apps') q.folder = folder(installed, i.layout || 'fan');
    if (i.type === 'folder') q.folder = folder(i.items, i.layout || (i.items.length <= 4 && i.items.every(x => x.type === 'hdmi') ? 'ports' : 'fan'));
    return q;
  };
  const folder = (items, layout) => ({ layout, items: items.map(line) });
  n.root = folder(n.menu, n.layout || (n.menu.length <= 6 ? 'poster' : 'fan'));
  n.start = clamp(n.start - 1, 0, n.menu.length - 1);
  return n;
})();
