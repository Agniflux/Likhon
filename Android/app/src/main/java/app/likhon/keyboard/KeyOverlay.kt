// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** Drawn over the keyboard: the letter above the finger, and the choices of a long press. Takes no touches. */
class KeyOverlay(context: Context) : View(context) {
    /** An open list of choices. It runs left when there is no room to the right. */
    class Choices(val items: List<Choice>, val box: RectF, val itemWidth: Float, val leftward: Boolean, var selected: Int)

    private class Preview(val label: String, val box: RectF)

    private val density = resources.displayMetrics.density
    private val previews = LinkedHashMap<Any, Preview>()
    private var choices: Choices? = null
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = density
        color = context.getColor(R.color.muted)
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = resources.getFont(R.font.likhon_keys)
    }
    private val cGround = context.getColor(R.color.key)
    private val cInk = context.getColor(R.color.ink)
    private val cAccent = context.getColor(R.color.accent)
    private val cOn = context.getColor(R.color.on)

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** [key] is the key's box inside a view that sits at [dx], [dy]. */
    fun showPreview(owner: Any, label: String, key: RectF, dx: Float, dy: Float) {
        val w = maxOf(key.width() * 1.55f, 46 * density)
        val h = maxOf(key.height() + 7 * density, 40 * density)
        val left = (key.centerX() + dx - w / 2).coerceIn(0f, maxOf(0f, width - w))
        val top = maxOf(0f, key.top + dy - h - 6 * density)
        previews[owner] = Preview(label, RectF(left, top, left + w, top + h))
        invalidate()
    }

    fun showChoices(items: List<Choice>, first: Int, key: RectF, dx: Float, dy: Float): Choices {
        text.textSize = SIZE * density
        val widest = items.maxOf { KeyText.width(it.label, text) } + 18 * density
        // All of them fit in one row: a long list gets narrower items.
        val w = maxOf(widest, key.width(), 40 * density).coerceAtMost((width - 8 * density) / items.size)
        val h = 50 * density
        val total = w * items.size
        val center = key.centerX() + dx
        val leftward = center - w / 2 + total > width - 4 * density && center > width / 2f
        val start = if (leftward) center + w / 2 - total else center - w / 2
        val left = start.coerceIn(4 * density, maxOf(4 * density, width - total - 4 * density))
        val top = maxOf(0f, key.top + dy - h - 6 * density)
        return Choices(items, RectF(left, top, left + total, top + h), w, leftward, first.coerceIn(0, items.lastIndex)).also {
            choices = it
            previews.clear()
            invalidate()
        }
    }

    /** The finger is at [x]. The choice it opened on stays until it has [moved]. */
    fun choose(c: Choices, x: Float, moved: Boolean) {
        if (!moved) return
        val place = ((x - c.box.left) / c.itemWidth).toInt().coerceIn(0, c.items.lastIndex)
        c.selected = if (c.leftward) c.items.lastIndex - place else place
        invalidate()
    }

    fun chosen(c: Choices): Choice {
        if (choices === c) choices = null
        invalidate()
        return c.items[c.selected]
    }

    fun clear(owner: Any) {
        if (previews.remove(owner) != null) invalidate()
    }

    fun clearAll() {
        previews.clear()
        choices = null
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        for (p in previews.values) {
            ground(canvas, p.box)
            write(canvas, p.label, p.box, 32f, cInk)
        }
        val c = choices ?: return
        ground(canvas, c.box)
        c.items.forEachIndexed { i, item ->
            val place = if (c.leftward) c.items.lastIndex - i else i
            val box = RectF(c.box.left + place * c.itemWidth, c.box.top, c.box.left + (place + 1) * c.itemWidth, c.box.bottom)
            if (i == c.selected) {
                fill.color = cAccent
                canvas.drawRoundRect(RectF(box).apply { inset(3 * density, 3 * density) }, 6 * density, 6 * density, fill)
            }
            write(canvas, item.label, box, if (item.label.length > 2) 15f else SIZE, if (i == c.selected) cOn else cInk)
        }
    }

    private fun ground(canvas: Canvas, box: RectF) {
        fill.color = cGround
        canvas.drawRoundRect(box, 9 * density, 9 * density, fill)
        canvas.drawRoundRect(box, 9 * density, 9 * density, line)
    }

    private fun write(canvas: Canvas, label: String, box: RectF, size: Float, color: Int) {
        text.textSize = size * density
        text.color = color
        val wide = KeyText.width(label, text)
        if (wide > box.width() - 6 * density) text.textSize *= (box.width() - 6 * density) / wide
        val m = text.fontMetrics
        KeyText.draw(canvas, label, box.centerX(), box.centerY() - (m.ascent + m.descent) / 2, text)
    }

    private companion object {
        const val SIZE = 22f
    }
}
