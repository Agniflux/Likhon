// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.icu.text.BreakIterator
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.style.UnderlineSpan
import android.view.KeyEvent
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection

/**
 * Carries what the engine says into the text box: the word being typed is underlined ("composing" text) until it ends.
 *
 * The text box belongs to another app and answers late, so this class keeps count of where the cursor should be. When
 * an app tells something else, the text itself decides: apps tell old places, half-done changes or their own counting,
 * and only when the word is no longer right before the cursor did someone move it. The word then ends as it stands, and
 * nothing is typed twice.
 *
 * Main thread only. Holds the word being typed and the last few before it in memory, and writes nothing anywhere.
 */
class Typing(
    private var engine: Engine,
    private val connection: () -> InputConnection?,
    /** The suggestion rows changed: the words, and which one Space would type. */
    private val showRows: (List<String>, Int) -> Unit,
) {
    /** English types straight into the text box, without the engine. */
    var english = false
        private set

    /** The layout file when a fixed layout is on. */
    private var fixed: FixedLayout? = null
    private var private = false

    /** The word being typed, as shown underlined in the text box. */
    private var word = ""

    /** Where [word] starts, and the selection as it will be once the text box has done everything it was told. -1: not known. */
    private var wordStart = -1
    private var start = -1
    private var end = -1

    /** Places the cursor was sent to that the text box has not confirmed yet, and when. */
    private val expected = ArrayDeque<Pair<Int, Long>>()
    private var rows: List<String> = emptyList()
    private var selected = 0

    /** A loaded engine waiting for the word to end. */
    private var next: Engine? = null

    val typing get() = word.isNotEmpty()

    /**
     * A change just sent to the text box, with the end of the text before and after it. Kept in memory for a second: an app
     * that starts its text box anew loses what is typed in that moment, and then it is done again.
     */
    private class Change(val before: String, val removed: String, var commit: String, var word: String, val after: String, val at: Long)

    private val changes = ArrayDeque<Change>()

    /** The end of the text before the cursor, as it will be. Null: not known, ask the app. */
    private var tail: String? = null

    /** What the app told while a step was being done, and how many steps are open. */
    private val told = ArrayDeque<() -> Unit>()
    private var steps = 0

    /**
     * One step: a key, a move, an answer. A text box in Likhon's own process can answer in the middle of the change that
     * caused it, before this class knows the new word: such an answer waits until the step is done.
     */
    private inline fun step(work: () -> Unit) {
        steps++
        try {
            work()
        } finally {
            if (steps == 1) while (told.isNotEmpty()) told.removeFirst()()
            steps--
        }
    }

    // ---- What is being typed into -------------------------------------------------------------------------------------

    /** A text box got the focus (or the app reset it), with its selection as the app gives it. */
    fun begin(selectionStart: Int, selectionEnd: Int, private: Boolean) {
        if (steps > 0) told.addLast { started(selectionStart, selectionEnd, private) } else step { started(selectionStart, selectionEnd, private) }
    }

    private fun started(selectionStart: Int, selectionEnd: Int, private: Boolean) {
        elsewhere()
        forget()
        expected.clear()
        start = selectionStart
        end = selectionEnd
        this.private = private
        engine.setPrivate(private)
    }

    /** The app started the same text box anew. Some do that after every letter: the word goes on if it is still there. */
    fun restart(selectionStart: Int, selectionEnd: Int, private: Boolean) {
        if (steps > 0) told.addLast { restarted(selectionStart, selectionEnd, private) } else step { restarted(selectionStart, selectionEnd, private) }
    }

    private fun restarted(selectionStart: Int, selectionEnd: Int, private: Boolean) {
        val ic = connection()
        if (ic != null && private == this.private && selectionStart == selectionEnd && doneAgain(ic)) return
        if (!typing || ic == null || private != this.private || selectionStart != selectionEnd || !wordIsThere(ic, unknown = false)) {
            return started(selectionStart, selectionEnd, private)
        }
        expected.clear()
        place(selectionStart)
        underline(ic)
    }

    /** English, or Bangla with the layout the engine's settings name. */
    fun use(english: Boolean, fixed: FixedLayout?) {
        finish()
        this.english = english
        this.fixed = fixed
    }

    /** New settings, for the engine in use. Ends the word. */
    fun applySettings(json: String) {
        finish()
        engine.applySettings(json)
    }

    /** Takes another engine (the one with the dictionary loaded) as soon as no word is being typed. */
    fun replaceEngine(engine: Engine) {
        next?.close()
        next = engine
        swap()
    }

    private fun swap() {
        val n = next ?: return
        if (typing) return
        next = null
        n.setPrivate(private)
        engine.close()
        engine = n
    }

    /** The text box is going away, or something else happens to the text: the word stays as it is. */
    fun finish() = step { finishNow() }

    private fun finishNow() {
        if (!typing) return
        connection()?.finishComposingText()
        changes.lastOrNull()?.let {
            it.commit += it.word
            it.word = ""
        }
        forget()
    }

    fun close() {
        engine.close()
        next?.close()
        next = null
    }

    private fun forget() {
        engine.reset()
        word = ""
        engine.setPrivate(private)
        show(emptyList(), 0)
        swap()
    }

    private fun show(rows: List<String>, selected: Int) {
        this.rows = rows
        this.selected = selected
        showRows(rows, selected)
    }

    // ---- Keys -----------------------------------------------------------------------------------------------------------

    /** Letter and punctuation keys: characters for the engine, or typed as they are in English. */
    fun type(keys: String) = step { typeNow(keys) }

    private fun typeNow(keys: String) {
        if (english) return insert(keys)
        for (ch in keys) key(ch)
    }

    fun space() = step { if (english) insert(" ") else key(' ') }

    private fun key(ch: Char) {
        val ic = connection() ?: return
        if (!typing && ch != ' ') startWord(ic, ch)
        if (ch == ' ' && typing && !correctionFits(ic)) {
            // The text is not what it was: no correction, only the space.
            finish()
            return insert(" ")
        }
        apply(ic, engine.key(ch))
    }

    /** Text a key shows, whatever the layout: symbols, digits, rare letters. */
    fun text(text: String) = step { textNow(text) }

    private fun textNow(text: String) {
        val ic = connection() ?: return
        if (typing) {
            // A letter goes on with the word; anything else ends it like a punctuation key.
            if (text[0].isBanglaLetter()) finish() else apply(ic, engine.end())
        }
        insert(text)
    }

    /** Before Enter does its work: the word ends with the selected suggestion, as Enter does everywhere in Likhon. */
    fun enter() = step { enterNow() }

    private fun enterNow() {
        val ic = connection() ?: return
        if (!typing) return
        if (!correctionFits(ic)) finish() else apply(ic, engine.accept())
    }

    fun newLine() = step { insert("\n") }

    /** Suggestion [row] was tapped; [shown] is the word the person saw. */
    fun pick(row: Int, shown: String) = step { pickNow(row, shown) }

    private fun pickNow(row: Int, shown: String) {
        val ic = connection() ?: return
        if (!typing || rows.getOrNull(row) != shown) return
        if (!wordIsThere(ic)) return finish()
        apply(ic, engine.pick(row))
    }

    fun backspace() = step { backspaceNow() }

    private fun backspaceNow() {
        val ic = connection() ?: return
        if (typing) {
            val step = engine.backspace()
            if (step.used) return apply(ic, step)
            finish()
        }
        if (start != end) {
            val at = minOf(start, end)
            elsewhere()
            ic.commitText("", 1)
            return moveTo(at)
        }
        elsewhere()
        val before = ic.getTextBeforeCursor(CONTEXT, 0)
        if (before.isNullOrEmpty()) {
            // Nothing known before the cursor: the app decides (a terminal, or the start of the text).
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
            return
        }
        val n = lastLength(before)
        ic.deleteSurroundingText(n, 0)
        if (start >= 0) moveTo(maxOf(0, start - n))
    }

    /** Sliding on the space bar: the cursor goes [letters] letters to the right, or to the left when negative. */
    fun moveCursor(letters: Int) = step { moveCursorNow(letters) }

    private fun moveCursorNow(letters: Int) {
        val ic = connection() ?: return
        finish()
        elsewhere()
        val right = letters > 0
        val from = cursor(ic) ?: if (right) maxOf(start, end) else minOf(start, end)
        val text = if (right) ic.getTextAfterCursor(CONTEXT, 0) else ic.getTextBeforeCursor(CONTEXT, 0)
        if (text == null || from < 0) {
            val code = if (right) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
            repeat(kotlin.math.abs(letters)) {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            }
            return
        }
        val breaks = BreakIterator.getCharacterInstance().apply { setText(text.toString()) }
        var at = if (right) breaks.first() else breaks.last()
        repeat(kotlin.math.abs(letters)) {
            val to = if (right) breaks.next() else breaks.previous()
            if (to != BreakIterator.DONE) at = to
        }
        val to = if (right) from + at else from - (text.length - at)
        if (to == start && to == end) return
        ic.setSelection(to, to)
        moveTo(to)
    }

    // ---- The text box answers -------------------------------------------------------------------------------------------

    /** The text box says where its selection is now, and where its underlined text is (-1: it has none). */
    fun selectionChanged(newStart: Int, newEnd: Int, composingStart: Int, composingEnd: Int) {
        if (steps > 0) told.addLast { changed(newStart, newEnd, composingStart, composingEnd) } else step { changed(newStart, newEnd, composingStart, composingEnd) }
    }

    private fun changed(newStart: Int, newEnd: Int, composingStart: Int, composingEnd: Int) {
        val old = SystemClock.uptimeMillis() - LATE
        while (expected.isNotEmpty() && expected.first().second < old) expected.removeFirst()
        if (newStart == newEnd && expected.any { it.first == newStart }) {
            // Places it went through are done. This one stays: the same place is told again when only the underline changed.
            while (expected.first().first != newStart) expected.removeFirst()
            // Everything is confirmed, but the app dropped the underline: mark the word again, or it would be typed twice.
            if (expected.size == 1 && typing && composingStart < 0) connection()?.let(::underline)
            return
        }
        if (newStart == start && newEnd == end) return
        if (typing && stillTyping(composingStart, composingEnd, newStart)) return
        val known = start >= 0
        elsewhere()
        expected.clear()
        start = newStart
        end = newEnd
        // The app had not said where the cursor was: this is the first time it does.
        if (!known) wordStart = newStart - word.length else finish()
    }

    /** The app told a place Likhon did not send the cursor to. True when the cursor is still at the end of the word. */
    private fun stillTyping(composingStart: Int, composingEnd: Int, told: Int): Boolean {
        val ic = connection() ?: return false
        if (!wordIsThere(ic, unknown = false) || !ic.getSelectedText(0).isNullOrEmpty()) return false
        val at = cursor(ic) ?: return true
        if (at == wordStart + word.length) return true
        // Somewhere else, after the same letters. The underline tells whether that is this word, or its twin.
        if (composingEnd >= 0 && composingEnd != told) return false
        if (told != at) return true // An old place: the newest one is still to come.
        expected.clear()
        place(at)
        if (composingStart < 0) underline(ic)
        return true
    }

    /** Marks the word before the cursor as the one being typed again, or the next letter would type it twice. */
    private fun underline(ic: InputConnection) {
        if (!wordIsThere(ic, unknown = false)) return
        val at = cursor(ic)
        if (at != null && at >= word.length) {
            place(at)
            ic.setComposingRegion(wordStart, at)
            return
        }
        // The app does not say where the cursor is, so no place is trusted: the word is taken out and put back.
        ic.beginBatchEdit()
        ic.finishComposingText()
        ic.deleteSurroundingText(word.length, 0)
        ic.setComposingText(underlined(word), 1)
        ic.endBatchEdit()
    }

    private fun underlined(text: String) = SpannableString(text).apply {
        setSpan(UnderlineSpan(), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE or Spanned.SPAN_COMPOSING)
    }

    /** The word ends at [at]. */
    private fun place(at: Int) {
        start = at
        end = at
        wordStart = at - word.length
    }

    /** Where the cursor really is, or null when the app does not say or something is selected. */
    private fun cursor(ic: InputConnection): Int? {
        val t = ic.getExtractedText(ExtractedTextRequest(), 0) ?: return null
        return if (t.selectionStart == t.selectionEnd && t.selectionStart >= 0) t.startOffset + t.selectionStart else null
    }

    // ---- Doing it ---------------------------------------------------------------------------------------------------------

    private fun apply(ic: InputConnection, step: Step) {
        val had = typing
        var at = if (had) wordStart else minOf(start, end)
        val known = at >= 0
        remember(ic, word, step.commit, step.preedit)
        ic.beginBatchEdit()
        if (step.commit.isNotEmpty()) {
            ic.commitText(step.commit, 1)
            at += step.commit.length
        }
        wordStart = if (known) at else -1
        if (step.preedit.isNotEmpty()) {
            ic.setComposingText(underlined(step.preedit), 1)
            at += step.preedit.length
        } else if (had && step.commit.isEmpty()) {
            ic.setComposingText("", 1)
            ic.finishComposingText()
        }
        ic.endBatchEdit()
        word = step.preedit
        if (word.isEmpty()) engine.setPrivate(private)
        if (known) moveTo(at)
        show(step.rows, step.selected)
        swap()
    }

    private fun insert(text: String) {
        val ic = connection() ?: return
        remember(ic, "", text, "")
        ic.commitText(text, 1)
        val at = minOf(start, end)
        if (at >= 0) moveTo(at + text.length)
    }

    /** The cursor is in another place now, or something was deleted: nothing before this is done again. */
    private fun elsewhere() {
        changes.clear()
        tail = null
    }

    private fun remember(ic: InputConnection, removed: String, commit: String, word: String) {
        if (removed.isEmpty() && start != end) return elsewhere()
        val before = tail ?: ic.getTextBeforeCursor(TAIL, 0)?.toString()
        if (before == null || !before.endsWith(removed)) return elsewhere()
        val after = (before.removeSuffix(removed) + commit + word).takeLast(TAIL)
        val now = SystemClock.uptimeMillis()
        while (changes.isNotEmpty() && changes.first().at < now - LATE) changes.removeFirst()
        changes.addLast(Change(before, removed, commit, word, after, now))
        tail = after
    }

    /** After the text box started anew: what it lost is typed again. False when it has everything, or is a different text. */
    private fun doneAgain(ic: InputConnection): Boolean {
        val last = changes.lastOrNull()?.takeIf { it.at >= SystemClock.uptimeMillis() - LATE && it.word == word } ?: return false
        val text = ic.getTextBeforeCursor(TAIL, 0)?.toString() ?: return false
        fun isAt(end: String) = if (end.isEmpty()) text.isEmpty() else text.endsWith(end)
        if (isAt(last.after)) return false
        val lost = changes.indexOfLast { isAt(it.before) }
        if (lost < 0) return false
        val first = changes[lost]
        val commit = changes.drop(lost).joinToString("") { it.commit }
        // The missing text stands right after the cursor: nothing was lost, the cursor was moved back over it.
        val missing = (commit + word).removePrefix(first.removed)
        if (missing.isEmpty() || ic.getTextAfterCursor(missing.length, 0)?.startsWith(missing) != false) return false
        ic.beginBatchEdit()
        ic.finishComposingText()
        if (first.removed.isNotEmpty()) ic.deleteSurroundingText(first.removed.length, 0)
        if (commit.isNotEmpty()) ic.commitText(commit, 1)
        if (word.isNotEmpty()) ic.setComposingText(underlined(word), 1)
        ic.endBatchEdit()
        // It keeps the time of the first one: a text box that refuses it is not asked for ever.
        changes.clear()
        changes.addLast(Change(first.before, first.removed, commit, word, last.after, first.at))
        expected.clear()
        val at = cursor(ic)
        if (at != null) place(at) else {
            start = -1
            end = -1
            wordStart = -1
        }
        return true
    }

    private fun moveTo(at: Int) {
        start = at
        end = at
        if (expected.lastOrNull()?.first != at) expected.addLast(at to SystemClock.uptimeMillis())
    }

    /** A new word: looks at the letter before the cursor, once. */
    private fun startWord(ic: InputConnection, ch: Char) {
        val before = ic.getTextBeforeCursor(1, 0)?.lastOrNull() ?: return
        if (!before.isBanglaLetter()) return
        // It joins letters already in the text, so it is only a part of a word: not corrected and not learned.
        engine.setPrivate(true)
        val f = fixed ?: return
        // A vowel sign typed right after a consonant that is already in the text belongs to it. The engine only knows
        // the word being typed, so that consonant is taken back into it.
        if (start != end || start < 1 || f.textFor(ch)?.singleOrNull() !in VOWEL_SIGNS || !before.isConsonant()) return
        val key = f.keyFor("$before") ?: return
        cursor(ic)?.let {
            start = it
            end = it
        }
        if (start < 1) return
        val step = engine.key(key)
        if (step.preedit != "$before" || !ic.setComposingRegion(start - 1, start)) {
            engine.reset()
            return
        }
        word = step.preedit
        wordStart = start - 1
    }

    /** True unless Space or Enter would correct the word and the word is no longer at the cursor. */
    private fun correctionFits(ic: InputConnection) = (rows.getOrNull(selected) ?: word) == word || wordIsThere(ic)

    /** The word is still right before the cursor; [unknown] when the app does not say. */
    private fun wordIsThere(ic: InputConnection, unknown: Boolean = true) = ic.getTextBeforeCursor(word.length, 0)?.toString()?.let { it == word } ?: unknown

    private companion object {
        const val CONTEXT = 64
        
        /** Longer than any word being typed. */
        const val TAIL = 100

        /** An answer from the text box that takes longer than this (ms) is not waited for. */
        const val LATE = 1000
        val VOWEL_SIGNS = "ািীুূৃেৈোৌ".toSet()

        fun Char.isBanglaLetter() = this in '\u0980'..'\u09FF' && (isLetter() || category == CharCategory.NON_SPACING_MARK || category == CharCategory.COMBINING_SPACING_MARK)
        fun Char.isConsonant() = this in '\u0995'..'\u09B9' || this == '\u09DC' || this == '\u09DD' || this == '\u09DF'

        /** How much one Backspace takes: one Bangla letter or sign, or a whole emoji. */
        fun lastLength(text: CharSequence): Int {
            val last = text.last()
            if (Boards.isBangla(last) || last == '\u200C' || last == '\u200D') return 1
            val letters = BreakIterator.getCharacterInstance().apply { setText(text.toString()) }
            letters.last()
            return text.length - letters.previous().coerceAtLeast(0)
        }
    }
}
