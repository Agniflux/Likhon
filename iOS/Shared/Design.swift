// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// Made by iOS/Tools/make-design.mjs from Reference/design-tokens.json. Do not edit.

import UIKit

enum Design {
    private static func color(_ light: UInt32, _ dark: UInt32) -> UIColor {
        UIColor { t in
            let v = t.userInterfaceStyle == .dark ? dark : light
            return UIColor(red: CGFloat(v >> 16 & 255) / 255, green: CGFloat(v >> 8 & 255) / 255, blue: CGFloat(v & 255) / 255, alpha: 1)
        }
    }

    /// Page and window ground
    static let bg = color(0xFBF9F4, 0x151922)
    /// Cards, bars, popups, toasts
    static let surface = color(0xFFFFFF, 0x1C212C)
    /// Hover, inset fields, keys, grey pill ground
    static let surface2 = color(0xF4F1EA, 0x232937)
    /// Primary text
    static let ink = color(0x1B2230, 0xE8EBF2)
    /// Secondary text, hints, grey pill ink, muted icons (primary)
    static let muted = color(0x5B6474, 0xA3ABBA)
    /// Outlines, dividers, muted icons (secondary)
    static let line = color(0xE3DED3, 0x2E3544)
    /// Bangla on, links, primary buttons, icon primary
    static let accent = color(0x2747C4, 0x8FA6FF)
    /// Text and icons on accent
    static let on = color(0xFFFFFF, 0x0E1430)
    /// Selection, soft accent, blue pill ground, icon secondary
    static let sel = color(0xE6EBFB, 0x263063)
    /// Errors, failures, conflicts
    static let red = color(0xC2362B, 0xFF8A80)
    /// Done, verified, signed
    static let green = color(0x1F7A4D, 0x6FD39C)
    /// Green pill and notice ground
    static let greenSoft = color(0xDDF1E6, 0x163A27)

    /// Behind the keys
    static let ground = color(0xF4F1EA, 0x151922)
    /// Letters, digits and signs
    static let key = color(0xFFFFFF, 0x2E3544)
    /// Shift, backspace, 123 and the like
    static let functionKey = color(0xE3DED3, 0x232937)
    /// The pressed key, enlarged, and the long-press choices
    static let bubble = color(0xFFFFFF, 0x2E3544)
}
