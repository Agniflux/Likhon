// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import kotlin.math.abs

/** The keyboard's sizes in dp: the table in .github/plans/phones-look.md. */
data class Metrics(val row: Float, val strip: Float, val gapX: Float, val gapY: Float, val letter: Float, val corner: Float, val wide: Boolean = false) {
    val side get() = if (wide) 6f else 3f

    companion object {
        val PHONE = Metrics(54f, 44f, 5f, 7f, 24f, 7f)

        /** Below the keys. */
        const val BELOW = 6f

        /** For a screen of [width] by [height] dp and [rows] rows, of which [fixed]: the five of Probhat and Jatiya on a phone. */
        fun fitting(width: Int, height: Int, tablet: Boolean, sideways: Boolean, rows: Int, fixed: Boolean): Metrics {
            var m = when {
                tablet && width >= 1000 -> Metrics(68f, 50f, 8f, 8f, 26f, 8f, wide = true)
                tablet -> Metrics(58f, 48f, 7f, 7f, 24f, 8f, wide = true)
                sideways -> Metrics(39f, 34f, 5f, 5f, 21f, 6f)
                width < 350 -> PHONE.copy(row = 47f)
                else -> PHONE
            }
            // A fifth row: lower keys and smaller letters, as on an iPhone, so the text above keeps its room.
            if (fixed && !tablet) m = m.copy(row = Math.round(m.row * 0.87f).toFloat(), letter = m.letter - 3)
            // At least half of the screen is for the app.
            val room = (height * 0.5f - m.strip - BELOW) / rows
            if (room < m.row) m = m.copy(row = maxOf(room, 28f), letter = minOf(m.letter, (maxOf(room, 28f) - m.gapY) * 0.66f))
            return m
        }
    }
}

/** Shift: off, for one letter, or locked. */
enum class Shift { OFF, ONCE, LOCKED }

/**
 * The keys. Draws a [Board], turns touches into [Action]s, and lists the keys for screen readers.
 *
 * Every point belongs to a key: the gaps between keys and the empty ends of a row go to the nearest one.
 */
@SuppressLint("ViewConstructor")
class KeyboardView(context: Context, private val overlay: KeyOverlay, private val listener: Listener) : View(context) {
    interface Listener {
        fun onKey(action: Action)

        /** The space bar is being slid: letters to the right, or to the left when negative. */
        fun onSlide(steps: Int)

        /** Shift was let go after another key was typed with it held. */
        fun onShiftReleased()
    }

    /** A key and where it is: [box] is drawn, [area] takes the touches. */
    class Placed(val key: Key, val box: RectF, val area: RectF)

    var vibrate = true

    /** Shows the letter above the finger. Off in private fields. */
    var preview = true
    var shift = Shift.OFF
        set(v) {
            field = v
            invalidate()
        }
    var board = Board(emptyList())
        set(v) {
            if (v.rows.size != field.rows.size) requestLayout()
            field = v
            place()
            invalidate()
            if (accessibility.isEnabled) sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        }

    /** Heights, gaps, letters and corners. */
    var metrics = Metrics.PHONE
        set(v) {
            field = v
            place()
            requestLayout()
        }

    /** The height of one row, gaps included, in pixels. */
    val rowHeight get() = metrics.row * density

    var placed: List<Placed> = emptyList()
        private set

