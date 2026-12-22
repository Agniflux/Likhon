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



def pill(x, y, label, c, fill, ink, face=SEMI, size=15, h=32):
    w = face.width(label, size) + 28
    return (f'<rect x="{x}" y="{y}" width="{w:.1f}" height="{h}" rx="{h / 2}" fill="{fill}"/>'
            + text(face, label, size, x + 14, y + h / 2 + size * 0.36, ink)), w


def hero(c):
    """The landing banner: name, promise, and a window with Bangla being typed."""
    W, H = 1200, 520
    b = [f'<circle cx="1010" cy="120" r="300" fill="{c["sel"]}" opacity="0.55"/>',
         f'<circle cx="1150" cy="470" r="150" fill="{c["sel"]}" opacity="0.4"/>']
    p, _ = pill(64, 64, 'New in 0.2.2: Fedora packages and Fcitx5', c, c['sel'], c['accent'])
    b.append(p)
    b.append(f'<rect x="64" y="122" width="92" height="92" rx="22" fill="{c["accent"]}"/>' + mark(64, 122, 92, c['on']))
    b.append(text(BOLD, 'Likhon', 76, 178, 196, c['ink']))
    b.append(text(BOLD, 'লিখন', 76, 64 + 0, 312, c['accent']))
    b.append(text(SEMI, 'Free Bangla typing for Windows, macOS and Linux.', 25, 64, 372, c['ink']))
    b.append(text(REG, 'Type English letters as they sound; get Bangla, with suggestions.', 21, 64, 410, c['muted']))
    x = 64
    for label in ('No account', 'No tracking', 'Works offline', 'Open source, MPL-2.0'):
        p, w = pill(x, 438, label, c, c['surface'], c['muted'], REG, 17, 36)
        b.append(p.replace('/>', f' stroke="{c["line"]}"/>', 1))
        x += w + 10
    # the window
    X, Y, WW, WH = 700, 96, 440, 330
    b.append(f'<rect x="{X + 8}" y="{Y + 14}" width="{WW}" height="{WH}" rx="16" fill="{c["ink"]}" opacity="0.06"/>')
    b.append(f'<rect x="{X}" y="{Y}" width="{WW}" height="{WH}" rx="16" fill="{c["surface"]}" stroke="{c["line"]}" stroke-width="1.5"/>')
    b.append(f'<path d="M{X} {Y + 44}H{X + WW}" stroke="{c["line"]}" stroke-width="1.5"/>')
    for i in range(3):
        b.append(f'<circle cx="{X + 24 + i * 18}" cy="{Y + 22}" r="5.5" fill="{c["line"]}"/>')
    b.append(text(SEMI, 'Any app', 15, X + WW / 2, Y + 28, c['muted'], 'middle'))
    b.append(text(REG, 'আমি বাংলায়', 30, X + 28, Y + 104, c['ink']))
    x0 = X + 28 + REG.width('আমি বাংলায় ', 30)
    b.append(text(REG, 'লিখি', 30, x0, Y + 104, c['ink']))
    w = REG.width('লিখি', 30)
    b.append(f'<rect x="{x0:.1f}" y="{Y + 112}" width="{w:.1f}" height="2.5" rx="1" fill="{c["accent"]}"/>')
    b.append(f'<rect x="{x0 + w + 4:.1f}" y="{Y + 74}" width="2" height="36" rx="1" fill="{c["ink"]}"/>')
    rows = ['লিখি', 'লিখিত', 'লিখিনি']
    px, py = x0 - 12, Y + 130
    b.append(f'<rect x="{px:.1f}" y="{py}" width="210" height="{12 + 40 * len(rows)}" rx="12" fill="{c["surface"]}" stroke="{c["line"]}" stroke-width="1.5"/>')
    for i, r in enumerate(rows):
        y = py + 6 + i * 40
        if i == 0:
            b.append(f'<rect x="{px + 6:.1f}" y="{y}" width="198" height="36" rx="8" fill="{c["sel"]}"/>')
        b.append(text(SEMI, str(i + 1), 15, px + 24, y + 24, c['accent'] if i == 0 else c['muted'], 'middle'))
        b.append(text(SEMI if i == 0 else REG, r, 22, px + 44, y + 26, c['accent'] if i == 0 else c['ink']))
    # what was typed
    kx, ky = X + 28, Y + WH - 58
    b.append(text(SEMI, 'You typed', 14, kx, ky - 10, c['muted']))
    for i, k in enumerate('likhi'):
        b.append(f'<rect x="{kx + i * 34}" y="{ky}" width="28" height="30" rx="6" fill="{c["surface2"]}" stroke="{c["line"]}"/>')
        b.append(text(SEMI, k, 17, kx + i * 34 + 14, ky + 21, c['ink'], 'middle'))
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}" role="img" '
            f'aria-label="Likhon, লিখন: free Bangla typing for Windows, macOS and Linux"><title>Likhon: free Bangla typing</title>'
            f'<clipPath id="r"><rect width="{W}" height="{H}" rx="20"/></clipPath><g clip-path="url(#r)">'
            f'<rect width="{W}" height="{H}" fill="{c["bg"]}"/>{"".join(b)}</g>'
            f'<rect x="0.5" y="0.5" width="{W - 1}" height="{H - 1}" rx="20" fill="none" stroke="{c["line"]}"/></svg>\n')


