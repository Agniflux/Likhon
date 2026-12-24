// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// Which keys the keyboard shows, row by row. Labels of Probhat and Jatiya come from the engine's own layout files, so
// a key always shows what the engine types.

import Foundation

struct Key: Equatable {
    enum Action: Equatable {
        /// A key of the US keyboard, already shifted: the engine decides what it types.
        case engine(Unicode.Scalar)
        /// Exactly this text; the word being typed ends first.
        case text(String)
        case shift, backspace, enter, space, language, nextKeyboard, hide
        case page(Page)
        /// Straight to a Bangla layout, or to English (nil).
        case layout(BanglaLayout?)
    }
    struct Alternate: Equatable {
        var label: String
        var action: Action
    }

    var id: String
    var action: Action
    var label = ""
    /// Small text in the corner: the first thing a long press offers.
    var hint = ""
    /// Width in the row's own units (a letter is 1).
    var width = 1.0
    /// Empty room before the key, in the same units. Touches there still go to the nearest key.
    var gap = 0.0
    var alternates: [Alternate] = []
}

enum Page: Equatable { case letters, symbols, moreSymbols }

struct KeyboardLayout {
    var rows: [[Key]]
    /// Units across the widest row: every row is laid out on this grid and centred.
    var units: Double
}

/// The part of a layout file the keys need: what each key types with nothing, Shift, AltGr and both held.
struct FixedLabels {
    struct Levels { var normal, shift, altgr, shiftAltgr: String? }
    let keys: [Character: Levels]

    init?(json: Data) {
        guard let o = try? JSONSerialization.jsonObject(with: json) as? [String: Any],
              let k = o["keys"] as? [String: [String: String]] else { return nil }
        var keys: [Character: Levels] = [:]
        for (name, v) in k where name.count == 1 {
            keys[Character(name)] = Levels(normal: v["normal"], shift: v["shift"], altgr: v["altgr"], shiftAltgr: v["shiftAltgr"])
        }
        self.keys = keys
    }
}

struct LayoutRequest: Equatable {
    var page = Page.letters
    var bangla = true
    var layout = BanglaLayout.phonetic
    var shift = false
    /// Room for the number row and the full set of keys: an iPad keyboard at full width.
    var wide = false
    var banglaDigits = false
    var dari = true
    /// iOS asks for a next-keyboard key (it has none of its own on screen).
    var needsNextKeyboard = true
}

enum Layouts {
    private static let shifted: [Character: Character] = [
        "`": "~", "1": "!", "2": "@", "3": "#", "4": "$", "5": "%", "6": "^", "7": "&", "8": "*", "9": "(", "0": ")", "-": "_",
        "=": "+", "[": "{", "]": "}", "\\": "|", ";": ":", "'": "\"", ",": "<", ".": ">", "/": "?",
    ]
    static func shift(_ c: Character) -> Character { shifted[c] ?? Character(c.uppercased()) }

    static let bangla: [Character: String] = Dictionary(uniqueKeysWithValues: zip("0123456789", "০১২৩৪৫৬৭৮৯".map(String.init)))

    /// The invisible joiners by name. Every other key shows what it types; a sign that sits on a letter stands
    /// alone, without the dotted circle (owner, 2026-12-24): SignLabel draws it.
    static func display(_ s: String) -> String { s == "\u{200C}" ? "ZWNJ" : s == "\u{200D}" ? "ZWJ" : s }

    /// A sign that has no letter of its own to sit on.
    static func isLoneSign(_ s: String) -> Bool {
        guard s.unicodeScalars.count == 1, let u = s.unicodeScalars.first?.value else { return false }
        return (0x0981...0x0983).contains(u) || u == 0x09BC || (0x09BE...0x09CD).contains(u) || u == 0x09D7 || u == 0x09E2 || u == 0x09E3
    }

    // MARK: Building

