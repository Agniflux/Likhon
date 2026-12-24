// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.content.Context
import org.json.JSONObject

/** What a key does. */
sealed interface Action {
    /** Characters for the engine (Bangla), or typed as they are (English). */
    data class Type(val keys: String) : Action

    /** Exactly this text, whatever the layout. */
    data class Text(val text: String) : Action

    /** Switches to a layout, or to English. */
    data class Layout(val id: String) : Action
    data object Space : Action
    data object Shift : Action
    data object Backspace : Action
    data object Enter : Action
    data object Language : Action
    data object OtherKeyboards : Action
    data object Letters : Action
    data object Symbols : Action
    data object MoreSymbols : Action
}

/** One choice in the list a long press opens. */
data class Choice(val label: String, val action: Action)

/** A key: [label] or [icon], [hint] in the corner, and [width] in units of its row. */
data class Key(
    val label: String,
    val action: Action,
    val width: Float = 1f,
    val hint: String = "",
    val choices: List<Choice> = emptyList(),
    val icon: Int = 0,
    /** The choice a long press starts on. */
    val first: Int = 0,
    /** What a screen reader says, when the label alone does not tell. */
    val description: Int = 0,
) {
    /** The keys at the ends of the bottom row are pills, as on the keyboards phones come with. */
    val pill get() = action == Action.Symbols || action == Action.Letters || action == Action.Enter

    /** Shift, Backspace, Enter and the like: a different ground from the letters. */
    val special get() = action !is Action.Type && action !is Action.Text && action != Action.Space
}

/** A row of keys, with empty space (in key units) before and after. The nearest key takes a touch there. */
class Row(val keys: List<Key>, val before: Float = 0f, val after: Float = 0f) {
    val units = before + after + keys.sumOf { it.width.toDouble() }.toFloat()
}

class Board(val rows: List<Row>)

enum class Page { LETTERS, SYMBOLS, MORE_SYMBOLS, NUMBERS }

/** Everything that decides which keys are shown. */
data class BoardState(
    val layout: String,
    val page: Page = Page.LETTERS,
    val shift: Boolean = false,
    val tablet: Boolean = false,
    val banglaDigits: Boolean = false,
    val dari: Boolean = true,
    val enterIcon: Int = R.drawable.ic_corner_down_left,
    val enterDescription: Int = R.string.key_enter,
    /** A key that suits the field instead of the comma: "@" for email, "/" for a web address. */
    val fieldKey: String = "",
)

/** A fixed layout's keys, from the same file the engine types with (Source/assets/layouts/avro). */
class FixedLayout(json: String) {
    /** Up to four texts for one key: plain, Shift, AltGr, Shift+AltGr. */
    class Levels(val normal: String?, val shift: String?, val altgr: String?, val shiftAltgr: String?)

    val keys: Map<Char, Levels> = JSONObject(json).getJSONObject("keys").let { all ->
        all.keys().asSequence().associate { name ->
            val k = all.getJSONObject(name)
            fun level(n: String) = if (k.has(n)) k.getString(n) else null
            name[0] to Levels(level("normal"), level("shift"), level("altgr"), level("shiftAltgr"))
        }
    }

    /** The character that types [text] through the engine, or null. */
    fun keyFor(text: String): Char? =
        keys.entries.firstOrNull { it.value.normal == text }?.key ?: keys.entries.firstOrNull { it.value.shift == text }?.let { shifted(it.key) }

    /** What the engine makes of the character [ch], before it forms full vowels. */
    fun textFor(ch: Char): String? = keys[ch]?.normal ?: keys.entries.firstOrNull { shifted(it.key) == ch }?.value?.shift

    companion object {
        private const val PLAIN = "1234567890-=[]\\;',./`"
        private const val SHIFTED = "!@#\$%^&*()_+{}|:\"<>?~"

        /** The character Shift and the key [ch] give on a US keyboard: how a fixed layout's keys are named. */
        fun shifted(ch: Char): Char = PLAIN.indexOf(ch).let { if (it >= 0) SHIFTED[it] else ch.uppercaseChar() }
    }
}

