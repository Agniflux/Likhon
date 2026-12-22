#!/usr/bin/env python3
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
# not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
"""Draws the README's pictures and icons from Likhon's own design files, in light and dark.

    pip install uharfbuzz fonttools
    python3 .github/readme/make-art.py          (from the repository root; needs node for the icons)

Colours come from Reference/design-tokens.json, icons from Reference/design-v2/icons.js (the duotone set), the
feather mark from Reference/design-v2/assets/likhon-icon.svg, and the text is Hind Siliguri
(Source/assets/fonts), shaped with HarfBuzz and written as outlines. GitHub shows an SVG as an image without web
fonts, so text left as text would fall back to whatever font the reader has, and Bangla conjuncts could break.
"""
import json
import re
import subprocess
from pathlib import Path

import uharfbuzz as hb
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(__file__).resolve().parent
TOKENS = json.loads((ROOT / 'Reference/design-tokens.json').read_text(encoding='utf-8'))['color']
THEMES = {t: {k: v[t] for k, v in TOKENS.items() if isinstance(v, dict) and t in v} for t in ('light', 'dark')}
MARK = re.search(r'<path fill="#FFFFFF" d="([^"]+)"', (ROOT / 'Reference/design-v2/assets/likhon-icon.svg').read_text()).group(1)


class Face:
    def __init__(self, file):
        data = (ROOT / 'Source/assets/fonts' / file).read_bytes()
        self.hb = hb.Font(hb.Face(data))
        self.tt = TTFont(ROOT / 'Source/assets/fonts' / file)
        self.glyphs = self.tt.getGlyphSet()
        self.order = self.tt.getGlyphOrder()
        self.upem = self.tt['head'].unitsPerEm

    def shape(self, text):
        buf = hb.Buffer()
        buf.add_str(text)
        buf.guess_segment_properties()
        hb.shape(self.hb, buf, {'kern': True, 'liga': True})
        return buf.glyph_infos, buf.glyph_positions

    def width(self, text, size):
        return sum(p.x_advance for p in self.shape(text)[1]) * size / self.upem

    def path(self, text, size, x, y, anchor='start'):
        infos, pos = self.shape(text)
        s = size / self.upem
        if anchor != 'start':
            x -= self.width(text, size) / (2 if anchor == 'middle' else 1)
        pen = SVGPathPen(self.glyphs, ntos=lambda v: ('%.1f' % v).rstrip('0').rstrip('.'))
        cx = 0
        for info, p in zip(infos, pos):
            t = TransformPen(pen, (s, 0, 0, -s, x + (cx + p.x_offset) * s, y - p.y_offset * s))
            self.glyphs[self.order[info.codepoint]].draw(t)
            cx += p.x_advance
        return pen.getCommands()


REG, SEMI, BOLD = Face('HindSiliguri-Regular.ttf'), Face('HindSiliguri-SemiBold.ttf'), Face('HindSiliguri-Bold.ttf')


def text(face, s, size, x, y, fill, anchor='start'):
    return f'<path fill="{fill}" d="{face.path(s, size, x, y, anchor)}"/>'


def icon_svgs(names, primary, secondary, size=24):
    """The duotone icons, drawn by icons.js itself (node)."""
    js = (
        "const vm=require('vm'),fs=require('fs');const g={Math};"
        "vm.runInNewContext(fs.readFileSync(process.argv[1],'utf8'),Object.assign(g,{globalThis:g}));"
        "const o={};for(const n of JSON.parse(process.argv[2]))o[n]=g.IconSet.toSVG(n,{primary:process.argv[3],secondary:process.argv[4],size:+process.argv[5]});"
        "process.stdout.write(JSON.stringify(o));"
    )
    out = subprocess.run(['node', '-e', js, str(ROOT / 'Reference/design-v2/icons.js'), json.dumps(names), primary, secondary, str(size)],
                         check=True, capture_output=True, text=True).stdout
    return json.loads(out)


def inline_icon(svg, x, y, scale):
    body = re.sub(r'^.*?<title[^>]*>.*?</title>', '', svg, flags=re.S).replace('</svg>', '').strip()
    return f'<g transform="translate({x} {y}) scale({scale})">{body}</g>'


