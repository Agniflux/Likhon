// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// Makes the Android app's shared resources from the files every Likhon build reads, so none of them is copied into git:
// colours (Reference/design-tokens.json), icons and the quill (Reference/design-v2/icons.js), the font, the fixed
// layouts, the dictionary, the agreement and the licence notices. Gradle runs it before each build.
//
//   node Android/scripts/make-resources.mjs <res folder> <assets folder>
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { iconSet, QUILL } from '../../Source/shared/icons/build-icons.mjs';

const here = path.dirname(fileURLToPath(import.meta.url));
const repo = path.resolve(here, '../..');
const source = path.join(repo, 'Source');
const [res, assets] = process.argv.slice(2);
if (!res || !assets) throw new Error('usage: make-resources.mjs <res folder> <assets folder>');
for (const d of [res, assets]) {
  fs.rmSync(d, { recursive: true, force: true });
  fs.mkdirSync(d, { recursive: true });
}

const read = (...p) => fs.readFileSync(path.join(repo, ...p), 'utf8');
const write = (dir, name, text) => {
  const file = path.join(dir, name);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, text);
};
const copy = (from, dir, name) => {
  const file = path.join(dir, name);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.copyFileSync(path.join(repo, from), file);
};
const xml = (body) => `<?xml version="1.0" encoding="utf-8"?>\n${body}\n`;