/** Builds the keys for each layout and page. */
class Boards(private val fixed: Map<String, FixedLayout>) {
    constructor(context: Context) : this(
        Settings.LAYOUTS.filter { it != Settings.PHONETIC }.associateWith { id ->
            FixedLayout(context.assets.open("layouts/$id.json").use { it.readBytes().toString(Charsets.UTF_8) })
        },
    )

    fun fixed(id: String): FixedLayout? = fixed[id]

    fun build(s: BoardState): Board = when (s.page) {
        Page.NUMBERS -> numbers(s)
        Page.SYMBOLS -> symbols(s, SYMBOLS, Key("=\\<", Action.MoreSymbols, 1.5f, description = R.string.key_more_symbols))
        Page.MORE_SYMBOLS -> symbols(s, MORE_SYMBOLS, Key("?123", Action.Symbols, 1.5f, description = R.string.key_symbols))
        Page.LETTERS -> if (s.tablet) wide(s) else narrow(s)
    }

    // ---- One letter key ------------------------------------------------------------------------------------------

    private fun letter(s: BoardState, ch: Char): Key = when (val f = fixed[s.layout]) {
        null -> latin(s, ch)
        else -> bangla(f, s, ch)
    }

    /** Phonetic and English: a Latin letter. */
    private fun latin(s: BoardState, ch: Char): Key {
        val english = s.layout == ENGLISH
        val out = if (s.shift) FixedLayout.shifted(ch) else ch
        val choices = mutableListOf<Choice>()
        var hint = ""
        val top = TOP.indexOf(ch)
        if (top >= 0 && !s.tablet) {
            hint = digit(top, s)
            choices += Choice(hint, Action.Text(hint))
        }
        if (ch.isLetter()) {
            val other = if (s.shift) ch else FixedLayout.shifted(ch)
            if (!english) choices += Choice("$other", Action.Type("$other"))
            if (english) ACCENTS[ch]?.forEach { a -> (if (s.shift) a.uppercase() else "$a").let { choices += Choice(it, Action.Type(it)) } }
        }
        val label = if (out == '.' && !english && s.dari) DARI else "$out"
        return Key(label, Action.Type("$out"), hint = hint, choices = choices)
    }

    /** A fixed layout's key: named by its place on a US keyboard, labelled by the layout file. */
    private fun bangla(f: FixedLayout, s: BoardState, ch: Char): Key {
        val k = f.keys[ch] ?: return latin(s, ch)
        val shifted = s.shift && k.shift != null
        val text = (if (shifted) k.shift else k.normal) ?: return latin(s, ch)
        val choices = mutableListOf<Choice>()
        if (!shifted && k.shift != null) choices += Choice(name(k.shift), Action.Type("${FixedLayout.shifted(ch)}"))
        // Hasant is where the two joining marks belong; a phone has no keys of their own for them.
        if (text == HASANT && !s.tablet) {
            for (mark in listOf(ZWNJ, ZWJ)) f.keyFor(mark)?.let { choices += Choice(name(mark), Action.Type("$it")) }
        }
        // The engine has no AltGr yet, so these are typed as they are. The ones after which a vowel sign would then
        // come out wrong (they are consonants) are left out.
        for (level in listOf(k.altgr, k.shiftAltgr)) {
            if (level != null && level !in NEEDS_ALTGR && choices.none { it.label == name(level) }) choices += Choice(name(level), Action.Text(level))
        }
        if (ch.isDigit()) choices += Choice("$ch", Action.Text("$ch"))
        val hint = if (!shifted && k.shift != null && k.shift.length == 1) name(k.shift).takeIf { it.length == 1 }.orEmpty() else ""
        return Key(name(text), Action.Type("${if (shifted) FixedLayout.shifted(ch) else ch}"), hint = hint, choices = choices)
    }

    private fun name(text: String) = when (text) {
        ZWNJ -> "ZWNJ"
        ZWJ -> "ZWJ"
        else -> text
    }

    private fun digit(i: Int, s: BoardState): String {
        val d = (i + 1) % 10
        return if (s.banglaDigits && s.layout != ENGLISH) "${'০' + d}" else "$d"
    }

