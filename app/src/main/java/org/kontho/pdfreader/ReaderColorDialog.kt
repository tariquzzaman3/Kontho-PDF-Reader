// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.core.graphics.ColorUtils

class ReaderColorPanel(
    private val activity: Activity,
    private val palette: Palette,
    private val onThemeChanged: (String) -> Unit
) {
    private val prefs = activity.getSharedPreferences(Ui.PREFS, Context.MODE_PRIVATE)
    private val cards = LinkedHashMap<String, LinearLayout>()
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val match = ViewGroup.LayoutParams.MATCH_PARENT

    private fun tr(en: String, bn: String) = if (Ui.isBangla(activity)) bn else en
    private fun dp(v: Int) = Ui.dp(activity, v)

    private fun overlay(): Int {
        val on = ReaderComfort.on(activity) || ReaderComfort.active(activity)
        return if (on) ReaderComfort.overlayColor(ReaderComfort.warmth(activity), ReaderComfort.dim(activity)) else Color.TRANSPARENT
    }

    private fun applied(color: Int): Int {
        val over = overlay()
        return if (Color.alpha(over) == 0) color else ColorUtils.compositeColors(over, color)
    }

    private fun paint() {
        val current = ReaderTheme.current(activity)
        cards.forEach { (theme, card) ->
            val colors = ReaderTheme.textColors(activity, theme)
            val on = theme == current
            card.background = Ui.shape(
                applied(colors.background), dp(14).toFloat(),
                if (on) palette.accent else palette.outline, dp(if (on) 3 else 1)
            )
            (card.getChildAt(0) as TextView).setTextColor(applied(colors.text))
            (card.getChildAt(1) as TextView).apply {
                setTextColor(applied(colors.text))
                text = (if (on) "✓ " else "") + ReaderTheme.label(activity, theme)
            }
        }
    }

    fun coloursView(): View {
        val grid = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        var row: LinearLayout? = null
        ReaderTheme.ALL.forEachIndexed { index, theme ->
            if (index % 3 == 0) {
                row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                grid.addView(row, LinearLayout.LayoutParams(match, wrap).apply { bottomMargin = dp(8) })
            }
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(12), dp(4), dp(10))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    ReaderTheme.save(activity, theme)
                    paint()
                    ReaderComfort.refresh(activity)
                    onThemeChanged(theme)
                }
            }
            card.addView(Ui.text(activity, "Aa  অ", 22f, Color.BLACK, bold = true).apply { gravity = Gravity.CENTER })
            card.addView(Ui.text(activity, "", 12f, Color.BLACK).apply { gravity = Gravity.CENTER; maxLines = 2 })
            cards[theme] = card
            row!!.addView(card, LinearLayout.LayoutParams(0, wrap, 1f).apply { marginEnd = dp(8) })
        }
        val remainder = ReaderTheme.ALL.size % 3
        if (remainder != 0) repeat(3 - remainder) {
            row!!.addView(View(activity), LinearLayout.LayoutParams(0, 1, 1f).apply { marginEnd = dp(8) })
        }
        paint()
        return grid
    }

    fun comfortView(): View {
        val box = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        fun comfortChanged() {
            ReaderComfort.refresh(activity)
            paint()
        }
        val warm = Switch(activity).apply {
            text = tr("Warm filter (less blue light)", "উষ্ণ ফিল্টার (কম নীল আলো)")
            setTextColor(palette.text)
            textSize = 15f
            isChecked = ReaderComfort.on(activity)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(ReaderComfort.KEY_ON, checked).apply()
                comfortChanged()
            }
        }
        box.addView(warm, LinearLayout.LayoutParams(match, wrap))
        box.addView(ReaderControls.percentEditor(
            activity, palette, tr("Warmth", "উষ্ণতা"), 0, 100, 5, ReaderComfort.warmth(activity)
        ) { value ->
            prefs.edit().putInt(ReaderComfort.KEY_WARMTH, value).apply()
            comfortChanged()
        }, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(8) })
        box.addView(ReaderControls.percentEditor(
            activity, palette, tr("Dim the screen", "স্ক্রিন কম উজ্জ্বল"), 0, 80, 5, ReaderComfort.dim(activity)
        ) { value ->
            prefs.edit().putInt(ReaderComfort.KEY_DIM, value).apply()
            comfortChanged()
        }, LinearLayout.LayoutParams(match, wrap))

        val schedule = Switch(activity).apply {
            text = tr("Turn on automatically at night", "রাতে নিজে থেকে চালু হোক")
            setTextColor(palette.text)
            textSize = 15f
            isChecked = ReaderComfort.scheduled(activity)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(ReaderComfort.KEY_SCHEDULE, checked).apply()
                comfortChanged()
            }
        }
        box.addView(schedule, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(8) })

        fun timeButton(caption: String, key: String, initial: Int): TextView {
            val button = Ui.text(activity, "", 14f, palette.accent, bold = true).apply {
                setPadding(dp(14), dp(8), dp(14), dp(8))
                background = Ui.rippleShape(palette.accentSoft, dp(16).toFloat(), palette.ripple)
                isClickable = true
                isFocusable = true
            }
            fun label(minutes: Int) { button.text = "$caption ${ReaderComfort.formatTime(minutes)}" }
            label(initial)
            button.setOnClickListener {
                val now = prefs.getInt(key, initial)
                TimePickerDialog(activity, { _, hour, minute ->
                    val value = hour * 60 + minute
                    prefs.edit().putInt(key, value).apply()
                    label(value)
                    comfortChanged()
                }, now / 60, now % 60, true).show()
            }
            return button
        }
        val times = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        times.addView(timeButton(tr("From", "শুরু"), ReaderComfort.KEY_START, ReaderComfort.startMinutes(activity)))
        times.addView(timeButton(tr("To", "শেষ"), ReaderComfort.KEY_END, ReaderComfort.endMinutes(activity)),
            LinearLayout.LayoutParams(wrap, wrap).apply { marginStart = dp(8) })
        box.addView(times, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(8) })
        return box
    }
}

object ReaderColorDialog {
    fun show(activity: Activity, onChanged: (String) -> Unit) {
        val bn = Ui.isBangla(activity)
        fun tr(en: String, bnText: String) = if (bn) bnText else en
        fun dp(v: Int) = Ui.dp(activity, v)
        val palette = Ui.palette(activity)
        val panel = ReaderColorPanel(activity, palette, onChanged)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        fun heading(text: String, first: Boolean = false) = Ui.text(activity, text, 13f, palette.accent, bold = true).apply {
            setPadding(0, if (first) 0 else dp(14), 0, dp(6))
        }
        box.addView(heading(tr("Page colour (shown as it will look)", "পাতার রং (যেমন দেখাবে)"), true))
        box.addView(panel.coloursView())
        box.addView(heading(tr("Night comfort", "রাতের আরাম")))
        box.addView(panel.comfortView())
        KDialog(activity)
            .setTitle(tr("Reading colours & comfort", "পড়ার রং ও আরাম"))
            .setView(ScrollView(activity).apply { addView(box) })
            .setNegativeButton(tr("Close", "বন্ধ"), null)
            .show()
    }
}
