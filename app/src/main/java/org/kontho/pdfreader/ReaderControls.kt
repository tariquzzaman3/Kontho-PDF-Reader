// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.app.Activity
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

object ReaderControls {

    fun percentEditor(
        activity: Activity,
        palette: Palette,
        caption: String,
        min: Int,
        max: Int,
        step: Int,
        initial: Int,
        onCommit: (Int) -> Unit
    ): View {
        fun dp(v: Int) = Ui.dp(activity, v)
        var value = initial.coerceIn(min, max)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        box.addView(Ui.text(activity, caption, 14.5f, palette.text, bold = true))

        val seek = SeekBar(activity).apply {
            this.max = (max - min) / step
            progress = (value - min) / step
        }
        val input = EditText(activity).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            imeOptions = EditorInfo.IME_ACTION_DONE
            isSingleLine = true
            gravity = Gravity.CENTER
            textSize = 16f
            setTextColor(palette.text)
            setSelectAllOnFocus(true)
            setText(value.toString())
            contentDescription = caption
        }

        fun apply(newValue: Int, fromSeek: Boolean = false) {
            value = newValue.coerceIn(min, max)
            input.setText(value.toString())
            input.setSelection(input.text.length)
            if (!fromSeek) seek.progress = (value - min) / step
            onCommit(value)
        }

