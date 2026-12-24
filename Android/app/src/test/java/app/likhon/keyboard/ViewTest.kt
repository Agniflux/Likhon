// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.text.TextRunShaper
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** Touches on the drawn keyboard, and pictures of it in app/build/keyboard-pictures. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ViewTest {
    private class Log : InputView.Actions {
        val keys = mutableListOf<Action>()
        val picked = mutableListOf<String>()
        var slid = 0
        var shiftReleased = 0
        override fun onKey(action: Action) { keys += action }
        override fun onSlide(steps: Int) { slid += steps }
        override fun onShiftReleased() { shiftReleased++ }
        override fun onPick(row: Int, word: String) {
            assertEquals(listOf("ক", "খ", "গ", "ঘ")[row], word)
            picked += word
        }
        override fun onOpenApp() = Unit
        override fun onHide() = Unit
        override fun onOtherKeyboards() = Unit
    }

    private val log = Log()

    private fun input(state: BoardState): InputView {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val v = InputView(activity, log)
        v.fit(Repo.boards.build(state.copy(tablet = v.tablet)))
        activity.setContentView(v)
        val m = activity.resources.displayMetrics
        fit(v, m.widthPixels)
        return v
    }

    /** As the system lays the keyboard out: the whole width, and as high as it wants to be. */
    private fun fit(v: InputView, width: Int) {
        v.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(v.resources.displayMetrics.heightPixels, View.MeasureSpec.AT_MOST))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
    }

    private fun KeyboardView.touch(what: Int, vararg at: Pair<Float, Float>) {
        val t = SystemClock.uptimeMillis()
        val p = Array(at.size) { i -> MotionEvent.PointerProperties().apply { id = i } }
        val c = Array(at.size) { i -> MotionEvent.PointerCoords().apply { x = at[i].first; y = at[i].second } }
        onTouchEvent(MotionEvent.obtain(t, t, what, at.size, p, c, 0, 0, 1f, 1f, 0, 0, 0, 0))
    }

    private fun KeyboardView.at(label: String) = placed.first { it.key.label == label }.box.let { it.centerX() to it.centerY() }
    private fun pass(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    @Test fun `every point belongs to the nearest key`() {
        val k = input(BoardState("phonetic")).keyboard
        for (x in 0 until k.width step 3) for (y in 0 until k.height step 3) assertTrue("$x $y", k.keyAt(x.toFloat(), y.toFloat()) != null)
        val a = k.placed.first { it.key.label == "a" }
        assertEquals("a", k.keyAt(0f, a.box.centerY())!!.key.label)
    }

    @Test fun `taps, fast fingers and long presses`() {
        val k = input(BoardState("phonetic")).keyboard
        val (a, m) = k.at("a") to k.at("m")
        k.touch(MotionEvent.ACTION_DOWN, a)
        // m goes down before a is up: a comes first.
        k.touch(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), a, m)
        k.touch(MotionEvent.ACTION_POINTER_UP, a, m)
        k.touch(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), a, m)
        assertEquals(listOf(Action.Type("a"), Action.Type("m")), log.keys)
        log.keys.clear()
        k.touch(MotionEvent.ACTION_DOWN, k.at("q"))
        pass(KeyboardView.HOLD + 20)
        k.touch(MotionEvent.ACTION_UP, k.at("q"))
        assertEquals(listOf(Action.Text("1")), log.keys.toList())
    }

    @Test fun `a letter is not lost when the keys change under the finger`() {
        val v = input(BoardState("phonetic"))
        val k = v.keyboard
        k.touch(MotionEvent.ACTION_DOWN, k.at("a"))
        v.fit(Repo.boards.build(BoardState("phonetic", shift = true)))
        k.touch(MotionEvent.ACTION_UP, k.placed[10].box.let { it.centerX() to it.centerY() })
        assertEquals(listOf<Action>(Action.Type("a")), log.keys)
    }

    @Test fun `holding the language key starts on the layout in use`() {
        for (layout in Boards.NAMES.keys) for (page in listOf(Page.LETTERS, Page.SYMBOLS)) {
            val k = input(BoardState(layout, page)).keyboard
            val at = k.placed.first { it.key.action == Action.Language }.also { assertEquals("…", it.key.hint) }.box.let { it.centerX() to it.centerY() }
            k.touch(MotionEvent.ACTION_DOWN, at)
            pass(KeyboardView.HOLD + 20)
            k.touch(MotionEvent.ACTION_UP, at)
            assertEquals(listOf<Action>(Action.Layout(layout)), log.keys)
            log.keys.clear()
        }
    }

    @Test fun `a shaky finger does not choose, a moving one does`() {
        val under = mutableSetOf<Action>()
        for (layout in Boards.NAMES.keys) {
            // The symbols page: there the key has the same place for every layout.
            val k = input(BoardState(layout, Page.SYMBOLS)).keyboard
            val (x, y) = k.placed.first { it.key.action == Action.Language }.box.let { it.centerX() to it.centerY() }
            val dp = k.resources.displayMetrics.density
            for (moved in listOf(11f, -11f, 13f)) {
                k.touch(MotionEvent.ACTION_DOWN, x to y)
                pass(KeyboardView.HOLD + 20)
                k.touch(MotionEvent.ACTION_MOVE, x + moved * dp to y)
                k.touch(MotionEvent.ACTION_UP, x + moved * dp to y)
                if (moved == 13f) under += log.keys.single() else assertEquals("$layout $moved", Action.Layout(layout), log.keys.single())
                log.keys.clear()
            }
        }
        assertEquals("what is under the finger is taken, whatever was in use: $under", 1, under.size)
    }

    @Test fun `screen readers get every choice of a held key as an action`() {
        for (layout in Boards.NAMES.keys) for (tablet in listOf(false, true)) {
            val k = input(BoardState(layout)).keyboard
            k.board = Repo.boards.build(BoardState(layout, tablet = tablet))
            k.placed.forEachIndexed { i, p ->
                val own = k.accessibilityNodeProvider.createAccessibilityNodeInfo(i)!!.actionList.filter { it.label != null }
                assertEquals("$layout ${p.key.label}", p.key.choices.size, own.size)
                own.forEachIndexed { n, action ->
                    log.keys.clear()
                    assertTrue(k.accessibilityNodeProvider.performAction(i, action.id, null))
                    assertEquals(p.key.choices[n].action, log.keys.single())
                }
            }
        }
    }

    @Test fun `sliding along a long press takes another choice`() {
        val k = input(BoardState("phonetic")).keyboard
        val (x, y) = k.at(",")
        k.touch(MotionEvent.ACTION_DOWN, x to y)
        pass(KeyboardView.HOLD + 20)
        k.touch(MotionEvent.ACTION_MOVE, x + 45 * k.resources.displayMetrics.density to y)
        k.touch(MotionEvent.ACTION_UP, x to y)
        assertEquals(listOf(Action.Type(":")), log.keys.toList())
    }

    @Test fun `backspace repeats while held`() {
        val k = input(BoardState("phonetic")).keyboard
        val back = k.placed.first { it.key.action == Action.Backspace }.box.let { it.centerX() to it.centerY() }
        k.touch(MotionEvent.ACTION_DOWN, back)
        assertEquals(1, log.keys.size)
        pass(KeyboardView.REPEAT_AFTER + 5 * KeyboardView.REPEAT + 10)
        k.touch(MotionEvent.ACTION_UP, back)
        val n = log.keys.size
        assertTrue("$n", n in 6..7 && log.keys.all { it == Action.Backspace })
        pass(1000)
        assertEquals(n, log.keys.size)
    }

    @Test fun `sliding on the space bar moves the cursor and types no space`() {
        val k = input(BoardState("phonetic")).keyboard
        val (x, y) = k.at("ফোনেটিক")
        val step = KeyboardView.SLIDE * k.resources.displayMetrics.density
        k.touch(MotionEvent.ACTION_DOWN, x to y)
        k.touch(MotionEvent.ACTION_MOVE, x - 2 * step to y)
        k.touch(MotionEvent.ACTION_MOVE, x - 5 * step - 2 to y)
        k.touch(MotionEvent.ACTION_UP, x - 5 * step to y)
        assertEquals(-3, log.slid)
        assertTrue(log.keys.isEmpty())
        k.touch(MotionEvent.ACTION_DOWN, x to y)
        k.touch(MotionEvent.ACTION_UP, x to y)
        assertEquals(listOf<Action>(Action.Space), log.keys)
    }

    @Test fun `shift held while typing is let go afterwards`() {
        val k = input(BoardState("phonetic")).keyboard
        val s = k.placed.first { it.key.action == Action.Shift }.box.let { it.centerX() to it.centerY() }
        val t = k.at("t")
        k.touch(MotionEvent.ACTION_DOWN, s)
        k.touch(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), s, t)
        k.touch(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), s, t)
        k.touch(MotionEvent.ACTION_UP, s)
        assertEquals(listOf(Action.Shift, Action.Type("t")), log.keys)
        assertEquals(1, log.shiftReleased)
    }

    @Test fun `screen readers find every key`() {
        val k = input(BoardState("probhat")).keyboard
        val p = k.accessibilityNodeProvider
        for (i in k.placed.indices) assertTrue(p.createAccessibilityNodeInfo(i)!!.contentDescription.isNotEmpty())
        assertTrue(p.performAction(k.placed.indexOfFirst { it.key.label == "ক" }, android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK, null))
        assertEquals(listOf(Action.Type("k")), log.keys.toList())
    }

    @Test fun `pictures of the keyboard`() {
        val out = File("build/keyboard-pictures").apply { mkdirs() }
        val sizes = mapOf("phone" to "w411dp-h891dp-port-420dpi", "phone-sideways" to "w891dp-h411dp-land-420dpi", "small-phone" to "w320dp-h569dp-port-xhdpi", "tablet" to "sw800dp-w800dp-h1280dp-port-xhdpi", "tablet-sideways" to "sw800dp-w1280dp-h800dp-land-xhdpi")
        for ((name, size) in sizes) for (night in listOf("notnight", "night")) {
            val states = listOf("phonetic", "english", "probhat", "jatiya").map { BoardState(it) } + BoardState("probhat", shift = true) + BoardState("phonetic", Page.SYMBOLS) + BoardState("phonetic", Page.MORE_SYMBOLS) + BoardState("phonetic", Page.NUMBERS)
            for (state in if (night == "night") states.take(1) else states) {
                RuntimeEnvironment.setQualifiers("${size.substringBeforeLast('-')}-$night-${size.substringAfterLast('-')}")
                val v = input(state)
                if (state.layout == "phonetic" && state.page == Page.LETTERS) v.showRows(listOf("বাংলা", "বাংলাদেশ", "বাঙলা", "বাংলায়", "বাংলার"), 0) else v.setNote("Likhon")
                fit(v, v.width)
                // Never more than about half of the screen.
                assertTrue("$name ${v.height}", v.height <= v.resources.displayMetrics.heightPixels * 0.56)
                val picture = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
                v.draw(Canvas(picture))
                File(out, "$name-$night-${state.layout}${if (state.shift) "-shift" else ""}-${state.page.name.lowercase()}.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 90, it) }
            }
        }
    }

    @Test fun `the font has every Bangla letter shown`() {
        val font = Paint().apply { typeface = RuntimeEnvironment.getApplication().resources.getFont(R.font.likhon_keys) }
        for (layout in listOf("probhat", "jatiya")) for (shift in listOf(false, true)) for (k in Repo.boards.build(BoardState(layout, shift = shift)).rows.flatMap { it.keys })
            for (label in listOf(k.label) + k.choices.map { it.label }) for (c in label) if (Boards.isBangla(c)) assertTrue("$layout $label", font.hasGlyph("$c"))
    }

    @Test fun `the strip has the chosen word in the middle and picks the right row`() {
        val v = input(BoardState("phonetic"))
        for ((selected, order) in listOf(0 to listOf("খ", "ক", "গ", "ঘ"), 2 to listOf("ক", "গ", "খ", "ঘ"))) {
            v.showRows(listOf("ক", "খ", "গ", "ঘ"), selected)
            fit(v, v.width)
            val found = ArrayList<View>()
            for (w in listOf("ক", "খ", "গ", "ঘ")) v.findViewsWithText(found, w, View.FIND_VIEWS_WITH_TEXT)
            val shown = found.sortedBy { it.left }
            assertEquals(order, shown.map { (it as TextView).text.toString() })
            assertTrue(shown[2].right <= v.width && shown[1].isSelected)
            shown.forEach { it.performClick() }
            assertEquals(order, log.picked)
            log.picked.clear()
        }
    }

    @Test fun `no key shows a dotted circle`() {
        val fonts = RuntimeEnvironment.getApplication().resources
        val paint = Paint().apply { typeface = fonts.getFont(R.font.hind_siliguri) }
        fun glyphs(t: String) = TextRunShaper.shapeTextRun(t, 0, t.length, 0, t.length, 0f, 0f, false, paint).let { g -> (0 until g.glyphCount()).map(g::getGlyphId) }
        val circle = glyphs("\u25CC").single()
        // The ordinary font shows the circle, so this test can see one.
        assertTrue(circle in glyphs("ে"))
        paint.typeface = fonts.getFont(R.font.likhon_keys)
        for (layout in Boards.NAMES.keys) for (tablet in listOf(false, true)) for (shift in listOf(false, true)) {
            for (k in Repo.boards.build(BoardState(layout, shift = shift, tablet = tablet)).rows.flatMap { it.keys }) {
                for (t in listOf(k.label, k.hint) + k.choices.map { it.label }) {
                    if (t.isEmpty()) continue
                    assertTrue("$layout \"$t\"", circle !in glyphs(t))
                    assertTrue("$layout \"$t\" has a missing letter", 0 !in glyphs(t))
                    assertTrue("$layout \"$t\" is empty", KeyText.width(t, Paint(paint).apply { textSize = 60f }) > 0)
                }
            }
        }
    }
}
