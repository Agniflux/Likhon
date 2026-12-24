// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.

import Foundation

func labels(_ src: String, _ l: BanglaLayout) -> FixedLabels? {
    l == .phonetic ? nil : (try? Data(contentsOf: URL(fileURLWithPath: "\(src)/assets/layouts/avro/\(l.rawValue).json"))).flatMap(FixedLabels.init)
}

func layoutTests(_ src: String) {
    /// Every combination the keyboard can show.
    func all(_ body: (LayoutRequest, KeyboardLayout) -> Void) {
        for page in [Page.letters, .symbols, .moreSymbols] { for bangla in [true, false] { for l in BanglaLayout.allCases {
            for bits in 0..<32 {
                let r = LayoutRequest(page: page, bangla: bangla, layout: l, shift: bits & 1 > 0, wide: bits & 2 > 0, banglaDigits: bits & 4 > 0, dari: bits & 8 > 0, needsNextKeyboard: bits & 16 > 0)
                body(r, Layouts.make(r, fixed: labels(src, l)))
            }
        } } }
    }

    test("every row fits its grid, every key has room and its own name") {
        all { r, layout in
            for row in layout.rows {
                let total = row.reduce(0) { $0 + $1.width + $1.gap }
                expect(total <= layout.units + 1e-6, true, "row of \(total) on \(layout.units): \(r)")
                expect(row.allSatisfy { $0.width >= 0.75 }, true, "a key is too narrow: \(r) \(row.map { "\($0.id) \($0.width)" })")
            }
            for k in layout.rows.joined() {
                let shown = [k.label, k.hint] + k.alternates.map(\.label)
                expect(shown.contains { $0.unicodeScalars.contains("\u{25CC}") }, false, "a dotted circle on \(k.id): \(r)")
            }
            let ids = layout.rows.joined().map(\.id)
            expect(Set(ids).count, ids.count, "two keys share a name: \(r)")
        }
    }

    test("Shift, backspace, Return, Space, language and the next-keyboard key are where they must be") {
        all { r, layout in
            let actions = layout.rows.joined().map(\.action)
            for a in [Key.Action.backspace, .enter, .space, .language] { expect(actions.contains(a), true, "\(a) missing: \(r)") }
            expect(actions.contains(.nextKeyboard), false, "a globe key: \(r)")
            let last = layout.rows.last!, space = last.firstIndex { $0.action == .space }!
            expect(last[space + 1].action == .settings, true, "the gear is not right of the space bar: \(r)")
            expect([last[space + 2].id].allSatisfy { ["stop", "hide"].contains($0) }, true, "beside the gear: \(r)")
            let held = layout.rows.joined().first { $0.action == .language }!.alternates.map(\.action)
            expect(held.contains(.nextKeyboard), r.needsNextKeyboard, "the way to the next keyboard: \(r)")
            if r.page == .letters { expect(actions.contains(.shift), true, "shift missing: \(r)") }
        }
    }

    test("Probhat and Jatiya keys show what the engine types") {
        for l in [BanglaLayout.probhat, .jatiya] {
            var s = KeyboardSettings()
            s.layout = l
            let e = Engine()
            e.apply(s)
            for shift in [false, true] { for wide in [false, true] {
                let layout = Layouts.make(.init(layout: l, shift: shift, wide: wide), fixed: labels(src, l))
                for key in layout.rows.joined() {
                    guard case .engine(let c) = key.action else { continue }
                    // After a consonant, where a vowel sign stays a sign.
                    _ = e.key(l == .probhat ? "k" : "j")
                    let step = e.key(c)
                    _ = e.cancel()
                    let typed = step.preedit.isEmpty ? step.commit : step.preedit
                    expect(Layouts.display(String(typed.unicodeScalars.dropFirst().map(Character.init))), key.label, "\(l) \(key.id) shift \(shift)")
                }
            } }
        }
    }

    test("the phone's rows are those of .github/plans/phones-look.md") {
        func rows(_ l: BanglaLayout, _ page: Page = .letters, bangla: Bool = true) -> [String] {
            Layouts.make(.init(page: page, bangla: bangla, layout: l, needsNextKeyboard: false), fixed: labels(src, l)).rows.map { $0.map { $0.label.isEmpty ? $0.id : $0.label }.joined(separator: " ") }
        }
        let probhat = rows(.probhat), jatiya = rows(.jatiya), last = "অ/A space settings"
        for bangla in [true, false] {
            expect(Array(rows(.phonetic, bangla: bangla)[0...2]), ["q w e r t y u i o p", "a s d f g h j k l", "shift z x c v b n m backspace"], "Latin letters")
        }
        for (l, bangla) in [(BanglaLayout.phonetic, true), (.probhat, true), (.jatiya, true), (.phonetic, false)] {
            expect(rows(l, .numbers, bangla: bangla), ["1 2 3 -", "4 5 6 /", "7 8 9 backspace", ". 0 , enter"], "number pad")
            let pad = Layouts.make(.init(page: .numbers, bangla: bangla, layout: l, needsNextKeyboard: true), fixed: nil).rows
            expect(pad.last!.map(\.id), ["settings", "language", "0", ".", "comma", "enter"], "number pad where iOS has no globe")
            expect(pad.map { $0.reduce(0) { $0 + $1.width } }, [4, 4, 4, 4], "number pad widths")
            expect(pad.last![1].alternates.last?.action == .nextKeyboard, true, "the way to the next keyboard on the number pad")
            expect(Array(rows(l, .symbols, bangla: bangla)[0...2]), ["1 2 3 4 5 6 7 8 9 0", "@ # ৳ % & - + ( ) /", "=\\< * \" ' : ; ! ? backspace"], "symbols")
            expect(Array(rows(l, .moreSymbols, bangla: bangla)[0...2]), ["1 2 3 4 5 6 7 8 9 0", "~ ` | • √ π ÷ × ° =", "?123 । ॥ { } [ ] \\ backspace"], "more symbols")
        }
        expect(rows(.phonetic, .symbols, bangla: false).last!, "ABC , \(last) . enter", "English symbols, last row")
        let phonetic = Layouts.make(.init(), fixed: nil).rows
        expect(phonetic[0].map(\.hint).joined(), "1234567890", "signs in the corners, top row")
        expect((phonetic[1] + phonetic[2]).map(\.hint).joined(), "@#৳%&-+()*\"':;!?", "signs in the corners")
        expect(phonetic[3].map(\.width), [1.25, 1, 1, 3.25, 1, 1, 1.5], "widths of the last row")
        expect(rows(.phonetic).last!, "?123 , \(last) । enter", "Phonetic, last row")
        expect(rows(.phonetic, bangla: false).last!, "?123 , \(last) . enter", "English, last row")
        expect(probhat[0], "১ ২ ৩ ৪ ৫ ৬ ৭ ৮ ৯ ০", "Probhat, digits")
        expect(probhat[1], "দ ূ ী র ট এ ু ি ও প", "Probhat, first letters")
        expect(probhat[2], "া স ড ত গ হ জ ক ল ে ো", "Probhat, middle")
        expect(probhat[3], "shift \u{09DF} শ চ আ ব ন ম ্ backspace", "Probhat, third")
        expect(probhat[4], "?123 , \(last) । enter", "Probhat, last")
        expect(jatiya[1], "ঙ য ড প ট চ জ হ গ ড়", "Jatiya, first letters")
        expect(jatiya[2], "ৃ ু ি ব ্ া ক ত দ", "Jatiya, middle")
        expect(jatiya[3], "shift ঁ ো ে র ন স ম backspace", "Jatiya, third")
        expect(jatiya[4], "?123 , \(last) . enter", "Jatiya, last")
        expect(rows(.jatiya, .symbols), ["1 2 3 4 5 6 7 8 9 0", "@ # ৳ % & - + ( ) /", "=\\< * \" ' : ; ! ? backspace", "কখগ , \(last) . enter"], "symbols")
        expect(rows(.phonetic, .moreSymbols)[1...2].joined(separator: " "), "~ ` | • √ π ÷ × ° = ?123 । ॥ { } [ ] \\ backspace", "more symbols")
    }

    test("Phonetic's comma key offers the marks of a word") {
        let e = Engine()
        e.apply(KeyboardSettings())
        let comma = Layouts.make(.init(), fixed: nil).rows.last!.first { $0.id == "comma" }!
        for (i, want) in ["কঁ", "কঃ", "ক্\u{200C}"].enumerated() {
            _ = e.key("k")
            var step: Step?
            switch comma.alternates[i].action {
            case .engine(let c): step = e.key(c)
            case .engineKeys(let s): for c in s.unicodeScalars { step = e.key(c) }
            default: break
            }
            expect(step?.preedit ?? "", want, "mark \(i)")
            _ = e.cancel()
        }
    }

    test("a phone reaches every sign of Probhat and Jatiya") {
        for l in [BanglaLayout.probhat, .jatiya] {
            let f = labels(src, l)!
            var reach = Set<String>()
            for shift in [false, true] { for page in [Page.letters, .symbols, .moreSymbols] {
                for k in Layouts.make(.init(page: page, layout: l, shift: shift), fixed: f).rows.joined() {
                    reach.insert(k.label)
                    k.alternates.forEach { reach.insert($0.label) }
                }
            } }
            var missing: [String] = []
            for lv in f.keys.values { for s in [lv.normal, lv.shift, lv.altgr, lv.shiftAltgr].compactMap({ $0 }) where !reach.contains(Layouts.display(s)) {
                if s.unicodeScalars.contains(where: { (0x0980...0x09FF).contains($0.value) || $0.value > 0x2000 }) { missing.append(s) }
            } }
            print("        \(l): not on a phone (only on the wide layout): \(missing.sorted().joined(separator: " "))")
            // The old currency numerators, ganda and isshar sit on AltGr + digits; everything words need must be here.
            expect(missing.filter { !"৴৵৶৷৸৹৺৲".contains($0) }, [], "\(l)")
        }
    }
}
