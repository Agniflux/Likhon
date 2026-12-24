// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// The keyboard's settings. They live in the extension's own storage: without "Allow Full Access" (which Likhon never
// asks for) the setup app cannot reach them, so they are changed on the keyboard itself.

import Foundation

enum BanglaLayout: String, CaseIterable {
    case phonetic, probhat, jatiya
    /// By its own name on the keys, whatever language the device speaks.
    var ownName: String { ["ফোনেটিক", "প্রভাত", "জাতীয়"][Self.allCases.firstIndex(of: self)!] }
}

struct KeyboardSettings: Equatable {
    var layout = BanglaLayout.phonetic
    /// The language the keyboard opens with: the one used last.
    var bangla = true
    var banglaDigits = false
    var dari = true
    var suggestions = true
    var autocorrect = true
    var learn = true
    /// Show the word being typed underlined (marked text). Off: type it plainly and replace it. Off by default, because
    /// while text is marked iOS does not tell a keyboard that the person tapped elsewhere: it sends nothing and goes on
    /// reporting the old place (seen in the simulators, 18.6 and 26.2), so typing would go on in the old word.
    var underline = false

    // The same names as Windows' settings.json, which the engine reads.
    private static let flags: [(String, WritableKeyPath<KeyboardSettings, Bool>)] = [
        ("typing.bangla_digits", \.banglaDigits), ("typing.dari", \.dari), ("typing.suggestions", \.suggestions),
        ("typing.autocorrect", \.autocorrect), ("typing.learn", \.learn),
        ("ios.underline", \.underline), ("ios.bangla", \.bangla),
    ]

    var engineJSON: String {
        var o: [String: Any] = ["layout": layout.rawValue]
        for (name, path) in Self.flags where name.hasPrefix("typing.") { o[name] = self[keyPath: path] }
        return (try? JSONSerialization.data(withJSONObject: o)).flatMap { String(data: $0, encoding: .utf8) } ?? "{}"
    }

    init() {}

    init(from store: UserDefaults) {
        layout = store.string(forKey: "layout").flatMap(BanglaLayout.init) ?? .phonetic
        for (name, path) in Self.flags { if let v = store.object(forKey: name) as? Bool { self[keyPath: path] = v } }
    }

    func save(to store: UserDefaults) {
        store.set(layout.rawValue, forKey: "layout")
        for (name, path) in Self.flags { store.set(self[keyPath: path], forKey: name) }
    }
}
