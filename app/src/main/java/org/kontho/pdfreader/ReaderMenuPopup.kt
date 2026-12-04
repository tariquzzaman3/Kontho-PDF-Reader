// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView

sealed class ReaderMenuEntry {
    class Action(val title: String, val action: () -> Unit, val settings: (() -> Unit)? = null) : ReaderMenuEntry()
    class PageJump(val count: Int, val current: Int, val onGo: (Int) -> Unit) : ReaderMenuEntry()
}

object ReaderMenuPopup {
    fun show(
        activity: Activity,
        anchor: View,
        entries: List<ReaderMenuEntry>,
        onDismiss: () -> Unit
    ): PopupWindow {
        val prefs = activity.getSharedPreferences(Ui.PREFS, android.content.Context.MODE_PRIVATE)
        val bn = Ui.isBangla(activity)
        val dark = when (prefs.getString("app_theme", "system")) {
            "dark" -> true
            "light" -> false
            else -> (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val primary = if (dark) Color.rgb(238, 242, 239) else Color.rgb(30, 55, 46)
        val secondary = if (dark) Color.rgb(174, 218, 202) else Color.rgb(20, 105, 80)
        val divider = if (dark) Color.rgb(71, 82, 77) else Color.rgb(225, 230, 227)
        val surface = if (dark) Color.rgb(28, 35, 32) else Color.WHITE
        var popup: PopupWindow? = null

        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(4), dp(4), 0)
        }
        fun addDivider() {
            content.addView(View(activity).apply { setBackgroundColor(divider) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))
        }
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val match = ViewGroup.LayoutParams.MATCH_PARENT

        entries.forEachIndexed { index, entry ->
            val last = index == entries.lastIndex
            when (entry) {
                is ReaderMenuEntry.Action -> {
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    row.addView(TextView(activity).apply {
                        text = entry.title
                        textSize = 15f
                        gravity = Gravity.CENTER_VERTICAL
                        setTextColor(primary)
                        setPadding(dp(10), dp(9), dp(8), dp(9))
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            popup?.dismiss()
                            entry.action()
                        }
                    }, LinearLayout.LayoutParams(0, dp(46), 1f))
                    entry.settings?.let { open ->
                        row.addView(TextView(activity).apply {
                            text = "⚙"
                            textSize = 20f
                            gravity = Gravity.CENTER
                            setTextColor(secondary)
                            contentDescription = entry.title + " settings"
                            isClickable = true
                            isFocusable = true
                            setOnClickListener {
                                popup?.dismiss()
                                open()
                            }
                        }, LinearLayout.LayoutParams(dp(46), dp(46)))
                    }
                    content.addView(row, LinearLayout.LayoutParams(match, wrap))
                }
                is ReaderMenuEntry.PageJump -> {
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    row.addView(TextView(activity).apply {
                        text = if (bn) "পৃষ্ঠা নম্বরে যান" else "Go to page"
                        textSize = 15f
                        gravity = Gravity.CENTER_VERTICAL
                        setTextColor(primary)
                        setPadding(dp(10), dp(9), dp(8), dp(9))
                    }, LinearLayout.LayoutParams(0, dp(40), 1f))
                    val input = EditText(activity).apply {
                        inputType = InputType.TYPE_CLASS_NUMBER
                        imeOptions = EditorInfo.IME_ACTION_GO
                        isSingleLine = true
                        textSize = 12f
                        gravity = Gravity.CENTER
                        setPadding(dp(4), 0, dp(4), 0)
                        setText((entry.current + 1).toString())
                        setSelectAllOnFocus(true)
                        hint = "1-" + entry.count
                        setTextColor(primary)
                        contentDescription = if (bn) "পৃষ্ঠা নম্বর" else "Page number"
                    }
                    row.addView(input, LinearLayout.LayoutParams(dp(64), dp(36)))
                    fun go() {
                        val number = input.text.toString().trim().toIntOrNull()
                        if (number == null || number !in 1..entry.count) {
                            input.error = if (bn) "১ থেকে ${entry.count} এর মধ্যে পৃষ্ঠা লিখুন" else "Enter a page from 1 to ${entry.count}"
                            return
                        }
                        popup?.dismiss()
                        entry.onGo(number - 1)
                    }
                    input.setOnEditorActionListener { _, actionId, _ ->
                        if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                            go()
                            true
                        } else false
                    }
                    row.addView(Button(activity).apply {
                        text = if (bn) "যান" else "Go"
                        isAllCaps = false
                        textSize = 12f
                        minHeight = dp(32)
                        minimumHeight = dp(32)
                        setPadding(dp(4), 0, dp(4), 0)
                        setOnClickListener { go() }
                    }, LinearLayout.LayoutParams(dp(52), dp(36)).apply {
                        leftMargin = dp(4)
                        rightMargin = dp(6)
                    })
                    content.addView(row, LinearLayout.LayoutParams(match, wrap))
                }
            }
            if (!last) addDivider()
        }

        val scroll = ScrollView(activity).apply {
            isFillViewport = false
            setBackgroundColor(surface)
            addView(content, ViewGroup.LayoutParams(match, wrap))
        }
        val metrics = activity.resources.displayMetrics
        val width = minOf(dp(360), metrics.widthPixels - dp(24)).coerceAtLeast(dp(240))
        content.measure(
            View.MeasureSpec.makeMeasureSpec((width - dp(8)).coerceAtLeast(dp(1)), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val available = (metrics.heightPixels - dp(100)).coerceAtLeast(dp(280))
        val height = minOf(content.measuredHeight + dp(8), dp(620), available).coerceAtLeast(dp(280))
        val window = PopupWindow(scroll, width, height, true).apply {
            setBackgroundDrawable(GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(surface)
                setStroke(dp(1), divider)
            })
            elevation = dp(12).toFloat()
            isOutsideTouchable = true
            setOnDismissListener { onDismiss() }
        }
        popup = window
        window.showAsDropDown(anchor, 0, dp(4), Gravity.END)
        return window
    }
}
