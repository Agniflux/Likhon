// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect

/**
 * Letters on keys. A sign that needs a consonant (ে, ো, ্, ঁ) is shown by itself: Likhon's layouts never show a dotted
 * circle under it (the owner's decision, 2026-12-24). The font for the keys has no such circle (make-resources.mjs), so
 * none is drawn. Here the sign is put in the middle of its key, and the smallest ones (্, ৃ, ু) are drawn larger: they
 * would be hard to read alone.
 */
object KeyText {
    /** A sign lower than this part of the text size is small. */
    private const val SMALL = 0.45f
    private const val LARGER = 1.6f

    /** Signs that stand on both sides of a letter: drawn as two halves with room between them, or they would collide. */
    private val HALVES = mapOf("ো" to ("ে" to "া"), "ৌ" to ("ে" to "ৗ"))
    private const val BETWEEN = 0.16f

    private fun isSign(label: String) = label.isNotEmpty() && Boards.isBangla(label[0]) &&
        label[0].category.let { it == CharCategory.NON_SPACING_MARK || it == CharCategory.COMBINING_SPACING_MARK }

    /** The room [label] takes: for a sign, only what is drawn. */
    fun width(label: String, paint: Paint): Float {
        HALVES[label]?.let { (left, right) -> return width(left, paint) + BETWEEN * paint.textSize + width(right, paint) }
        return if (isSign(label)) sign(label, paint) { ink, _ -> ink.width().toFloat() } else paint.measureText(label)
    }

    /** Draws [label] with its middle at [x] and its baseline at [y]. */
    fun draw(canvas: Canvas, label: String, x: Float, y: Float, paint: Paint) {
        HALVES[label]?.let { (left, right) ->
            val half = width(label, paint) / 2
            draw(canvas, left, x - half + width(left, paint) / 2, y, paint)
            return draw(canvas, right, x + half - width(right, paint) / 2, y, paint)
        }
        if (!isSign(label)) return canvas.drawText(label, x, y, paint)
        // Half the height of a letter above the baseline: the middle of the letters beside it.
        val middle = y - paint.textSize * 0.32f
        sign(label, paint) { ink, small ->
            canvas.drawText(label, x - ink.exactCenterX(), if (small) middle - ink.exactCenterY() else y, paint)
        }
    }

    /** Runs [use] with what is drawn of the sign, from the start of its text, at the size it is shown in. */
    private inline fun <T> sign(label: String, paint: Paint, use: (Rect, Boolean) -> T): T {
        val size = paint.textSize
        val align = paint.textAlign
        paint.textAlign = Paint.Align.LEFT
        val ink = Rect().also { paint.getTextBounds(label, 0, label.length, it) }
        val small = ink.height() < size * SMALL
        if (small) {
            paint.textSize = size * LARGER
            paint.getTextBounds(label, 0, label.length, ink)
        }
        val out = use(ink, small)
        paint.textSize = size
        paint.textAlign = align
        return out
    }
}
