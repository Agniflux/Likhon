// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// Puts what the engine says into the text field, and lets go of the word the moment the field no longer holds it at
// the cursor. The word being typed exists twice, in the engine and in the field: every rule here keeps the two equal,
// so that nothing is lost, typed twice, or put in the wrong place.

import Foundation

/// The text field, as much of it as a keyboard may touch.
protocol TextTarget: AnyObject {
    /// Text around the cursor; nil when the app does not say.
    var before: String? { get }
    var after: String? { get }
    var hasText: Bool { get }
    func insert(_ text: String)
    func deleteBackward()
    /// Shows `text` underlined at the cursor, in place of what was underlined before.
    func setMarked(_ text: String)
    /// The underlined text becomes ordinary text.
    func unmark()
    func moveCursor(by characters: Int)
}

final class Typist {
    let engine: Engine
    weak var target: TextTarget?
    /// The word as the field shows it now; empty between words.
    private(set) var word = ""
    /// The word was begun against other letters (the middle of a word, or after a sign typed directly). The engine
    /// knows only a part of it: nothing is suggested, corrected or learned.
    private var fragment = false
    private var underline = true
    /// The text around the cursor when the word began. iOS leaves underlined text out of what it reports before the
    /// cursor, though an app may include it: while either is there, the word is still ours.
    private var around = (before: "", after: "")
    private var sawText = false
    /// When we last changed the field. What it reports right after may still be from before that change.
    var lastEdit = Date.distantPast
    static let echo = 0.25
    /// Asks to be called again (`fieldChanged`) once the echo is over: the field looked wrong, but too early to tell.
    var askAgain: (() -> Void)?
    /// Our own change is going on: what the field reports meanwhile is not news.
    private var busy = false

    init(engine: Engine) { self.engine = engine }

    /// The suggestions to show, and which of them Space types.
    var rows: [String] { word.isEmpty || fragment ? [] : engine.rows }
    var selected: Int { engine.selected }

    func apply(_ settings: KeyboardSettings) {
        finish()
        engine.apply(settings)
        underline = settings.underline
    }

    /// A private field: nothing is suggested, corrected or learned.
    func setPrivate(_ on: Bool) {
        finish()
        engine.setPrivate(on)
    }

    // MARK: Keys

    /// A key the engine decides about.
    func key(_ c: Unicode.Scalar) {
        settle()
        if c == " " && (word.isEmpty || fragment) { return text(" ") }
        if word.isEmpty { fragment = touchesLetters() }
        show(engine.key(c))
    }

    /// Exactly this text, whatever the engine would make of it.
    func text(_ s: String) {
        settle()
        finish()
        edit { $0.insert(s) }
    }

    func backspace() {
        settle()
        let step = engine.backspace()
        if step.used { show(step) } else { edit { $0.deleteBackward() } }
    }

    /// Backspace held for long: back to the start of the word before the cursor.
    func deleteWord() {
        settle()
        finish()
        guard let before = target?.before, !before.isEmpty else { return edit { $0.deleteBackward() } }
        let word = before.reversed().drop { $0.isWhitespace }.prefix { !$0.isWhitespace }.count
        let spaces = before.reversed().prefix { $0.isWhitespace }.count
        delete(downTo: String(before.dropLast(word + spaces)))
    }

    /// A tapped suggestion. It counts only while the row still says that word and the field still holds the one it
    /// was offered for.
    func pick(_ row: Int, _ shown: String) {
        settle()
        guard rows.indices.contains(row), rows[row] == shown else { return }
        show(engine.pick(row))
    }

    func moveCursor(by characters: Int) {
        finish()
        edit { $0.moveCursor(by: characters) }
    }

    /// Ends the word as it is shown.
    func finish() {
        guard !word.isEmpty else { return _ = engine.cancel() }
        show(engine.reset())
    }

    /// The field or the cursor changed, by someone else's hand or as an echo of ours.
    func fieldChanged() { if !busy { settle() } }