def button(c, icon_svg, title, sub):
    W, H = 360, 96
    b = [f'<rect x="0" y="0" width="{W}" height="{H}" rx="16" fill="{c["accent"]}"/>',
         f'<rect x="16" y="18" width="60" height="60" rx="14" fill="{c["on"]}" opacity="0.14"/>',
         inline_icon(icon_svg, 28, 30, 1.5),
         text(BOLD, title, 21, 92, 46, c['on']),
         text(REG, sub, 15, 92, 72, c['on'])]
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}" role="img" aria-label="{title}">'
            f'<title>{title}</title>{"".join(b)}</svg>\n')


FEATURES = [
    ('phonetic', 'Phonetic typing', ['Avro-style rules: ami gives আমি,', 'bangladesh gives বাংলাদেশ.'], False),
    ('list', 'Suggestions', ['About 836,000 words, with', 'common slips fixed as you type.'], False),
    ('keyboard', 'Fixed layouts', ['Probhat and Jatiya by key position,', 'more from the library on Windows.'], False),
    ('user', 'Learns your words', ['Your words come first next time,', 'never from password fields.'], False),
    ('bangla-digits', 'Digits and punctuation', ['Bangla or Latin digits, and', 'a choice for what : types.'], False),
    ('shield-check', 'Private', ['What you type stays on your', 'computer and is never logged.'], False),
    ('legacy-mark', 'Old fonts', ['Unicode to Bijoy or Proshika and', 'back, or type into an old font.'], True),
    ('wrench', 'Tools', ['Converter, cleaner, Taka in words,', 'dates, symbols and more.'], True),
    ('list-checks', 'Win+Space keyboard', ['Add Likhon to the Windows list;', 'it works in every app.'], True),
    ('smile', 'Emoji by name', [':hashi: or :smile: types', 'a smiling face.'], True),
    ('palette', 'Themes, two languages', ['Default, Paper and Green, light', 'and dark; English or Bangla.'], True),
    ('wifi-off', 'Offline by default', ['No telemetry. It goes online', 'only when you ask it to.'], False),
]


