// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

/** What the engine says after a key: text to insert, the word being typed, and the suggestion rows. */
class Step(val used: Boolean, val commit: String, val preedit: String, val selected: Int, val rows: List<String>)

/**
 * The Likhon typing engine (Rust, Source/crates/likhon-jni over likhon-ffi). It does all the Bangla typing; there is
 * no second engine in the app. One thread uses it at a time: it may be loaded on a worker thread and then handed over.
 */
class Engine : AutoCloseable {
    private var handle = nativeNew()

    /** Opens the dictionary for suggestions and autocorrect. False: typing works, without them. */
    fun loadDictionary(path: String) = nativeLoadDictionary(handle, path)

    /** Opens the person's own words (made if missing), for suggestions and learning. */
    fun openUserData(path: String) = nativeOpenUserData(handle, path)

    /** Typing settings, with the names every Likhon app uses. Ends the word being typed. */
    fun applySettings(json: String) = nativeApplySettings(handle, json)

    /** A password field, or one that asks for no learning: no suggestions, nothing learned. */
    fun setPrivate(private: Boolean) = nativeSetPrivate(handle, private)

    /** A typed character, already shifted. */
    fun key(ch: Char) = step(KEY, ch.code)
    fun backspace() = step(BACKSPACE)

    /** Types suggestion row [row] with a space after it. */
    fun pick(row: Int) = step(PICK, row)

    /** Enter: ends the word with the selected row. */
    fun accept() = step(ACCEPT)

    /** Ends the word as it is, without learning it. */
    fun reset() = step(RESET)

    /** Ends the word as typed and learns it, the way a punctuation key does (a control character is never typed). */
    fun end() = step(KEY, '\n'.code)

    private fun step(op: Int, arg: Int = 0): Step {
        val r = nativeStep(handle, op, arg) ?: return Step(false, "", "", 0, emptyList())
        return Step(r[0] == "1", r[1], r[2], r[3].toInt(), r.asList().subList(4, r.size))
    }

    override fun close() {
        nativeFree(handle)
        handle = 0
    }

    companion object {
        private const val KEY = 0
        private const val BACKSPACE = 1
        private const val PICK = 2
        private const val ACCEPT = 3
        private const val RESET = 4

        init {
            System.loadLibrary("likhon_jni")
        }

        /** The words learned so far, most used first. */
        fun learned(path: String): List<String> = nativeLearned(path)?.asList() ?: emptyList()

        /** Deletes every learned word. */
        fun forget(path: String) = nativeForget(path)

        @JvmStatic private external fun nativeNew(): Long
        @JvmStatic private external fun nativeFree(handle: Long)
        @JvmStatic private external fun nativeLoadDictionary(handle: Long, path: String): Boolean
        @JvmStatic private external fun nativeOpenUserData(handle: Long, path: String): Boolean
        @JvmStatic private external fun nativeApplySettings(handle: Long, json: String): Boolean
        @JvmStatic private external fun nativeSetPrivate(handle: Long, private: Boolean)
        @JvmStatic private external fun nativeStep(handle: Long, op: Int, arg: Int): Array<String>?
        @JvmStatic private external fun nativeLearned(path: String): Array<String>?
        @JvmStatic private external fun nativeForget(path: String): Boolean
    }
}
