// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

object ReaderColorDialog {
    fun show(activity: Activity, onChanged: (String) -> Unit) {
        val bn = Ui.isBangla(activity)
        fun tr(en: String, bnText: String) = if (bn) bnText else en
        fun dp(v: Int) = Ui.dp(activity, v)
        val palette = Ui.palette(activity)
        val prefs = activity.getSharedPreferences(Ui.PREFS, Context.MODE_PRIVATE)
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val match = ViewGroup.LayoutParams.MATCH_PARENT

        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        fun heading(text: String) = Ui.text(activity, text, 13f, palette.accent, bold = true).apply {
            setPadding(0, dp(14), 0, dp(6))
        }
        fun changed() {
            ReaderComfort.refresh(activity)
            onChanged(ReaderTheme.current(activity))
        }
        fun comfortChanged() = ReaderComfort.refresh(activity)

        box.addView(heading(tr("Page colour", "পাতার রং")).apply { setPadding(0, 0, 0, dp(6)) })
        val themeRows = LinkedHashMap<String, TextView>()
        fun paintThemes() {
            val current = ReaderTheme.current(activity)
            themeRows.forEach { (theme, view) ->
                view.text = (if (theme == current) "◉  " else "○  ") + ReaderTheme.label(activity, theme)
                view.setTextColor(if (theme == current) palette.accent else palette.text)
            }
        }
        ReaderTheme.ALL.forEach { theme ->
            val row = Ui.text(activity, "", 15f, palette.text).apply {
                setPadding(dp(4), dp(9), dp(4), dp(9))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    ReaderTheme.save(activity, theme)
                    paintThemes()
                    changed()
                }
            }
            themeRows[theme] = row
            box.addView(row, LinearLayout.LayoutParams(match, wrap))
        }
        paintThemes()

        box.addView(heading(tr("Night comfort", "রাতের আরাম")))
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
            fun paint(minutes: Int) { button.text = "$caption ${ReaderComfort.formatTime(minutes)}" }
            paint(initial)
            button.setOnClickListener {
                val now = prefs.getInt(key, initial)
                TimePickerDialog(activity, { _, hour, minute ->
                    val value = hour * 60 + minute
                    prefs.edit().putInt(key, value).apply()
                    paint(value)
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

        KDialog(activity)
            .setTitle(tr("Reading colours & comfort", "পড়ার রং ও আরাম"))
            .setView(ScrollView(activity).apply { addView(box) })
            .setNegativeButton(tr("Close", "বন্ধ"), null)
            .show()
    }
}