        fun stepButton(label: String, delta: Int): View = Ui.text(activity, label, 20f, palette.accent, bold = true).apply {
            gravity = Gravity.CENTER
            background = Ui.rippleShape(palette.surfaceAlt, dp(20).toFloat(), palette.ripple)
            isClickable = true
            isFocusable = true
            contentDescription = if (delta < 0) "−" else "+"
            setOnClickListener { apply(value + delta) }
        }

        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(stepButton("−", -step), LinearLayout.LayoutParams(dp(44), dp(44)))
        row.addView(input, LinearLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(8)
            marginEnd = dp(2)
        })
        row.addView(Ui.text(activity, "%", 16f, palette.text).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(8) })
        row.addView(stepButton("+", step), LinearLayout.LayoutParams(dp(44), dp(44)))
        box.addView(row, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) })

        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                apply(input.text.toString().trim().toIntOrNull() ?: value)
                true
            } else false
        }
        input.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) apply(input.text.toString().trim().toIntOrNull() ?: value)
        }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) input.setText((min + progress * step).toString())
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                apply(min + (seekBar?.progress ?: 0) * step, fromSeek = true)
            }
        })
        box.addView(seek, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) })
        box.addView(
            Ui.text(activity, "$min% – $max%", 12f, palette.textMuted),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(2) }
        )
        return box
    }

    fun buttonEditor(activity: Activity, palette: Palette, onChanged: () -> Unit): View {
        fun dp(v: Int) = Ui.dp(activity, v)
        fun t(en: String, bn: String) = if (Ui.isBangla(activity)) bn else en
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        var layout = ReaderLayout.load(activity)

        fun commit(next: ReaderLayout) {
            layout = next
            ReaderLayout.save(activity, next)
            render(list, activity, palette, layout, ::commit, onChanged)
            onChanged()
        }
        fun reset() {
            ReaderLayout.reset(activity)
            layout = ReaderLayout.load(activity)
            render(list, activity, palette, layout, ::commit, onChanged)
            onChanged()
        }
        render(list, activity, palette, layout, ::commit, onChanged)
        list.addView(
            Ui.text(activity, t("Reset to default", "ডিফল্টে ফিরুন"), 13.5f, palette.accent, bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(12), dp(8), dp(8))
                isClickable = true
                isFocusable = true
                setOnClickListener { reset() }
            }
        )
        return list
    }

    private fun render(
        list: LinearLayout, activity: Activity, palette: Palette, layout: ReaderLayout,
        commit: (ReaderLayout) -> Unit, onChanged: () -> Unit
    ) {
        fun dp(v: Int) = Ui.dp(activity, v)
        fun t(en: String, bn: String) = if (Ui.isBangla(activity)) bn else en

        val reset = if (list.childCount > 0) list.getChildAt(list.childCount - 1) else null
        list.removeAllViews()
        for (action in ReaderAction.values()) {
            val zone = layout.zoneOf(action)
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(8), dp(8), dp(8))
                background = Ui.shape(palette.surfaceAlt, dp(14).toFloat())
            }
            val top = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            top.addView(Ui.icon(activity, action.icon, if (zone != null) palette.accent else palette.textMuted, 22))
            top.addView(
                Ui.text(activity, action.label(activity), 14.5f,
                    if (zone != null) palette.text else palette.textMuted, bold = zone != null),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
            )
            fun small(label: String, enabled: Boolean, click: () -> Unit): TextView =
                Ui.text(activity, label, 14f, if (enabled) palette.accent else palette.outline, bold = true).apply {
                    gravity = Gravity.CENTER
                    minWidth = dp(34)
                    minHeight = dp(36)
                    isClickable = enabled
                    isFocusable = enabled
                    if (enabled) setOnClickListener { click() }
                }
            if (zone != null) {
                val at = layout.inZone(zone).indexOf(action)
                val last = layout.inZone(zone).size - 1
                top.addView(small("▲", at > 0) { commit(layout.nudge(action, -1)) })
                top.addView(small("▼", at < last) { commit(layout.nudge(action, 1)) })
            }
            card.addView(top)
            val chips = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(6), 0, 0)
            }
            fun chip(label: String, selected: Boolean, target: ReaderZone?) {
                chips.addView(
                    Ui.text(activity, label, 13f, if (selected) palette.onAccent else palette.text, bold = selected).apply {
                        gravity = Gravity.CENTER
                        minHeight = dp(36)
                        background = Ui.rippleShape(if (selected) palette.accent else palette.surface, dp(16).toFloat(), palette.ripple)
                        isClickable = true
                        isFocusable = true
                        setOnClickListener { commit(layout.place(action, target)) }
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
                )
            }
            for (z in ReaderZone.values()) chip(z.label(activity), zone == z, z)
            chip(t("Off", "বন্ধ"), zone == null, null)
            card.addView(chips)
            if (action == ReaderAction.LONG_PRESS) {
                val tick = Ui.text(activity, "", 13.5f, palette.text, bold = true).apply {
                    setPadding(dp(4), dp(10), dp(4), dp(4))
                    isClickable = true
                    isFocusable = true
                }
                fun label() {
                    tick.text = (if (LongPressTools.enabled(activity)) "☑  " else "☐  ") +
                        t("Enable long-press text tools", "লং-প্রেস লেখার টুল চালু রাখুন")
                }
                label()
                tick.setOnClickListener {
                    LongPressTools.toggle(activity)
                    label()
                    onChanged()
                }
                card.addView(tick)
            }
            list.addView(card, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) })
        }
        reset?.let { list.addView(it) }
    }

    fun showButtonEditorDialog(activity: Activity, onClosed: () -> Unit) {
        val palette = Ui.palette(activity)
        val bn = Ui.isBangla(activity)
        KDialog(activity)
            .setTitle(if (bn) "বোতাম সাজান" else "Arrange buttons")
            .setMessage(if (bn) "প্রতিটি বোতাম বাঁ, নিচে বা ডানে রাখুন, অথবা বন্ধ করুন। ক্রম বদলাতে ▲ ▼ চাপুন। পেছনে, নাম ও ⋮ বদলানো যায় না।"
                else "Put each button on the Left, Bottom or Right, or turn it off. Use ▲ ▼ to reorder. Back, the title and ⋮ stay fixed.")
            .setView(buttonEditor(activity, palette) {})
            .setPositiveButton(if (bn) "শেষ" else "Done") { _, _ -> onClosed() }
            .setOnCancelListener { onClosed() }
            .show()
    }
}
