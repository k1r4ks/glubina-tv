#!/usr/bin/env python3
"""Puts the menu into one web page to see changes without a TV.

    python3 preview/build.py [folder with your files]

Reads app/src/main/assets; files from the given folder replace the built-in ones, exactly as on the TV.
The result is preview/index.html, open it with a double click.
"""
import base64
import json
import mimetypes
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ASSETS = HERE.parent / 'app/src/main/assets'
OWN = Path(sys.argv[1]) if len(sys.argv) > 1 else None
mimetypes.add_type('image/webp', '.webp')
mimetypes.add_type('audio/ogg', '.ogg')
mimetypes.add_type('font/ttf', '.ttf')


def find(name):
    if OWN and (OWN / name).is_file():
        return OWN / name
    return ASSETS / name


def data(name):
    p = find(name)
    if not p.is_file():
        sys.exit(f'There is no file {name}')
    return f'data:{mimetypes.guess_type(p.name)[0]};base64,' + base64.b64encode(p.read_bytes()).decode()


source = find('config.json').read_text(encoding='utf-8')
# the launcher allows // and /* */ comments in the config
source = re.sub(r'("(?:\\.|[^"\\])*")|//[^\n]*|/\*.*?\*/', lambda m: m[1] or '', source, flags=re.S)
try:
    config = json.loads(source)
except json.JSONDecodeError as e:
    sys.exit(f'config.json, line {e.lineno}: {e.msg}')

names = {f'icons/{p.name}' for p in (ASSETS / 'icons').glob('*.webp')}


def collect(value):
    """Everything in the config that looks like a file of ours."""
    if isinstance(value, dict):
        for v in value.values():
            collect(v)
    elif isinstance(value, list):
        for v in value:
            collect(v)
    elif isinstance(value, str) and re.search(r'\.(webp|png|jpe?g|ogg|wav|mp3)$', value):
        names.add(value)


collect(config)
names.update(p.relative_to(ASSETS).as_posix() for p in (ASSETS / 'sounds').glob('*.ogg'))
names.update({'background/background.webp', 'background/motion.webp'})
fonts = config.get('fonts') or {}
shaders = {n: find('shaders/' + n).read_text(encoding='utf-8') for n in ('water.frag', 'bubbles.vert', 'bubbles.frag')}
parts = ['const USER = ' + json.dumps(config, ensure_ascii=False) + ';', 'const SHADERS = ' + json.dumps(shaders) + ';',
         'const FILES = ' + json.dumps({n: data(n) for n in sorted(names)}) + ';']
parts += [(HERE / 'src' / f).read_text(encoding='utf-8') for f in ('motion.js', 'config.js', 'draw.js', 'icons.js', 'water.js', 'menu.js', 'main.js')]
page = (HERE / 'src/page.html').read_text(encoding='utf-8')
page = page.replace('@TITLE@', data(fonts.get('title', 'fonts/title.ttf'))).replace('@TEXT@', data(fonts.get('text', 'fonts/text.ttf')))
page = page.replace('@SCRIPT@', '\n'.join(parts).replace('</', '<\\/'))
(HERE / 'index.html').write_text(page, encoding='utf-8')
print(f'{HERE / "index.html"}: {len(page) // 1024} KB')
