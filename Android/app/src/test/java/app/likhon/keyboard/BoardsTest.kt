// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BoardsTest {
    private fun board(layout: String, tablet: Boolean, shift: Boolean = false, page: Page = Page.LETTERS) = Repo.boards.build(BoardState(layout, page, shift, tablet))

    /** What a key or a choice puts into an empty text box. */
    private fun result(layout: String, action: Action): String {
        val b = Bench(layout, dictionary = false)
        when (action) {
            is Action.Type -> b.typing.type(action.keys)
            is Action.Text -> b.typing.text(action.text)
            else -> return ""
        }
        return b.answer().text
    }

    private val vowels = "ািীুূৃেৈোৌ".zip("আইঈউঊঋএঐওঔ").toMap()

    @Test fun `every fixed key types its label`() {
        for (layout in listOf("probhat", "jatiya")) for (tablet in listOf(false, true)) for (shift in listOf(false, true)) {
            for (key in board(layout, tablet, shift).rows.flatMap { it.keys }.filter { !it.special && it.action != Action.Space }) {
                // In an empty text box a vowel sign gives the full vowel: the engine's rule.
                val want = key.label.map { vowels[it] ?: it }.joinToString("").replace("ZWNJ", Boards.ZWNJ).replace("ZWJ", Boards.ZWJ)
                assertEquals("$layout tablet=$tablet shift=$shift ${key.label}", want, result(layout, key.action))
            }
        }
    }

    @Test fun `every Bangla letter of a fixed layout is on the phone`() {
        for (layout in listOf("probhat", "jatiya")) {
            val boards = listOf(board(layout, false), board(layout, false, shift = true), board(layout, false, page = Page.SYMBOLS), board(layout, false, page = Page.MORE_SYMBOLS))
            val keys = boards.flatMap { it.rows }.flatMap { r -> r.keys }
            val there = keys.flatMap { k -> listOf(k.label) + k.choices.map { it.label } }.toSet()
            val all = Repo.layout(layout).keys.values.flatMap { listOf(it.normal, it.shift, it.altgr, it.shiftAltgr) }.filterNotNull().filter { Boards.isBangla(it[0]) }.toSet()
            // Left out on purpose until the engine has AltGr (README.md): the nukta, and Assamese ra and wa.
            assertEquals(layout, emptySet<String>(), all - there - setOf("\u09BC", "ৰ", "ৱ"))
        }
    }

    @Test fun `a tablet has every key of a full keyboard for the fixed layouts`() {
        for (layout in listOf("probhat", "jatiya")) {
            val typed = board(layout, true).rows.flatMap { it.keys }.mapNotNull { (it.action as? Action.Type)?.keys }.toSet()
            assertEquals("`1234567890-=qwertyuiop[]\\asdfghjkl;'zxcvbnm,./".map { "$it" }.toSet(), typed)
        }
    }

    @Test fun `held letters give the signs in their corners, the same on phones and tablets`() {
        for (tablet in listOf(false, true)) for ((layout, taka) in listOf("phonetic" to "৳", "english" to "$")) {
            val keys = board(layout, tablet).rows.flatMap { it.keys }.filter { it.label.length == 1 && it.label[0] in "asdfghjklzxcvbnm" }
            assertEquals("@#$taka%&-+()*\"':;!?", keys.joinToString("") { it.hint })
            for (k in keys) assertEquals(Action.Text(k.hint), k.choices.first().action)
        }
    }

    @Test fun `every board has the keys nobody can do without`() {
        for (layout in Boards.NAMES.keys) for (tablet in listOf(false, true)) for (page in listOf(Page.LETTERS, Page.SYMBOLS, Page.MORE_SYMBOLS)) {
            val b = board(layout, tablet, page = page)
            val actions = b.rows.flatMap { it.keys }.map { it.action }
            for (a in listOf(Action.Backspace, Action.Enter, Action.Space, Action.Language, Action.Settings)) assertTrue("$layout $page $a", a in actions)
            assertEquals("the gear is second from the left in the bottom row", Action.Settings, b.rows.last().keys[1].action)
            assertTrue(b.rows.all { r -> r.keys.isNotEmpty() && r.units < 16 })
            assertTrue(b.rows.flatMap { it.keys }.all { it.label.isNotEmpty() || it.icon != 0 })
        }
    }

    @Test fun `phonetic marks go into the word`() {
        val stop = board("phonetic", false).rows.last().keys.first { it.action == Action.Type(".") }
        val got = stop.choices.mapNotNull { it.action as? Action.Type }.map { a -> Bench(dictionary = false).type("k").also { it.typing.type(a.keys) }.text }
        assertEquals(listOf("কঃ", "কঁ", "ক্" + Boards.ZWNJ), got)
    }

    @Test fun `digits follow the setting, with the other kind on a long press`() {
        for ((bangla, first, second) in listOf(Triple(false, "1", "১"), Triple(true, "১", "1"))) {
            val key = Repo.boards.build(BoardState("phonetic", Page.SYMBOLS, banglaDigits = bangla)).rows[0].keys[0]
            assertEquals(first, key.label)
            assertEquals(second, key.choices.single().label)
        }
        assertEquals("1", Repo.boards.build(BoardState("english", Page.SYMBOLS, banglaDigits = true)).rows[0].keys[0].label)
    }
}