    // ---- Phones ---------------------------------------------------------------------------------------------------

    private fun narrow(s: BoardState): Board {
        val f = fixed[s.layout]
        val rows = mutableListOf<Row>()
        // Fixed layouts keep letters above the digits (ঞ, ৎ), so they get the digit row too.
        if (f != null) rows += Row("1234567890".map { letter(s, it) })
        rows += Row(TOP.map { letter(s, it) })
        // Some keep vowel signs on the bracket and slash keys: those go where a phone has room.
        fun extra(chars: String) = if (f == null) "" else chars.filter { f.keys[it]?.normal?.first()?.let(::isBangla) == true }
        val middle = "asdfghjkl" + extra("[]")
        rows += Row(middle.map { letter(s, it) }, before = if (middle.length < 10) 0.5f else 0f, after = if (middle.length < 10) 0.5f else 0f)
        rows += Row(listOf(shift(1.5f)) + ("zxcvbnm" + extra("/")).map { letter(s, it) } + backspace(1.5f))
        rows += bottom(s)
        return Board(rows)
    }

    private fun bottom(s: BoardState) = Row(
        listOf(
            Key("?123", Action.Symbols, 1.5f, description = R.string.key_symbols),
            comma(s),
            language(s),
            space(s, 4f),
            fullStop(s),
            enter(s, 1.5f),
        ),
    )

    private fun comma(s: BoardState): Key {
        if (s.fieldKey.isNotEmpty() && s.layout == ENGLISH) return Key(s.fieldKey, Action.Text(s.fieldKey), choices = listOf(Choice(",", Action.Text(","))))
        val k = letter(s.copy(shift = s.shift && fixed[s.layout] != null), ',')
        // Marks that belong to the word being typed: the engine's own keys for them.
        return if (s.layout == Settings.PHONETIC) k.copy(hint = "ঁ", choices = listOf(Choice("ঁ", Action.Type("^")), Choice("ঃ", Action.Type(":")), Choice(HASANT, Action.Type(",,")))) else k
    }

    private fun fullStop(s: BoardState): Key {
        val k = letter(s.copy(shift = s.shift && fixed[s.layout] != null), '.')
        val more = (if (s.layout == ENGLISH) listOf("?", "!", ",", ":", ";", "'", "\"") else listOf("?", "!", ".", DARI, "॥", ":", ";", "৳"))
            .filter { it != k.label }.map { Choice(it, Action.Text(it)) }
        return k.copy(choices = k.choices + more, hint = k.hint.ifEmpty { "?" })
    }

    // ---- Tablets: every key of a full keyboard ----------------------------------------------------------------------

    private fun wide(s: BoardState): Board {
        fun keys(chars: String) = chars.map { letter(s, it) }
        return Board(
            listOf(
                Row(keys("`1234567890-=") + backspace(1.5f)),
                Row(keys("qwertyuiop[]") + letter(s, '\\').copy(width = 1.5f), before = 1f),
                Row(keys("asdfghjkl;'") + enter(s, 2.25f), before = 1.25f),
                Row(listOf(shift(1.75f)) + keys("zxcvbnm,./") + shift(2.75f)),
                Row(
                    listOf(
                        Key("?123", Action.Symbols, 1.75f, description = R.string.key_symbols),
                        language(s).copy(width = 1.5f),
                        space(s, 7.75f),
                        fullStop(s.copy(shift = false)).copy(width = 1.5f),
                        Key("?123", Action.Symbols, 2f, description = R.string.key_symbols),
                    ),
                ),
            ),
        )
    }

    // ---- Symbols and numbers ------------------------------------------------------------------------------------------