def features(c, icons):
    W, cols, cw, ch, gap, m = 1200, 3, 360, 184, 24, 36
    rows = (len(FEATURES) + cols - 1) // cols
    H = m * 2 + rows * ch + (rows - 1) * gap
    b = []
    for i, (ic, title, lines, win) in enumerate(FEATURES):
        x, y = m + (i % cols) * (cw + gap), m + (i // cols) * (ch + gap)
        b.append(f'<rect x="{x}" y="{y}" width="{cw}" height="{ch}" rx="16" fill="{c["surface"]}" stroke="{c["line"]}" stroke-width="1.5"/>')
        b.append(f'<rect x="{x + 20}" y="{y + 20}" width="48" height="48" rx="12" fill="{c["sel"]}"/>')
        b.append(inline_icon(icons[ic], x + 28, y + 28, 1.333))
        if win:
            p, w = pill(0, 0, 'Windows', c, c['surface2'], c['muted'], SEMI, 15, 28)
            b.append(f'<g transform="translate({x + cw - 20 - w:.1f} {y + 30})">{p}</g>')
        b.append(text(SEMI, title, 23, x + 20, y + 106, c['ink']))
        for j, l in enumerate(lines):
            b.append(text(REG, l, 19, x + 20, y + 138 + j * 26, c['muted']))
    return svg(W, H, 'Likhon features: phonetic typing, suggestions, layouts, your words, digits, privacy, old fonts, tools, Windows keyboard, emoji, themes, offline', ''.join(b), c)


def stats(c):
    W, H = 1200, 150
    items = [('836,000', 'words in the dictionary'), ('3', 'systems, plus the website'), ('1', 'typing engine, in Rust'), ('0', 'accounts or trackers')]
    b = []
    for i, (n, l) in enumerate(items):
        cx = 150 + i * 300
        if i:
            b.append(f'<path d="M{cx - 150} 36V114" stroke="{c["line"]}" stroke-width="1.5"/>')
        b.append(text(BOLD, n, 52, cx, 84, c['accent'], 'middle'))
        b.append(text(REG, l, 20, cx, 120, c['muted'], 'middle'))
    return svg(W, H, '836,000 words; 3 systems plus the website; 1 Rust engine; 0 accounts or trackers', ''.join(b), c)


def swatches(c, theme):
    names = ['bg', 'surface', 'surface2', 'line', 'muted', 'ink', 'sel', 'accent', 'amber', 'green', 'red']
    W, H, sw = 1200, 172, 92
    gap = (W - 72 - len(names) * sw) / (len(names) - 1)
    b = [text(SEMI, f'{theme.capitalize()} theme', 15, 36, 38, c['muted'])]
    for i, n in enumerate(names):
        x = 36 + i * (sw + gap)
        b.append(f'<rect x="{x:.1f}" y="56" width="{sw}" height="56" rx="12" fill="{c[n]}" stroke="{c["line"]}"/>')
        b.append(text(SEMI, n, 14, x + sw / 2, 136, c['ink'], 'middle'))
        b.append(text(REG, c[n].upper(), 13, x + sw / 2, 156, c['muted'], 'middle'))
    return svg(W, H, f'Likhon {theme} colours: ' + ', '.join(f'{n} {c[n]}' for n in names), ''.join(b), c)


def cta(c):
    W, H = 1200, 220
    b = [f'<rect x="0" y="0" width="{W}" height="{H}" rx="20" fill="{c["accent"]}"/>',
         f'<circle cx="1120" cy="30" r="160" fill="{c["on"]}" opacity="0.07"/>',
         f'<circle cx="80" cy="230" r="120" fill="{c["on"]}" opacity="0.07"/>',
         mark(64, 58, 104, c['on']),
         text(BOLD, 'Start typing Bangla.', 40, 200, 104, c['on']),
         text(REG, 'Free, with no account and no paid tier. Pick your system on the website.', 19, 200, 142, c['on'])]
    p, w = pill(0, 0, 'likhon.agniflux.com', c, c['on'], c['accent'], BOLD, 17, 40)
    b.append(f'<g transform="translate(200 160)">{p}</g>')
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}" role="img" '
            f'aria-label="Start typing Bangla at likhon.agniflux.com"><title>Start typing Bangla</title>{"".join(b)}</svg>\n')


def wrap(face, s, size, maxw):
    out, line = [], ''
    for w in s.split(' '):
        t = (line + ' ' + w).strip()
        if line and face.width(t, size) > maxw:
            out.append(line)
            line = w
        else:
            line = t
    return out + [line]


def para(face, s, size, x, y, maxw, lh, fill):
    lines = wrap(face, s, size, maxw)
    return ''.join(text(face, l, size, x, y + i * lh, fill) for i, l in enumerate(lines)), len(lines)


