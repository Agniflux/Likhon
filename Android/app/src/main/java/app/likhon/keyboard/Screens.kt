// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS
import android.provider.Settings.Secure
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ImageSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread

/** The parts Likhon's screens are made of, in the design tokens' colours and shapes. */
abstract class Screen : Activity() {
    protected lateinit var settings: Settings
    protected lateinit var page: LinearLayout
    private val density get() = resources.displayMetrics.density
    private val regular: Typeface by lazy { resources.getFont(R.font.hind_siliguri) }
    private val semibold: Typeface by lazy { resources.getFont(R.font.hind_siliguri_semibold) }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        settings = Settings(this)
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(24))
        }
        // Text stays readable on a tablet: the column does not grow past 640 dp.
        val column = LinearLayout(this).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            addView(page, LinearLayout.LayoutParams(minOf(resources.displayMetrics.widthPixels, dp(640)), WRAP_CONTENT))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(column)
        }
        // The keyboard makes the scrolling part itself smaller: only then does it bring the box being typed in into view.
        val frame = FrameLayout(this).apply {
            setBackgroundColor(getColor(R.color.bg))
            addView(scroll, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        frame.setOnApplyWindowInsetsListener { v, insets ->
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= 30) {
                val e = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(e.left, e.top, e.right, e.bottom)
            } else {
                v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            }
            insets
        }
        setContentView(frame)
    }

    protected fun dp(n: Int) = (n * density).toInt()

    protected fun text(size: Float, ink: Int = R.color.ink, bold: Boolean = false) = TextView(this).apply {
        textSize = size
        setTextColor(getColor(ink))
        typeface = if (bold) semibold else regular
        setLineSpacing(0f, 1.15f)
    }

    private fun shape(ground: Int, radius: Int, line: Int = 0) = GradientDrawable().apply {
        setColor(getColor(ground))
        cornerRadius = radius * density
        if (line != 0) setStroke(dp(1), getColor(line))
    }

    private fun ripple(ground: Int, radius: Int) = RippleDrawable(ColorStateList.valueOf(getColor(R.color.line)), shape(ground, radius), null)

    protected fun title(words: CharSequence) {
        page.addView(text(21f, bold = true).apply {
            text = words
            setPadding(dp(4), dp(8), 0, dp(12))
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        })
    }

    /** A card; what is added inside [fill] stacks in it. */
    protected fun card(fill: LinearLayout.() -> Unit): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(R.color.surface, 12, R.color.line)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            fill()
        }
        page.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(12) })
        return card
    }

    protected fun ViewGroup.heading(words: Int, icon: Int = 0) = addView(text(16f, bold = true).apply {
        setText(words)
        if (icon != 0) {
            setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
            compoundDrawablePadding = dp(8)
        }
    })

    /** The tip about switching layouts, with the language key's own icon where the words name it. */
    protected fun layoutTip(): CharSequence {
        val words = getString(R.string.layout_note)
        val at = words.indexOf(LANGUAGE_KEY)
        if (at < 0) return words
        val icon = getDrawable(R.drawable.ic_languages)!!.apply { setBounds(0, 0, dp(22), dp(22)) }
        // Screen readers still get the words.
        return SpannableString(words).apply { setSpan(ImageSpan(icon, ImageSpan.ALIGN_BOTTOM), at, at + LANGUAGE_KEY.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
    }

    protected fun ViewGroup.body(words: CharSequence): TextView = text(14f, R.color.muted).also {
        it.text = words
        addView(it)
    }

    protected fun ViewGroup.button(words: Int, main: Boolean = true, click: () -> Unit): TextView =
        text(15f, if (main) R.color.on else R.color.accent, bold = true).also {
            it.setText(words)
            it.gravity = Gravity.CENTER
            it.minHeight = dp(48)
            it.setPadding(dp(20), dp(6), dp(20), dp(6))
            it.background = ripple(if (main) R.color.accent else R.color.surface2, 8)
            it.setOnClickListener { click() }
            addView(it, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) })
        }

    /** A row that opens something. */
    protected fun ViewGroup.link(words: Int, note: CharSequence = "", click: () -> Unit) {
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(52)
            background = ripple(R.color.surface, 8)
            setOnClickListener { click() }
        }
        val lines = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        lines.addView(text(15f).apply { setText(words) })
        if (note.isNotEmpty()) lines.body(note)
        row.addView(lines, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        row.addView(ImageView(context).apply { setImageResource(R.drawable.ic_chevron_right) })
        addView(row)
    }

    /** An on-off setting. */
    protected fun ViewGroup.switch(name: String, words: Int, note: Int = 0) {
        val row = Switch(context).apply {
            setText(words)
            textSize = 15f
            typeface = regular
            setTextColor(getColor(R.color.ink))
            minHeight = dp(52)
            isChecked = settings.flag(name)
            val on = intArrayOf(android.R.attr.state_checked)
            thumbTintList = ColorStateList(arrayOf(on, intArrayOf()), intArrayOf(getColor(R.color.accent), getColor(R.color.muted)))
            trackTintList = ColorStateList(arrayOf(on, intArrayOf()), intArrayOf(getColor(R.color.accent), getColor(R.color.muted)))
            setOnCheckedChangeListener { _, checked -> settings.setFlag(name, checked) }
        }
        addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        if (note != 0) body(getString(note)).setPadding(0, 0, dp(56), dp(6))
    }

    /** One of several: [chosen] is ticked. */
    protected fun ViewGroup.choice(words: CharSequence, chosen: Boolean, click: () -> Unit) {
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            background = ripple(R.color.surface, 8)
            isSelected = chosen
            addView(text(15f, if (chosen) R.color.accent else R.color.ink, bold = chosen).apply { text = words }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            if (chosen) addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_check)
                contentDescription = getString(R.string.in_use)
            })
            setOnClickListener { click() }
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    private companion object {
        /** The language key's name in the texts. */
        const val LANGUAGE_KEY = "অ/A"
    }

    protected fun open(screen: Class<*>, file: String = "") = startActivity(Intent(this, screen).putExtra(TextActivity.FILE, file))
}

