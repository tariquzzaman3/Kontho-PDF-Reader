// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.app.Activity
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

/** Small building blocks shared by the readers' pop-ups. */
object ReaderControls {
    /**
     * A percentage you can set three ways: drag the slider, tap − and +, or type the number.
     * [onCommit] is called with the new value after each change the person finishes.
     */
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

    /**
     * The list for choosing the reader's bottom-row buttons: switch each on or off and move them up or down.
     * Used by Settings and by the pop-up that opens when you long-press a reader button.
     */
    fun buttonEditor(activity: Activity, palette: Palette, onChanged: () -> Unit): View {
        fun dp(v: Int) = Ui.dp(activity, v)
        fun t(en: String, bn: String) = if (Ui.isBangla(activity)) bn else en
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        var chosen = ReaderAction.chosen(activity).toMutableList()

        fun render() {
            list.removeAllViews()
            val ordered = chosen + ReaderAction.values().filter { it !in chosen }
            for (action in ordered) {
                val on = action in chosen
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(6), dp(6), dp(6))
                    background = Ui.shape(palette.surfaceAlt, dp(14).toFloat())
                }
                row.addView(Ui.icon(activity, action.icon, if (on) palette.accent else palette.textMuted, 22))
                row.addView(
                    Ui.text(activity, action.label(activity), 14.5f, if (on) palette.text else palette.textMuted, bold = on),
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
                )
                fun small(label: String, enabled: Boolean, click: () -> Unit): TextView =
                    Ui.text(activity, label, 14f, if (enabled) palette.accent else palette.outline, bold = true).apply {
                        gravity = Gravity.CENTER
                        minWidth = dp(34)
                        minHeight = dp(40)
                        isClickable = enabled
                        isFocusable = enabled
                        if (enabled) setOnClickListener { click() }
                    }
                fun commit() {
                    ReaderAction.save(activity, chosen)
                    render()
                    onChanged()
                }
                if (on) {
                    val at = chosen.indexOf(action)
                    row.addView(small("▲", at > 0) {
                        chosen[at] = chosen[at - 1].also { chosen[at - 1] = chosen[at] }
                        commit()
                    })
                    row.addView(small("▼", at < chosen.size - 1) {
                        chosen[at] = chosen[at + 1].also { chosen[at + 1] = chosen[at] }
                        commit()
                    })
                }
                row.addView(
                    Ui.text(activity, if (on) t("On", "চালু") else t("Off", "বন্ধ"), 13f,
                        if (on) palette.onAccent else palette.text, bold = on).apply {
                        gravity = Gravity.CENTER
                        setPadding(dp(14), dp(8), dp(14), dp(8))
                        background = Ui.rippleShape(if (on) palette.accent else palette.surface, dp(16).toFloat(), palette.ripple)
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            if (on) chosen.remove(action) else chosen.add(action)
                            commit()
                        }
                    },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        .apply { marginStart = dp(6) }
                )
                list.addView(row, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) })
            }
            list.addView(
                Ui.text(activity, t("Reset to default", "ডিফল্টে ফিরুন"), 13.5f, palette.accent, bold = true).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(12), dp(8), dp(8))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        ReaderAction.reset(activity)
                        chosen = ReaderAction.chosen(activity).toMutableList()
                        render()
                        onChanged()
                    }
                }
            )
        }
        render()
        return list
    }

    /** The pop-up shown when a reader button is long-pressed. */
    fun showButtonEditorDialog(activity: Activity, onClosed: () -> Unit) {
        val palette = Ui.palette(activity)
        val bn = Ui.isBangla(activity)
        KDialog(activity)
            .setTitle(if (bn) "নিচের বোতাম বদলান" else "Edit bottom buttons")
            .setMessage(if (bn) "যেগুলো দরকার চালু রাখুন, ক্রম বদলাতে ▲ ▼ চাপুন।" else "Turn buttons on or off and use ▲ ▼ to change their order.")
            .setView(buttonEditor(activity, palette) {})
            .setPositiveButton(if (bn) "শেষ" else "Done") { _, _ -> onClosed() }
            .setOnCancelListener { onClosed() }
            .show()
    }
}
