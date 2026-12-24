// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
//
// Writes what the iPhone and iPad app takes from Reference/: the colours (Shared/Design.swift) and the icons
// (Shared/Icons.xcassets). The output is in git, so a Mac needs no Node to build. After a design change:
//
//   node iOS/Tools/make-design.mjs            write
//   node iOS/Tools/make-design.mjs --check    fail when the files in git are out of date (CI)
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const ref = path.join(here, '../../Reference');
const shared = path.join(here, '../Shared');
const tokens = JSON.parse(fs.readFileSync(path.join(ref, 'design-tokens.json'), 'utf8')).color;
const box = {};
vm.runInNewContext(fs.readFileSync(path.join(ref, 'design-v2/icons.js'), 'utf8'), box);

const COLORS = ['bg', 'surface', 'surface2', 'ink', 'muted', 'line', 'accent', 'on', 'sel', 'red', 'green', 'greenSoft'];
// The keyboard's own surfaces: keys that stand out from the ground, and function keys that
// step back, in Likhon's tokens. [use, light token, dark token]
const KEYS = {
  ground: ['Behind the keys', 'surface2', 'bg'],
  key: ['Letters, digits and signs', 'surface', 'line'],
  functionKey: ['Shift, backspace, 123 and the like', 'line', 'surface2'],
  bubble: ['The pressed key, enlarged, and the long-press choices', 'surface', 'line'],
};
// name: tone. "key" icons are drawn in the text colour, "on" for a key in the accent colour, the others in the accent pair.
const ICONS = {
  'arrow-up': 'key', 'chevrons-up': 'key', 'corner-down-left': 'on', 'settings': 'key', 'chevron-down': 'key', 'x': 'key',
  'keyboard': 'accent', 'shield-check': 'accent', 'list-checks': 'accent', 'text-cursor-input': 'accent', 'scroll-text': 'accent',
  'scale': 'accent', 'info': 'accent', 'circle-check': 'accent', 'languages': 'accent',
};

// Backspace is not in the set: an outline of its own, the same on Android (.github/plans/phones-look.md), in the text colour.
const BACKSPACE = ['M9 5.5H19.5a1.5 1.5 0 0 1 1.5 1.5v10a1.5 1.5 0 0 1-1.5 1.5H9L3 12z', 'M11.5 9.5l5 5', 'M16.5 9.5l-5 5'];

const out = new Map();
const H = `// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// Made by iOS/Tools/make-design.mjs from Reference/design-tokens.json. Do not edit.
`;
out.set('Design.swift', `${H}
import UIKit

enum Design {
    private static func color(_ light: UInt32, _ dark: UInt32) -> UIColor {
        UIColor { t in
            let v = t.userInterfaceStyle == .dark ? dark : light
            return UIColor(red: CGFloat(v >> 16 & 255) / 255, green: CGFloat(v >> 8 & 255) / 255, blue: CGFloat(v & 255) / 255, alpha: 1)
        }
    }

${COLORS.map((c) => `    /// ${tokens[c].use}
    static let ${c} = color(0x${tokens[c].light.slice(1)}, 0x${tokens[c].dark.slice(1)})`).join('\n')}

${Object.entries(KEYS).map(([n, [use, l, d]]) => `    /// ${use}
    static let ${n} = color(0x${tokens[l].light.slice(1)}, 0x${tokens[d].dark.slice(1)})`).join('\n')}
}
`);

const info = { info: { author: 'xcode', version: 1 } };
const json = (o) => JSON.stringify(o, null, 2) + '\n';
out.set('Icons.xcassets/Contents.json', json(info));
for (const [name, tone] of [...Object.entries(ICONS), ['backspace', 'key']]) {
  if (name !== 'backspace' && !box.IconSet.flat[name]) throw new Error(`no icon "${name}" in icons.js`);
  const pair = tone === 'key' ? ['ink', 'line'] : tone === 'on' ? ['on', 'on'] : ['accent', 'sel'];
  const images = [];
  for (const mode of ['light', 'dark']) {
    const file = `${name}-${mode}.svg`;
    // Letters knocked out of a filled shape are white in the set; in dark that shape is light, so they take the surface.
    const svg = name === 'backspace'
      ? `<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="${tokens.ink[mode]}" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">\n${BACKSPACE.map((d) => `  <path d="${d}"/>`).join('\n')}\n</svg>\n`
      : box.IconSet.toSVG(name, { size: 24, primary: tokens[pair[0]][mode], secondary: tokens[pair[1]][mode] });
    out.set(`Icons.xcassets/${name}.imageset/${file}`, svg.replaceAll('fill="#FFFFFF"', `fill="${tokens.surface[mode]}"`));
    images.push({ ...(mode === 'dark' ? { appearances: [{ appearance: 'luminosity', value: 'dark' }] } : {}), filename: file, idiom: 'universal' });
  }
  out.set(`Icons.xcassets/${name}.imageset/Contents.json`, json({ images, ...info, properties: { 'preserves-vector-representation': true } }));
}

const read = (f) => { try { return fs.readFileSync(path.join(shared, f), 'utf8').replace(/\r\n/g, '\n'); } catch { return null; } };
if (process.argv.includes('--check')) {
  const stale = [...out].filter(([f, s]) => read(f) !== s).map(([f]) => f);
  if (stale.length) { console.error('Out of date, run node iOS/Tools/make-design.mjs:\n  ' + stale.join('\n  ')); process.exit(1); }
  console.log(`make-design: ${out.size} files are up to date`);
} else {
  fs.rmSync(path.join(shared, 'Icons.xcassets'), { recursive: true, force: true });
  for (const [f, s] of out) { fs.mkdirSync(path.dirname(path.join(shared, f)), { recursive: true }); fs.writeFileSync(path.join(shared, f), s); }
  console.log(`make-design: wrote ${out.size} files`);
}