/** The first screen: read the agreement, turn Likhon on, choose it, try it. */
class MainActivity : Screen() {
    override fun onResume() {
        super.onResume()
        show()
    }

    /** The keyboard chooser is a system window over this one: look again when it closes. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && state() != shown) show()
    }

    private var shown = Triple(false, false, false)

    private fun state(): Triple<Boolean, Boolean, Boolean> {
        val on = getSystemService(InputMethodManager::class.java).enabledInputMethodList.any { it.packageName == packageName }
        val chosen = Secure.getString(contentResolver, Secure.DEFAULT_INPUT_METHOD).orEmpty().startsWith("$packageName/")
        return Triple(settings.accepted, on, chosen)
    }

    private fun show() {
        shown = state()
        val (accepted, on, chosen) = shown
        page.removeAllViews()
        page.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(8), 0, dp(12))
            addView(ImageView(context).apply { setImageResource(R.drawable.ic_quill) }, LinearLayout.LayoutParams(dp(40), dp(40)))
            addView(text(24f, bold = true).apply {
                setText(R.string.name_both)
                setPadding(dp(12), 0, 0, 0)
            })
        })
        step(1, R.string.step_agreement, R.string.step_agreement_note, accepted, R.string.step_agreement_do, true) { open(TextActivity::class.java, TextActivity.AGREEMENT) }
        step(2, R.string.step_on, R.string.step_on_note, on, R.string.step_on_do, accepted) { startActivity(Intent(ACTION_INPUT_METHOD_SETTINGS)) }
        step(3, R.string.step_choose, R.string.step_choose_note, chosen, R.string.step_choose_do, accepted && on) {
            getSystemService(InputMethodManager::class.java).showInputMethodPicker()
        }
        if (accepted && on && chosen) card {
            heading(R.string.try_it)
            body(getString(R.string.try_it_note))
            body(layoutTip())
            addView(EditText(context).apply {
                setHint(R.string.try_it_hint)
                textSize = 17f
                setTextColor(getColor(R.color.ink))
                setHintTextColor(getColor(R.color.muted))
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                minLines = 2
                gravity = Gravity.TOP
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        card {
            link(R.string.settings) { open(SettingsActivity::class.java) }
            link(R.string.agreement) { open(TextActivity::class.java, TextActivity.AGREEMENT) }
            link(R.string.credits, getString(R.string.credits_note)) { open(TextActivity::class.java, TextActivity.NOTICES) }
        }
        page.addView(text(13f, R.color.muted).apply {
            text = getString(R.string.about, packageManager.getPackageInfo(packageName, 0).versionName)
            setPadding(dp(4), dp(4), dp(4), 0)
        })
    }

    private fun step(number: Int, name: Int, note: Int, done: Boolean, act: Int, possible: Boolean, click: () -> Unit) = card {
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text(16f, bold = true).apply { text = getString(R.string.step_title, number, getString(name)) }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            if (done) addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_check)
                setColorFilter(getColor(R.color.green))
                contentDescription = getString(R.string.done)
            })
        })
        if (!done) {
            body(getString(note))
            if (possible) button(act, click = click)
        }
    }
}

/** Everything that can be set, and the learned words. */
class SettingsActivity : Screen() {
    override fun onResume() {
        super.onResume()
        show()
    }

