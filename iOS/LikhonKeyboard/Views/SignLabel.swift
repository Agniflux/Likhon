// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// A label that can show a vowel sign or another dependent sign by itself. Text drawing puts a dotted circle under a
// sign with no letter to sit on; Likhon never shows that circle (owner, 2026-12-24). So a lone sign is not drawn as text:
// its shape is taken straight from the font, centred by what is really seen of it, and small signs are enlarged.

import CoreText
import UIKit

final class SignLabel: UILabel {
    /// In Hind Siliguri these two hold the circle in the glyph itself: they are put together from their halves.
    private static let halves: [String: (String, String)] = ["ো": ("ে", "া"), "ৌ": ("ে", "ৗ")]

    override func drawText(in rect: CGRect) {
        guard let text = text, Layouts.isLoneSign(text), let path = Self.shape(text, font) else { return super.drawText(in: rect) }
        guard let context = UIGraphicsGetCurrentContext() else { return }
        let box = path.boundingBoxOfPath, size = font.pointSize
        // At least 0.42 of the type size in its larger direction, at most what the label has room for.
        var scale = max(1, size * 0.42 / max(box.width, box.height))
        scale = min(scale, (rect.width - 2) / box.width, (rect.height - 2) / box.height)
        context.saveGState()
        context.translateBy(x: textAlignment == .right ? rect.maxX - box.width * scale / 2 : rect.midX, y: rect.midY)
        context.scaleBy(x: scale, y: -scale)
        context.translateBy(x: -box.midX, y: -box.midY)
        context.addPath(path)
        context.setFillColor(textColor.resolvedColor(with: traitCollection).cgColor)
        context.fillPath()
        context.restoreGState()
    }

    private static func shape(_ sign: String, _ font: UIFont) -> CGPath? {
        if let (left, right) = halves[sign] {
            guard let a = shape(left, font), let b = shape(right, font) else { return nil }
            let path = CGMutablePath(), gap = font.pointSize * 0.3
            path.addPath(a)
            path.addPath(b, transform: CGAffineTransform(translationX: a.boundingBoxOfPath.maxX + gap - b.boundingBoxOfPath.minX, y: 0))
            return path
        }
        var unit = Array(sign.utf16), glyph = [CGGlyph](repeating: 0, count: unit.count)
        let ct = font as CTFont
        guard CTFontGetGlyphsForCharacters(ct, &unit, &glyph, unit.count), let path = CTFontCreatePathForGlyph(ct, glyph[0], nil), !path.isEmpty else { return nil }
        return path
    }
}
