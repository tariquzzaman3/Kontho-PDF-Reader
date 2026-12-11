// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class AppearanceSettingsActivity : ComponentActivity() {
    private lateinit var palette: Palette
    private lateinit var column: LinearLayout
    private val prefs by lazy { getSharedPreferences(Ui.PREFS, MODE_PRIVATE) }

    private lateinit var colorCard: LinearLayout
    private lateinit var columnsBox: LinearLayout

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
            Ui.text(this, t("Appearance", "থিম ও চেহারা"), 22f, palette.text, bold = true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(header, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }
        buildAll()

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            addView(column, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)

        for (index in 0 until column.childCount) {
            val card = column.getChildAt(index)
            if (card.visibility == View.VISIBLE) Ui.revealIn(card, 60L * index, dp(14).toFloat())
        }
    }

    private fun buildAll() {
        column.removeAllViews()
        section(t("APP", "অ্যাপ"))
        buildThemeCard()
        buildColorCard()
        section(t("BOOK LIST", "বইয়ের তালিকা"))
        buildLayoutCard()
        section(t("READER", "রিডার"))
        buildReaderCard()
        buildButtonsCard()
        section(t("EYE CARE", "চোখের যত্ন"))
        buildEyeCareCard()
    }

    private fun section(title: String) {
        column.addView(
            Ui.text(this, title, 12.5f, palette.accent, bold = true).apply { letterSpacing = 0.12f },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10); bottomMargin = dp(8); marginStart = dp(4) }
        )
    }

    private fun card(title: String, hint: String?): LinearLayout {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = Ui.shape(palette.surface, dp(18).toFloat(), palette.outline, dp(1))
        }
        outer.addView(Ui.text(this, title, 17f, palette.text, bold = true))
        if (hint != null) {
            outer.addView(
                Ui.text(this, hint, 13f, palette.textMuted),
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4) }
            )
        }
        column.addView(outer, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) })
        return outer
    }

    private fun chip(text: String, on: Boolean, onClick: () -> Unit): TextView =
        Ui.text(this, text, 14f, if (on) palette.onAccent else palette.text, bold = on).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = Ui.rippleShape(
                if (on) palette.accent else palette.surfaceAlt, dp(20).toFloat(), palette.ripple
            )
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

    private fun chipRow(vararg chips: TextView): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        chips.forEachIndexed { index, chip ->
            row.addView(chip, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { if (index > 0) marginStart = dp(8) })
        }
        return row
    }

    private fun buildThemeCard() {
        val theme = prefs.getString("app_theme", "system") ?: "system"
        val outer = card(t("Theme", "থিম"), t("Light, dark, or follow the phone.", "লাইট, ডার্ক, অথবা ফোনের সাথে মিলিয়ে।"))
        fun pick(value: String) {
            if (value == theme) return
            prefs.edit().putString("app_theme", value).apply()
            recreate()
        }
        outer.addView(
            chipRow(
                chip(t("System default", "সিস্টেম ডিফল্ট"), theme == "system") { pick("system") },
                chip(t("Light", "লাইট"), theme == "light") { pick("light") },
                chip(t("Dark", "ডার্ক"), theme == "dark") { pick("dark") }
            ),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        )
    }

    private fun buildColorCard() {
        colorCard = card(
            t("Colour", "রং"),
            t("Pick the colour of the light theme.", "লাইট থিমের রং বেছে নিন।")
        )
        val selected = Ui.accentKey(this)
        val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        Palette.ACCENTS.forEachIndexed { index, family ->
            val on = family.key == (Palette.ACCENTS.firstOrNull { it.key == selected } ?: Palette.ACCENTS.first()).key
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                isClickable = true
                isFocusable = true
                contentDescription = t(family.nameEn, family.nameBn)
                setPadding(dp(6), dp(4), dp(6), dp(4))
                setOnClickListener {
                    if (!on) {
                        prefs.edit().putString(Ui.KEY_ACCENT, family.key).apply()
                        recreate()
                    }
                }
            }
            val swatch = TextView(this).apply {
                gravity = Gravity.CENTER
                text = if (on) "✓" else ""
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = Ui.shape(
                    family.accent, dp(24).toFloat(),
                    if (on) palette.text else family.soft, if (on) dp(3) else dp(2)
                )
            }
            item.addView(swatch, LinearLayout.LayoutParams(dp(48), dp(48)))
            item.addView(
                Ui.text(this, t(family.nameEn, family.nameBn), 11f, if (on) palette.text else palette.textMuted, bold = on),
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4) }
            )
            strip.addView(item, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { if (index > 0) marginStart = dp(4) })
        }
        colorCard.addView(
            HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                addView(strip)
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        )

        colorCard.visibility = if (palette.dark) View.GONE else View.VISIBLE
    }

    private val colorPanel by lazy { ReaderColorPanel(this, palette) { } }

    private fun buildReaderCard() {
        val outer = card(
            t("Reading colours", "পড়ার রং"),
            t("Each option is shown as it will look in the reader, including the warm filter. Same in PDF, EPUB, Word and comics.",
                "প্রতিটি রং রিডারে যেমন দেখাবে সেভাবেই দেখানো হয়েছে, উষ্ণ ফিল্টারসহ। PDF, EPUB, Word ও কমিকে একই।")
        )
        outer.addView(colorPanel.coloursView(), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(12) })
    }

    private fun buildButtonsCard() {
        val outer = card(
            t("Reader buttons", "রিডারের বোতাম"),
            t("Choose which buttons appear in the reader and where. Includes the long-press text tools tick.",
                "রিডারে কোন বোতাম কোথায় থাকবে বাছুন। লং-প্রেস টুলের টিকও এখানে।")
        )
        val editor = ReaderControls.buttonEditor(this, palette) {}
        editor.visibility = View.GONE
        val toggle = Ui.secondaryButton(this, palette, t("Arrange buttons ▾", "বোতাম সাজান ▾")) {}
        toggle.setOnClickListener {
            val open = editor.visibility != View.VISIBLE
            TransitionManager.beginDelayedTransition(column, AutoTransition().setDuration(180L))
            editor.visibility = if (open) View.VISIBLE else View.GONE
            toggle.text = if (open) t("Arrange buttons ▴", "বোতাম সাজান ▴") else t("Arrange buttons ▾", "বোতাম সাজান ▾")
        }
        outer.addView(toggle, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(12) })
        outer.addView(editor, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) })
    }

    private fun buildEyeCareCard() {
        val outer = card(
            t("Night comfort", "রাতের আরাম"),
            t("Warm filter, dimming and an automatic night schedule for all readers.",
                "সব রিডারের জন্য উষ্ণ ফিল্টার, আলো কমানো ও স্বয়ংক্রিয় রাতের সময়সূচি।")
        )
        outer.addView(colorPanel.comfortView(), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) })
    }

    private fun buildLayoutCard() {
        val outer = card(
            t("Library layout", "বই দেখানোর ধরন"),
            t("How your books are shown on the home screen.", "হোম স্ক্রিনে বই কীভাবে দেখাবে।")
        )
        val layout = prefs.getString("library_view", "grid") ?: "grid"
        val modeRow = chipRow(
            chip(t("Grid", "গ্রিড"), layout != "list") { setLayout("grid") },
            chip(t("List", "লিস্ট"), layout == "list") { setLayout("list") }
        )
        outer.addView(modeRow, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(12) })

        columnsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val columns = prefs.getInt("grid_columns", 2).coerceIn(1, 10)
        columnsBox.addView(
            Ui.text(this, t("Grid columns", "গ্রিড কলাম"), 14f, palette.text, bold = true),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16); bottomMargin = dp(8) }
        )
        val numbers = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (count in 1..10) {
            val on = count == columns
            numbers.addView(
                Ui.text(this, count.toString(), 14f, if (on) palette.onAccent else palette.text, bold = on).apply {
                    gravity = Gravity.CENTER
                    background = Ui.rippleShape(
                        if (on) palette.accent else palette.surfaceAlt, dp(20).toFloat(), palette.ripple
                    )
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        prefs.edit().putInt("grid_columns", count).apply()
                        rebuildColumns()
                    }
                },
                LinearLayout.LayoutParams(dp(40), dp(40)).apply { if (count > 1) marginStart = dp(6) }
            )
        }
        columnsBox.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(numbers)
        })
        columnsBox.visibility = if (layout == "list") View.GONE else View.VISIBLE
        outer.addView(columnsBox, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
    }

    private fun setLayout(mode: String) {
        if ((prefs.getString("library_view", "grid") ?: "grid") == mode) return
        prefs.edit().putString("library_view", mode).apply()
        TransitionManager.beginDelayedTransition(column, AutoTransition().setDuration(200L))
        buildAll()
    }

    private fun rebuildColumns() = buildAll()

    private fun t(en: String, bn: String): String = VoiceEngines.t(this, en, bn)

    private fun dp(value: Int): Int = Ui.dp(this, value)
}
