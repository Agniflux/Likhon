// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package app.likhon.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Everything the keyboard shows: the suggestion strip, the keys, and what is drawn over them. */
@SuppressLint("ViewConstructor")
class InputView(context: Context, private val actions: Actions) : FrameLayout(context) {
    interface Actions : KeyboardView.Listener {
        fun onPick(row: Int, word: String)
        fun onOpenApp()
        fun onHide()
        fun onOtherKeyboards()
    }

    private val overlay = KeyOverlay(context)
    val keyboard = KeyboardView(context, overlay, actions)
    private val density = resources.displayMetrics.density
    private val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val strip = FrameLayout(context)
    private val scroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        isFillViewport = true
    }
    private val words = LinearLayout(context).apply {
        // A thin line between two words.
        dividerDrawable = GradientDrawable().apply {
            setColor(context.getColor(R.color.line))
            setSize((density + 0.5f).toInt(), 0)
        }
        showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
        dividerPadding = dp(12)
    }
    private val idle = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
    private val note = label(14f, R.color.muted).apply { gravity = Gravity.CENTER }
    private var gate: View? = null

    /** The rows shown now, and the row Space types. */
    var rows: List<String> = emptyList()
        private set
    var selected = 0
        private set

    /** 600 dp and up on the short side is a tablet; the width it is given decides, not the device. */
    val tablet get() = resources.configuration.run { smallestScreenWidthDp >= 600 && screenWidthDp >= 600 }

    init {
        setBackgroundColor(context.getColor(R.color.keyboard))
        scroll.addView(words, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        // As much room on the left as the button takes on the right: the name stays in the middle.
        val hide = iconButton(R.drawable.ic_chevron_down, R.string.key_hide) { actions.onHide() }
        idle.addView(View(context), LinearLayout.LayoutParams(dp(48), 1))
        idle.addView(note, LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        idle.addView(hide)
        hide.setColorFilter(context.getColor(R.color.ink))
        // A tablet has a key for it.
        if (tablet) hide.visibility = View.INVISIBLE
        strip.addView(idle, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        strip.addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        column.addView(strip, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(44)))
        column.addView(keyboard, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(overlay, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        showRows(emptyList(), 0)
        // Keeps the keys clear of the gesture bar, the navigation buttons and a camera cut-out.
        setOnApplyWindowInsetsListener { _, insets ->
            val (l, r, b) = edges(insets)
            column.setPadding(l, 0, r, b)
            insets
        }
    }

    /** As high as the strip and the keys, and no higher: what lies over them must not make the keyboard fill the screen. */
    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        column.measure(widthSpec, heightSpec)
        super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(column.measuredHeight, MeasureSpec.EXACTLY))
    }

    @Suppress("DEPRECATION")
    private fun edges(insets: WindowInsets): Triple<Int, Int, Int> =
        if (Build.VERSION.SDK_INT >= 30) {
            insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()).let { Triple(it.left, it.right, it.bottom) }
        } else {
            Triple(insets.systemWindowInsetLeft, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestApplyInsets()
    }

    private fun landscapePhone() = resources.configuration.run { orientation == Configuration.ORIENTATION_LANDSCAPE && !tablet }

    fun fit(board: Board) {
        val m = resources.configuration.run { Metrics.fitting(screenWidthDp, screenHeightDp, tablet, landscapePhone(), board.rows.size, fixed = board.rows.size > 4) }
        if (m != keyboard.metrics || keyboard.paddingBottom == 0) {
            strip.layoutParams = strip.layoutParams.apply { height = dp(m.strip.toInt()) }
            keyboard.setPadding(dp(m.side.toInt()), 0, dp(m.side.toInt()), dp(Metrics.BELOW.toInt()))
            keyboard.metrics = m
        }
        keyboard.board = board
    }

    // ---- The strip ------------------------------------------------------------------------------------------------------

    /** The line shown when there are no suggestions. */
    fun setNote(text: CharSequence) {
        note.text = text
    }

    fun showRows(rows: List<String>, selected: Int) {
        if (rows == this.rows && selected == this.selected && (rows.isEmpty() == (scroll.visibility == View.GONE))) return
        this.rows = rows
        this.selected = selected
        scroll.visibility = if (rows.isEmpty()) View.GONE else View.VISIBLE
        idle.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        while (words.childCount < rows.size) words.addView(wordView(), LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, 1f))
        // Three words at a time (five on a tablet), the one Space types second; the rest by sliding the strip.
        val others = rows.indices.filter { it != selected }
        val order = if (selected in rows.indices && others.isNotEmpty()) listOf(others[0], selected) + others.drop(1) else rows.indices.toList()
        val share = (width - column.paddingLeft - column.paddingRight) / minOf(if (tablet) 5 else 3, maxOf(1, rows.size))
        for (i in 0 until words.childCount) {
            val view = words.getChildAt(i) as TextView
            view.visibility = if (i < rows.size) View.VISIBLE else View.GONE
            if (i >= rows.size) continue
            val row = order[i]
            view.minWidth = share
            view.text = rows[row]
            view.isSelected = row == selected
            view.setTextColor(context.getColor(if (row == selected) R.color.accent else R.color.ink))
            // The one Space types stands on its own ground.
            if (view.tag != view.isSelected) {
                view.tag = view.isSelected
                view.background = InsetDrawable(ripple(if (view.isSelected) R.color.key else R.color.keyboard, 8), dp(2), dp(3), dp(2), dp(3))
            }
            view.setOnClickListener { actions.onPick(row, rows[row]) }
        }
        scroll.scrollTo(0, 0)
    }

    private fun wordView() = label(18f, R.color.ink).apply {
        gravity = Gravity.CENTER
        setPadding(dp(12), 0, dp(12), 0)
        maxLines = 1
    }

    // ---- Before the agreement ----------------------------------------------------------------------------------------------

    /** Until the agreement is accepted the keyboard types nothing: it only says where to read it. */
    fun setGate(shown: Boolean) {
        column.visibility = if (shown) View.INVISIBLE else View.VISIBLE
        if (!shown) {
            gate?.let(::removeView)
            gate = null
            return
        }
        if (gate != null) return
        gate = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(12), dp(24), dp(12))
            addView(label(16f, R.color.ink).apply {
                gravity = Gravity.CENTER
                setText(R.string.gate_text)
            })
            addView(button(R.string.gate_open, R.color.accent, R.color.on) { actions.onOpenApp() })
            addView(button(R.string.gate_other, R.color.surface, R.color.ink) { actions.onOtherKeyboards() })
        }.also { addView(it, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)) }
    }

    private fun button(title: Int, ground: Int, ink: Int, click: () -> Unit) = label(15f, ink).apply {
        setText(title)
        gravity = Gravity.CENTER
        minHeight = dp(48)
        setPadding(dp(20), 0, dp(20), 0)
        background = ripple(ground, 8)
        layoutParams = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        setOnClickListener { click() }
    }

    // ---- Small parts --------------------------------------------------------------------------------------------------------

    private fun label(size: Float, color: Int) = TextView(context).apply {
        textSize = size
        setTextColor(context.getColor(color))
        typeface = resources.getFont(R.font.hind_siliguri)
        includeFontPadding = false
        maxLines = 3
    }

    private fun iconButton(icon: Int, title: Int, click: () -> Unit) = ImageView(context).apply {
        setImageResource(icon)
        contentDescription = context.getString(title)
        scaleType = ImageView.ScaleType.CENTER
        background = ripple(R.color.keyboard)
        layoutParams = LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.MATCH_PARENT)
        setOnClickListener { click() }
    }

    private fun ripple(ground: Int, radius: Int = 6): RippleDrawable {
        val shape = GradientDrawable().apply {
            setColor(context.getColor(ground))
            cornerRadius = radius * density
        }
        return RippleDrawable(ColorStateList.valueOf(context.getColor(R.color.sel)), shape, null)
    }

    private fun dp(n: Int) = (n * density).toInt()
}