def splash_data():
    """The homepage artwork (Reference/design-v2/assets/splash.png), cropped and made small enough to embed."""
    import base64, io
    from PIL import Image
    im = Image.open(ROOT / 'Reference/design-v2/assets/splash.png').convert('RGB')
    w, h = im.size
    im = im.resize((1400, round(h * 1400 / w)), Image.LANCZOS)
    top = max(0, (im.size[1] - 700) // 2 + 40)
    im = im.crop((0, top, 1400, top + 700))
    buf = io.BytesIO()
    im.save(buf, 'JPEG', quality=80, optimize=True, progressive=True)
    return 'data:image/jpeg;base64,' + base64.b64encode(buf.getvalue()).decode()


SPLASH = None


def home_hero(c):
    """The homepage hero: the artwork, and the card with the promise and a phonetic example."""
    global SPLASH
    SPLASH = SPLASH or splash_data()
    W, H = 1200, 600
    b = [f'<image href="{SPLASH}" x="0" y="0" width="{W}" height="{H}" preserveAspectRatio="xMinYMid slice"/>']
    X, Y, CW, CH = 610, 64, 546, 472
    b.append(f'<rect x="{X}" y="{Y + 10}" width="{CW}" height="{CH}" rx="18" fill="#000" opacity="0.12"/>')
    b.append(f'<rect x="{X}" y="{Y}" width="{CW}" height="{CH}" rx="18" fill="{c["surface"]}"/>')
    px = X + 32
    b.append(text(SEMI, 'Free Bangla keyboard for Windows, Mac and Linux', 15, px, Y + 46, c['accent']))
    b.append(text(BOLD, 'লিখি ইচ্ছেমতো', 50, px, Y + 112, c['ink']))
    p, n = para(REG, 'Type Bangla in any app on Windows, Mac and Linux. Free for everyone and private, with no paid '
                     'tiers and no caps. On Windows, the Portable version needs no install and no admin rights.',
                17, px, Y + 152, CW - 64, 26, c['muted'])
    b.append(p)
    ty = Y + 152 + n * 26 + 8
    b.append(f'<rect x="{px}" y="{ty}" width="{CW - 64}" height="118" rx="12" fill="{c["surface2"]}" stroke="{c["line"]}"/>')
    b.append(f'<path d="M{px} {ty + 34}H{px + CW - 64}" stroke="{c["line"]}"/>')
    b.append(text(REG, 'Try it: type Bangla with English letters', 13, px + 14, ty + 22, c['muted']))
    b.append(text(SEMI, 'Phonetic', 13, px + CW - 78, ty + 22, c['accent'], 'end'))
    b.append(text(REG, 'amar sOnar bangla, ami tOmay bhalobasi', 16, px + 14, ty + 62, c['muted']))
    b.append(text(REG, 'আমার সোনার বাংলা, আমি তোমায় ভালবাসি', 25, px + 14, ty + 100, c['ink']))
    ly = ty + 118 + 34
    b.append(text(REG, 'Likhon runs on your computer. Nothing you type is sent anywhere.', 14, px, ly, c['muted']))
    b.append(text(REG, 'Version 0.2.2 · alpha · free and open source (MPL-2.0)', 13, px, ly + 32, c['muted']))
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}" role="img" '
            f'aria-label="লিখি ইচ্ছেমতো. Free Bangla keyboard for Windows, Mac and Linux."><title>Likhon: লিখি ইচ্ছেমতো</title>'
            f'<clipPath id="r"><rect width="{W}" height="{H}" rx="20"/></clipPath><g clip-path="url(#r)">{"".join(b)}</g></svg>\n')


