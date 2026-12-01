// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The controls every reader shares, so a PDF, a book and a comic feel the same:
 * - top: back button and title (left) and the ⋮ menu (right)
 * - left, right and bottom: groups of buttons the person places in Settings (long-press any to edit)
 * Everything shows together and hides together after 4 seconds.
 */
class ReaderChrome(
    private val activity: Activity,
    private val root: FrameLayout,
    private val kind: BookKind,
    private val title: String,
    private val handlers: Handlers,
    /** The PDF screen already has its own title and ⋮ button; it asks for only the extra controls. */
    private val ownsTopBar: Boolean = true,
    private val topOffsetDp: Int = 0,
    /** The PDF screen runs its own 4-second timer, so it turns this one off. */
    private val autoHide: Boolean = true
) {
    class Handlers(
        val onBack: () -> Unit = {},
        val onMenu: (View) -> Unit = {},
        /** Buttons this reader can actually do; others are left out wherever the person placed them. */
        val actions: Map<ReaderAction, () -> Unit> = emptyMap(),
        val isActive: (ReaderAction) -> Boolean = { false },
        /** Called with true when the button editor opens and false when it closes, so the reader can pause its own timer. */
        val onEditing: (Boolean) -> Unit = {}
    )

    private val handler = Handler(Looper.getMainLooper())
    private val hideRunnable = Runnable { hide() }
    private val green = Color.rgb(98, 225, 164)

    private var insetTop = 0
    private var insetBottom = 0
    private var barLeft: LinearLayout? = null
    private var menuHolder: View? = null
    private val side = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private val rightSide = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private val row = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
    }
    private val icons = HashMap<ReaderAction, ImageView>()
    val views = ArrayList<View>()
    var shown = false
        private set

    private fun dp(value: Int) = Ui.dp(activity, value)
    private fun tr(en: String, bn: String) = if (Ui.isBangla(activity)) bn else en

    private fun glass(radiusDp: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(radiusDp).toFloat()
        setColor(Color.argb(224, 22, 29, 26))
        setStroke(dp(1), Color.argb(80, 255, 255, 255))
    }

    private fun roundButton(res: Int, description: String, onClick: () -> Unit): Pair<View, ImageView> {
        val icon = Ui.icon(activity, res, Color.WHITE, 22)
        val holder = FrameLayout(activity).apply {
            contentDescription = description
            isClickable = true
            isFocusable = true
            background = glass(22)
            elevation = dp(6).toFloat()
            addView(icon, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
            setOnClickListener {
                onClick()
                keepVisible()
            }
            Ui.pressable(this, 0.92f)
        }
        return holder to icon
    }

    init {
        if (ownsTopBar) {
            val left = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glass(22)
                elevation = dp(6).toFloat()
                setPadding(dp(4), dp(2), dp(14), dp(2))
            }
            val (back, _) = roundButton(R.drawable.ic_back, tr("Back", "পেছনে")) { handlers.onBack() }
            back.background = null
            back.elevation = 0f
            left.addView(back, LinearLayout.LayoutParams(dp(44), dp(44)))
            left.addView(
                Ui.text(activity, title, 14f, Color.WHITE, bold = true).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            barLeft = left
            root.addView(left, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48), Gravity.TOP or Gravity.START
            ).apply { marginStart = dp(12); marginEnd = dp(72) })
            views += left

            val menu = TextView(activity).apply {
                text = "⋮"
                textSize = 24f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = glass(24)
                elevation = dp(6).toFloat()
                contentDescription = tr("Menu", "মেনু")
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    handlers.onMenu(this)
                    keepVisible()
                }
                Ui.pressable(this, 0.92f)
            }
            menuHolder = menu
            root.addView(menu, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.END)
                .apply { marginEnd = dp(12) })
            views += menu
        }

        root.addView(side, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START
        ).apply { marginStart = dp(12) })
        views += side
        root.addView(rightSide, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END
        ).apply { marginEnd = dp(14) })
        views += rightSide

        row.background = glass(26)
        row.elevation = dp(8).toFloat()
        row.setOnLongClickListener {
            editButtons()
            true
        }
        row.setPadding(dp(8), dp(4), dp(8), dp(4))
        rebuild()
        root.addView(row, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ))
        views += row
        views.forEach { it.visibility = View.GONE }
        layout()
    }

    /** Another view (for example a page slider) that should show and hide together with the controls. */
    fun attach(view: View) {
        views += view
        view.visibility = if (shown) View.VISIBLE else View.GONE
    }

    /** Rebuilds the left, bottom and right groups from the layout chosen in Settings. */
    fun rebuild() {
        row.removeAllViews()
        side.removeAllViews()
        rightSide.removeAllViews()
        icons.clear()
        val layout = ReaderLayout.load(activity)
        fun wanted(zone: ReaderZone) =
            layout.inZone(zone).filter { it.appliesTo(kind) && handlers.actions.containsKey(it) }

        fun button(action: ReaderAction, round: Boolean): View {
            val icon = Ui.icon(activity, action.icon, Color.WHITE, if (round) 22 else 24)
            icons[action] = icon
            val holder = FrameLayout(activity).apply {
                contentDescription = action.label(activity)
                isClickable = true
                isFocusable = true
                background = if (round) glass(22) else Ui.rippleShape(Color.TRANSPARENT, dp(22).toFloat(), 0x33FFFFFF)
                if (round) elevation = dp(6).toFloat()
                addView(icon, FrameLayout.LayoutParams(dp(if (round) 22 else 24), dp(if (round) 22 else 24), Gravity.CENTER))
                setOnClickListener {
                    handlers.actions[action]?.invoke()
                    refresh()
                    keepVisible()
                }
                setOnLongClickListener {
                    editButtons()
                    true
                }
                Ui.pressable(this, 0.9f)
            }
            return holder
        }
        for (action in wanted(ReaderZone.LEFT)) {
            side.addView(button(action, true), LinearLayout.LayoutParams(dp(44), dp(44)).apply { bottomMargin = dp(10) })
        }
        for (action in wanted(ReaderZone.RIGHT)) {
            rightSide.addView(button(action, true), LinearLayout.LayoutParams(dp(44), dp(44)).apply { bottomMargin = dp(10) })
        }
        for (action in wanted(ReaderZone.BOTTOM)) {
            row.addView(button(action, false), LinearLayout.LayoutParams(dp(48), dp(44)))
        }
        val visible = if (shown) View.VISIBLE else View.GONE
        row.visibility = if (row.childCount == 0) View.GONE else visible
        side.visibility = if (side.childCount == 0) View.GONE else visible
        rightSide.visibility = if (rightSide.childCount == 0) View.GONE else visible
        refresh()
    }

    fun rebuildRow() = rebuild()

    /** Opens the pop-up for choosing the bottom-row buttons, then redraws the row. */
    fun editButtons() {
        pauseHide()
        handlers.onEditing(true)
        ReaderControls.showButtonEditorDialog(activity) {
            rebuild()
            handlers.onEditing(false)
            keepVisible()
        }
    }

    /** Re-tints buttons that are "on" (for example while reading aloud). */
    fun refresh() {
        for ((action, icon) in icons) icon.setColorFilter(if (handlers.isActive(action)) green else Color.WHITE)
    }

    fun setInsets(top: Int, bottom: Int) {
        insetTop = top
        insetBottom = bottom
        layout()
    }

    /** Lifts the bottom row, for example above a playback panel. */
    var bottomExtraDp = 0
        set(value) {
            field = value
            layout()
        }

    private fun layout() {
        val base = insetTop + dp(8 + topOffsetDp)
        barLeft?.let { setTopMargin(it, base) }
        menuHolder?.let { setTopMargin(it, base) }
        val sideTop = base + (if (ownsTopBar || topOffsetDp > 0) dp(60) else dp(8))
        setTopMargin(side, sideTop)
        setTopMargin(rightSide, sideTop)
        (row.layoutParams as? FrameLayout.LayoutParams)?.let {
            it.bottomMargin = insetBottom + dp(16 + bottomExtraDp)
            row.layoutParams = it
        }
    }

    private fun setTopMargin(view: View, margin: Int) {
        (view.layoutParams as? FrameLayout.LayoutParams)?.let {
            it.topMargin = margin
            view.layoutParams = it
        }
    }

    fun show() {
        shown = true
        views.forEach { it.visibility = View.VISIBLE }
        if (row.childCount == 0) row.visibility = View.GONE
        if (side.childCount == 0) side.visibility = View.GONE
        if (rightSide.childCount == 0) rightSide.visibility = View.GONE
        refresh()
        keepVisible()
    }

    fun hide() {
        shown = false
        handler.removeCallbacks(hideRunnable)
        views.forEach { it.visibility = View.GONE }
    }

    fun toggle() = if (shown) hide() else show()

    /** Restarts the 4-second timer; call after any touch on a control. */
    fun keepVisible() {
        handler.removeCallbacks(hideRunnable)
        if (shown && autoHide) handler.postDelayed(hideRunnable, HIDE_MS)
    }

    /** Stops auto-hide while a dialog is open. */
    fun pauseHide() = handler.removeCallbacks(hideRunnable)

    fun destroy() = handler.removeCallbacks(hideRunnable)

    companion object {
        const val HIDE_MS = 4_000L

        /** A simple ⋮ menu: a list of actions in the app's own dialog. */
        fun showMenu(activity: Activity, title: String, items: List<Pair<String, () -> Unit>>, onClosed: () -> Unit = {}) {
            KDialog(activity)
                .setTitle(title)
                .setSingleChoiceItems(items.map { it.first }.toTypedArray(), -1) { _, which -> items[which].second() }
                .setOnCancelListener { onClosed() }
                .setNegativeButton(if (Ui.isBangla(activity)) "বন্ধ" else "Close") { _, _ -> onClosed() }
                .show()
        }

        /** Choose one of the reading colours. */
        fun showThemeDialog(activity: Activity, onChosen: (String) -> Unit) {
            val themes = ReaderTheme.ALL
            val current = ReaderTheme.current(activity)
            KDialog(activity)
                .setTitle(if (Ui.isBangla(activity)) "পড়ার রং" else "Reading colours")
                .setSingleChoiceItems(
                    themes.map { ReaderTheme.label(activity, it) }.toTypedArray(),
                    themes.indexOf(current).coerceAtLeast(0)
                ) { _, which ->
                    ReaderTheme.save(activity, themes[which])
                    onChosen(themes[which])
                }
                .setNegativeButton(if (Ui.isBangla(activity)) "বন্ধ" else "Close", null)
                .show()
        }
    }
}
