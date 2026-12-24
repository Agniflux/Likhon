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
    data object Hide : Action
    data object Settings : Action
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
    /** Empty room before the key, in the same units. Touches there still go to the nearest key. */
    val gap: Float = 0f,
) {
    /** Shift, Backspace, Enter and the like: a different ground from the letters. */
    val special get() = action !is Action.Type && action !is Action.Text && action != Action.Space
}

class Row(val keys: List<Key>) {
    val units = keys.sumOf { (it.gap + it.width).toDouble() }.toFloat()
}

/** The rows, all on one grid as wide as the widest of them; a shorter row stands in the middle. */
class Board(val rows: List<Row>) {
    val units = rows.maxOfOrNull { it.units } ?: 1f
}

enum class Page { LETTERS, SYMBOLS, MORE_SYMBOLS, NUMBERS }

/** Everything that decides which keys are shown. */
data class BoardState(
    val layout: String,
    val page: Page = Page.LETTERS,
    val shift: Boolean = false,
    val tablet: Boolean = false,
    val banglaDigits: Boolean = false,
    val dari: Boolean = true,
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

/**
 * Builds the keys for each layout and page: the rows of .github/plans/phones-look.md, the same as on iPhone and iPad.
 */
class Boards(private val fixed: Map<String, FixedLayout>) {
    constructor(context: Context) : this(
        Settings.LAYOUTS.filter { it != Settings.PHONETIC }.associateWith { id ->
            FixedLayout(context.assets.open("layouts/$id.json").use { it.readBytes().toString(Charsets.UTF_8) })
        },
    )

    fun fixed(id: String): FixedLayout? = fixed[id]

    fun build(s: BoardState): Board = when (s.page) {
        Page.NUMBERS -> numbers(s)
        Page.SYMBOLS -> symbols(s, more = false)
        Page.MORE_SYMBOLS -> symbols(s, more = true)
        Page.LETTERS -> if (s.tablet) wide(s) else narrow(s)
    }

    // ---- Letters ---------------------------------------------------------------------------------------------------

    private fun texts(all: Iterable<String>) = all.map { Choice(name(it), Action.Text(it)) }
    private fun texts(all: String) = texts(all.map { "$it" })
    private fun plain(text: String, more: String = "") = Key(name(text), Action.Text(text), choices = texts(more))

    /** Phonetic and English: a Latin letter. [digit] is the one a phone keeps on the top row. */
    private fun latin(s: BoardState, ch: Char, digit: Char? = null): Key {
        val english = s.layout == ENGLISH
        val out = if (s.shift) FixedLayout.shifted(ch) else ch
        val other = if (s.shift) ch else FixedLayout.shifted(ch)
        // What a hold gives first, small in the corner: digits on the top row (a tablet has its own), signs on the others.
        val hint = if (digit != null) digit(digit, s) else HELD[ch]?.let { if (it == '$' && !english) "৳" else "$it" }.orEmpty()
        val choices = mutableListOf<Choice>()
        if (hint.isNotEmpty()) choices += Choice(hint, Action.Text(hint))
        choices += Choice("$other", Action.Type("$other"))
        if (english) ACCENTS[ch]?.forEach { a -> (if (s.shift) a.uppercase() else "$a").let { choices += Choice(it, Action.Type(it)) } }
        return Key("$out", Action.Type("$out"), hint = hint, choices = choices)
    }

    /** A fixed layout's key: named by its place on a US keyboard, labelled by the layout file. */
    private fun fixedKey(f: FixedLayout, s: BoardState, ch: Char): Key {
        val k = f.keys[ch] ?: return plain("$ch")
        val normal = k.normal?.let { Choice(name(it), Action.Type("$ch")) }
        val shift = k.shift?.let { Choice(name(it), Action.Type("${FixedLayout.shifted(ch)}")) }
        val main = (if (s.shift) shift ?: normal else normal) ?: return plain("$ch")
        val choices = mutableListOf<Choice>()
        (if (s.shift) normal else shift)?.let { if (it != main) choices += it }
        // The engine has no AltGr yet, so these are typed as they are. The ones after which a vowel sign would then
        // come out wrong (they are consonants) are left out.
        for (level in listOf(k.altgr, k.shiftAltgr)) if (level != null && level !in NEEDS_ALTGR) choices += Choice(name(level), Action.Text(level))
        if (ch.isDigit()) choices += Choice("$ch", Action.Text("$ch"))
        return Key(main.label, main.action, hint = if (s.shift) "" else choices.firstOrNull()?.label.orEmpty(), choices = choices)
    }

    private fun name(text: String) = when (text) {
        ZWNJ -> "ZWNJ"
        ZWJ -> "ZWJ"
        else -> text
    }

    private fun digit(latin: Char, s: BoardState) = if (s.banglaDigits && s.layout != ENGLISH) "${'০' + (latin - '0')}" else "$latin"

    private fun digitKey(latin: Char, s: BoardState): Key {
        val shown = digit(latin, s)
        val other = if (shown == "$latin") "${'০' + (latin - '0')}" else "$latin"
        return Key(shown, Action.Text(shown), hint = if (s.tablet) "" else other, choices = texts(other))
    }

    // ---- Phones ---------------------------------------------------------------------------------------------------

    private fun narrow(s: BoardState): Board {
        val f = fixed[s.layout] ?: return board(
            s, 10f,
            TOP.zip(DIGITS).map { (c, d) -> latin(s, c, d) },
            "asdfghjkl".map { latin(s, it) },
            listOf(shift(1.5f)) + "zxcvbnm".map { latin(s, it) } + backspace(1.5f),
        )
        // The digit row too, because signs sit above the digits (ঞ, ৎ), and the bracket and slash keys where they hold a
        // Bangla sign.
        fun extra(chars: String) = chars.filter { c -> f.keys[c]?.normal?.let { it[0] in '\u0980'..'\u09FF' } == true }
        fun keys(chars: String) = chars.map { c ->
            val k = fixedKey(f, s, c)
            // The joiners belong with the hasant: a phone has no keys of their own for them.
            if (k.label != HASANT) k else k.copy(choices = k.choices + listOf(ZWNJ, ZWJ).mapNotNull { mark -> f.keyFor(mark)?.let { Choice(name(mark), Action.Type("$it")) } })
        }
        val middle = "asdfghjkl" + extra("[]")
        val units = maxOf(10, middle.length).toFloat()
        return board(
            s, units, fill(keys(DIGITS), units), fill(keys(TOP), units), keys(middle),
            fill(listOf(shift(1.5f)) + keys("zxcvbnm" + extra("/")) + backspace(1.5f), units),
        )
    }

    /** Stretches a row to the whole width. */
    private fun fill(row: List<Key>, units: Float) = (units / Row(row).units).let { by -> row.map { it.copy(width = it.width * by, gap = it.gap * by) } }

    private fun board(s: BoardState, units: Float, vararg rows: List<Key>) = Board(rows.map(::Row) + bottom(s, units))

    private fun bottom(s: BoardState, units: Float): Row {
        val u = units / 10
        val letters = s.page == Page.LETTERS
        val wide = s.tablet && letters
        val page = if (letters) Key("?123", Action.Symbols, (if (wide) 1.3f else 1.25f) * u, description = R.string.key_symbols)
        else Key(if (s.layout == ENGLISH) "ABC" else "কখগ", Action.Letters, 1.25f * u, description = R.string.key_letters)
        val left = mutableListOf(page)
        val right: List<Key>
        if (wide) {
            // The wide letter pages have the comma, the stop and Enter in their own rows.
            left += language(s, 1.2f * u)
            right = listOf(settings(u), Key("", Action.Hide, 1.3f * u, icon = R.drawable.ic_chevron_down, description = R.string.key_hide))
        } else {
            left += (if (letters) comma(s) else plain(",")).copy(width = u)
            left += language(s, u)
            right = listOf(settings(u), (if (letters) fullStop(s) else plain(".", "।॥…")).copy(width = u), enter(s, 1.5f * u))
        }
        val taken = (left + right).sumOf { it.width.toDouble() }.toFloat()
        return Row(left + Key(NAMES.getValue(s.layout), Action.Space, units - taken, description = R.string.key_space) + right)
    }

    private fun comma(s: BoardState): Key {
        if (s.layout == ENGLISH) return if (s.fieldKey.isEmpty()) plain(",") else plain(s.fieldKey, ",")
        fixed[s.layout]?.let { return fixedKey(it, s, ',') }
        // Marks that belong to the word being typed: the engine's own keys for them.
        return Key(",", Action.Text(","), hint = "ঁ", choices = listOf(Choice("ঁ", Action.Type("^")), Choice("ঃ", Action.Type(":")), Choice(HASANT, Action.Type(",,"))))
    }

    /** The full stop, or the dari. In Phonetic the engine makes the dari, and a second one a full stop, as on every system. */
    private fun fullStop(s: BoardState): Key {
        val english = s.layout == ENGLISH
        val f = fixed[s.layout]
        val k = when {
            f != null -> fixedKey(f, s, '.')
            english || !s.dari -> plain(".")
            else -> Key(DARI, Action.Type("."))
        }
        val signs = (if (english) "?!,:;'\"" else "?!.।॥:;৳").map { "$it" }.filter { sign -> sign != k.label && k.choices.none { it.label == sign } }
        val choices = k.choices + texts(signs)
        return k.copy(choices = choices, hint = if (s.tablet) k.hint else choices.first().label)
    }

    // ---- Tablets --------------------------------------------------------------------------------------------------------

    private fun wide(s: BoardState): Board {
        fun List<Key>.after(gap: Float) = listOf(first().copy(gap = gap)) + drop(1)
        // Probhat and Jatiya use every key of a full keyboard, each in its place.
        fixed[s.layout]?.let { f ->
            fun keys(chars: String) = chars.map { fixedKey(f, s, it) }
            return board(
                s, 14.5f,
                keys("`1234567890-=") + backspace(1.5f),
                keys("$TOP[]\\").after(1.5f),
                keys("asdfghjkl;'").after(1.75f) + enter(s, 1.75f),
                listOf(shift(2.25f)) + keys("zxcvbnm,./") + shift(2.25f),
            )
        }
        fun keys(chars: String) = chars.map { latin(s, it) }
        return board(
            s, 11.5f,
            DIGITS.map { digitKey(it, s) } + backspace(1.5f),
            keys(TOP).after(0.5f) + plain("-", "–—_"),
            keys("asdfghjkl").after(0.75f) + enter(s, 1.75f),
            listOf(shift(1f)) + keys("zxcvbnm") + listOf(comma(s), fullStop(s), plain("?", "!¿")).map { it.copy(width = 0.8f) } + shift(1.1f),
        )
    }

    // ---- Symbols and numbers ------------------------------------------------------------------------------------------

    /** What each key shows is what it types, in every layout. */
    private fun symbols(s: BoardState, more: Boolean): Board {
        fun keys(chars: String) = chars.map { plain("$it", MORE[it].orEmpty()) }
        val other = if (more) Key("?123", Action.Symbols, 1.5f, description = R.string.key_symbols) else Key("=\\<", Action.MoreSymbols, 1.5f, description = R.string.key_more_symbols)
        return board(
            s, 10f,
            DIGITS.map { digitKey(it, s) },
            keys(if (more) "~`|•√π÷×°=" else "@#৳%&-+()/"),
            listOf(other) + keys(if (more) "।॥{}[]\\" else "*\"':;!?") + backspace(1.5f),
        )
    }

    /** Number, phone and date fields take Latin digits only. */
    private fun numbers(s: BoardState): Board {
        fun keys(chars: String) = chars.map { plain("$it") }
        return Board(
            listOf(
                Row(keys("123-")),
                Row(keys("456/")),
                Row(keys("789") + backspace(1f)),
                Row(keys(".0") + plain(",", "+*#:()").copy(hint = "+") + enter(s, 1f)),
            ),
        )
    }

    // ---- Keys every board has ------------------------------------------------------------------------------------------

    private fun shift(width: Float) = Key("", Action.Shift, width, icon = R.drawable.ic_arrow_up, description = R.string.key_shift)
    private fun backspace(width: Float) = Key("", Action.Backspace, width, icon = R.drawable.ic_backspace, description = R.string.key_backspace)

    /** Always the same sign; a screen reader says what it does in this field. */
    private fun enter(s: BoardState, width: Float) = Key("", Action.Enter, width, icon = R.drawable.ic_corner_down_left, description = s.enterDescription)

    /** The gear, right of the space bar. There is no globe key: Android shows its own under the keyboard. */
    private fun settings(width: Float) = Key("", Action.Settings, width, icon = R.drawable.ic_settings, description = R.string.settings)

    /** Tap: Bangla or English. Long press: every layout, starting on the one in use, and the phone's other keyboards. */
    private fun language(s: BoardState, width: Float) = Key(
        "", Action.Language, width, hint = "…", first = NAMES.keys.indexOf(s.layout), icon = R.drawable.ic_languages, description = R.string.key_language,
        choices = NAMES.map { (id, name) -> Choice(name, Action.Layout(id)) } + Choice("…", Action.OtherKeyboards),
    )

    companion object {
        const val ENGLISH = "english"
        const val DARI = "।"
        const val HASANT = "\u09CD"
        const val ZWNJ = "\u200C"
        const val ZWJ = "\u200D"
        private const val TOP = "qwertyuiop"
        private const val DIGITS = "1234567890"

        /** Assamese ra and wa, and the nukta. */
        private val NEEDS_ALTGR = setOf("ৰ", "ৱ", "\u09BC")

        /** The layouts by their own names, as shown on the space bar. */
        val NAMES = linkedMapOf(Settings.PHONETIC to "ফোনেটিক", "probhat" to "প্রভাত", "jatiya" to "জাতীয়", ENGLISH to "English")

        /** The sign a held letter gives first. */
        private val HELD = "asdfghjklzxcvbnm".zip("@#$%&-+()*\"':;!?").toMap()

        /** What a held sign offers on the symbol pages. */
        private val MORE = mapOf(
            '~' to "^", '৳' to "$€£₹", '-' to "–—_", '+' to "±=", '(' to "[{<", ')' to "]}>", '"' to "“”«»", '\'' to "‘’", '/' to "\\|", '।' to "॥",
        )
        private val ACCENTS = mapOf('a' to "àáâäãåæ", 'c' to "çć", 'e' to "èéêë", 'i' to "ìíîï", 'n' to "ñ", 'o' to "òóôöõøœ", 's' to "śšß", 'u' to "ùúûü", 'y' to "ÿý", 'z' to "žź")

        fun isBangla(c: Char) = c in '\u0980'..'\u09FF' || c == '।' || c == '॥'
    }
}
