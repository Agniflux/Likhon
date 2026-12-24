// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.content.ComponentName
import android.content.Intent
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.text.InputType
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/** Fingers on the real keyboard, typing into a text box of another process. */
@RunWith(AndroidJUnit4::class)
class KeyboardTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext
    private val device = UiDevice.getInstance(instrumentation)
    private val settings = Settings(app)
    private val ime = ComponentName(app, LikhonService::class.java).flattenToShortString()
    private val pictures = File(app.getExternalFilesDir(null), "screenshots").apply { mkdirs() }

    private fun <T> main(f: () -> T): T {
        var out: Result<T>? = null
        instrumentation.runOnMainSync { out = runCatching(f) }
        return out!!.getOrThrow()
    }

    /** Waits for [what], and says what was there instead when it does not come. */
    private fun until(what: String, ms: Long = 20_000, seen: () -> String = { "" }, f: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + ms
        while (!f()) {
            if (SystemClock.uptimeMillis() > end) {
                runCatching { device.takeScreenshot(File(pictures, "failure-${SystemClock.uptimeMillis()}.png")) }
                throw AssertionError("waited for $what; there was: ${seen()}")
            }
            SystemClock.sleep(50)
        }
    }

    @Before fun setUp() {
        device.wakeUp()
        device.executeShellCommand("wm dismiss-keyguard")
        main {
            settings.store.edit().clear().commit()
            settings.accept()
        }
        device.executeShellCommand("ime enable $ime")
        device.executeShellCommand("ime set $ime")
        until("the Likhon service") { LikhonService.current != null }
        until("the dictionary", 60_000) { main { LikhonService.current?.ready == true } }
        Engine.forget(Files.userData(app).path)
    }

    @After fun tearDown() {
        main { settings.store.edit().clear().commit() }
    }

    private fun field(
        inputType: Int = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
        imeOptions: Int = 0,
        text: String = "",
    ) {
        // The text box of the test before may still be there: this one is known by its mark.
        val mark = "${SystemClock.uptimeMillis()}"
        val intent = Intent().setComponent(ComponentName(instrumentation.context.packageName, FieldsActivity::class.java.name))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra("inputType", inputType).putExtra("imeOptions", imeOptions).putExtra("text", text).putExtra("mark", mark)
        app.startActivity(intent)
        until("the keyboard on the screen") {
            main { LikhonService.current?.run { isInputViewShown && currentInputEditorInfo?.privateImeOptions == mark } == true }
        }
        settle()
    }

    /** The keyboard has slid in and stopped moving. */
    private fun settle() {
        var last = -1
        var same = 0
        until("the keyboard to stand still") {
            val at = main { IntArray(2).also { view().keyboard.getLocationOnScreen(it) }[1] }
            same = if (at == last && at > 0) same + 1 else 0
            last = at
            SystemClock.sleep(50)
            same >= 6
        }
    }

    private fun view() = LikhonService.current!!.view!!

    private fun center(find: (Key) -> Boolean): Point = main {
        val k = view().keyboard
        val p = k.placed.firstOrNull { find(it.key) } ?: throw AssertionError("no such key among ${k.placed.map { it.key.label }}")
        val at = IntArray(2).also { k.getLocationOnScreen(it) }
        Point(at[0] + p.box.centerX().toInt(), at[1] + p.box.centerY().toInt())
    }

    private fun send(what: Int, down: Long, x: Float, y: Float) {
        val e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), what, x, y, 0)
        e.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
        assertTrue(instrumentation.uiAutomation.injectInputEvent(e, true))
        e.recycle()
    }

    private fun tap(p: Point, hold: Long = 20) {
        val t = SystemClock.uptimeMillis()
        send(MotionEvent.ACTION_DOWN, t, p.x.toFloat(), p.y.toFloat())
        SystemClock.sleep(hold)
        send(MotionEvent.ACTION_UP, t, p.x.toFloat(), p.y.toFloat())
        instrumentation.waitForIdleSync()
    }

    private fun press(action: Action, hold: Long = 20) = tap(center { it.action == action }, hold)

    private fun type(keys: String) {
        for (k in keys) {
            if (k.isUpperCase()) press(Action.Shift)
            press(if (k == ' ') Action.Space else Action.Type("$k"))
        }
    }

    private fun boxText() = device.findObject(By.desc("box"))?.text.orEmpty()
    private fun expect(text: String) = until("\"$text\"", 10_000, { "\"${boxText()}\"" }) { boxText() == text }
    private fun rows() = main { view().rows }

    @Test fun typesThroughTheEngine() {
        field()
        type("ami ")
        expect("আমি ")
        type("bangladesh ")
        expect("আমি বাংলাদেশ ")
    }

    /** Web pages and apps that restart the input tell the keyboard about the cursor in ways of their own. */
    private fun open(extra: Intent.() -> Unit): String {
        val mark = "${SystemClock.uptimeMillis()}"
        app.startActivity(
            Intent().setComponent(ComponentName(instrumentation.context.packageName, FieldsActivity::class.java.name))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra("mark", mark).apply(extra),
        )
        return mark
    }

    private fun waitForField(mark: String) {
        until("the keyboard on the screen") { main { LikhonService.current?.run { isInputViewShown && currentInputEditorInfo?.privateImeOptions == mark } == true } }
        settle()
    }

    @Test fun typesInWebPages() {
        for (kind in listOf("textarea", "rich")) {
            val mark = open { putExtra("web", kind) }
            until("the web page") { device.findObject(By.desc("web"))?.text == "||" }
            SystemClock.sleep(1500)
            // The page starts right under the line that shows its text.
            tap(Point(device.displayWidth / 2, device.findObject(By.desc("web")).visibleBounds.bottom + (60 * app.resources.displayMetrics.density).toInt()))
            waitForField(mark)
            fun page() = device.findObject(By.desc("web"))?.text.orEmpty()
            type("ami ")
            until("ami in a web page ($kind)", 10_000, ::page) { page() == "|আমি |" }
            type("bangladesh amir")
            press(Action.Backspace)
            type(" ")
            until("a sentence in a web page ($kind)", 10_000, ::page) { page() == "|আমি বাংলাদেশ আমি |" }
        }
    }

    @Test fun typesWhereTheInputRestartsAfterEveryLetter() {
        val mark = open { putExtra("restarts", true) }
        waitForField(mark)
        type("ami bangladesh ")
        expect("আমি বাংলাদেশ ")
    }

    @Test fun typesInItsOwnTryItBox() {
        app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        val box = device.wait(Until.findObject(By.clazz("android.widget.EditText").pkg(app.packageName)), 20_000) ?: throw AssertionError("no box to try it in")
        box.click()
        until("the keyboard on the screen") { main { LikhonService.current?.run { isInputViewShown && currentInputEditorInfo?.packageName == app.packageName } == true } }
        settle()
        val keys = main { IntArray(2).also { view().getLocationOnScreen(it) }[1] }
        until("the box above the keyboard") { device.findObject(By.clazz("android.widget.EditText").pkg(app.packageName))?.visibleBounds?.let { it.height() > 20 && it.bottom <= keys } == true }
        type("ami bangladesh ")
        fun text() = device.findObject(By.clazz("android.widget.EditText").pkg(app.packageName))?.text.orEmpty()
        until("the text", 10_000, ::text) { text() == "আমি বাংলাদেশ " }
    }

    @Test fun tappingASuggestionTypesItOnce() {
        field()
        type("bangla")
        until("suggestions") { rows().size > 1 }
        val row = main { (0 until view().rows.size).first { it != view().selected } }
        val word = rows()[row]
        val found = device.wait(Until.findObject(By.text(word).pkg(app.packageName)), 10_000)
        assertNotNull("\"$word\" in the strip", found)
        val c = found.visibleCenter
        tap(c)
        expect("$word ")
        tap(c)
        SystemClock.sleep(500)
        expect("$word ")
    }

    @Test fun backspaceInTheMiddleOfAWord() {
        field()
        type("bangladesh ")
        expect("বাংলাদেশ ")
        slide(-4)
        val before = boxText()
        press(Action.Backspace)
        until("one letter less") { boxText().length == before.length - 1 }
        type("ami ")
        until("the new letters") { "আমি" in boxText() }
        assertTrue(boxText(), boxText().startsWith("বা"))
    }

    @Test fun movingTheCursorInAWordNeitherLosesNorDoublesIt() {
        field()
        type("ami bangla")
        expect("আমি বাংলা")
        slide(-3)
        SystemClock.sleep(500)
        expect("আমি বাংলা")
        assertFalse(main { LikhonService.current!!.typing.typing })
        // Taps in the text box while a word is being typed, several times: this is where a slow app could upset the keyboard.
        val touched = AtomicInteger()
        main { view().keyboard.setOnTouchListener { _, e -> false.also { if (e.actionMasked == MotionEvent.ACTION_DOWN) touched.incrementAndGet() } } }
        fun state() = "\"${boxText()}\", $touched touches reached the keys, connected: ${main { LikhonService.current?.currentInputConnection != null }}"
        repeat(6) { round ->
            val before = boxText().length
            type("k")
            until("the letter, round $round", 10_000, ::state) { boxText().length == before + 1 }
            val with = boxText()
            val box = device.findObject(By.desc("box")).visibleBounds
            tap(Point(if (round % 2 == 0) box.left + 20 else box.right - 20, box.centerY()))
            SystemClock.sleep(500)
            // Android may slide the keyboard in again when the text box is tapped.
            settle()
            expect(with)
            type("m ")
            until("the second letter, round $round", 10_000, ::state) { boxText().length == with.length + 2 }
        }
    }

    /** Slides on the space bar by [letters]. */
    private fun slide(letters: Int) {
        val from = center { it.action == Action.Space }
        val step = KeyboardView.SLIDE * app.resources.displayMetrics.density
        val t = SystemClock.uptimeMillis()
        send(MotionEvent.ACTION_DOWN, t, from.x.toFloat(), from.y.toFloat())
        val direction = if (letters < 0) -1 else 1
        var x = from.x + direction * step * 1.6f
        send(MotionEvent.ACTION_MOVE, t, x, from.y.toFloat())
        repeat(kotlin.math.abs(letters)) {
            x += direction * (step + 1)
            SystemClock.sleep(30)
            send(MotionEvent.ACTION_MOVE, t, x, from.y.toFloat())
        }
        send(MotionEvent.ACTION_UP, t, x, from.y.toFloat())
        instrumentation.waitForIdleSync()
    }

    @Test fun privateFieldsSuggestAndLearnNothing() {
        val learned = Files.userData(app).path
        field(imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
        type("bangla")
        expect("বাংলা")
        assertTrue(rows().isEmpty())
        type(" ")
        expect("বাংলা ")
        field(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        // A password starts in English; Bangla is still one key away.
        press(Action.Language)
        type("bangla")
        assertTrue(rows().isEmpty())
        type(" ")
        assertEquals(emptyList<String>(), Engine.learned(learned))
        // The same words in an ordinary field are learned.
        field()
        type("ami ")
        expect("আমি ")
        until("a learned word") { Engine.learned(learned) == listOf("আমি") }
    }

    @Test fun fixedLayoutsSymbolsAndLongPress() {
        field()
        main { settings.layout = "probhat" }
        type("kam ")
        expect("কাম ")
        main { settings.layout = "jatiya" }
        type("jhf ")
        expect("কাম কাব ")
        main { settings.layout = "phonetic" }
        // A tablet has its own row of digits.
        if (main { view().tablet }) press(Action.Text("1")) else press(Action.Type("q"), hold = KeyboardView.HOLD + 250)
        press(Action.Symbols)
        press(Action.Text("?"))
        expect("কাম কাব 1?")
        press(Action.Letters)
        press(Action.Language)
        type("ok")
        expect("কাম কাব 1?ok")
        press(Action.Backspace, hold = 1500)
        until("Backspace to repeat") { boxText().length < 8 }
    }

    @Test fun enterMakesANewLineAfterTheWord() {
        field()
        type("ami")
        press(Action.Enter)
        type("tumi ")
        expect("আমি\nতুমি ")
    }

    @Test fun nothingIsTypedBeforeTheAgreement() {
        field()
        main { settings.store.edit().remove(Settings.AGREEMENT).commit() }
        val gate = device.wait(Until.findObject(By.text(app.getString(R.string.gate_open)).pkg(app.packageName)), 10_000)
        assertNotNull("the way to the agreement", gate)
        main { LikhonService.current!!.onKey(Action.Type("a")) }
        assertEquals("", boxText())
        picture("agreement-gate")
        gate.click()
        assertTrue(device.wait(Until.hasObject(By.text(app.getString(R.string.step_agreement_do)).pkg(app.packageName)), 15_000))
    }

    @Test fun theGearKeyOpensSettings() {
        field()
        press(Action.Settings)
        assertTrue(device.wait(Until.hasObject(By.text(app.getString(R.string.layout)).pkg(app.packageName)), 15_000))
    }

    @Test fun screenReadersFindTheKeys() {
        field()
        val found = device.wait(Until.findObject(By.desc(app.getString(R.string.key_backspace)).pkg(app.packageName)), 10_000)
        assertNotNull(found)
        assertTrue(main { view().keyboard.accessibilityNodeProvider.performAction(view().keyboard.placed.indexOfFirst { it.key.label == "k" }, AccessibilityNodeInfo.ACTION_CLICK, null) })
        expect("ক")
    }

    @Test fun keysStayClearOfTheSystemsOwnBar() {
        field()
        val bottom = main {
            val k = view().keyboard
            val at = IntArray(2).also { k.getLocationOnScreen(it) }
            at[1] + k.placed.maxOf { it.box.bottom }
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val bar = main { view().rootWindowInsets.getInsets(android.view.WindowInsets.Type.systemBars()).bottom }
            val height = app.getSystemService(android.view.WindowManager::class.java).maximumWindowMetrics.bounds.height()
            assertTrue("$bottom + $bar > $height", bottom + bar <= height + 1)
        }
        assertTrue(bottom <= device.displayHeight + 200)
        // And the app stays in view above it.
        assertTrue("${main { view().height }} of ${device.displayHeight}", main { view().height } < device.displayHeight * 0.65)
    }

    // ---- Pictures for the owner ----------------------------------------------------------------------------------------------

    private fun picture(name: String) {
        SystemClock.sleep(600)
        val look = if (app.resources.configuration.uiMode and 0x30 == 0x20) "dark" else "light"
        val size = if (app.resources.configuration.smallestScreenWidthDp >= 600) "tablet" else "phone"
        val turn = if (device.displayWidth > device.displayHeight) "sideways" else "upright"
        assertTrue(device.takeScreenshot(File(pictures, "$size-$turn-$look-$name.png")))
    }

    @Test fun pictures() {
        // Older Android has no command for dark mode.
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        try {
            for (night in listOf("no", "yes")) {
                device.executeShellCommand("cmd uimode night $night")
                for (sideways in listOf(false, true)) {
                    device.setOrientationNatural()
                    val wide = device.displayWidth > device.displayHeight
                    if (wide != sideways) device.setOrientationLeft()
                    SystemClock.sleep(1500)
                    main { settings.layout = "phonetic" }
                    field()
                    type("amar sOnar bangla")
                    until("suggestions") { rows().size > 1 }
                    picture("1-phonetic")
                    main { settings.layout = "probhat" }
                    settle()
                    picture("2-probhat")
                    main { settings.layout = "jatiya" }
                    settle()
                    picture("3-jatiya")
                    press(Action.Language)
                    settle()
                    picture("3b-english")
                    press(Action.Language)
                    press(Action.Symbols)
                    picture("4-symbols")
                    press(Action.MoreSymbols)
                    picture("4b-more-symbols")
                    device.pressBack()
                    for ((name, screen, title) in listOf(Triple("5-setup", MainActivity::class.java, R.string.name_both), Triple("6-settings", SettingsActivity::class.java, R.string.settings))) {
                        app.startActivity(Intent(app, screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                        assertTrue(device.wait(Until.hasObject(By.text(app.getString(title)).pkg(app.packageName)), 15_000))
                        picture(name)
                    }
                }
            }
        } finally {
            device.executeShellCommand("cmd uimode night no")
            device.setOrientationNatural()
            device.unfreezeRotation()
        }
    }
}
