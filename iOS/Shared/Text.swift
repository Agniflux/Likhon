// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// Hind Siliguri (Reference/design-tokens.json, fontFamily) and the words the app and the keyboard show.

import UIKit

extension UIFont {
    static func likhon(_ size: CGFloat, semibold: Bool = false) -> UIFont {
        UIFont(name: semibold ? "HindSiliguri-SemiBold" : "HindSiliguri-Regular", size: size)
            ?? .systemFont(ofSize: size, weight: semibold ? .semibold : .regular)
    }
}

/// Text from text.json, in Bangla on a phone set to Bangla and in English otherwise.
enum Text {
    static let isBangla = (Locale.preferredLanguages.first ?? "en").hasPrefix("bn")

    private static let table: [String: String] = {
        guard let url = Bundle.main.url(forResource: "text", withExtension: "json"), let data = try? Data(contentsOf: url),
              let all = try? JSONSerialization.jsonObject(with: data) as? [String: [String: String]] else { return [:] }
        return all.compactMapValues { $0[isBangla ? "bn" : "en"] }
    }()

    static subscript(_ id: String) -> String { table[id] ?? id }
}
