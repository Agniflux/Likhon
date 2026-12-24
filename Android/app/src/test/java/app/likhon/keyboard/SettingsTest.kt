// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsTest {
    @Test fun `English QWERTY can be picked beside the Bangla layouts`() {
        val screen = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        val settings = Settings(screen)
        fun row(name: Int): View = ArrayList<View>().also { screen.window.decorView.findViewsWithText(it, screen.getString(name), View.FIND_VIEWS_WITH_TEXT) }.first().parent as View
        assertTrue(row(R.string.layout_phonetic).isSelected)
        row(R.string.layout_english).performClick()
        assertTrue(settings.english && row(R.string.layout_english).isSelected)
        assertFalse(row(R.string.layout_phonetic).isSelected)
        // Back to Bangla with another layout.
        row(R.string.layout_probhat).performClick()
        assertFalse(settings.english)
        assertEquals("probhat", settings.layout)
    }

    @Test fun `the language key's icon stands beside the layouts and in the tip`() {
        val screen = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        fun view(text: String) = ArrayList<View>().also { screen.window.decorView.findViewsWithText(it, text, View.FIND_VIEWS_WITH_TEXT) }.first() as android.widget.TextView
        assertTrue(view(screen.getString(R.string.layout)).compoundDrawablesRelative[0] != null)
        val tip = view(screen.getString(R.string.layout_note)).text as android.text.Spanned
        val icon = tip.getSpans(0, tip.length, android.text.style.ImageSpan::class.java).single()
        assertEquals("অ/A", tip.substring(tip.getSpanStart(icon), tip.getSpanEnd(icon)))
    }

    @Test fun `the English board is a standard QWERTY`() {
        val rows = Repo.boards.build(BoardState(Boards.ENGLISH)).rows.map { r -> r.keys.filter { it.action is Action.Type && it.label[0].isLetter() }.joinToString("") { it.label } }
        assertEquals(listOf("qwertyuiop", "asdfghjkl", "zxcvbnm", ""), rows)
        assertEquals("Hello ", Bench("english").type("Hello ").text)
    }
}