    // MARK: Keeping the engine and the field equal

    /// When the field does not hold the word at the cursor any more, the word is over: what is in the field stays
    /// exactly as it is, and the engine forgets it.
    private func settle() {
        guard !word.isEmpty, !holdsWord() else { return }
        if Date().timeIntervalSince(lastEdit) < Self.echo { askAgain?(); return }
        word = ""
        _ = engine.cancel()
        if underline { edit { $0.unmark() } }
    }

    private func holdsWord() -> Bool {
        guard let t = target else { return true }
        let before = t.before, after = t.after
        if before == nil && after == nil {
            // An empty field, underlined text only, or an app that does not say. Only the first has lost the word:
            // a message that was sent, a search box that was cleared.
            if t.hasText { sawText = true } else if sawText { return false }
            return around.before.isEmpty && around.after.isEmpty || !t.hasText
        }
        sawText = true
        /// The same place in a text, although iOS may hand out more or less of a long one each time.
        func same(_ a: String, _ b: String, _ end: (String) -> Substring) -> Bool {
            a == b || (min(a.count, b.count) >= 20 && end(a) == end(b))
        }
        let b = before ?? "", last: (String) -> Substring = { $0.suffix(20) }, first: (String) -> Substring = { $0.prefix(20) }
        return same(after ?? "", around.after, first) && (same(b, around.before + word, last) || (underline && same(b, around.before, last)))
    }

    private func touchesLetters() -> Bool {
        func bangla(_ u: Unicode.Scalar?) -> Bool {
            guard let u = u else { return false }
            return (0x0980...0x09E3).contains(u.value) || u.value == 0x200C || u.value == 0x200D
        }
        return bangla(target?.before?.unicodeScalars.last) || bangla(target?.after?.unicodeScalars.first)
    }

    private func edit(_ change: (TextTarget) -> Void) {
        guard let t = target else { return }
        let outer = busy
        busy = true
        change(t)
        busy = outer
        lastEdit = Date()
    }

    private func show(_ step: Step) {
        let old = word
        word = step.preedit
        if old.isEmpty {
            around = (target?.before ?? "", target?.after ?? "")
            sawText = false
        }
        around.before += step.commit
        edit { t in
            if underline {
                // Inserting takes the place of the underlined word and is final at once. `unmark` is not: iOS ends the
                // underlining late, and a word begun in the same step would overwrite the finished one.
                if !step.commit.isEmpty { t.insert(step.commit) }
                if !step.preedit.isEmpty { t.setMarked(step.preedit) } else if step.commit.isEmpty && !old.isEmpty { t.setMarked(""); t.unmark() }
            } else {
                replace(old, with: step.commit + step.preedit, t)
            }
        }
    }

    /// Without marked text: the word is ordinary text, so only its changed end is taken out and typed again.
    private func replace(_ old: String, with new: String, _ t: TextTarget) {
        let same = zip(old, new).prefix { $0 == $1 }.count
        if same < old.count, let before = t.before, before.hasSuffix(old) {
            delete(downTo: String(before.dropLast(old.count - same)))
        } else {
            for _ in 0..<(old.count - same) { t.deleteBackward() }
        }
        let rest = String(new.dropFirst(same))
        if !rest.isEmpty { t.insert(rest) }
    }

    /// Deletes until the text before the cursor is `kept`. An app may take a whole letter or one sign of it at a time,
    /// so the text decides when to stop, not a count.
    private func delete(downTo kept: String) {
        edit { t in
            var length = t.before?.unicodeScalars.count ?? 0
            let want = kept.unicodeScalars.count
            while length > want {
                t.deleteBackward()
                let now = t.before?.unicodeScalars.count ?? 0
                if now >= length { break }
                length = now
            }
            // It took more than it should: put the difference back.
            if length < want, let b = t.before, kept.hasPrefix(b) { t.insert(String(String.UnicodeScalarView(kept.unicodeScalars.dropFirst(length)))) }
        }
    }
}