def promises(c, icons):
    items = [('lock', 'Private', 'Nothing you type leaves your computer.'),
             ('shield-check', 'Portable on Windows', 'One file with no install and no admin rights. It runs from any folder, even at work.'),
             ('hand-heart', 'Free for everyone', 'No paid tiers, no caps, nothing locked.'),
             ('keyboard', 'Your layout', 'Phonetic, Probhat and Jatiya built in; UniJoy, Khipro, Munir and more from the library on Windows.')]
    W, H = 1200, 200
    b = []
    for i, (ic, t, d) in enumerate(items):
        x = 40 + i * 286
        b.append(inline_icon(icons[ic], x, 38, 1.25))
        b.append(text(SEMI, t, 20, x + 42, 60, c['ink']))
        p, _ = para(REG, d, 17, x + 42, 92, 226, 25, c['muted'])
        b.append(p)
    return svg(W, H, 'Private. No install, no admin. Free for everyone. Your layout.', ''.join(b), c)


def on_screen(c, icons):
    """It looks like this on your screen: the bar, a word being fixed, and four things Likhon does."""
    W, H = 1200, 430
    b = [text(SEMI, 'It looks like this on your screen', 30, 48, 78, c['ink'])]
    p, n = para(REG, 'A small bar shows whether you are typing বাংলা or English. Suggestions follow your cursor and fix '
                     'common misspellings.', 18, 48, 118, 500, 28, c['muted'])
    b.append(p)
    pts = [('phonetic', 'Phonetic typing', 'that guesses the word you meant.'),
           ('spell-check', 'Autocorrect', 'for common misspellings, which you can edit.'),
           ('unicode-convert', 'Bijoy and Proshika', 'converted both ways, on Windows.'),
           ('library', 'Community library', 'of layouts and themes, on Windows.')]
    for i, (ic, t, d) in enumerate(pts):
        y = 118 + n * 28 + 30 + i * 44
        b.append(inline_icon(icons[ic], 48, y - 18, 1.0))
        b.append(text(SEMI, t, 17, 84, y, c['ink']))
        b.append(text(REG, d, 17, 84 + SEMI.width(t + ' ', 17), y, c['muted']))
    # the panel
    X, Y, PW, PH = 610, 36, 554, 358
    b.append(f'<rect x="{X}" y="{Y}" width="{PW}" height="{PH}" rx="18" fill="{c["surface2"]}" stroke="{c["line"]}"/>')
    # the bar
    bx, by = X + 28, Y + 28
    b.append(f'<rect x="{bx}" y="{by}" width="232" height="44" rx="12" fill="{c["surface"]}" stroke="{c["line"]}"/>')
    b.append(f'<rect x="{bx + 12}" y="{by + 11}" width="22" height="22" rx="6" fill="{c["accent"]}"/>' + mark(bx + 12, by + 11, 22, c['on']))
    b.append(f'<rect x="{bx + 42}" y="{by + 8}" width="58" height="28" rx="8" fill="{c["sel"]}"/>')
    b.append(text(SEMI, 'বাংলা', 16, bx + 71, by + 28, c['accent'], 'middle'))
    b.append(text(REG, 'Phonetic', 15, bx + 112, by + 27, c['ink']))
    b.append(f'<path d="M{bx + 182} {by + 19}l4 4 4-4" stroke="{c["muted"]}" stroke-width="1.5" fill="none" stroke-linecap="round"/>')
    b.append(inline_icon(icons['settings'], bx + 200, by + 12, 0.83))
    # the field
    fx, fy = X + 28, Y + 92
    b.append(f'<rect x="{fx}" y="{fy}" width="{PW - 56}" height="236" rx="14" fill="{c["surface"]}" stroke="{c["line"]}"/>')
    before = 'আমাদের গ্রামের নাম '
    b.append(text(REG, before + 'বিগ্যান', 22, fx + 20, fy + 42, c['ink']))
    x1 = fx + 20 + REG.width(before, 22)
    w1 = REG.width('বিগ্যান', 22)
    b.append(f'<rect x="{x1:.1f}" y="{fy + 48}" width="{w1:.1f}" height="2" rx="1" fill="{c["accent"]}"/>')
    b.append(f'<rect x="{x1 + w1 + 3:.1f}" y="{fy + 20}" width="2" height="28" rx="1" fill="{c["ink"]}"/>')
    lx, ly = fx + 20, fy + 64
    b.append(f'<rect x="{lx}" y="{ly}" width="236" height="154" rx="10" fill="{c["surface"]}" stroke="{c["line"]}"/>')
    b.append(text(REG, 'bigyan', 13, lx + 12, ly + 21, c['muted']))
    b.append(f'<path d="M{lx} {ly + 32}H{lx + 236}" stroke="{c["line"]}"/>')
    for i, (num, word) in enumerate([('১', 'বিজ্ঞান'), ('২', 'বিগ্যান'), ('৩', 'বিজ্ঞানী')]):
        y = ly + 38 + i * 38
        if i == 0:
            b.append(f'<rect x="{lx + 5}" y="{y}" width="226" height="34" rx="7" fill="{c["sel"]}"/>')
            b.append(text(REG, 'auto', 12, lx + 222, y + 15, c['muted'], 'end'))
        b.append(text(REG, num, 13, lx + 18, y + 23, c['muted'], 'middle'))
        b.append(text(REG, word, 20, lx + 36, y + 25, c['ink']))
    return svg(W, H, 'It looks like this on your screen: a small bar shows বাংলা or English, and suggestions fix বিগ্যান to বিজ্ঞান', ''.join(b), c)


