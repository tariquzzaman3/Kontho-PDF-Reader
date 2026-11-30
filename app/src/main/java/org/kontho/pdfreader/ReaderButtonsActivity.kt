// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Settings → Appearance → Reader buttons: pick which buttons the reader's bottom row shows, and in what order. */
class ReaderButtonsActivity : ComponentActivity() {
    private lateinit var palette: Palette
    private lateinit var list: LinearLayout
    private var chosen = mutableListOf<ReaderAction>()

    override fun onCreate(savedInstanceState: Bundle?) {
        palette = Ui.palette(this)
        setTheme(
            if (palette.dark) android.R.style.Theme_Material_NoActionBar
            else android.R.style.Theme_Material_Light_NoActionBar
        )
        super.onCreate(savedInstanceState)
        Ui.edgeToEdge(window)
        Ui.applySystemBars(window, palette)
        chosen = ReaderAction.chosen(this).toMutableList()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.background)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(4))
        }
        header.addView(
            Ui.iconButton(this, palette, R.drawable.ic_back, t("Back", "পেছনে")) { finish() },
            LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) }
        )
        header.addView(
            Ui.text(this, t("Reader buttons", "রিডারের বোতাম"), 22f, palette.text, bold = true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            addView(list, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
        render()
    }

    private fun render() {
        list.removeAllViews()
        list.addView(
            Ui.text(
                this,
                t(
                    "These buttons show at the bottom of every reader (PDF, EPUB and comics) in this order. Turn off the ones you do not use, and move the rest up or down. A button only appears in readers where it works.",
                    "এই বোতামগুলো প্রতিটি রিডারের (PDF, EPUB ও কমিক) নিচে এই ক্রমে দেখাবে। যেগুলো দরকার নেই বন্ধ করুন, বাকিগুলো উপরে-নিচে সরান। যে রিডারে যেটা কাজ করে, সেখানেই শুধু দেখাবে।"
                ),
                13.5f, palette.textMuted
            ),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(12) }
        )
        val ordered = chosen + ReaderAction.values().filter { it !in chosen }
        ordered.forEachIndexed { index, action ->
            val on = action in chosen
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(10), dp(10), dp(10))
                background = Ui.shape(palette.surface, dp(16).toFloat(), palette.outline, dp(1))
            }
            row.addView(Ui.icon(this, action.icon, if (on) palette.accent else palette.textMuted, 24))
            row.addView(
                Ui.text(this, action.label(this), 15f, if (on) palette.text else palette.textMuted, bold = on),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(12) }
            )
            if (on) {
                val position = chosen.indexOf(action)
                row.addView(arrow("▲", position > 0) { swap(position, position - 1) })
                row.addView(arrow("▼", position < chosen.size - 1) { swap(position, position + 1) })
            }
            row.addView(
                chip(if (on) t("On", "চালু") else t("Off", "বন্ধ"), on) {
                    if (on) chosen.remove(action) else chosen.add(action)
                    save()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { marginStart = dp(6) }
            )
            list.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(8) })
        }
        list.addView(
            Ui.secondaryButton(this, palette, t("Reset to default", "ডিফল্টে ফিরুন")) {
                ReaderAction.reset(this)
                chosen = ReaderAction.chosen(this).toMutableList()
                render()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(8) }
        )
    }

    private fun swap(a: Int, b: Int) {
        val moved = chosen[a]
        chosen[a] = chosen[b]
        chosen[b] = moved
        save()
    }

    private fun save() {
        ReaderAction.save(this, chosen)
        render()
    }

    private fun arrow(label: String, enabled: Boolean, onClick: () -> Unit): TextView =
        Ui.text(this, label, 14f, if (enabled) palette.accent else palette.outline, bold = true).apply {
            gravity = Gravity.CENTER
            minWidth = dp(36)
            minHeight = dp(40)
            isClickable = enabled
            isFocusable = enabled
            if (enabled) setOnClickListener { onClick() }
        }

    private fun chip(text: String, on: Boolean, onClick: () -> Unit): TextView =
        Ui.text(this, text, 13.5f, if (on) palette.onAccent else palette.text, bold = on).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = Ui.rippleShape(if (on) palette.accent else palette.surfaceAlt, dp(18).toFloat(), palette.ripple)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

    private fun t(en: String, bn: String): String = if (Ui.isBangla(this)) bn else en
    private fun dp(value: Int): Int = Ui.dp(this, value)
}