    private fun show() {
        page.removeAllViews()
        title(getString(R.string.settings))
        card {
            heading(R.string.layout, R.drawable.ic_languages)
            for ((id, name) in LAYOUTS) choice(getString(name), !settings.english && settings.layout == id) {
                settings.layout = id
                settings.english = false
                show()
            }
            choice(getString(R.string.layout_english), settings.english) {
                settings.english = true
                show()
            }
            body(layoutTip())
        }
        card {
            heading(R.string.digits)
            for ((bangla, name) in listOf(false to R.string.digits_latin, true to R.string.digits_bangla)) choice(getString(name), settings.flag(Settings.DIGITS) == bangla) {
                settings.setFlag(Settings.DIGITS, bangla)
                show()
            }
        }
        card {
            heading(R.string.dari)
            for ((dari, name) in listOf(true to Boards.DARI, false to ".")) choice(name, settings.flag(Settings.DARI) == dari) {
                settings.setFlag(Settings.DARI, dari)
                show()
            }
            body(getString(R.string.dari_note))
        }
        card {
            switch(Settings.SUGGESTIONS, R.string.suggestions)
            switch(Settings.AUTOCORRECT, R.string.autocorrect)
            switch(Settings.LEARN, R.string.learn, R.string.learn_note)
            link(R.string.learned) { open(WordsActivity::class.java) }
        }
        card {
            heading(R.string.keys)
            switch(Settings.VIBRATE, R.string.vibrate)
            switch(Settings.PREVIEW, R.string.preview)
        }
        card {
            heading(R.string.privacy)
            body(getString(R.string.privacy_note))
        }
    }

    companion object {
        val LAYOUTS = listOf(Settings.PHONETIC to R.string.layout_phonetic, "probhat" to R.string.layout_probhat, "jatiya" to R.string.layout_jatiya)
    }
}

/** The words Likhon learned: see them, save them to a file, delete them. */
class WordsActivity : Screen() {
    private var words: List<String> = emptyList()
    private val file: File get() = Files.userData(this)

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        load()
    }

    private fun load() = thread {
        val found = Engine.learned(file.path)
        runOnUiThread {
            if (!isDestroyed) show(found)
        }
    }

    private fun show(found: List<String>) {
        words = found
        page.removeAllViews()
        title(getString(R.string.learned))
        card {
            body(if (words.isEmpty()) getString(R.string.learned_none) else resources.getQuantityString(R.plurals.learned_count, words.size, words.size))
            if (words.isEmpty()) return@card
            button(R.string.learned_save, main = false) { save() }
            button(R.string.learned_forget, main = false) { ask() }
        }
        if (words.isNotEmpty()) card { addView(text(16f).apply { text = words.take(SHOWN).joinToString("   ") }) }
    }

    private fun ask() {
        AlertDialog.Builder(this).setMessage(R.string.learned_forget_ask)
            .setPositiveButton(R.string.learned_forget) { _, _ ->
                thread {
                    val done = Engine.forget(file.path)
                    runOnUiThread { Toast.makeText(this, if (done) R.string.learned_forgotten else R.string.failed, Toast.LENGTH_SHORT).show() }
                    load()
                }
            }
            .setNegativeButton(R.string.cancel, null).show()
    }

    /** The system asks where to put the file, so no permission is needed. */
    private fun save() = startActivityForResult(
        Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE, "likhon-words.txt"), 1,
    )

    @Deprecated("The replacement needs a library this app does not carry")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        val place = data?.data ?: return
        if (request != 1 || result != RESULT_OK) return
        val list = words.joinToString("\n", postfix = "\n")
        thread {
            val done = try {
                contentResolver.openOutputStream(place, "wt")?.use { it.write(list.toByteArray()) } != null
            } catch (_: IOException) {
                false
            }
            runOnUiThread { Toast.makeText(this, if (done) R.string.saved else R.string.failed, Toast.LENGTH_SHORT).show() }
        }
    }

    private companion object {
        /** As many as one text view shows without getting slow; the saved file has them all. */
        const val SHOWN = 1000
    }
}

/** The agreement (with Accept and Decline until it is accepted), or the licence notices. */
class TextActivity : Screen() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val agreement = intent.getStringExtra(FILE) != NOTICES
        title(getString(if (agreement) R.string.agreement else R.string.credits))
        val file = if (!agreement) "notices.txt" else if (resources.configuration.locales[0].language == "bn") "agreement.bn.txt" else "agreement.en.txt"
        if (agreement && !settings.accepted) card {
            body(getString(R.string.agreement_intro, getString(R.string.agreement_date)))
        }
        // Long texts in pieces: one huge text view is slow to lay out.
        val text = assets.open("legal/$file").use { it.readBytes().toString(Charsets.UTF_8) }
        for (piece in text.split("\n\n").chunked(12)) page.addView(text(13f).apply {
            this.text = piece.joinToString("\n\n", postfix = "\n")
            setTextIsSelectable(true)
        })
        if (agreement && !settings.accepted) card {
            button(R.string.accept) {
                settings.accept()
                finish()
            }
            button(R.string.decline, main = false) { finish() }
        }
    }

    companion object {
        const val FILE = "file"
        const val AGREEMENT = "agreement"
        const val NOTICES = "notices"
    }
}
