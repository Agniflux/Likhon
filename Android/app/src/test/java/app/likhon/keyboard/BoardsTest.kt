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

    private fun Key.shown() = when (action) {
        Action.Shift -> "Shift"
        Action.Backspace -> "Backspace"
        Action.Enter -> "Return"
        Action.Settings -> "gear"
        Action.Language -> "অ/A"
        Action.Space -> "space"
        Action.Hide -> "hide"
        else -> label
    }

    /** The table in .github/plans/phones-look.md, which the iPhone and iPad build is checked against too. */
    @Test fun `the rows of a phone are the ones in the plan`() {
        val fixedDigits = "১ ২ ৩ ৪ ৫ ৬ ৭ ৮ ৯ ০"
        val latin = listOf("q w e r t y u i o p", "a s d f g h j k l", "Shift z x c v b n m Backspace")
        val want = mapOf(
            "phonetic" to latin + "?123 , অ/A space gear । Return",
            "english" to latin + "?123 , অ/A space gear . Return",
            "probhat" to listOf(fixedDigits, "দ ূ ী র ট এ ু ি ও প", "া স ড ত গ হ জ ক ল ে ো", "Shift য় শ চ আ ব ন ম ্ Backspace", "?123 , অ/A space gear । Return"),
            "jatiya" to listOf(fixedDigits, "ঙ য ড প ট চ জ হ গ ড়", "ৃ ু ি ব ্ া ক ত দ", "Shift ঁ ো ে র ন স ম Backspace", "?123 , অ/A space gear . Return"),
        )
        for ((layout, rows) in want) {
            // One letter can be written as one character or as two: compared by what it is, not by how it is stored.
            fun same(t: String) = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD)
            assertEquals(layout, rows.map(::same), board(layout, false).rows.map { r -> same(r.keys.joinToString(" ") { it.shown() }) })
            val back = if (layout == "english") "ABC" else "কখগ"
            assertEquals(
                listOf("1 2 3 4 5 6 7 8 9 0", "@ # ৳ % & - + ( ) /", "=\\< * \" ' : ; ! ? Backspace", "$back , অ/A space gear . Return"),
                board(layout, false, page = Page.SYMBOLS).rows.map { r -> r.keys.joinToString(" ") { it.shown() } },
            )
            assertEquals(
                listOf("1 2 3 4 5 6 7 8 9 0", "~ ` | • √ π ÷ × ° =", "?123 । ॥ { } [ ] \\ Backspace", "$back , অ/A space gear . Return"),
                board(layout, false, page = Page.MORE_SYMBOLS).rows.map { r -> r.keys.joinToString(" ") { it.shown() } },
            )
        }
    }

    @Test fun `the widths of the bottom row are the ones in the plan`() {
        for (layout in Boards.NAMES.keys) for (page in listOf(Page.LETTERS, Page.SYMBOLS, Page.MORE_SYMBOLS)) {
            val b = board(layout, false, page = page)
            val got = b.rows.last().keys.map { it.width * 10 / b.units }
            listOf(1.25f, 1f, 1f, 3.25f, 1f, 1f, 1.5f).zip(got).forEach { (w, g) -> assertEquals("$layout $page $got", w, g, 0.01f) }
        }
    }

    @Test fun `the rows of a tablet are the ones of an iPad`() {
        for (layout in Boards.NAMES.keys) {
            val b = board(layout, true)
            assertEquals(if (layout == "probhat" || layout == "jatiya") 14.5f else 11.5f, b.units, 0.01f)
            for (row in b.rows) assertEquals("$layout ${row.keys.map { it.label }}", b.units, row.units, 0.01f)
            assertEquals("?123 অ/A space gear hide", b.rows.last().keys.joinToString(" ") { it.shown() })
        }
        assertEquals("Shift z x c v b n m , । ? Shift", board("phonetic", true).rows[3].keys.joinToString(" ") { it.shown() })
    }

    @Test fun `the sizes are the ones in the plan`() {
        fun fit(w: Int, h: Int, rows: Int = 4, tablet: Boolean = false) = Metrics.fitting(w, h, tablet, sideways = w > h && !tablet, rows, fixed = rows > 4)
        assertEquals(Metrics(54f, 44f, 5f, 7f, 24f, 7f), fit(411, 891))
        assertEquals(Metrics(47f, 44f, 5f, 7f, 24f, 7f), fit(320, 569))
        assertEquals(Metrics(39f, 34f, 5f, 5f, 21f, 6f), fit(891, 411))
        assertEquals(Metrics(58f, 48f, 7f, 7f, 24f, 8f, true), fit(800, 1280, 5, true))
        assertEquals(Metrics(68f, 50f, 8f, 8f, 26f, 8f, true), fit(1000, 1280, 5, true))
        // Five rows on a phone: the iPhone's own numbers.
        assertEquals(Metrics(47f, 44f, 5f, 7f, 21f, 7f), fit(411, 891, 5))
    }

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
            val last = b.rows.last().keys.map { it.action }
            assertEquals("the gear is just right of the space bar", last.indexOf(Action.Space) + 1, last.indexOf(Action.Settings))
            assertTrue(b.rows.all { r -> r.keys.isNotEmpty() && r.units <= b.units + 0.01f })
            assertEquals("the bottom row is full", b.units, b.rows.last().units, 0.01f)
            assertTrue(b.rows.flatMap { it.keys }.all { it.label.isNotEmpty() || it.icon != 0 })
        }
    }

    @Test fun `phonetic marks go into the word`() {
        val comma = board("phonetic", false).rows.last().keys.first { it.label == "," }
        val got = comma.choices.mapNotNull { it.action as? Action.Type }.map { a -> Bench(dictionary = false).type("k").also { it.typing.type(a.keys) }.text }
        assertEquals(listOf("কঁ", "কঃ", "ক্" + Boards.ZWNJ), got)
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