    static func make(_ r: LayoutRequest, fixed: FixedLabels?) -> KeyboardLayout {
        let isFixed = r.bangla && r.layout != .phonetic && fixed != nil
        var rows: [[Key]]
        var units: Double
        switch (r.page, isFixed, r.wide) {
        case (.letters, false, false): (rows, units) = (latin(r), 10)
        case (.letters, false, true): (rows, units) = (wideLatin(r), 11.5)
        case (.letters, true, false): (rows, units) = narrowFixed(r, fixed!)
        case (.letters, true, true): (rows, units) = (wideFixed(r, fixed!), 14.5)
        default: (rows, units) = (symbols(r), 10)
        }
        rows.append(bottom(r, units: units, isFixed: isFixed))
        return KeyboardLayout(rows: rows, units: units)
    }

    private static func special(_ id: String, _ action: Key.Action, _ width: Double, gap: Double = 0, label: String = "") -> Key {
        Key(id: id, action: action, label: label, width: width, gap: gap)
    }

    private static func digit(_ c: Character, _ r: LayoutRequest) -> Key {
        let latin = String(c), bn = bangla[c]!
        let own = r.bangla && r.banglaDigits ? bn : latin, other = own == bn ? latin : bn
        return Key(id: latin, action: .text(own), label: own, alternates: [.init(label: other, action: .text(other))])
    }

    // MARK: Phonetic and English

    private static let accents: [Character: String] = [
        "a": "àáâäãåæ", "c": "çć", "e": "èéêë", "i": "ìíîï", "n": "ñ", "o": "òóôöõøœ", "s": "śšß", "u": "ùúûü", "y": "ÿý", "z": "žź",
    ]

    /// The sign each letter offers first when held, shown small in its corner.
    private static let held: [Character: String] = Dictionary(uniqueKeysWithValues: zip("asdfghjklzxcvbnm", "@#$%&-+()*\"':;!?".map(String.init)))

    /// A letter: through the engine in Phonetic (where t and T are different letters), as it is in English.
    private static func letter(_ c: Character, _ r: LayoutRequest, digit d: Character? = nil) -> Key {
        let c2 = r.shift ? shift(c) : c, other = r.shift ? c : shift(c)
        func act(_ c: Character) -> Key.Action { r.bangla ? .engine(c.unicodeScalars.first!) : .text(String(c)) }
        var k = Key(id: String(c), action: act(c2), label: String(c2))
        if let d = d {
            let own = r.bangla && r.banglaDigits ? bangla[d]! : String(d)
            k.hint = own
            k.alternates.append(.init(label: own, action: .text(own)))
        } else if let h = held[c].map({ r.bangla && $0 == "$" ? "৳" : $0 }) {
            k.hint = h
            k.alternates.append(.init(label: h, action: .text(h)))
        }
        k.alternates.append(.init(label: String(other), action: act(other)))
        if !r.bangla, let a = accents[c] {
            k.alternates += a.map { let s = r.shift ? $0.uppercased() : String($0); return .init(label: s, action: .text(s)) }
        }
        return k
    }

    private static func latin(_ r: LayoutRequest) -> [[Key]] {
        [
            zip("qwertyuiop", "1234567890").map { letter($0, r, digit: $1) },
            "asdfghjkl".map { letter($0, r) },
            [special("shift", .shift, 1.4)] + gapFirst("zxcvbnm".map { letter($0, r) }, 0.1) + [special("backspace", .backspace, 1.4, gap: 0.1)],
        ]
    }

    private static func wideLatin(_ r: LayoutRequest) -> [[Key]] {
        [
            "1234567890".map { digit($0, r) } + [special("backspace", .backspace, 1.5)],
            gapFirst("qwertyuiop".map { letter($0, r) }, 0.5) + [plain("-", ["–", "—", "_"])],
            gapFirst("asdfghjkl".map { letter($0, r) }, 0.75) + [special("enter", .enter, 1.75)],
            [special("shift", .shift, 1.0)] + "zxcvbnm".map { letter($0, r) }
                + [comma(r), stop(r), plain("?", ["!", "¿"])].map { var k = $0; k.width = 0.8; return k } + [special("shift-right", .shift, 1.1)],
        ]
    }

