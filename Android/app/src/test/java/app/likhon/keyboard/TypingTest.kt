// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.random.Random

/** The real engine typing into a text box that answers late. */
@RunWith(RobolectricTestRunner::class)
class TypingTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun `the engine gives ami from Kotlin`() {
        Engine().use { e ->
            e.key('a')
            e.key('m')
            assertEquals("আমি", e.key('i').preedit)
            assertEquals("আমি ", e.key(' ').commit)
        }
    }

    @Test fun `words are underlined, then typed`() {
        val b = Bench().type("ami")
        assertEquals("আমি", b.text)
        assertEquals("আমি", b.underlined)
        b.type(" bangladesh ")
        assertEquals("আমি বাংলাদেশ ", b.text)
        assertEquals("", b.underlined)
    }

    @Test fun `a text box that answers late changes nothing`() {
        val keys = "amar sOnar bangla, ami tomay bhalobasi. "
        val want = Bench().type(keys).text
        assertTrue(want, want.startsWith("আমার সোনার বাংলা"))
        assertEquals(want, Bench(wait = true).type(keys).answer().text)
        // Answers trickle in while typing goes on.
        val b = Bench(wait = true)
        for ((i, k) in keys.withIndex()) {
            b.type("$k")
            if (i % 3 != 0) b.answer(1)
        }
        assertEquals(want, b.answer().text)
    }

    @Test fun `any mix of keys and late answers types the same text`() {
        for (layout in listOf("phonetic", "probhat", "jatiya")) for (seed in 0 until 40) {
            val r = Random(seed)
            val keys = String(CharArray(40) { "amibngldeshkrtoOTU  <<<.,/["[r.nextInt(27)] })
            val want = Bench(layout, dictionary = seed % 8 == 0).type(keys).text
            val late = Bench(layout, wait = true, dictionary = seed % 8 == 0)
            for (k in keys) {
                late.type("$k")
                late.answer(r.nextInt(3))
            }
            assertEquals("$layout $seed: $keys", want, late.answer().text)
        }
    }

    @Test fun `an app that drops the underline does not double the word`() {
        assertEquals("আমি বাংলাদেশ ", Bench(box = Box(dropsUnderline = true)).type("ami bangladesh ").text)
    }

    @Test fun `apps with other habits get the same text`() {
        for (habit in Habit.entries) for (wait in listOf(false, true)) for (tells in listOf(false, true)) {
            fun bench() = Bench(box = Box(habit = habit, tellsText = tells), wait = wait)
            assertEquals("$habit wait=$wait", "আমি", bench().type("ami").answer().text)
            assertEquals("$habit wait=$wait", "আমি বাংলাদেশ। ", bench().type("ami banglaa<desh. ").answer().text)
        }
        for (habit in Habit.entries) for (seed in 0 until 120) {
            val r = Random(seed)
            // A deletion with no word being typed cannot be told apart from one the app refused.
            val some = if (habit == Habit.RESTARTS_AND_LOSES) "amibngldeshkrtoOTU  .,/" else "amibngldeshkrtoOTU  <.,/"
            val keys = String(CharArray(30) { some[r.nextInt(some.length)] })
            val late = Bench(box = Box(habit = habit, tellsText = seed % 2 == 0), wait = true, dictionary = false)
            for (k in keys) {
                late.type("$k")
                late.answer(r.nextInt(4))
            }
            assertEquals("$habit $seed: $keys", Bench(dictionary = false).type(keys).text, late.answer().text)
        }
    }

    @Test fun `English is not lost either when the app starts anew`() {
        for (seed in 0 until 60) {
            val r = Random(seed)
            val late = Bench("english", box = Box(habit = Habit.RESTARTS_AND_LOSES), wait = true)
            for (k in "Hello there, ok 12 ") {
                late.type("$k")
                late.answer(r.nextInt(3))
            }
            assertEquals("Hello there, ok 12 ", late.answer().text)
        }
    }

    @Test fun `a real move still ends the word, whatever habits the app has`() {
        for (habit in Habit.entries) {
            val b = Bench(box = Box(habit = habit)).type("ami bangla").tap(5)
            assertEquals("$habit", "আমি বাংলা", b.text)
            assertEquals("$habit", "আমি বকাংলা", b.type("k").text)
        }
    }

    @Test fun `moving behind the same word elsewhere ends the word`() {
        val b = Bench().type("ami ami").tap(3)
        assertEquals("", b.underlined)
        assertEquals("আমির আমি", b.type("r").text)
    }

    @Test fun `backspace takes one key off the word, then letters off the text`() {
        val b = Bench().type("amir<")
        assertEquals("আমি", b.text)
        b.type("<<<")
        assertEquals("", b.text)
        assertFalse(b.typing.typing)
        b.type("ami <<")
        assertEquals("আম", b.text)
    }

    @Test fun `backspace in the middle of a word`() {
        val b = Bench().type("bangladesh ").tap(5).type("<")
        assertEquals("বাংলদেশ ", b.text.let { "বাংল" + it.substring(4) })
        assertEquals("বাংলদেশ ".length, b.text.length)
        assertTrue(b.text.startsWith("বাংল"))
    }

    @Test fun `moving the cursor in the middle of a word neither loses nor doubles it`() {
        val b = Bench().type("ami bangla").tap(5)
        assertEquals("আমি বাংলা", b.text)
        assertEquals("", b.underlined)
        assertTrue(b.rows.isEmpty())
        b.type("k").tap(b.text.length).type(" ")
        assertEquals("আমি বকাংলা ", b.text)
    }

    @Test fun `tapping a suggestion types it once`() {
        val b = Bench().type("ami bangla")
        val i = b.rows.indices.first { it != b.selected }
        val word = b.rows[i]
        b.typing.pick(i, word)
        b.answer()
        assertEquals("আমি $word ", b.text)
        b.typing.pick(i, word)
        assertEquals("আমি $word ", b.answer().text)
    }

    @Test fun `a suggestion is not applied when the text is no longer what it was`() {
        val box = Box()
        val b = Bench(box = box).type("bangla")
        val word = b.rows[1]
        box.text.replace(0, box.text.length, "xyz")
        b.typing.pick(1, word)
        assertEquals("xyz", b.answer().text)
    }

    @Test fun `space types the correction, and Enter too`() {
        val b = Bench().type("account")
        val word = b.rows[b.selected]
        assertTrue(word != b.underlined)
        b.type(" account").typing.enter()
        assertEquals("$word $word", b.answer().text)
    }

    @Test fun `a private field shows no suggestions and learns nothing`() {
        val user = File(folder.root, "user.sqlite")
        val b = Bench(user = user)
        b.typing.begin(0, 0, true)
        b.type("ami bangla")
        assertTrue(b.rows.isEmpty())
        b.type(" ")
        assertEquals("আমি বাংলা ", b.text)
        assertTrue(Engine.learned(user.path).isEmpty())
        b.typing.begin(b.text.length, b.text.length, false)
        b.type("ami ")
        assertEquals(listOf("আমি"), Engine.learned(user.path))
        assertTrue(Engine.forget(user.path))
        assertTrue(Engine.learned(user.path).isEmpty())
    }

    @Test fun `part of a word is not learned or corrected`() {
        val user = File(folder.root, "user.sqlite")
        val b = Bench(user = user).type("bangla ").tap(5).type("desh")
        assertTrue(b.rows.isEmpty())
        b.type(" ")
        assertEquals("বাংলাদেশ  ", b.text)
        assertEquals(listOf("বাংলা"), Engine.learned(user.path))
        // The next whole word is.
        b.type("ami ")
        assertEquals(setOf("বাংলা", "আমি"), Engine.learned(user.path).toSet())
    }

    @Test fun `symbols and digits end the word and it is learned`() {
        val user = File(folder.root, "user.sqlite")
        val b = Bench(user = user).type("ami")
        b.typing.text("!")
        b.typing.text("১")
        assertEquals("আমি!১", b.answer().text)
        assertEquals(listOf("আমি"), Engine.learned(user.path))
    }

    @Test fun `a full stop is a dari, twice a full stop`() {
        assertEquals("আমি। ", Bench().type("ami. ").text)
        assertEquals("আমি. ", Bench().type("ami.. ").text)
        assertEquals("আমি", Bench().type("ami.<").text)
    }

    @Test fun `fixed layouts type by their own keys`() {
        assertEquals("কমল কাম আ ", Bench("probhat").type("kml kam a ").text)
        assertEquals("কাব আ ", Bench("jatiya").type("jhf h ").text)
    }

    @Test fun `a vowel sign joins the consonant already in the text`() {
        // Probhat k ক, m ম, a া. Back into the word after a space:
        val b = Bench("probhat").type("kam <<")
        assertEquals("কা", b.text)
        assertEquals("ক", b.type("<").text)
        assertEquals("কাম ", b.type("am ").text)
        assertEquals("কাকম ", Bench("probhat").type("kkm ").tap(1).type("a").text)
    }

    @Test fun `English goes straight in`() {
        val b = Bench("english").type("Hello, 12 ")
        assertEquals("Hello, 12 ", b.text)
        assertTrue(b.rows.isEmpty())
        assertEquals("", b.underlined)
    }

    @Test fun `switching language ends the word`() {
        val b = Bench().type("ami")
        b.typing.use(true, null)
        assertEquals("আমিok", b.type("ok").text)
    }

    @Test fun `sliding moves by whole letters and stops at the ends`() {
        val b = Bench().type("ami kol ")
        b.typing.moveCursor(-2)
        b.answer().type("x<")
        assertEquals("আমি কল ", b.text)
        b.typing.moveCursor(-50)
        b.answer()
        b.typing.text("1")
        assertEquals("1আমি কল ", b.answer().text)
        b.typing.moveCursor(50)
        b.answer()
        b.typing.text("2")
        assertEquals("1আমি কল 2", b.answer().text)
    }

    @Test fun `typing over a selection replaces it`() {
        val b = Bench().type("ami bangla ").tap(0, 3).type("tumi")
        assertEquals("তুমি বাংলা ", b.text)
        assertEquals(" বাংলা ", b.tap(0, 4).type("<").text)
        assertEquals("", b.tap(0, b.text.length).type("k<").text)
    }

    @Test fun `backspace takes a whole emoji, and asks the app when nothing is known`() {
        val box = Box()
        val b = Bench(box = box)
        b.typing.text("👍🏽")
        b.answer().type("<")
        assertEquals("", b.text)
        b.type("<")
        assertEquals(2, box.keysSent)
    }

    @Test fun `an app that says late where its cursor is`() {
        val b = Bench(wait = true)
        b.typing.begin(-1, -1, false)
        assertEquals("আমি বাংলা ", b.type("ami").answer().type(" bangla ").answer().text)
    }

    @Test fun `the engine with the dictionary waits for the word to end`() {
        val b = Bench(dictionary = false).type("am")
        b.typing.replaceEngine(Engine().apply { loadDictionary(Repo.dictionary) })
        b.type("i ")
        assertEquals("আমি ", b.text)
        assertTrue(b.type("bangla").rows.size > 1)
    }

    @Test fun `going back over the last word does not type it again`() {
        // The app starts anew at every move: what stands after the cursor is not lost.
        for (at in 0..9) {
            val b = Bench(box = Box(habit = Habit.RESTARTS)).type("ami bangla").tap(at)
            assertEquals("$at", "আমি বাংলা", b.text)
            assertEquals("$at", "আমি বাংলা".let { it.take(at) + "ক" + it.drop(at) }, b.type("k").text)
        }
    }
}