def mark(x, y, size, fill):
    # likhon-icon.svg draws the feather in a 1200 box at translate(190,190) scale(0.9111) translate(-150,-150).
    k = size / 1200
    return f'<g transform="translate({x} {y}) scale({k}) translate(190 190) scale(0.9111) translate(-150 -150)"><path fill="{fill}" d="{MARK}"/></g>'


def svg(w, h, title, body, c):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}" role="img" aria-label="{title}">'
            f'<title>{title}</title><rect x="0.5" y="0.5" width="{w - 1}" height="{h - 1}" rx="16" fill="{c["bg"]}" stroke="{c["line"]}"/>'
            f'{body}</svg>\n')


def arrow(x1, x2, y, c):
    return (f'<path d="M{x1} {y}H{x2 - 9}" stroke="{c["muted"]}" stroke-width="2" stroke-linecap="round" fill="none"/>'
            f'<path d="M{x2 - 11} {y - 6}L{x2} {y}L{x2 - 11} {y + 6}" stroke="{c["muted"]}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" fill="none"/>')


def typing(c):
    """You type ami, Likhon writes আমি and shows suggestions."""
    b = []
    # 1. the keys
    b.append(text(SEMI, 'You type', 15, 48, 58, c['muted']))
    for i, k in enumerate('ami'):
        x = 48 + i * 66
        b.append(f'<rect x="{x}" y="92" width="56" height="56" rx="10" fill="{c["surface"]}" stroke="{c["line"]}" stroke-width="1.5"/>')
        b.append(f'<rect x="{x + 4}" y="140" width="48" height="4" rx="2" fill="{c["surface2"]}"/>')
        b.append(text(SEMI, k, 28, x + 28, 129, c['ink'], 'middle'))
    b.append(text(REG, 'English letters, as they sound', 15, 48, 186, c['muted']))
    b.append(arrow(268, 330, 120, c))
    # 2. the engine
    b.append(f'<rect x="346" y="84" width="72" height="72" rx="18" fill="{c["accent"]}"/>')
    b.append(mark(346, 84, 72, c['on']))
    b.append(text(SEMI, 'Likhon', 15, 382, 58, c['muted'], 'middle'))
    b.append(text(REG, 'phonetic rules', 15, 382, 186, c['muted'], 'middle'))
    b.append(text(REG, 'and a dictionary', 15, 382, 206, c['muted'], 'middle'))
    b.append(arrow(434, 496, 120, c))
    # 3. the field and the suggestion list
    b.append(text(SEMI, 'You get Bangla, with suggestions', 15, 512, 58, c['muted']))
    b.append(f'<rect x="512" y="88" width="400" height="64" rx="10" fill="{c["surface"]}" stroke="{c["line"]}" stroke-width="1.5"/>')
    b.append(text(REG, 'আমি', 30, 532, 132, c['ink']))
    w = REG.width('আমি', 30)
    b.append(f'<rect x="532" y="138" width="{w:.1f}" height="2.5" rx="1" fill="{c["accent"]}"/>')
    b.append(f'<rect x="{536 + w:.1f}" y="104" width="2" height="34" rx="1" fill="{c["ink"]}"/>')
    rows = ['আমি', 'আমিও', 'আমির']
    b.append(f'<rect x="532" y="160" width="220" height="{12 + 40 * len(rows)}" rx="12" fill="{c["surface"]}" stroke="{c["line"]}" stroke-width="1.5"/>')
    for i, r in enumerate(rows):
        y = 166 + i * 40
        if i == 0:
            b.append(f'<rect x="538" y="{y}" width="208" height="36" rx="8" fill="{c["sel"]}"/>')
        b.append(text(SEMI, str(i + 1), 15, 556, y + 24, c['accent'] if i == 0 else c['muted'], 'middle'))
        b.append(text(SEMI if i == 0 else REG, r, 22, 576, y + 26, c['accent'] if i == 0 else c['ink']))
    for j, l in enumerate(['Space types the selected', 'word; Up and Down', 'choose another.', None, 'The words you use', 'come first next time.']):
        if l:
            b.append(text(REG, l, 15, 776, 186 + j * 22, c['muted']))
    return svg(960, 312, 'You type ami in English letters; Likhon writes আমি and lists suggestions', ''.join(b), c)