def steps(c):
    W, H = 1200, 250
    b = [text(SEMI, 'Start typing Bangla in a minute', 30, 48, 66, c['ink']),
         text(REG, 'On Windows. The Mac and Linux steps are under Install.', 16, 1152, 66, c['muted'], 'end')]
    items = [('Download one file', 'Portable runs from any folder. Nothing to install.'),
             ('Press F12', 'The bar turns to বাংলা. Press again for English.'),
             ('Type in any app', 'Word, Chrome, Facebook, email: everywhere.')]
    for i, (t, d) in enumerate(items):
        x = 48 + i * 376
        b.append(f'<rect x="{x}" y="100" width="352" height="116" rx="16" fill="{c["surface"]}" stroke="{c["line"]}" stroke-width="1.5"/>')
        b.append(f'<circle cx="{x + 38}" cy="140" r="17" fill="{c["accent"]}"/>')
        b.append(text(BOLD, str(i + 1), 17, x + 38, 146, c['on'], 'middle'))
        b.append(text(SEMI, t, 20, x + 68, 147, c['ink']))
        p, _ = para(REG, d, 16, x + 24, 184, 310, 22, c['muted'])
        b.append(p)
    return svg(W, H, 'Start typing Bangla in a minute: download one file, press F12, type in any app', ''.join(b), c)


def numbers(c):
    W, H = 1200, 140
    items = [('836,000', 'words in the dictionary', c['accent']), ('3', 'systems: Windows, Mac and Linux', c['amber']),
             ('0', 'bytes of your typing sent anywhere', c['red'])]
    b = []
    for i, (n, l, col) in enumerate(items):
        x = 48 + i * 376
        b.append(f'<rect x="{x}" y="34" width="4" height="74" rx="2" fill="{col}"/>')
        b.append(text(BOLD, n, 40, x + 20, 78, c['ink']))
        b.append(text(REG, l, 17, x + 20, 104, c['muted']))
    return svg(W, H, '836,000 words in the dictionary; 3 systems; 0 bytes of your typing sent anywhere', ''.join(b), c)


