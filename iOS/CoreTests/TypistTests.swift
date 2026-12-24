// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.

import Foundation

/// A text field in memory that treats marked text as UIKit does.
final class FakeField: TextTarget {
    enum Delete { case scalar, letter }
    var left: String, right: String
    var marked = ""
    var deletes = Delete.letter
    var silent = false
    /// iOS 18 and 26 leave marked text out of the text they report before the cursor (seen in the simulators).
    var hidesMarked = true
    init(_ left: String = "", _ right: String = "") { self.left = left; self.right = right }

    var all: String { left + marked + "|" + right }
    var before: String? { let s = left + (hidesMarked ? "" : marked); return silent || s.isEmpty ? nil : s }
    var after: String? { silent || right.isEmpty ? nil : right }
    var hasText: Bool { !(left + marked + right).isEmpty }
    func insert(_ text: String) { left += text; marked = ""; unmarking = "" }
    func deleteBackward() {
        if !marked.isEmpty { left += marked; marked = "" }
        if left.isEmpty { return }
        if deletes == .letter { left.removeLast() } else { left.unicodeScalars.removeLast() }
    }
    /// iOS ends the underlining only after the call returns to it: text marked in the same step takes the place of the
    /// text just unmarked (seen in the simulator). `settled` is that return.
    private var unmarking = ""
    func setMarked(_ text: String) {
        if left.hasSuffix(unmarking) { left = String(left.unicodeScalars.dropLast(unmarking.unicodeScalars.count)) }
        unmarking = ""
        marked = text
    }
    func unmark() { left += marked; unmarking = marked; marked = "" }
    func settled() { unmarking = "" }
    func moveCursor(by n: Int) {
        unmark()
        if n < 0 { let k = min(-n, left.count); right = String(left.suffix(k)) + right; left = String(left.dropLast(k)) } else {
            let k = min(n, right.count); left += right.prefix(k); right = String(right.dropFirst(k)) }
    }
    /// The person taps elsewhere. For marked text this is an app that ends the marking and says so; iOS's own fields do
    /// neither, which no keyboard can notice (KeyboardSettings.underline).
    func tap(at n: Int) { unmark(); settled(); let all = left + right; left = String(all.prefix(n)); right = String(all.dropFirst(n)) }
}

