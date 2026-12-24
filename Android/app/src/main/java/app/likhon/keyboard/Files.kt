// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

/** Likhon's files in the app's private storage, which is never backed up (see the manifest). */
object Files {
    /** The person's own words. */
    fun userData(context: Context) = File(context.noBackupFilesDir, "user.sqlite")

    /**
     * The dictionary as a real file: SQLite cannot open one inside an APK. It is copied out the first time and again
     * when the APK carries another one (the checksum is in the file's name). Slow, so never on the main thread.
     * Null when there is no room for it: typing then works without suggestions.
     */
    @Synchronized
    fun dictionary(context: Context): File? {
        val sum = context.getString(R.string.dictionary_sha256)
        val folder = File(context.noBackupFilesDir, "dictionary")
        val file = File(folder, "words-${sum.take(16)}.sqlite")
        if (file.exists()) return file
        folder.mkdirs()
        // Earlier dictionaries, and a copy that was cut short.
        folder.listFiles()?.forEach { it.delete() }
        val part = File(folder, "words.part")
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            context.assets.open("words.sqlite").use { from ->
                FileOutputStream(part).use { to ->
                    val buffer = ByteArray(1 shl 16)
                    while (true) {
                        val n = from.read(buffer)
                        if (n < 0) break
                        digest.update(buffer, 0, n)
                        to.write(buffer, 0, n)
                    }
                    to.fd.sync()
                }
            }
            val got = digest.digest().joinToString("") { "%02x".format(it) }
            if (got == sum && part.renameTo(file)) file else null
        } catch (_: IOException) {
            null
        } finally {
            part.delete()
        }
    }
}
