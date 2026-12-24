// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.View
import android.view.WindowInsetsController
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import java.util.concurrent.Executors

/** The Likhon keyboard. Asks for no permissions, opens no connections, and logs nothing that is typed. */
class LikhonService : InputMethodService(), InputView.Actions, SharedPreferences.OnSharedPreferenceChangeListener {
    private lateinit var settings: Settings
    private lateinit var boards: Boards
    lateinit var typing: Typing
        private set
    var view: InputView? = null
        private set

    private var editor = EditorInfo()
    private var page = Page.LETTERS
    private var shift = Shift.OFF
    private var shiftTapped = 0L
    /** A symbol was typed from the symbols page: the next space goes back to the letters. */
    private var symbolTyped = false

    /** English for this field only (a password, an address), without changing what the person last chose. */
    private var english = false
    private var privateField = false

    /** The field is one that starts in English. */
    private var latinField = false
    private var shown: BoardState? = null

    /** The dictionary and the person's words are open. */
    var ready = false
        private set
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var gone = false

    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
        boards = Boards(this)
        english = settings.english
        typing = Typing(Engine().apply { applySettings(settings.engineJson()) }, { currentInputConnection }, { rows, selected -> view?.showRows(rows, selected) })
        typing.use(english, boards.fixed(settings.layout))
        settings.store.registerOnSharedPreferenceChangeListener(this)
        current = this
        load()
    }

    /** Opens an engine with the dictionary on the worker thread, then hands it over. Typing works meanwhile. */
    private fun load() {
        worker.execute {
            val engine = Engine()
            Files.dictionary(this)?.let { engine.loadDictionary(it.path) }
            engine.openUserData(Files.userData(this).path)
            main.post {
                if (gone) return@post engine.close()
                engine.applySettings(settings.engineJson())
                typing.replaceEngine(engine)
                ready = true
            }
        }
    }

    override fun onDestroy() {
        gone = true
        current = null
        settings.store.unregisterOnSharedPreferenceChangeListener(this)
        worker.shutdown()
        typing.close()
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(store: SharedPreferences?, key: String?) {
        if (key == Settings.ENGLISH) return
        if (key != Settings.AGREEMENT && key != Settings.VIBRATE && key != Settings.PREVIEW) {
            typing.applySettings(settings.engineJson())
            typing.use(english, boards.fixed(settings.layout))
        }
        refresh()
    }

    // ---- The view -----------------------------------------------------------------------------------------------------------

    override fun onCreateInputView(): View {
        shown = null
        return InputView(this, this).also {
            view = it
            refresh()
        }
    }

    override fun onWindowShown() {
        super.onWindowShown()
        matchSystemBar()
    }

    /** The system's own buttons under the keys (hide, other keyboards) are dark on the light ground and light on the dark one. */
    @Suppress("DEPRECATION")
    private fun matchSystemBar() {
        val w = window?.window ?: return
        val light = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
        if (Build.VERSION.SDK_INT >= 27) w.navigationBarColor = getColor(R.color.keyboard)
        if (Build.VERSION.SDK_INT >= 30) {
            val flag = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            w.insetsController?.setSystemBarsAppearance(if (light) flag else 0, flag)
        } else if (Build.VERSION.SDK_INT >= 27) {
            val flag = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            w.decorView.systemUiVisibility = w.decorView.systemUiVisibility.let { if (light) it or flag else it and flag.inv() }
        }
    }

    /** The app stays in view when the phone is sideways. */
    override fun onEvaluateFullscreenMode() = false

    override fun onConfigurationChanged(newConfig: Configuration) {
        typing.finish()
        super.onConfigurationChanged(newConfig)
    }

    private fun refresh() {
        val v = view ?: return
        v.setGate(!settings.accepted)
        v.keyboard.vibrate = settings.flag(Settings.VIBRATE)
        v.keyboard.preview = settings.flag(Settings.PREVIEW) && !privateField && !v.tablet
        v.keyboard.shift = shift
        val state = BoardState(
            layout = if (english) Boards.ENGLISH else settings.layout,
            page = page,
            shift = shift != Shift.OFF,
            tablet = v.tablet,
            banglaDigits = settings.flag(Settings.DIGITS),
            dari = settings.flag(Settings.DARI),
            enterIcon = enter().first,
            enterDescription = enter().second,
            fieldKey = fieldKey(),
        )
        if (state != shown) {
            shown = state
            v.fit(boards.build(state))
        }
        v.setNote(if (privateField) getString(R.string.note_private) else getString(R.string.app_name))
    }

    // ---- Fields ------------------------------------------------------------------------------------------------------------

    override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        editor = attribute
        privateField = isPrivate(attribute)
        if (restarting) {
            typing.restart(attribute.initialSelStart, attribute.initialSelEnd, privateField)
        } else {
            typing.begin(attribute.initialSelStart, attribute.initialSelEnd, privateField)
        }
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        // A web page names its field only once it is tapped: that comes as the same field started anew.
        val latin = wantsLatin(info)
        if (!restarting || latin != latinField) {
            latinField = latin
            page = if (isNumber(info)) Page.NUMBERS else Page.LETTERS
            shift = Shift.OFF
            val wanted = settings.english || latin
            if (wanted != english) {
                english = wanted
                typing.use(english, boards.fixed(settings.layout))
            }
        }
        capitals()
        refresh()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        typing.finish()
        view?.keyboard?.cancelTouches()
        super.onFinishInputView(finishingInput)
    }

    override fun onFinishInput() {
        typing.finish()
        super.onFinishInput()
    }

    override fun onUpdateSelection(oldStart: Int, oldEnd: Int, newStart: Int, newEnd: Int, composingStart: Int, composingEnd: Int) {
        super.onUpdateSelection(oldStart, oldEnd, newStart, newEnd, composingStart, composingEnd)
        typing.selectionChanged(newStart, newEnd, composingStart, composingEnd)
        capitals()
    }

    private fun kind(info: EditorInfo) = info.inputType and InputType.TYPE_MASK_CLASS
    private fun variation(info: EditorInfo) = info.inputType and InputType.TYPE_MASK_VARIATION
    private fun isText(info: EditorInfo) = kind(info) == InputType.TYPE_CLASS_TEXT
    private fun isNumber(info: EditorInfo) = kind(info).let { it == InputType.TYPE_CLASS_NUMBER || it == InputType.TYPE_CLASS_PHONE || it == InputType.TYPE_CLASS_DATETIME }

    private fun isPassword(info: EditorInfo) = when (kind(info)) {
        InputType.TYPE_CLASS_TEXT -> variation(info).let {
            it == InputType.TYPE_TEXT_VARIATION_PASSWORD || it == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD || it == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        }
        InputType.TYPE_CLASS_NUMBER -> variation(info) == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        else -> false
    }

    /** Passwords, and fields that ask for no learning or no suggestions: nothing is suggested and nothing learned. */
    private fun isPrivate(info: EditorInfo) = isPassword(info) ||
        info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0 ||
        isText(info) && info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0

    private fun isEmail(info: EditorInfo) = isText(info) && variation(info).let { it == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || it == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS }
    private fun isAddress(info: EditorInfo) = isText(info) && variation(info) == InputType.TYPE_TEXT_VARIATION_URI

    /** Fields that start in English: the language key still gives Bangla. */
    private fun wantsLatin(info: EditorInfo) = isPassword(info) || isEmail(info) || isAddress(info) || info.inputType == InputType.TYPE_NULL ||
        info.imeOptions and EditorInfo.IME_FLAG_FORCE_ASCII != 0

    private fun fieldKey() = if (isEmail(editor)) "@" else if (isAddress(editor)) "/" else ""

    // ---- Keys --------------------------------------------------------------------------------------------------------------

    override fun onKey(action: Action) {
        if (!settings.accepted) return
        when (action) {
            is Action.Type -> {
                typing.type(action.keys)
                letterTyped()
            }
            is Action.Text -> {
                typing.text(action.text)
                if (!action.text[0].isDigit()) symbolTyped = true
                letterTyped()
            }
            Action.Space -> {
                typing.space()
                if (symbolTyped && page != Page.NUMBERS) page = Page.LETTERS
                symbolTyped = false
            }
            Action.Backspace -> typing.backspace()
            Action.Enter -> pressEnter()
            Action.Shift -> pressShift()
            Action.Hide -> onHide()
            Action.Letters -> page = Page.LETTERS
            Action.Symbols -> {
                page = Page.SYMBOLS
                symbolTyped = false
            }
            Action.MoreSymbols -> page = Page.MORE_SYMBOLS
            Action.Language -> language(!english)
            is Action.Layout -> {
                if (action.id != Boards.ENGLISH) settings.layout = action.id
                language(action.id == Boards.ENGLISH)
            }
            Action.OtherKeyboards -> onOtherKeyboards()
        }
        refresh()
    }

    private fun language(toEnglish: Boolean) {
        english = toEnglish
        // In a password or an address the choice is for that field only.
        if (!wantsLatin(editor)) settings.english = toEnglish
        page = Page.LETTERS
        shift = Shift.OFF
        typing.use(english, boards.fixed(settings.layout))
        capitals()
    }

    private fun letterTyped() {
        if (shift == Shift.ONCE && view?.keyboard?.shiftHeld != true) shift = Shift.OFF
    }

    /** A tap: the next letter. Two quick taps: locked. */
    private fun pressShift() {
        val now = SystemClock.uptimeMillis()
        shift = when (shift) {
            Shift.OFF -> Shift.ONCE
            Shift.ONCE -> if (now - shiftTapped < DOUBLE_TAP) Shift.LOCKED else Shift.OFF
            Shift.LOCKED -> Shift.OFF
        }
        shiftTapped = now
    }

    override fun onShiftReleased() {
        shift = Shift.OFF
        refresh()
    }

    /** English sentences start with a capital where the text box asks for it. Bangla has none, and in Phonetic they mean other letters. */
    private fun capitals() {
        if (!english || page != Page.LETTERS || shift == Shift.LOCKED || !isText(editor) || view?.keyboard?.shiftHeld == true) return
        val caps = editor.inputType and (InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        if (caps == 0) return
        val now = if ((currentInputConnection?.getCursorCapsMode(caps) ?: 0) != 0) Shift.ONCE else Shift.OFF
        if (now != shift) {
            shift = now
            refresh()
        }
    }

    // ---- Enter -------------------------------------------------------------------------------------------------------------

    private fun enterAction(): Int =
        if (editor.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) EditorInfo.IME_ACTION_NONE else editor.imeOptions and EditorInfo.IME_MASK_ACTION

    private fun enter(): Pair<Int, Int> = when (enterAction()) {
        EditorInfo.IME_ACTION_SEARCH -> R.drawable.ic_search to R.string.key_search
        EditorInfo.IME_ACTION_SEND -> R.drawable.ic_arrow_right to R.string.key_send
        EditorInfo.IME_ACTION_GO, EditorInfo.IME_ACTION_NEXT -> R.drawable.ic_arrow_right to R.string.key_next
        EditorInfo.IME_ACTION_PREVIOUS -> R.drawable.ic_arrow_left to R.string.key_previous
        EditorInfo.IME_ACTION_DONE -> R.drawable.ic_check to R.string.key_done
        else -> R.drawable.ic_corner_down_left to R.string.key_enter
    }

    private fun pressEnter() {
        typing.enter()
        val ic = currentInputConnection ?: return
        val action = enterAction()
        when {
            editor.actionLabel != null && editor.actionId != 0 -> ic.performEditorAction(editor.actionId)
            action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED -> ic.performEditorAction(action)
            isText(editor) && editor.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0 -> typing.newLine()
            // One line and no action named: the app decides what the Enter key does.
            else -> sendDownUpKeyEvents(android.view.KeyEvent.KEYCODE_ENTER)
        }
    }

    // ---- The strip and the gate ----------------------------------------------------------------------------------------------

    override fun onPick(row: Int, word: String) = typing.pick(row, word)
    override fun onSlide(steps: Int) = typing.moveCursor(steps)
    override fun onHide() = requestHideSelf(0)
    override fun onOtherKeyboards() = getSystemService(InputMethodManager::class.java).showInputMethodPicker()
    override fun onOpenApp() = open(MainActivity::class.java)
    override fun onSettings() = open(SettingsActivity::class.java)

    private fun open(screen: Class<*>) {
        requestHideSelf(0)
        startActivity(Intent(this, screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }

    companion object {
        private const val DOUBLE_TAP = 300L

        /** The running keyboard, for the tests in Android/app/src/androidTest. */
        var current: LikhonService? = null
            private set
    }
}