func typistTests(_ src: String) {
    let engine = Engine()
    let words = FileManager.default.temporaryDirectory.appendingPathComponent("likhon-core-tests-\(ProcessInfo.processInfo.processIdentifier).sqlite").path
    func clean() { for s in ["", "-wal", "-shm"] { try? FileManager.default.removeItem(atPath: words + s) } }
    defer { clean() }
    expect(engine.loadDictionary("\(src)/assets/dict/mpl/words.full.sqlite"), true, "dictionary")

    /// Runs once with the word underlined and twice as plain text, on fields that delete by letter and by sign.
    func everyWay(_ name: String, _ body: (Typist, FakeField, (String) -> Void) -> Void, left: String = "", right: String = "", _ settings: KeyboardSettings = .init()) {
        for (way, underline, d, hides) in [("underlined", true, FakeField.Delete.letter, true), ("underlined, reported", true, .letter, false),
                                          ("plain, by letter", false, .letter, true), ("plain, by sign", false, .scalar, true)] {
            test("\(name) (\(way))") {
                let f = FakeField(left, right), t = Typist(engine: engine)
                f.deletes = d
                f.hidesMarked = hides
                t.target = f
                var s = settings
                s.underline = underline
                t.apply(s)
                t.setPrivate(false)
                // Every key is followed by the field's own report of it, as in iOS; later keys come after the echo.
                body(t, f) { for u in $0.unicodeScalars { t.key(u); f.settled(); t.fieldChanged(); t.lastEdit = .distantPast; t.fieldChanged() } }
            }
        }
    }

    everyWay("ami, bangladesh", { t, f, type in
        type("ami "); expect(f.all, "আমি |", "ami ")
        type("bangladesh "); expect(f.all, "আমি বাংলাদেশ |", "bangladesh ")
    })
    everyWay("the word shows while it is typed", { t, f, type in
        type("ban"); expect(f.all, "বান|", "ban")
        type("gla"); expect(f.all, "বাংলা|", "bangla"); expect(t.word, "বাংলা", "word")
    })
    everyWay("a suggestion is typed once", { t, f, type in
        type("ami bangla")
        let i = t.rows.count - 1, w = t.rows[i]
        t.pick(i, w); expect(f.all, "আমি \(w) |", "pick")
        t.pick(i, w); expect(f.all, "আমি \(w) |", "a second tap on a row that is gone")
    })
    everyWay("a suggestion is refused when the text is no longer there", { t, f, type in
        type("bangla")
        let w = t.rows[0]
        f.unmark(); f.left = "x"; t.lastEdit = .distantPast
        t.pick(0, w); expect(f.all, "x|", "text replaced by the app")
    })
    everyWay("backspace inside the word being typed", { t, f, type in
        type("banglaa"); t.backspace(); expect(f.all, "বাংলা|", "one key back")
        for _ in 0..<6 { t.backspace() }
        expect(f.all, "|", "all of it"); expect(t.word, "", "word")
        type("ami "); expect(f.all, "আমি |", "and on")
    })
    everyWay("backspace in the middle of old text", { t, f, _ in t.backspace(); expect(f.all, f.deletes == .letter ? "|লা" : "ব|লা", "one off, as the app counts") }, left: "বা", right: "লা")
    everyWay("a tap elsewhere keeps the word once", { t, f, type in
        type("ami tumi"); f.tap(at: 1); t.fieldChanged()
        expect(f.all.replacingOccurrences(of: "|", with: ""), "আমি তুমি", "text"); expect(t.word, "", "word")
        t.text("x"); expect(f.all.replacingOccurrences(of: "|", with: ""), "আxমি তুমি", "typing goes to the new place")
    })
    everyWay("a tap elsewhere that nobody reported", { t, f, type in
        type("ami tumi"); f.tap(at: 0); type("ar ")
        expect(f.all.replacingOccurrences(of: "|", with: "").hasSuffix("আমি তুমি"), true, f.all)
    })
    everyWay("a tap right before the word being typed", { t, f, type in
        type("ami tumi"); f.tap(at: 4); t.fieldChanged(); expect(t.word, "", "still holding the word")
    })
    everyWay("a message sent before the word ended", { t, f, type in
        type("ami"); f.unmark(); f.settled(); f.left = ""; t.fieldChanged(); type("tumi "); expect(f.all, "তুমি |", "the sent word came back")
    })
    everyWay("a late report of the last key is not a moved cursor", { t, f, _ in
        for u in "tumi".unicodeScalars { t.key(u); let l = f.left; f.left = l + "?"; t.fieldChanged(); f.left = l }
        expect(f.all, "আমি তুমি|", "text"); expect(t.word, "তুমি", "word")
    }, left: "আমি ")
    everyWay("the space bar slide ends the word first", { t, f, type in
        type("ami"); t.finish(); t.moveCursor(by: -1); expect(f.all.replacingOccurrences(of: "|", with: ""), "আমি", "text")
    })
    everyWay("the middle of a word gets no suggestion or correction", { t, f, type in
        type("r"); expect(t.rows, [], "rows"); type(" "); expect(f.all, "বার |লা", "as typed")
    }, left: "বা", right: "লা")
    everyWay("full stops", { t, f, type in
        type("ami."); expect(f.all, "আমি।|", "dari"); type("."); expect(f.all, "আমি.|", "two make a full stop")
        t.text("\n"); type("tumi. "); expect(f.all, "আমি.\nতুমি। |", "dari and space")
    })
    everyWay("text typed directly ends the word", { t, f, type in
        type("ami"); t.text(","); t.text("\n"); expect(f.all, "আমি,\n|", "comma, Return")
    })
    everyWay("held backspace takes words", { t, f, type in
        type("ami tumi "); t.deleteWord(); expect(f.all, "আমি |", "one"); t.deleteWord(); expect(f.all, "|", "two"); t.deleteWord(); expect(f.all, "|", "none left")
    })
    everyWay("an app that does not say what is before the cursor", { t, f, type in
        // Plain typing into such an app is a guess when it also deletes sign by sign: nothing tells how much went.
        if f.deletes == .scalar { return }
        f.silent = true
        type("ami"); t.backspace(); type("i "); f.silent = false; expect(f.all, "আমি |", "text")
    })
    var probhat = KeyboardSettings(), jatiya = KeyboardSettings()
    probhat.layout = .probhat
    jatiya.layout = .jatiya
    everyWay("Probhat", { t, f, type in type("ami"); expect(t.rows, [], "rows"); type(" kl/a "); expect(f.all, "আমি কলআ |", "a, m, i; hasant and aa") }, probhat)
    everyWay("Jatiya", { t, f, type in type("hmd "); expect(f.all, "আমি |", "h, m, d") }, jatiya)

    test("learned words: only from ordinary fields, only when on, gone when forgotten") {
        let word = "ঝঞঝঞঝঞ"  // not in any dictionary
        let keys = "jhNGjhNGjhNG"
        clean()
        expect(engine.openUserData(words), true, "opened")
        func offered() -> Bool {
            let f = FakeField(), t = Typist(engine: engine)
            t.target = f; t.apply(.init()); t.setPrivate(false)
            for u in keys.dropLast(4).unicodeScalars { t.key(u) }
            return t.rows.contains(learned)
        }
        var learned = word
        func type(_ s: KeyboardSettings, secret: Bool, left: String = "") {
            let f = FakeField(left), t = Typist(engine: engine)
            t.target = f; t.apply(s); t.setPrivate(secret)
            for u in keys.unicodeScalars { t.key(u) }
            if secret { expect(t.rows, [], "rows in a private field") }
            learned = t.word
            t.key(" ")
        }
        type(.init(), secret: true); expect(offered(), false, "a private field taught it")
        var off = KeyboardSettings(); off.learn = false
        type(off, secret: false); expect(offered(), false, "learned while off")
        type(.init(), secret: false, left: "ক"); expect(offered(), false, "half a word was learned")
        type(.init(), secret: false); expect(offered(), true, "not learned in an ordinary field (\(learned))")
        engine.closeUserData()
        clean()
        expect(engine.openUserData(words), true, "opened again"); expect(offered(), false, "still known after forgetting")
        engine.closeUserData()
    }

    test("settings survive saving, and the engine reads them") {
        let store = UserDefaults(suiteName: "likhon-core-tests")!
        store.removePersistentDomain(forName: "likhon-core-tests")
        expect(KeyboardSettings(from: store), KeyboardSettings(), "defaults")
        var s = KeyboardSettings()
        s.layout = .jatiya; s.banglaDigits = true; s.dari = false; s.underline = false; s.bangla = false; s.learn = false
        s.save(to: store)
        expect(KeyboardSettings(from: store), s, "saved")
        store.removePersistentDomain(forName: "likhon-core-tests")
        s.layout = .phonetic
        let f = FakeField(), t = Typist(engine: engine)
        t.target = f; t.apply(s)
        for u in "ami.".unicodeScalars { t.key(u) }
        expect(f.all, "আমি.|", "dari off")
    }
}
