// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.text.Editable
import android.text.Selection
import android.text.SpannableStringBuilder
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import org.robolectric.RuntimeEnvironment
import java.io.File

/** Ways in which real apps tell the keyboard about their text, other than Android's own text box does. */
enum class Habit {
    PLAIN,

    /** Tells the place from before the change first, then the new one. */
    OLD_PLACE_FIRST,

    /** Tells every step inside one change: the word taken out, then put back. */
    EVERY_STEP,

    /** Starts the input anew after every change. */
    RESTARTS,

    /** Counts places from somewhere else (rich text, a hidden prefix). */
    OTHER_COUNT,

    /** Says the old place again after the new one. */
    ECHO,

    /** Answers at once, in the middle of the change itself: a text box of Likhon's own on older Android. */
    AT_ONCE,

    /** The same, starting the input anew each time. */
    RESTARTS_AT_ONCE,

    /** Starts anew after every change, and what is typed before the keyboard knows of it is lost. */
    RESTARTS_AND_LOSES,
}

/** A text box in another app: Android's own editing code, whose answers arrive when [answer] is called. */
class Box(var dropsUnderline: Boolean = false, val habit: Habit = Habit.PLAIN, val tellsText: Boolean = true) {
    private class Answer(val start: Int, val end: Int, val composing: Int, val composingEnd: Int)

    private data class Told(val start: Int, val end: Int, val composing: Int, val composingEnd: Int)

    val text: Editable = SpannableStringBuilder()
    private val answers = ArrayDeque<Answer>()
    private var last = Told(0, 0, -1, -1)
    private var depth = 0
    var keysSent = 0

    /** Told at once, for the habits that do. */
    var keyboard: Typing? = null

    val connection = object : BaseInputConnection(View(RuntimeEnvironment.getApplication()), true) {
        override fun getEditable() = text
        override fun beginBatchEdit(): Boolean = true.also { if (depth == 0) deafStep = deaf; depth++ }
        override fun endBatchEdit(): Boolean = true.also { if (--depth == 0) { deafStep = false; report() } }
        override fun commitText(t: CharSequence, at: Int) = if (deaf || deafStep) true else super.commitText(t, at).also { report() }
        override fun setComposingText(t: CharSequence, at: Int) = if (deaf || deafStep) true else super.setComposingText(t, at).also { report() }
        override fun setComposingRegion(a: Int, b: Int) = if (deaf || deafStep) true else super.setComposingRegion(a, b).also { report() }
        override fun finishComposingText() = if (deaf || deafStep) true else super.finishComposingText().also { report() }
        override fun deleteSurroundingText(b: Int, a: Int) = if (deaf || deafStep) true else super.deleteSurroundingText(b, a).also { report() }
        override fun setSelection(a: Int, b: Int) = if (deaf || deafStep) true else super.setSelection(a, b).also { report() }
        override fun getTextBeforeCursor(n: Int, f: Int) = if (deaf || deafStep) null else super.getTextBeforeCursor(n, f)
        override fun getExtractedText(r: ExtractedTextRequest?, f: Int) = if (!tellsText || deaf || deafStep) null else ExtractedText().also {
            it.text = text
            it.selectionStart = Selection.getSelectionStart(text)
            it.selectionEnd = Selection.getSelectionEnd(text)
        }
        override fun sendKeyEvent(e: KeyEvent) = true.also { keysSent++ }
    }

    private val restarts get() = habit == Habit.RESTARTS || habit == Habit.RESTARTS_AT_ONCE || habit == Habit.RESTARTS_AND_LOSES

    /** The keyboard still talks to the text box as it was before it started anew: nobody listens. */
    private val deaf get() = habit == Habit.RESTARTS_AND_LOSES && answers.isNotEmpty() && depth == 0
    private var deafStep = false
    private val composing get() = BaseInputConnection.getComposingSpanStart(text)