// ---- Colours: the v2 token names, light in values/ and dark in values-night/ -----------------------------------------
const tokens = JSON.parse(read('Reference/design-tokens.json')).color;
const NAMES = ['bg', 'surface', 'surface2', 'ink', 'muted', 'line', 'accent', 'accentHi', 'on', 'sel', 'amber', 'amberSoft', 'red', 'redSoft', 'green', 'greenSoft'];
for (const [folder, mode] of [['values', 'light'], ['values-night', 'dark']]) {
  const rows = NAMES.map((n) => {
    const value = tokens[n]?.[mode];
    if (!/^#[0-9A-F]{6}$/i.test(value ?? '')) throw new Error(`design-tokens.json: no ${mode} colour "${n}"`);
    return `    <color name="${n.replace(/[A-Z]/g, (c) => `_${c.toLowerCase()}`)}">${value}</color>`;
  });
  write(res, `${folder}/tokens.xml`, xml(`<resources>\n${rows.join('\n')}\n</resources>`));
}

// ---- Icons: vector drawables. An unknown name is an error (iconSet throws). ----------------------------------------
const ICONS = ['settings', 'languages', 'corner-down-left', 'arrow-up', 'chevrons-up', 'check', 'chevron-down', 'chevron-right', 'shield', 'keyboard'];
const circle = (x, y, r) => `M${x - r},${y}a${r},${r} 0 1,0 ${2 * r},0a${r},${r} 0 1,0 ${-2 * r},0z`;
const box = (x, y, w, h, r) => `M${x + r},${y}h${w - 2 * r}a${r},${r} 0 0,1 ${r},${r}v${h - 2 * r}a${r},${r} 0 0,1 ${-r},${r}h${-(w - 2 * r)}a${r},${r} 0 0,1 ${-r},${-r}v${-(h - 2 * r)}a${r},${r} 0 0,1 ${r},${-r}z`;
function vectorPath(name, [tag, a]) {
  const n = (k) => Number(a[k] ?? 0);
  const d = tag === 'path' ? a.d : tag === 'circle' ? circle(n('cx'), n('cy'), n('r')) : tag === 'rect' ? box(n('x'), n('y'), n('width'), n('height'), n('rx')) : null;
  if (!d || a.transform) throw new Error(`icon "${name}": <${tag}> is not supported here`);
  const second = String(a.class ?? '');
  const out = [`android:pathData="${d}"`];
  // The secondary colour is a fill (class i2) or a stroke (i2s); the primary one is currentColor.
  if (/\bi2\b/.test(second)) out.push('android:fillColor="@color/sel"');
  // Knocked-out letters (class ik) take the ground's colour.
  else if (/\bik\b/.test(second)) out.push('android:fillColor="@color/surface"');
  else if (a.fill && a.fill !== 'none') out.push('android:fillColor="@color/accent"');
  if (/\bi2s\b/.test(second)) out.push('android:strokeColor="@color/sel"');
  else if (a.stroke && a.stroke !== 'none') out.push('android:strokeColor="@color/accent"');
  if (a['stroke-width']) out.push(`android:strokeWidth="${a['stroke-width']}"`, 'android:strokeLineCap="round"', 'android:strokeLineJoin="round"');
  return `    <path ${out.join(' ')} />`;
}
const vector = (size, grid, body) => xml(`<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="${size}dp" android:height="${size}dp" android:viewportWidth="${grid}" android:viewportHeight="${grid}">\n${body}\n</vector>`);
for (const [name, elements] of Object.entries(iconSet(ICONS))) {
  write(res, `drawable/ic_${name.replace(/-/g, '_')}.xml`, vector(24, 24, elements.map((e) => vectorPath(name, e)).join('\n')));
}
// Likhon's set has no Backspace: this outline is the one iPhone and iPad draw too (.github/plans/phones-look.md).
const BACKSPACE = 'M9 5.5H19.5a1.5 1.5 0 0 1 1.5 1.5v10a1.5 1.5 0 0 1-1.5 1.5H9L3 12z M11.5 9.5l5 5 M16.5 9.5l-5 5';
write(res, 'drawable/ic_backspace.xml', vector(24, 24, `    <path android:pathData="${BACKSPACE}" android:strokeColor="@color/ink" android:strokeWidth="1.8" android:strokeLineCap="round" android:strokeLineJoin="round" />`));
// The app icon: the white quill on the brand blue. An adaptive icon is 108 dp with the middle 66 dp always visible.
const quill = (color, scale) => `    <group android:translateX="${(1200 - 1200 * scale) / 2}" android:translateY="${(1200 - 1200 * scale) / 2}" android:scaleX="${scale}" android:scaleY="${scale}">\n        <path android:fillColor="${color}" android:pathData="${QUILL}" />\n    </group>`;
write(res, 'drawable/ic_launcher_foreground.xml', vector(108, 1200, quill('#FFFFFF', 0.62)));
write(res, 'drawable/ic_quill.xml', vector(48, 1200, quill('@color/accent', 1)));

// ---- Font --------------------------------------------------------------------------------------------------------
copy('Source/assets/fonts/HindSiliguri-Regular.ttf', res, 'font/hind_siliguri.ttf');
copy('Source/assets/fonts/HindSiliguri-SemiBold.ttf', res, 'font/hind_siliguri_semibold.ttf');
// Keys show a sign such as ে by itself. Text drawing puts a dotted circle (U+25CC) under a lone sign: the keys get a copy of
// the font in which that character is as empty as a space. (Leaving it out is not enough: Android 8 then draws the box
// for a missing letter.) Nothing else in the font changes.
function withoutDottedCircle(font) {
  const CIRCLE = 0x25cc;
  const tables = font.readUInt16BE(4);
  let done = 0;
  for (let i = 0; i < tables; i++) {
    const entry = 12 + i * 16;
    if (font.toString('latin1', entry, entry + 4) !== 'cmap') continue;
    const cmap = font.readUInt32BE(entry + 8);
    const length = font.readUInt32BE(entry + 12);
    const offsets = new Set(Array.from({ length: font.readUInt16BE(cmap + 2) }, (_, k) => cmap + font.readUInt32BE(cmap + 4 + k * 8 + 4)));
    for (const at of offsets) {
      const format = font.readUInt16BE(at);
      if (format === 0 || format === 6) continue; // one-byte tables: no such character
      if (format !== 4) throw new Error(`font: character table format ${format} is not handled`);
      const segments = font.readUInt16BE(at + 6); // twice the number
      const segment = (char, k) => char >= font.readUInt16BE(at + 16 + segments + k) && char <= font.readUInt16BE(at + 14 + k);
      let space = 0;
      for (let k = 0; k < segments; k += 2) {
        if (segment(0x20, k) && font.readUInt16BE(at + 16 + 3 * segments + k) === 0) space = (0x20 + font.readUInt16BE(at + 16 + 2 * segments + k)) & 0xffff;
      }
      if (!space) throw new Error('font: no space found');
      for (let k = 0; k < segments; k += 2) {
        if (!segment(CIRCLE, k)) continue;
        const end = font.readUInt16BE(at + 14 + k);
        const start = font.readUInt16BE(at + 16 + segments + k);
        if (start !== end || font.readUInt16BE(at + 16 + 3 * segments + k) !== 0) throw new Error('font: the dotted circle shares its segment');
        font.writeUInt16BE((0x10000 + space - CIRCLE) & 0xffff, at + 16 + 2 * segments + k);
        done++;
      }
    }
    let sum = 0;
    for (let o = cmap; o < cmap + length; o += 4) sum = (sum + (Buffer.concat([font.subarray(o, Math.min(o + 4, cmap + length)), Buffer.alloc(4)]).readUInt32BE(0))) >>> 0;
    font.writeUInt32BE(sum, entry + 4);
  }
  if (!done) throw new Error('font: no dotted circle found');
  return font;
}
fs.writeFileSync(path.join(res, 'font/likhon_keys.ttf'), withoutDottedCircle(fs.readFileSync(path.join(repo, 'Source/assets/fonts/HindSiliguri-Regular.ttf'))));

// ---- Layouts and the dictionary ----------------------------------------------------------------------------------
for (const l of ['probhat', 'jatiya']) copy(`Source/assets/layouts/avro/${l}.json`, assets, `layouts/${l}.json`);
const words = path.join(source, 'assets/dict/mpl/words.full.sqlite');
fs.copyFileSync(words, path.join(assets, 'words.sqlite'));
// The keyboard copies the dictionary out of the APK once for each checksum.
const sum = crypto.createHash('sha256').update(fs.readFileSync(words)).digest('hex');

// ---- The agreement and the notices: the same files as the Mac and Linux builds, plus the parts only Android has ----
const clean = (t) => t.replace(/^\uFEFF/, '').replace(/\r\n/g, '\n');
const agreement = clean(read('Source/assets/legal/eula.en.txt'));
const date = /^Last updated: (\d{4}-\d{2}-\d{2})$/m.exec(agreement)?.[1];
if (!date) throw new Error('eula.en.txt has no "Last updated" line');
write(assets, 'legal/agreement.en.txt', agreement);
write(assets, 'legal/agreement.bn.txt', clean(read('Source/assets/legal/eula.bn.txt')));
const NOTICES = [
  'NOTICE', 'NOTICES.md', 'SOURCE-OFFER.txt', 'Source/assets/licenses/NOTICE.txt', 'Source/assets/dict/mpl/SOURCE.md',
  'Source/assets/layouts/avro/SOURCE.md', 'LICENSE', 'Source/assets/licenses/HindSiliguri-OFL.txt', 'Source/assets/licenses/rust-crates.txt',
  'Source/assets/licenses/khipro-MIT.txt', 'Source/assets/licenses/unicode-cldr.txt', 'Android/licenses/jni-sys-MIT.txt', 'Android/licenses/kotlin-Apache-2.0.txt',
];
const rule = '='.repeat(60);
write(assets, 'legal/notices.txt', NOTICES.map((f) => `${rule}\n${f}\n${rule}\n\n${clean(read(f)).trim()}\n`).join('\n\n'));

write(res, 'values/generated.xml', xml(`<resources>\n    <string name="agreement_date" translatable="false">${date}</string>\n    <string name="dictionary_sha256" translatable="false">${sum}</string>\n</resources>`));
console.log(`make-resources: ${NAMES.length} colours, ${ICONS.length} icons, dictionary ${sum.slice(0, 12)}, agreement ${date}`);