def privacy(c, icons):
    W, H = 1200, 400
    b = [f'<rect x="24" y="24" width="{W - 48}" height="190" rx="18" fill="{c["sel"]}"/>',
         inline_icon(icons['shield-check'], 56, 56, 1.4),
         text(SEMI, 'Your typing stays on your computer', 26, 104, 82, c['ink'])]
    p, _ = para(REG, 'Likhon never sends what you type. It goes online only when you check for updates, open the '
                     'library, download the dictionary or donate words, and the website uses no tracking cookies.',
                17, 104, 116, 500, 26, c['ink'])
    b.append(p)
    for i, t in enumerate(['No analytics or tracking cookies', 'Download counts are totals only',
                           'Word donation is opt-in and anonymous', 'Updates only when you check']):
        y = 76 + i * 34
        b.append(inline_icon(icons['check'], 660, y - 16, 0.83))
        b.append(text(REG, t, 17, 690, y, c['ink']))
    # where your typing goes
    b.append(text(SEMI, 'Where your typing goes', 20, 48, 266, c['ink']))
    boxes = [('keyboard', 'Your keyboard'), ('feather', 'Likhon, on your PC'), ('app-window', 'The app you type in')]
    x = 48
    for i, (ic, t) in enumerate(boxes):
        w = REG.width(t, 16) + 40
        hl = i == 1
        b.append(f'<rect x="{x}" y="288" width="{w:.0f}" height="76" rx="12" fill="{c["surface"]}" stroke="{c["accent"] if hl else c["line"]}" stroke-width="1.5"/>')
        if ic == 'feather':
            b.append(f'<rect x="{x + w / 2 - 13:.1f}" y="300" width="26" height="26" rx="7" fill="{c["accent"]}"/>' + mark(x + w / 2 - 13, 300, 26, c['on']))
        else:
            b.append(inline_icon(icons[ic], x + w / 2 - 12, 301, 1.0))
        b.append(text(REG, t, 16, x + w / 2, 350, c['ink'], 'middle'))
        x += w
        if i < 2:
            b.append(arrow(x + 10, x + 46, 326, c))
            x += 56
    nx = x + 40
    nw = REG.width('Never to the internet', 16) + 64
    b.append(f'<rect x="{nx}" y="300" width="{nw:.0f}" height="52" rx="12" fill="none" stroke="{c["red"]}" stroke-width="1.5" stroke-dasharray="5 4"/>')
    b.append(inline_icon(icons['ban'], nx + 16, 314, 1.0))
    b.append(text(REG, 'Never to the internet', 16, nx + 48, 332, c['red']))
    return svg(W, H, 'Your typing stays on your computer: from your keyboard to Likhon on your PC to the app you type in, never to the internet', ''.join(b), c)


ICONS = ['wand-sparkles', 'phonetic', 'list', 'keyboard', 'user', 'bangla-digits', 'legacy-mark', 'wrench', 'smile',
         'command', 'palette', 'wifi-off', 'download', 'monitor', 'terminal', 'settings', 'file-down', 'code', 'columns',
         'book-open', 'shield-check', 'hand-heart', 'app-window', 'layout', 'list-checks', 'scale', 'languages', 'play', 'lock', 'spell-check', 'unicode-convert', 'library', 'check', 'ban']

for theme, c in THEMES.items():
    d = OUT / theme
    (d / 'icons').mkdir(parents=True, exist_ok=True)
    icons = icon_svgs(ICONS, c['accent'], c['sel'])
    for name, s in icons.items():
        (d / 'icons' / f'{name}.svg').write_text(s, encoding='utf-8')
    for f in d.glob('*.svg'):
        f.unlink()
    (d / 'home.svg').write_text(home_hero(c), encoding='utf-8')
    (d / 'promises.svg').write_text(promises(c, icons), encoding='utf-8')
    (d / 'on-screen.svg').write_text(on_screen(c, icons), encoding='utf-8')
    (d / 'steps.svg').write_text(steps(c), encoding='utf-8')
    (d / 'numbers.svg').write_text(numbers(c), encoding='utf-8')
    (d / 'privacy.svg').write_text(privacy(c, icons), encoding='utf-8')
    (d / 'platforms.svg').write_text(platforms(c, icons), encoding='utf-8')
    (d / 'colours.svg').write_text(swatches(c, theme), encoding='utf-8')
    (d / 'start.svg').write_text(cta(c), encoding='utf-8')
    white = icon_svgs(['monitor', 'command', 'terminal'], c['on'], c['accent'])
    for key, ic, title, sub in [('windows', 'monitor', 'Download for Windows', '10 and 11 · Portable or installer'),
                                ('macos', 'command', 'Download for Mac', 'macOS 13 or later · Apple Silicon, Intel'),
                                ('linux', 'terminal', 'Download for Linux', 'Debian, Ubuntu, Fedora · IBus, Fcitx5')]:
        (d / f'get-{key}.svg').write_text(button(c, white[ic], title, sub), encoding='utf-8')
print('Wrote', OUT)