    private fun report() {
        if (depth > 0) return
        if (restarts && last.start == Selection.getSelectionStart(text) && last.end == Selection.getSelectionEnd(text)) return
        val now = Told(Selection.getSelectionStart(text), Selection.getSelectionEnd(text), composing, BaseInputConnection.getComposingSpanEnd(text))
        if (now == last) return
        val old = last
        last = now
        fun tell(t: Told) = answers.addLast(Answer(t.start, t.end, t.composing, t.composingEnd))
        when (habit) {
            Habit.OLD_PLACE_FIRST -> { tell(old); tell(now) }
            Habit.EVERY_STEP -> { if (now.composing >= 0) tell(Told(now.composing, now.composing, -1, -1)); tell(now) }
            Habit.OTHER_COUNT -> tell(if (now.composing < 0) Told(now.start + 7, now.end + 7, -1, -1) else Told(now.start + 7, now.end + 7, now.composing + 7, now.composingEnd + 7))
            Habit.ECHO -> { tell(now); tell(old); tell(now) }
            else -> tell(now)
        }
        if (habit == Habit.AT_ONCE || habit == Habit.RESTARTS_AT_ONCE) keyboard?.let { answer(it) }
    }

    init {
        Selection.setSelection(text, 0)
    }

    /** Tells the keyboard about up to [n] changes. */
    fun answer(typing: Typing, n: Int = Int.MAX_VALUE) {
        var left = n
        while (left-- > 0 && answers.isNotEmpty()) {
            val a = answers.removeFirst()
            if (dropsUnderline) BaseInputConnection.removeComposingSpans(text)
            if (restarts) {
                // The app's own editing code forgets the underline when it starts anew.
                BaseInputConnection.removeComposingSpans(text)
                typing.restart(Selection.getSelectionStart(text), Selection.getSelectionEnd(text), false)
            } else {
                typing.selectionChanged(a.start, a.end, if (dropsUnderline) -1 else a.composing, if (dropsUnderline) -1 else a.composingEnd)
            }
        }
    }

    /** The person taps between two letters. */
    fun tap(at: Int, to: Int = at) {
        Selection.setSelection(text, at, to)
        report()
    }

    override fun toString() = text.toString()
}

/** The shipped files, straight from the repository. */
object Repo {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "Source/Cargo.toml").exists() }
    val dictionary = File(root, "Source/assets/dict/mpl/words.full.sqlite").path
    fun layout(id: String) = FixedLayout(File(root, "Source/assets/layouts/avro/$id.json").readText())
    val boards = Boards(listOf("probhat", "jatiya").associateWith(::layout))
}

/** A keyboard and a text box. [wait] answers are held back, as a busy app does. */
class Bench(layout: String = "phonetic", private val wait: Boolean = false, private val box: Box = Box(), user: File? = null, dictionary: Boolean = true, options: String = "") {
    var rows: List<String> = emptyList()
    var selected = 0
    private val engine = Engine().apply {
        check(applySettings("""{"layout": "$layout"$options}"""))
        if (dictionary) check(loadDictionary(Repo.dictionary))
        if (user != null) check(openUserData(user.path))
    }
    val typing = Typing(engine, { box.connection }, { r, s -> rows = r; selected = s })

    init {
        typing.use(layout == "english", Repo.boards.fixed(layout))
        typing.begin(0, 0, false)
        box.keyboard = typing
    }

    fun type(keys: String) = apply {
        for (k in keys) {
            when (k) {
                ' ' -> typing.space()
                '<' -> typing.backspace()
                else -> typing.type("$k")
            }
            if (!wait) answer()
        }
    }

    fun answer(n: Int = Int.MAX_VALUE) = apply { box.answer(typing, n) }
    fun tap(at: Int, to: Int = at) = apply {
        box.tap(at, to)
        answer()
    }

    val text get() = box.toString()
    val underlined get() = BaseInputConnection.getComposingSpanStart(box.text).let { if (it < 0) "" else box.text.substring(it, BaseInputConnection.getComposingSpanEnd(box.text)) }
}
