// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Settings → Appearance → Reader buttons: pick which buttons the reader's bottom row shows, and in what order. */
class ReaderButtonsActivity : ComponentActivity() {
    private lateinit var palette: Palette
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        palette = Ui.palette(this)
        setTheme(
            if (palette.dark) android.R.style.Theme_Material_NoActionBar
            else android.R.style.Theme_Material_Light_NoActionBar
        )
        super.onCreate(savedInstanceState)
        Ui.edgeToEdge(window)
        Ui.applySystemBars(window, palette)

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
                    "These buttons show at the bottom of every reader (PDF, EPUB and comics) in this order. Turn off the ones you do not use, and move the rest up or down. A button only appears in readers where it works. You can also long-press any reader button to edit them there.",
                    "এই বোতামগুলো প্রতিটি রিডারের (PDF, EPUB ও কমিক) নিচে এই ক্রমে দেখাবে। যেগুলো দরকার নেই বন্ধ করুন, বাকিগুলো উপরে-নিচে সরান। যে রিডারে যেটা কাজ করে, সেখানেই শুধু দেখাবে। রিডারের যেকোনো বোতামে লং-প্রেস করেও এগুলো বদলাতে পারেন।"
                ),
                13.5f, palette.textMuted
            ),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(12) }
        )
        list.addView(ReaderControls.buttonEditor(this, palette) {})
    }

    private fun t(en: String, bn: String): String = if (Ui.isBangla(this)) bn else en
    private fun dp(value: Int): Int = Ui.dp(this, value)
}