    private static func gapFirst(_ keys: [Key], _ gap: Double) -> [Key] {
        var k = keys
        k[0].gap = gap
        return k
    }

    private static func plain(_ s: String, _ more: [String] = [], id: String? = nil) -> Key {
        Key(id: id ?? s, action: .text(s), label: display(s), alternates: more.map { .init(label: display($0), action: .text($0)) })
    }

    private static func comma(_ r: LayoutRequest) -> Key { plain(",", r.bangla ? [";", ":", "'", "\""] : [";", ":", "'", "\""], id: "comma") }

    /// The full stop. In Phonetic the engine makes it a dari (and a second one a full stop), as on every system.
    private static func stop(_ r: LayoutRequest) -> Key {
        guard r.bangla else { return plain(".", ["?", "!", "…"], id: "stop") }
        if r.layout == .phonetic && r.dari {
            var k = plain("।", [".", "?", "!", "॥", "ঃ", "ঁ"], id: "stop")
            k.action = .engine(".")
            return k
        }
        return r.layout == .phonetic ? plain(".", ["।", "?", "!", "॥"], id: "stop") : plain("।", [".", "?", "!", "॥"], id: "stop")
    }

    // MARK: Probhat and Jatiya

    /// Signs that sit on the number row, which a phone does not show: offered by a long press on a related key.
    private static let extras: [BanglaLayout: [Character: Character]] = [
        .probhat: ["n": "&", "f": "*"], .jatiya: [:], .phonetic: [:],
    ]

    private static func fixedKey(_ c: Character, _ r: LayoutRequest, _ f: FixedLabels) -> Key {
        let lv = f.keys[c]
        func engine(_ ch: Character, _ label: String?) -> Key.Alternate? {
            label.map { .init(label: display($0), action: .engine(ch.unicodeScalars.first!)) }
        }
        let normal = engine(c, lv?.normal), shift = engine(self.shift(c), lv?.shift)
        let main = (r.shift ? shift ?? normal : normal) ?? .init(label: String(c), action: .text(String(c)))
        var k = Key(id: String(c), action: main.action, label: main.label)
        if let other = r.shift ? normal : shift, other != main { k.alternates.append(other) }
        if !r.wide, let e = extras[r.layout]?[c], let base = shifted.first(where: { $0.value == e })?.key,
           let a = engine(e, f.keys[base]?.shift) { k.alternates.append(a) }
        // The AltGr characters are not in the engine's C interface: they are typed as they are.
        for s in [lv?.altgr, lv?.shiftAltgr].compactMap({ $0 }) { k.alternates.append(.init(label: display(s), action: .text(s))) }
        if let d = bangla[c] {
            k.alternates.append(.init(label: String(c), action: .text(String(c))))
            if k.label != d && !r.shift { k.label = d }
        }
        k.hint = r.shift ? "" : (k.alternates.first?.label ?? "")
        return k
    }

    private static func narrowFixed(_ r: LayoutRequest, _ f: FixedLabels) -> ([[Key]], Double) {
        func row(_ s: String) -> [Key] { s.map { fixedKey($0, r, f) } }
        if r.layout == .probhat {
            // Probhat keeps vowel signs, the hasant and the dari on punctuation keys, so a phone needs them too.
            var hasant = fixedKey("/", r, f)
            for j in ["\u{200C}", "\u{200D}"] { hasant.alternates.append(.init(label: display(j), action: .text(j))) }
            return ([row("qwertyuiop[]"), row("asdfghjkl") + [hasant],
                     [special("shift", .shift, 1.4)] + gapFirst(row("zxcvbnm,."), 0.1) + [special("backspace", .backspace, 1.4, gap: 0.1)]], 12)
        }
        var third = row("zxcvbnm")
        third[0].gap = 0.1
        var second = row("asdfghjkl")
        if let g = second.firstIndex(where: { $0.id == "g" }) {
            for j in ["\u{200C}", "\u{200D}"] { second[g].alternates.append(.init(label: display(j), action: .text(j))) }
        }
        return ([row("qwertyuiop"), second,
                 [special("shift", .shift, 1.4)] + third + [special("backspace", .backspace, 1.4, gap: 0.1)]], 10)
    }