def platforms(c, icons):
    """One engine, three systems and the website."""
    b = []
    W = 960
    # the engine
    b.append(f'<rect x="270" y="28" width="420" height="80" rx="14" fill="{c["accent"]}"/>')
    b.append(mark(286, 40, 56, c['on']))
    b.append(text(BOLD, 'One typing engine, in Rust', 21, 356, 66, c['on']))
    b.append(text(REG, 'every typing rule, the dictionary and the tests', 15, 356, 90, c['on']))
    # the bridges
    bridges = [(33, 210, 'the Windows app'), (261, 438, 'likhon-ffi, a C interface'), (717, 210, 'likhon-wasm')]
    for x, w, label in bridges:
        b.append(f'<rect x="{x}" y="148" width="{w}" height="36" rx="18" fill="{c["surface2"]}" stroke="{c["line"]}"/>')
        b.append(text(SEMI, label, 15, x + w / 2, 171, c['muted'], 'middle'))
    line = f'stroke="{c["line"]}" stroke-width="2" fill="none"'
    b.append(f'<path d="M370 108V128H138V148" {line}/>')
    b.append(f'<path d="M480 108V148" {line}/>')
    b.append(f'<path d="M590 108V128H822V148" {line}/>')
    # the systems
    cards = [
        ('monitor', 'Windows 10 and 11', ['Tray app, top bar, Settings', 'Win+Space keyboard', 'Portable or installer']),
        ('command', 'macOS 13 and later', ['Input method in Swift', 'Apple Silicon and Intel', 'one .dmg']),
        ('terminal', 'Linux', ['IBus engine in C', 'Fcitx5 addon in C++', '.deb and .rpm']),
        ('app-window', 'The website', ['Browser tools', 'Converter, cleaner, numbers', 'nothing is sent']),
    ]
    feeds = [138, 366, 594, 822]
    for i, (ic, title, lines) in enumerate(cards):
        x = 33 + i * 228
        b.append(f'<path d="M{feeds[i]} 184V{224}" {line}/>')
        b.append(f'<rect x="{x}" y="224" width="210" height="136" rx="14" fill="{c["surface"]}" stroke="{c["line"]}" stroke-width="1.5"/>')
        b.append(inline_icon(icons[ic], x + 18, 242, 1.25))
        b.append(text(SEMI, title, 17, x + 56, 264, c['ink']))
        for j, l in enumerate(lines):
            b.append(text(REG, l, 15, x + 18, 304 + j * 22, c['muted']))
    return svg(W, 388, 'One Rust typing engine shared by the Windows app, the Mac and Linux input methods and the website', ''.join(b), c)


def divider(c):
    b = [f'<path d="M0 12H210M270 12H480" stroke="{c["line"]}" stroke-width="1.5"/>',
         f'<rect x="228" y="0" width="24" height="24" rx="6" fill="{c["accent"]}"/>', mark(228, 0, 24, c['on'])]
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="480" height="24" viewBox="0 0 480 24" aria-hidden="true">{"".join(b)}</svg>\n'


ICONS = ['wand-sparkles', 'phonetic', 'list', 'keyboard', 'user', 'bangla-digits', 'legacy-mark', 'wrench', 'smile',
         'command', 'palette', 'wifi-off', 'download', 'monitor', 'terminal', 'settings', 'file-down', 'code', 'columns',
         'book-open', 'shield-check', 'hand-heart', 'app-window', 'layout', 'list-checks', 'scale', 'languages']

for theme, c in THEMES.items():
    d = OUT / theme
    (d / 'icons').mkdir(parents=True, exist_ok=True)
    icons = icon_svgs(ICONS, c['accent'], c['sel'])
    for name, s in icons.items():
        (d / 'icons' / f'{name}.svg').write_text(s, encoding='utf-8')
    (d / 'typing.svg').write_text(typing(c), encoding='utf-8')
    (d / 'platforms.svg').write_text(platforms(c, icons), encoding='utf-8')
    (d / 'divider.svg').write_text(divider(c), encoding='utf-8')
print('Wrote', OUT)