    private val density = resources.displayMetrics.density
    /** Half of the gap between two keys. */
    private val gapX get() = metrics.gapX * density / 2
    private val gapY get() = metrics.gapY * density / 2
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = resources.getFont(R.font.likhon_keys)
    }
    private val cKey = context.getColor(R.color.key)
    private val cSpecial = context.getColor(R.color.function)
    private val cPressed = context.getColor(R.color.sel)
    private val cInk = context.getColor(R.color.ink)
    private val cMuted = context.getColor(R.color.muted)
    private val cAccent = context.getColor(R.color.accent)
    private val cOn = context.getColor(R.color.on)
    private val icons = HashMap<Int, Drawable>()
    private val accessibility = context.getSystemService(AccessibilityManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    // ---- Places ---------------------------------------------------------------------------------------------------------

    override fun onMeasure(widthSpec: Int, heightSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), (rowHeight * board.rows.size + paddingTop + paddingBottom).toInt())

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = place()

    /** A finger that is down keeps the key it pressed: changing the keys under it must not lose a letter. */
    private fun place() {
        val out = mutableListOf<Placed>()
        val width = (width - paddingLeft - paddingRight).toFloat()
        val unit = width / board.units
        board.rows.forEachIndexed { r, row ->
            val top = paddingTop + r * rowHeight
            // The first and the last row also take the padding above and below them.
            val areaTop = if (r == 0) 0f else top
            val areaBottom = if (r == board.rows.lastIndex) height.toFloat() else top + rowHeight
            var x = paddingLeft + (board.units - row.units) / 2 * unit
            row.keys.forEachIndexed { i, key ->
                val w = key.width * unit
                val left = if (i == 0) 0f else x
                x += key.gap * unit
                val right = if (i == row.keys.lastIndex) this.width.toFloat() else x + w
                out += Placed(key, RectF(x + gapX, top + gapY, x + w - gapX, top + rowHeight - gapY), RectF(left, areaTop, right, areaBottom))
                x += w
            }
        }
        placed = out
    }

    /** The key a touch belongs to. */
    fun keyAt(x: Float, y: Float): Placed? {
        val cx = x.coerceIn(0f, maxOf(0f, width - 1f))
        val cy = y.coerceIn(0f, maxOf(0f, height - 1f))
        return placed.firstOrNull { it.area.contains(cx, cy) }
    }

    // ---- Drawing --------------------------------------------------------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        for (p in placed) {
            val pressed = touches.values.any { it.key === p || it.key.box == p.box }
            val enter = p.key.action == Action.Enter
            val corner = metrics.corner * density
            // Flat keys: only a hint of an edge, so white keys stand out from the light ground.
            fill.color = EDGE
            canvas.drawRoundRect(p.box.left, p.box.top + density, p.box.right, p.box.bottom + density, corner, corner, fill)
            fill.color = when {
                enter -> cAccent
                pressed -> cPressed
                p.key.special -> cSpecial
                else -> cKey
            }
            // Pressed, Enter shows the ground through it.
            if (enter && pressed) {
                fill.color = context.getColor(R.color.keyboard)
                canvas.drawRoundRect(p.box, corner, corner, fill)
                fill.color = cAccent
                fill.alpha = 179
            }
            canvas.drawRoundRect(p.box, corner, corner, fill)
            val ink = if (enter) cOn else if (p.key.action == Action.Space) cMuted else cInk
            if (p.key.icon != 0) drawIcon(canvas, p, ink) else drawLabel(canvas, p, ink)
        }
    }

    private fun drawIcon(canvas: Canvas, p: Placed, ink: Int) {
        val id = if (p.key.action == Action.Shift && shift == Shift.LOCKED) R.drawable.ic_chevrons_up else p.key.icon
        val icon = icons.getOrPut(id) { context.getDrawable(id)!!.mutate() }
        val half = minOf((p.box.height() - 10 * density) / 2, p.box.width() / 2 - density, 12 * density).toInt()
        val x = p.box.centerX().toInt()
        val y = p.box.centerY().toInt()
        icon.setBounds(x - half, y - half, x + half, y + half)
        // Two-coloured icons keep their colours.
        if (p.key.action == Action.Language || p.key.action == Action.Settings) icon.setTintList(null) else icon.setTint(ink)
        icon.draw(canvas)
        drawHint(canvas, p)
    }

    private fun drawLabel(canvas: Canvas, p: Placed, ink: Int) {
        val label = p.key.label
        val letter = metrics.letter * density
        text.textSize = when {
            p.key.action == Action.Space -> (if (metrics.wide) 18 else 15) * density
            p.key.special -> letter * 0.72f
            label.length > 2 -> 13 * density
            else -> letter
        }
        text.color = ink
        val room = p.box.width() - 2 * density
        val wide = KeyText.width(label, text)
        if (wide > room) text.textSize *= room / wide
        // Bangla letters hang from their headline: the font's own middle keeps them and Latin letters level.
        KeyText.draw(canvas, label, p.box.centerX(), middle(p.box.centerY() + if (p.key.hint.isEmpty()) 0f else 2 * density), text)
        drawHint(canvas, p)
    }

    /** The small sign in the corner: what a long press gives. */
    private fun drawHint(canvas: Canvas, p: Placed) {
        val hint = p.key.hint
        if (hint.isNotEmpty()) {
            text.textSize = (if (metrics.wide) 13 else 10) * density
            text.color = cMuted
            KeyText.draw(canvas, hint, p.box.right - 3 * density - KeyText.width(hint, text) / 2, middle(p.box.top + (if (metrics.wide) 8 else 7) * density), text)
        }
    }

    private fun middle(y: Float) = y - (text.fontMetrics.ascent * 0.72f + text.fontMetrics.descent * 0.28f) / 2 - text.fontMetrics.descent * 0.12f

    // ---- Touches --------------------------------------------------------------------------------------------------------

    private inner class Touch(var key: Placed, val downX: Float) {
        /** Already done: a repeated Backspace, a slid space bar, or a key another finger finished. */
        var done = false
        var sliding = false
        var slidX = downX
        var choices: KeyOverlay.Choices? = null
        val hold = Runnable { held(this) }
    }

    private val touches = LinkedHashMap<Int, Touch>()
    private var typedWithShiftHeld = false

    /** A finger is on Shift. */
    val shiftHeld get() = touches.values.any { it.key.key.action == Action.Shift }

    @SuppressLint("ClickableViewAccessibility") // Screen readers use the node provider below.
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                // The next key goes down before the last one is up: the last one is typed first.
                for (t in touches.values.toList()) if (t.choices == null && t.key.key.action != Action.Shift) complete(t)
                keyAt(e.getX(i), e.getY(i))?.let { down(e.getPointerId(i), it, e.getX(i)) }
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) touches[e.getPointerId(i)]?.let { moved(it, e.getX(i), e.getY(i)) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> up(e.getPointerId(e.actionIndex))
            MotionEvent.ACTION_CANCEL -> cancelTouches()
        }
        return true
    }

    private fun down(id: Int, p: Placed, x: Float) {
        val t = Touch(p, x)
        touches[id] = t
        if (vibrate) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        when (p.key.action) {
            Action.Backspace -> {
                listener.onKey(Action.Backspace)
                t.done = true
                handler.postDelayed(t.hold, REPEAT_AFTER)
            }
            Action.Shift -> {
                typedWithShiftHeld = false
                listener.onKey(Action.Shift)
                t.done = true
            }
            else -> if (p.key.choices.isNotEmpty()) handler.postDelayed(t.hold, HOLD)
        }
        showPreview(t)
        invalidate()
    }

    private fun held(t: Touch) {
        if (t.key.key.action == Action.Backspace) {
            listener.onKey(Action.Backspace)
            handler.postDelayed(t.hold, REPEAT)
            return
        }
        if (t.done || t.sliding) return
        if (vibrate) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        t.choices = overlay.showChoices(t.key.key.choices, t.key.key.first, t.key.box, left.toFloat(), top.toFloat())
    }

    private fun moved(t: Touch, x: Float, y: Float) {
        t.choices?.let { return overlay.choose(it, x + left, abs(x - t.downX) > WOBBLE * density) }
        if (t.key.key.action == Action.Space) {
            val step = SLIDE * density
            if (!t.sliding && abs(x - t.downX) > step * 1.5f) {
                t.sliding = true
                t.done = true
                t.slidX = x
            }
            if (t.sliding) {
                val steps = ((x - t.slidX) / step).toInt()
                if (steps != 0) {
                    t.slidX += steps * step
                    listener.onSlide(steps)
                }
            }
            return
        }
        if (t.done) return
        // A finger that rolls onto the next key means that one, once it is clearly there.
        val now = keyAt(x, y) ?: return
        if (now === t.key || t.key.box.let { x > it.left - gapX * 3 && x < it.right + gapX * 3 && y > it.top - gapY * 3 && y < it.bottom + gapY * 3 }) return
        if (now.key.action == Action.Backspace || now.key.action == Action.Shift) return
        handler.removeCallbacks(t.hold)
        t.key = now
        if (now.key.choices.isNotEmpty()) handler.postDelayed(t.hold, HOLD)
        showPreview(t)
        invalidate()
    }

    private fun up(id: Int) {
        val t = touches[id] ?: return
        complete(t)
        touches.remove(id)
        overlay.clear(t)
        if (t.key.key.action == Action.Shift && typedWithShiftHeld) listener.onShiftReleased()
        invalidate()
    }

    private fun complete(t: Touch) {
        handler.removeCallbacks(t.hold)
        if (t.done) return
        t.done = true
        val chosen = t.choices
        t.choices = null
        overlay.clear(t)
        if (shiftHeld) typedWithShiftHeld = true
        listener.onKey(if (chosen != null) overlay.chosen(chosen).action else t.key.key.action)
    }

    private fun showPreview(t: Touch) {
        val k = t.key.key
        if (preview && !k.special && k.action != Action.Space) overlay.showPreview(t, k.label, t.key.box, left.toFloat(), top.toFloat()) else overlay.clear(t)
    }

    /** Lets go of everything without typing it: the keyboard is going away. */
    fun cancelTouches() {
        for (t in touches.values) handler.removeCallbacks(t.hold)
        // The fingers may still be down: their keys are done.
        for (t in touches.values) t.done = true
        if (touches.isNotEmpty()) overlay.clearAll()
        touches.values.forEach { it.choices = null }
    }

    override fun onDetachedFromWindow() {
        cancelTouches()
        touches.clear()
        super.onDetachedFromWindow()
    }

    // ---- Screen readers -------------------------------------------------------------------------------------------------

    fun describe(k: Key): CharSequence = if (k.description != 0) resources.getString(k.description) else k.label

    private fun spoken(c: Choice): CharSequence = if (c.action == Action.OtherKeyboards) resources.getString(R.string.gate_other) else c.label

    private var hovered = -1

    override fun dispatchHoverEvent(e: MotionEvent): Boolean {
        if (!accessibility.isTouchExplorationEnabled) return super.dispatchHoverEvent(e)
        val now = if (e.actionMasked == MotionEvent.ACTION_HOVER_EXIT) -1 else placed.indexOf(keyAt(e.x, e.y))
        if (now != hovered) {
            if (hovered >= 0) announce(hovered, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT)
            hovered = now
            if (now >= 0) announce(now, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER)
        }
        return true
    }

    private fun announce(id: Int, type: Int) {
        val p = placed.getOrNull(id) ?: return
        if (!accessibility.isEnabled) return
        @Suppress("DEPRECATION") // The replacement constructor needs Android 11.
        val event = AccessibilityEvent.obtain(type)
        event.setSource(this, id)
        event.className = "android.widget.Button"
        event.packageName = context.packageName
        event.contentDescription = describe(p.key)
        parent?.requestSendAccessibilityEvent(this, event)
    }

    private val nodes = object : AccessibilityNodeProvider() {
        private var focused = -1

        @Suppress("DEPRECATION")
        override fun createAccessibilityNodeInfo(id: Int): AccessibilityNodeInfo? {
            if (id == HOST_VIEW_ID) {
                val node = AccessibilityNodeInfo.obtain(this@KeyboardView)
                onInitializeAccessibilityNodeInfo(node)
                placed.indices.forEach { node.addChild(this@KeyboardView, it) }
                return node
            }
            val p = placed.getOrNull(id) ?: return null
            val node = AccessibilityNodeInfo.obtain(this@KeyboardView, id)
            node.className = "android.widget.Button"
            node.packageName = context.packageName
            node.contentDescription = describe(p.key)
            node.setParent(this@KeyboardView)
            val box = Rect().also { p.box.round(it) }
            node.setBoundsInParent(box)
            val at = IntArray(2).also { getLocationOnScreen(it) }
            box.offset(at[0], at[1])
            node.setBoundsInScreen(box)
            node.isEnabled = true
            node.isVisibleToUser = isShown
            node.isClickable = true
            node.isFocusable = true
            node.isAccessibilityFocused = focused == id
            node.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
            // Holding and sliding is hard with a screen reader: each choice is an action of its own.
            p.key.choices.zip(CHOICE_IDS).forEach { (choice, action) -> node.addAction(AccessibilityNodeInfo.AccessibilityAction(action, spoken(choice))) }
            node.addAction(if (focused == id) AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS else AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS)
            return node
        }

        override fun performAction(id: Int, action: Int, args: Bundle?): Boolean {
            if (id == HOST_VIEW_ID) return performAccessibilityAction(action, args)
            val p = placed.getOrNull(id) ?: return false
            when (action) {
                AccessibilityNodeInfo.ACTION_CLICK -> {
                    announce(id, AccessibilityEvent.TYPE_VIEW_CLICKED)
                    listener.onKey(p.key.action)
                }
                AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS -> {
                    focused = id
                    announce(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED)
                }
                AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS -> {
                    focused = -1
                    announce(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED)
                }
                in CHOICE_IDS -> listener.onKey((p.key.choices.getOrNull(CHOICE_IDS.indexOf(action)) ?: return false).action)
                else -> return false
            }
            return true
        }
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = nodes

    companion object {
        /** The edge under each key: black at 12%. */
        private const val EDGE = 0x1F000000

        /** How long to hold a key for its choices, and Backspace before it repeats (ms). */
        const val HOLD = 350L
        const val REPEAT_AFTER = 400L
        const val REPEAT = 50L

        /** How far the finger may move (dp) before a held key's list takes it as choosing: a finger is never quite still. */
        const val WOBBLE = 12f

        private val CHOICE_IDS = listOf(R.id.choice_1, R.id.choice_2, R.id.choice_3, R.id.choice_4, R.id.choice_5, R.id.choice_6, R.id.choice_7, R.id.choice_8, R.id.choice_9, R.id.choice_10, R.id.choice_11, R.id.choice_12)

        /** How far the finger slides on the space bar for one letter (dp). */
        const val SLIDE = 12f
    }
}