    /** What each key shows is what it types, in every layout. */
    private fun symbols(s: BoardState, rows: List<String>, other: Key): Board {
        fun keys(chars: String) = chars.map { c -> Key("$c", Action.Text("$c"), choices = SYMBOL_CHOICES[c].orEmpty().map { Choice("$it", Action.Text("$it")) }) }
        val digits = (0..9).map { i ->
            val shown = digit(i, s)
            val latin = "${(i + 1) % 10}"
            val bangla = "${'০' + (i + 1) % 10}"
            val second = if (shown == latin) bangla else latin
            Key(shown, Action.Text(shown), hint = second, choices = listOf(Choice(second, Action.Text(second))))
        }
        return Board(
            listOf(
                Row(digits),
                Row(keys(rows[0])),
                Row(listOf(other) + keys(rows[1]) + backspace(1.5f)),
                Row(
                    listOf(
                        Key(if (s.layout == ENGLISH) "ABC" else "কখগ", Action.Letters, 1.5f, description = R.string.key_letters),
                        Key(",", Action.Text(",")),
                        language(s),
                        space(s, 4f),
                        Key(".", Action.Text("."), choices = listOf(DARI, "॥", "…").map { Choice(it, Action.Text(it)) }),
                        enter(s, 1.5f),
                    ),
                ),
            ),
        )
    }

    /** Number, phone and date fields take Latin digits only. */
    private fun numbers(s: BoardState): Board {
        fun keys(chars: String) = chars.map { Key("$it", Action.Text("$it")) }
        return Board(
            listOf(
                Row(keys("123") + keys("-")),
                Row(keys("456") + keys("/")),
                Row(keys("789") + backspace(1f)),
                Row(keys(".0") + Key(",", Action.Text(","), choices = listOf("+", "*", "#", ":", "(", ")").map { Choice(it, Action.Text(it)) }, hint = "+") + enter(s, 1f)),
            ),
        )
    }

    // ---- Keys every board has ------------------------------------------------------------------------------------------

    private fun shift(width: Float) = Key("", Action.Shift, width, icon = R.drawable.ic_arrow_up, description = R.string.key_shift)
    private fun backspace(width: Float) = Key("⌫", Action.Backspace, width, description = R.string.key_backspace)
    private fun enter(s: BoardState, width: Float) = Key("", Action.Enter, width, icon = s.enterIcon, description = s.enterDescription)
    private fun space(s: BoardState, width: Float) = Key(NAMES.getValue(s.layout), Action.Space, width, description = R.string.key_space)

    /** Tap: Bangla or English. Long press: every layout, starting on the one in use, and the phone's other keyboards. */
    private fun language(s: BoardState) = Key(
        "", Action.Language, hint = "…", first = NAMES.keys.indexOf(s.layout), icon = R.drawable.ic_languages, description = R.string.key_language,
        choices = NAMES.map { (id, name) -> Choice(name, Action.Layout(id)) } + Choice("…", Action.OtherKeyboards),
    )

    companion object {
        const val ENGLISH = "english"
        const val DARI = "।"
        const val HASANT = "\u09CD"
        const val ZWNJ = "\u200C"
        const val ZWJ = "\u200D"
        private const val TOP = "qwertyuiop"

        /** Assamese ra and wa, and the nukta. */
        private val NEEDS_ALTGR = setOf("ৰ", "ৱ", "\u09BC")

        /** The layouts by their own names, as shown on the space bar. */
        val NAMES = linkedMapOf(Settings.PHONETIC to "ফোনেটিক", "probhat" to "প্রভাত", "jatiya" to "জাতীয়", ENGLISH to "English")

        private val SYMBOLS = listOf("@#৳%&-+()/", "*\"':;!?")
        private val MORE_SYMBOLS = listOf("~`|•√π÷×°=", "।॥{}[]\\")
        private val SYMBOL_CHOICES = mapOf('~' to "^", '৳' to "$€£₹", '-' to "–—_", '+' to "±=", '(' to "[{<", ')' to "]}>", '"' to "“”«»", '\'' to "‘’", '/' to "\\|", '।' to "॥")
        private val ACCENTS = mapOf('a' to "àáâäãå", 'c' to "ç", 'e' to "èéêë", 'i' to "ìíîï", 'n' to "ñ", 'o' to "òóôöõ", 's' to "ß", 'u' to "ùúûü", 'y' to "ýÿ")

        fun isBangla(c: Char) = c in '\u0980'..'\u09FF' || c == '।' || c == '॥'
    }
}