    private static func wideFixed(_ r: LayoutRequest, _ f: FixedLabels) -> [[Key]] {
        func row(_ s: String) -> [Key] { s.map { fixedKey($0, r, f) } }
        return [
            row("`1234567890-=") + [special("backspace", .backspace, 1.5)],
            gapFirst(row("qwertyuiop[]\\"), 1.5),
            gapFirst(row("asdfghjkl;'"), 1.75) + [special("enter", .enter, 1.75)],
            [special("shift", .shift, 2.25)] + row("zxcvbnm,./") + [special("shift-right", .shift, 2.25)],
        ]
    }

    // MARK: Symbols

    private static func symbols(_ r: LayoutRequest) -> [[Key]] {
        let more = r.page == .moreSymbols
        let first = more ? "[]{}#%^*+=".map { plain(String($0)) } : "1234567890".map { digit($0, r) }
        let second: [Key] = more
            ? "_\\|~<>€£₹•".map { plain(String($0)) }
            : [plain("-", ["–", "—", "•"]), plain("/", ["\\"]), plain(":"), plain(";"), plain("("), plain(")"),
               r.bangla ? plain("৳", ["$", "€", "£", "₹"]) : plain("$", ["৳", "€", "£", "₹"]), plain("&"), plain("@"), plain("\"", ["“", "”", "„"])]
        let signs: [Key] = r.bangla
            ? (more ? ["॥", "ঃ", "ঁ", "ৎ", "্", "\u{200C}", "\u{200D}"].map { plain($0) }
                    : [plain("।", ["॥"]), plain(".", ["…"]), plain(",") , plain("?"), plain("!"), plain("'", ["‘", "’"]), plain("%", ["‰"])])
            : [plain(".", ["…"]), plain(","), plain("?", ["¿"]), plain("!", ["¡"]), plain("'", ["‘", "’"])].map { var k = $0; k.width = 1.4; return k }
        let toggle = special("more", .page(more ? .symbols : .moreSymbols), 1.4, label: more ? "123" : "#+=")
        return [first, second, [toggle] + gapFirst(signs, 0.1) + [special("backspace", .backspace, 1.4, gap: 0.1)]]
    }

    // MARK: Bottom row

    private static func bottom(_ r: LayoutRequest, units: Double, isFixed: Bool) -> [Key] {
        let s = units / 10
        var left = [special("page", .page(r.page == .letters ? .symbols : .letters), 1.3 * s, label: r.page == .letters ? "123" : (r.bangla ? "কখগ" : "ABC"))]
        if r.needsNextKeyboard { left.append(special("next", .nextKeyboard, 1.0 * s)) }
        // A tap switches Bangla and English; a hold offers every layout. The key shows an icon; the choices' labels are ids in text.json.
        var language = special("language", .language, 1.2 * s, label: "অ/A")
        language.hint = "…"
        language.alternates = BanglaLayout.allCases.map { .init(label: "layout.\($0.rawValue)", action: .layout($0)) }
            + [.init(label: "english", action: .layout(nil))]
        left.append(language)
        var right: [Key] = []
        // The wide letter pages and Probhat have these keys in their own rows.
        let ownStops = r.page != .letters || r.wide || (isFixed && r.layout == .probhat)
        if !ownStops {
            left.append(sized(comma(r), 0.9 * s))
            right.append(sized(stop(r), 0.9 * s))
        }
        right.append(r.wide && r.page == .letters ? special("hide", .hide, 1.3 * s) : special("enter", .enter, 1.7 * s))
        let taken = (left + right).reduce(0) { $0 + $1.width + $1.gap }
        return left + [special("space", .space, units - taken)] + right
    }

    private static func sized(_ k: Key, _ w: Double) -> Key { var k = k; k.width = w; return k }
}
