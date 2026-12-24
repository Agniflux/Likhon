// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.content.Context
import android.content.SharedPreferences

/** Likhon's settings on this phone. The `typing.*` names are the ones every Likhon app uses. */
class Settings(context: Context) {
    private val appContext = context.applicationContext
    val store: SharedPreferences = appContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** The Bangla layout: phonetic, probhat or jatiya. */
    var layout: String
        get() = store.getString(LAYOUT, null)?.takeIf { it in LAYOUTS } ?: PHONETIC
        set(v) = store.edit().putString(LAYOUT, v).apply()

    /** The language key was last left on English. */
    var english: Boolean
        get() = store.getBoolean(ENGLISH, false)
        set(v) = store.edit().putBoolean(ENGLISH, v).apply()

    fun flag(name: String) = store.getBoolean(name, name != DIGITS)
    fun setFlag(name: String, on: Boolean) = store.edit().putBoolean(name, on).apply()

    /** The current agreement's date, once the person has accepted it. The keyboard types nothing before that. */
    val accepted: Boolean
        get() = store.getString(AGREEMENT, null) == appContext.getString(R.string.agreement_date)

    fun accept() = store.edit().putString(AGREEMENT, appContext.getString(R.string.agreement_date)).apply()

    /** The settings text the engine reads. */
    fun engineJson(): String {
        val flags = listOf(DIGITS, DARI, SUGGESTIONS, AUTOCORRECT, LEARN).joinToString("") { ", \"$it\": ${flag(it)}" }
        return "{\"layout\": \"$layout\"$flags}"
    }

    companion object {
        const val PHONETIC = "phonetic"
        val LAYOUTS = listOf(PHONETIC, "probhat", "jatiya")
        const val LAYOUT = "layout"
        const val ENGLISH = "english"
        const val AGREEMENT = "agreement"
        const val DIGITS = "typing.bangla_digits"
        const val DARI = "typing.dari"
        const val SUGGESTIONS = "typing.suggestions"
        const val AUTOCORRECT = "typing.autocorrect"
        const val LEARN = "typing.learn"
        const val VIBRATE = "keyboard.vibrate"
        const val PREVIEW = "keyboard.preview"
    }
}
