// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.text.Editable
import android.text.Selection
import android.text.SpannableStringBuilder
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import org.robolectric.RuntimeEnvironment
import java.io.File

/** A text box in another app: Android's own editing code, whose answers arrive when [answer] is called. */
class Box(var dropsUnderline: Boolean = false) {
    private class Answer(val start: Int, val end: Int, val composing: Int)

    val text: Editable = SpannableStringBuilder()
    private val answers = ArrayDeque<Answer>()
    private var last = Triple(0, 0, -1)
    private var depth = 0
    var keysSent = 0

    val connection = object : BaseInputConnection(View(RuntimeEnvironment.getApplication()), true) {
        override fun getEditable() = text
        override fun beginBatchEdit(): Boolean = true.also { depth++ }
        override fun endBatchEdit(): Boolean = true.also { if (--depth == 0) report() }
        override fun commitText(t: CharSequence, at: Int) = super.commitText(t, at).also { report() }
        override fun setComposingText(t: CharSequence, at: Int) = super.setComposingText(t, at).also { report() }
        override fun setComposingRegion(a: Int, b: Int) = super.setComposingRegion(a, b).also { report() }
        override fun finishComposingText() = super.finishComposingText().also { report() }
        override fun deleteSurroundingText(b: Int, a: Int) = super.deleteSurroundingText(b, a).also { report() }
        override fun setSelection(a: Int, b: Int) = super.setSelection(a, b).also { report() }
        override fun sendKeyEvent(e: KeyEvent) = true.also { keysSent++ }
    }

    private val composing get() = BaseInputConnection.getComposingSpanStart(text)

    private fun report() {
        if (depth > 0) return
        val now = Triple(Selection.getSelectionStart(text), Selection.getSelectionEnd(text), composing)
        if (now == last) return
        last = now
        answers.addLast(Answer(now.first, now.second, now.third))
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
            typing.selectionChanged(a.start, a.end, if (dropsUnderline) -1 else a.composing)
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
