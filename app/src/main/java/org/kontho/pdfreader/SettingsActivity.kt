// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import androidx.activity.ComponentActivity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.io.File

class SettingsActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("kontho_library", MODE_PRIVATE) }
    private var firstRun = false
    private var setupStep = 0
    private var mainShown = false

    private val chooseBooks = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            BookFolders.add(this, uri)
            Toast.makeText(this, label("Folder added", "ফোল্ডার যোগ হয়েছে"), Toast.LENGTH_LONG).show()
            render()
            showFoldersDialog()
        }
    }

    private val chooseDownloads = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            BookFolders.setDownloadFolder(this, uri)
            Toast.makeText(this, label("Download folder saved. Books saved there also show in your library.", "ডাউনলোড ফোল্ডার সংরক্ষিত। সেখানে সংরক্ষিত বই লাইব্রেরিতেও দেখাবে।"), Toast.LENGTH_LONG).show()
            render()
        }
    }

    private val chooseCache = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            } catch (_: Exception) { }
            prefs.edit().putString("cache_folder_uri", uri.toString()).apply()
            Toast.makeText(this, label("Cache folder saved", "ক্যাশ ফোল্ডার সংরক্ষিত"), Toast.LENGTH_LONG).show()
            render()
        }
    }

    private val chooseSetupBooks = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            BookFolders.add(this, uri)
            prefs.edit().putBoolean("setup_done", true).apply()
            finish()
        } else {
            renderSetupStep()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        firstRun = intent.getBooleanExtra("first_run", false)
        val theme = prefs.getString("app_theme", "system")
        val dark = when (theme) {
            "dark" -> true
            "light" -> false
            else -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        setTheme(if (dark) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false
        if (firstRun && !prefs.getBoolean("setup_done", false)) {
            renderSetupStep()
        } else {
            render()
        }
    }

    /**
     * Four short onboarding screens: language, appearance, library layout,
     * and PDF folder. The regular Settings screen remains available afterward.
     */
    private fun renderSetupStep() {
        val language = prefs.getString("app_language", "en") == "bn"
        val dark = when (prefs.getString("app_theme", "system")) {
            "dark" -> true
            "light" -> false
            else -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        setTheme(if (dark) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar)
        val pal = Ui.palette(this)
        val screenBackground = pal.background
        val foreground = pal.text
        val muted = pal.textMuted
        val accent = pal.accent

        Ui.applySystemBars(window, pal)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(14))
            setBackgroundColor(screenBackground)
        }
        val scroll = android.widget.ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
        }
        scroll.addView(content, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.kontho_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "কণ্ঠ · Kontho PDF Reader logo"
        }
        content.addView(logo, LinearLayout.LayoutParams(dp(112), dp(112)).apply {
            bottomMargin = dp(10)
        })

        val brand = TextView(this).apply {
            text = if (language) "বাংলা বই, আপনার কণ্ঠে" else "Bangla books, brought to life"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(muted)
        }
        content.addView(brand, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(20) })

        val stepTitle = TextView(this).apply {
            text = when (setupStep) {
                0 -> if (language) "ভাষা নির্বাচন করুন" else "Choose your language"
                1 -> if (language) "আপনার থিম বেছে নিন" else "Choose your theme"
                2 -> if (language) "বই কীভাবে দেখাব?" else "Choose your library layout"
                else -> if (language) "PDF বইয়ের ফোল্ডার" else "Choose your PDF folder"
            }
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(foreground)
            setPadding(0, 0, 0, dp(6))
        }
        content.addView(stepTitle, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val helper = TextView(this).apply {
            text = when (setupStep) {
                0 -> if (language) "শুরু করার জন্য ভাষা বেছে নিন" else "Pick the language you want to use"
                1 -> if (language) "পরে সেটিংস থেকে বদলাতে পারবেন" else "You can change this later in Settings"
                2 -> if (language) "বইয়ের তালিকা বা কভার গ্রিড" else "A simple list or a book-cover grid"
                else -> if (language) "শুধু নির্বাচিত ফোল্ডারেই বই খোঁজা হবে" else "Kontho will scan this folder and its subfolders"
            }
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(muted)
            setPadding(dp(4), 0, dp(4), dp(18))
        }
        content.addView(helper, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        fun cardBackground(selected: Boolean) = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(if (selected) pal.accentSoft else pal.surface)
            setStroke(dp(if (selected) 2 else 1), if (selected) accent else pal.outline)
        }

        fun choiceCard(symbol: String, title: String, selected: Boolean, action: () -> Unit): LinearLayout {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(14), dp(8), dp(14))
                background = cardBackground(selected)
                isClickable = true
                isFocusable = true
                setOnClickListener { action() }
            }
            val icon = TextView(this).apply {
                text = symbol
                textSize = 36f
                gravity = Gravity.CENTER
                setTextColor(foreground)
            }
            card.addView(icon, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58)
            ))
            val labelView = TextView(this).apply {
                text = title
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(foreground)
                setPadding(0, dp(6), 0, 0)
            }
            card.addView(labelView, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ))
            return card
        }

        fun addChoiceRow(cards: List<View>) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            cards.forEachIndexed { index, view ->
                row.addView(view, LinearLayout.LayoutParams(0, dp(124), 1f).apply {
                    if (index > 0) marginStart = dp(8)
                    if (index < cards.lastIndex) marginEnd = dp(8)
                })
            }
            content.addView(row, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) })
        }

        when (setupStep) {
            0 -> {
                val languageRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                val banglaCard = choiceCard("🇧🇩", "বাংলা", language) {
                    prefs.edit().putString("app_language", "bn").apply()
                    setupStep = 1
                    renderSetupStep()
                }
                val englishCard = choiceCard("🇬🇧", "English", !language) {
                    prefs.edit().putString("app_language", "en").apply()
                    setupStep = 1
                    renderSetupStep()
                }
                languageRow.addView(banglaCard, LinearLayout.LayoutParams(0, dp(150), 1f).apply { marginEnd = dp(6) })
                languageRow.addView(englishCard, LinearLayout.LayoutParams(0, dp(150), 1f).apply { marginStart = dp(6) })
                content.addView(languageRow, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))
                val caption = TextView(this).apply {
                    text = if (language) "ভাষা" else "Language"
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setTextColor(muted)
                    setPadding(0, dp(8), 0, dp(18))
                }
                content.addView(caption, ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))
            }
            1 -> {
        val theme = prefs.getString("app_theme", "system") ?: "system"
                addChoiceRow(listOf(
                    choiceCard("◐", label("System", "সিস্টেম"), theme == "system") {
                        prefs.edit().putString("app_theme", "system").apply()
                        setupStep = 2
                        renderSetupStep()
                    },
                    choiceCard("☀", label("Light", "লাইট"), theme == "light") {
                        prefs.edit().putString("app_theme", "light").apply()
                        setupStep = 2
                        renderSetupStep()
                    },
                    choiceCard("☾", label("Dark", "ডার্ক"), theme == "dark") {
                        prefs.edit().putString("app_theme", "dark").apply()
                        setupStep = 2
                        renderSetupStep()
                    }
                ))
                val caption = TextView(this).apply {
                    text = label("Theme", "থিম")
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setTextColor(muted)
                }
                content.addView(caption, ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))
            }
            2 -> {
                val viewMode = prefs.getString("library_view", "grid") ?: "grid"
                addChoiceRow(listOf(
                    choiceCard("☷", label("List", "তালিকা"), viewMode == "list") {
                        prefs.edit().putString("library_view", "list").apply()
                        setupStep = 3
                        renderSetupStep()
                    },
                    choiceCard("▦", label("Grid", "গ্রিড"), viewMode == "grid") {
                        prefs.edit().putString("library_view", "grid").apply()
                        setupStep = 3
                        renderSetupStep()
                    }
                ))
                val caption = TextView(this).apply {
                    text = label("Library layout", "বই দেখানোর ধরন")
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setTextColor(muted)
                }
                content.addView(caption, ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))
            }
            else -> {
                val selectedFolder = BookFolders.signature(this).ifBlank { null }
                val folderCard = choiceCard(
                    if (selectedFolder.isNullOrBlank()) "📁" else "✓",
                    if (selectedFolder.isNullOrBlank()) label("Choose book folders", "বইয়ের ফোল্ডার বাছুন") else label("Folder selected", "ফোল্ডার নির্বাচিত"),
                    !selectedFolder.isNullOrBlank()
                ) {
                    chooseSetupBooks.launch(null)
                }
                content.addView(folderCard, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(110)
                ).apply { bottomMargin = dp(10) })
                // The other way to find books: let Kontho scan the whole phone (optional).
                val allFilesOn = AllFilesAccess.enabled(this)
                val allFilesCard = choiceCard(
                    if (allFilesOn) "✓" else "🔍",
                    if (allFilesOn) label("All files access is on", "সব ফাইলের অ্যাক্সেস চালু")
                        else label("Can't pick a folder? Allow All files access", "ফোল্ডার বাছা যাচ্ছে না? সব ফাইলের অ্যাক্সেস দিন"),
                    allFilesOn
                ) {
                    if (!allFilesOn) AllFilesAccess.request(this)
                }
                content.addView(allFilesCard, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(110)
                ).apply { bottomMargin = dp(10) })
                val caption = TextView(this).apply {
                    text = label("Choose the folder or folders that hold your books. Some Android versions do not let you pick the Downloads folder: in that case allow All files access instead and Kontho will find every supported file on your internal storage and SD card. You can change this later in Settings.", "আপনার বইয়ের ফোল্ডার বা ফোল্ডারগুলো বাছুন। কিছু অ্যান্ড্রয়েডে Downloads ফোল্ডার বাছা যায় না: তখন সব ফাইলের অ্যাক্সেস দিন, কণ্ঠ ইন্টারনাল স্টোরেজ ও SD কার্ডের সব সমর্থিত ফাইল খুঁজে নেবে। পরে সেটিংসে বদলাতে পারবেন।")
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setTextColor(muted)
                    setPadding(0, dp(6), 0, dp(12))
                }
                content.addView(caption, ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))
            }
        }

        val currentStepText = if (language) {
            listOf("০", "১", "২", "৩", "৪")[setupStep + 1]
        } else {
            (setupStep + 1).toString()
        }
        val totalStepText = if (language) "৪" else "4"
        val progressText = TextView(this).apply {
            text = if (language) "ধাপ $currentStepText / $totalStepText"
                else "Step $currentStepText of $totalStepText"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(muted)
            setPadding(0, dp(8), 0, dp(8))
        }
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(progressText, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        setContentView(root)
        installSafeInsets(root, dp(20), dp(12), dp(20), dp(14))
    }

    private fun installSafeInsets(root: View, left: Int, top: Int, right: Int, bottom: Int) {
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(left + safe.left, top + safe.top, right + safe.right, bottom + safe.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    /** Lists the scanned folders with a remove button each, and a button to add another. */
    private fun showFoldersDialog() {
        val palette = Ui.palette(this)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val folders = BookFolders.all(this)
        if (folders.isEmpty()) {
            box.addView(Ui.text(this, label("No folders yet.", "এখনো কোনো ফোল্ডার নেই।"), 14f, palette.textMuted))
        }
        lateinit var shown: android.app.Dialog
        for (folder in folders) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(6), dp(6), dp(6))
                background = Ui.shape(palette.surfaceAlt, dp(14).toFloat())
            }
            row.addView(
                Ui.text(this, BookFolders.displayName(this, folder), 14.5f, palette.text, bold = true).apply { maxLines = 2 },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(Ui.text(this, label("Remove", "সরান"), 13.5f, palette.accent, bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(10), dp(12), dp(10))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    BookFolders.remove(this@SettingsActivity, folder)
                    shown.dismiss()
                    render()
                    showFoldersDialog()
                }
            })
            box.addView(row, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) })
        }
        shown = KDialog(this)
            .setTitle(label("Book folders", "বইয়ের ফোল্ডার"))
            .setMessage(label(
                "Kontho looks for PDF, EPUB, CBZ and CBR files in all of these folders. Removing a folder only stops Kontho scanning it; no file is deleted.",
                "কণ্ঠ এই সব ফোল্ডারে PDF, EPUB, CBZ ও CBR খোঁজে। ফোল্ডার সরালে শুধু স্ক্যান বন্ধ হয়; কোনো ফাইল মোছা হয় না।"
            ))
            .setView(box)
            .setPositiveButton(label("Add folder", "ফোল্ডার যোগ করুন")) { _, _ -> chooseBooks.launch(null) }
            .setNegativeButton(label("Close", "বন্ধ"), null)
            .show()
    }

    private fun showDownloadFolderDialog() {
        val has = BookFolders.downloadFolder(this) != null
        val dialog = KDialog(this)
            .setTitle(label("Download folder", "ডাউনলোড ফোল্ডার"))
            .setMessage(label(
                "Choose where Download saves books. Newer Android does not let apps pick the Downloads folder itself, so pick or create any other folder. Books saved there also appear in your library. Without a choice, books go to Downloads and Kontho still finds them.",
                "ডাউনলোড বোতাম বই কোথায় রাখবে তা বাছুন। নতুন অ্যান্ড্রয়েডে অ্যাপ Downloads ফোল্ডার নিজে বাছতে পারে না, তাই অন্য যেকোনো ফোল্ডার বাছুন বা বানান। সেখানে রাখা বই লাইব্রেরিতেও দেখাবে। কিছু না বাছলে বই Downloads-এ যায় এবং কণ্ঠ সেগুলো খুঁজে পায়।"
            ))
            .setPositiveButton(label("Choose folder", "ফোল্ডার বাছুন")) { _, _ -> chooseDownloads.launch(null) }
        if (has) dialog.setNeutralButton(label("Use Downloads", "Downloads ব্যবহার করুন")) { _, _ ->
            BookFolders.setDownloadFolder(this, null)
            render()
        }
        dialog.setNegativeButton(label("Close", "বন্ধ"), null).show()
    }

    private fun label(en: String, bn: String): String = if (prefs.getString("app_language", "en") == "bn") bn else en

    override fun onResume() {
        super.onResume()
        // Summaries (voice, OCR) can change in their own screens.
        if (mainShown) render()
        // In the first-run setup, show the result of the permission screen the person just came back from.
        else if (firstRun && !prefs.getBoolean("setup_done", false)) renderSetupStep()
    }

    private fun render() {
        mainShown = true
        val lang = prefs.getString("app_language", "en") ?: "en"
        val dark = when (prefs.getString("app_theme", "system")) {
            "dark" -> true
            "light" -> false
            else -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        val pal = Ui.palette(this)
        Ui.edgeToEdge(window)
        Ui.applySystemBars(window, pal)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(16))
            setBackgroundColor(pal.background)
        }
        val title = TextView(this).apply {
            text = label("Settings", "সেটিংস")
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(pal.text)
            setPadding(dp(2), 0, 0, dp(8))
        }
        root.addView(title)
        val scroll = android.widget.ScrollView(this)
        val options = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(options)
        val foreground = pal.text
        val muted = pal.textMuted
        val accent = pal.accent

        fun cardBackground(): android.graphics.drawable.Drawable =
            Ui.rippleShape(pal.surface, dp(16).toFloat(), pal.ripple, pal.outline, dp(1))

        fun reveal(card: View) {
            Ui.revealIn(card, minOf(options.childCount, 12) * 28L, dp(8).toFloat())
        }

        fun addSection(sectionTitle: String) {
            val heading = TextView(this).apply {
                text = sectionTitle
                textSize = 12f
                letterSpacing = 0.08f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(accent)
                setPadding(dp(2), dp(18), 0, dp(8))
            }
            options.addView(heading, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }

        fun addRow(titleText: String, summary: String, action: () -> Unit) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(13), dp(13), dp(13))
                background = cardBackground()
                isClickable = true
                isFocusable = true
                setOnClickListener { action() }
            }
            val textColumn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val heading = TextView(this).apply {
                text = titleText
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(foreground)
            }
            val detail = TextView(this).apply {
                text = summary
                textSize = 12f
                setTextColor(muted)
                setPadding(0, dp(4), 0, 0)
            }
            textColumn.addView(heading, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ))
            textColumn.addView(detail, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ))
            val arrow = TextView(this).apply {
                text = "›"
                textSize = 25f
                gravity = Gravity.CENTER
                setTextColor(muted)
                setPadding(dp(8), 0, 0, 0)
            }
            card.addView(textColumn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            card.addView(arrow, LinearLayout.LayoutParams(dp(24), ViewGroup.LayoutParams.WRAP_CONTENT))
            reveal(card)
            options.addView(card, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) })
            Ui.pressable(card, 0.985f)
        }

        fun addToggleRow(titleText: String, summary: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(13), dp(12), dp(13))
                background = cardBackground()
            }
            val textColumn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val heading = TextView(this).apply {
                text = titleText
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(foreground)
            }
            val detail = TextView(this).apply {
                text = summary
                textSize = 12f
                setTextColor(muted)
                setPadding(0, dp(4), 0, 0)
            }
            textColumn.addView(heading)
            textColumn.addView(detail)
            val toggle = android.widget.Switch(this).apply {
                isChecked = checked
                contentDescription = titleText
                setOnCheckedChangeListener { _, enabled -> onChanged(enabled) }
            }
            card.addView(textColumn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            card.addView(toggle, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(8) })
            card.setOnClickListener { toggle.isChecked = !toggle.isChecked }
            reveal(card)
            options.addView(card, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) })
            Ui.pressable(card, 0.985f)
        }

        addSection(label("GENERAL", "সাধারণ"))
        val language = prefs.getString("app_language", "en") ?: "en"
        addRow(label("App language", "অ্যাপের ভাষা"), if (language == "bn") "বাংলা" else "English") {
            KDialog(this).setTitle(label("App language", "অ্যাপের ভাষা"))
                .setSingleChoiceItems(arrayOf("English", "বাংলা"), if (language == "bn") 1 else 0) { dialog, which ->
                    prefs.edit().putString("app_language", if (which == 1) "bn" else "en").apply()
                    dialog.dismiss(); render()
                }.setNegativeButton(label("Cancel", "বাতিল"), null).show()
        }

        val theme = prefs.getString("app_theme", "system") ?: "system"
        addRow(
            label("Set as default reader", "ডিফল্ট রিডার হিসেবে সেট করুন"),
            label("Open PDFs from other apps with Kontho", "অন্যান্য অ্যাপের PDF কণ্ঠে খুলুন")
        ) {
            KDialog(this)
                .setTitle(label("Set as default PDF reader", "ডিফল্ট PDF রিডার হিসেবে সেট করুন"))
                .setMessage(
                    label(
                        "Android controls default apps, so Kontho cannot select itself automatically. Open App info and look for Open by default. If your phone does not offer a PDF option there, open a PDF from Files, choose Kontho PDF Reader, then tap Always.",
                        "ডিফল্ট অ্যাপ Android নিয়ন্ত্রণ করে, তাই কণ্ঠ নিজে থেকে ডিফল্ট হতে পারে না। App info-তে Open by default দেখুন। সেখানে PDF-এর অপশন না থাকলে Files থেকে PDF খুলে Kontho PDF Reader বেছে নিয়ে Always চাপুন।"
                    )
                )
                .setNegativeButton(label("Cancel", "বাতিল"), null)
                .setPositiveButton(label("Open app settings", "অ্যাপ সেটিংস খুলুন")) { _, _ ->
                    val appUri = Uri.parse("package:$packageName")
                    try {
                        val target = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, appUri)
                        } else {
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri)
                        }
                        startActivity(target)
                    } catch (_: Exception) {
                        try {
                            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri))
                        } catch (_: Exception) {
                            Toast.makeText(this, label("Could not open Android app settings.", "Android অ্যাপ সেটিংস খোলা যায়নি।"), Toast.LENGTH_LONG).show()
                        }
                    }
                }
                .show()
        }

        val themeName = when (theme) { "light" -> label("Light", "লাইট"); "dark" -> label("Dark", "ডার্ক"); else -> label("System default", "সিস্টেম ডিফল্ট") }
        val view = prefs.getString("library_view", "grid") ?: "grid"
        val columns = prefs.getInt("grid_columns", 2).coerceIn(1, 10)
        val layoutName = if (view == "list") label("List", "লিস্ট") else label("Grid · $columns columns", "গ্রিড · $columns কলাম")
        val accentFamily = Palette.ACCENTS.firstOrNull { it.key == Ui.accentKey(this) } ?: Palette.ACCENTS.first()
        val themeSummary = if (pal.dark) themeName else "$themeName · " + label(accentFamily.nameEn, accentFamily.nameBn)
        addRow(label("Appearance", "থিম ও চেহারা"), "$themeSummary\n$layoutName") {
            startActivity(Intent(this, AppearanceSettingsActivity::class.java))
        }

        val sort = prefs.getString("sort_field", "name") ?: "name"
        val descending = prefs.getBoolean("sort_descending", false)
        val sortSummary = when (sort) {
            "date" -> if (descending) label("Date · newest first", "তারিখ · নতুন আগে") else label("Date · oldest first", "তারিখ · পুরোনো আগে")
            else -> if (descending) label("Name · descending", "নাম: শেষ থেকে শুরু") else label("Name · ascending", "নাম: শুরু থেকে শেষ")
        }
        addRow(label("Sort books", "বই সাজান"), sortSummary) {
            val items = arrayOf(label("Name · ascending", "নাম: শুরু থেকে শেষ"), label("Name · descending", "নাম: শেষ থেকে শুরু"), label("Date · newest first", "তারিখ · নতুন আগে"), label("Date · oldest first", "তারিখ · পুরোনো আগে"))
            val selected = when (sort) { "date" -> if (descending) 2 else 3; else -> if (descending) 1 else 0 }
            KDialog(this).setTitle(label("Sort books", "বই সাজান")).setSingleChoiceItems(items, selected) { dialog, which ->
                prefs.edit().putString("sort_field", if (which < 2) "name" else "date").putBoolean("sort_descending", which == 1 || which == 2).apply()
                dialog.dismiss(); render()
            }.setNegativeButton(label("Cancel", "বাতিল"), null).show()
        }

        addSection(label("READING", "পাঠ"))
        addRow(
            label("Reading voice", "পাঠের কণ্ঠ"),
            VoiceEngines.title(this, VoiceEngines.selected(this)) + "\n" +
                label("Voice, speed, pitch and what is read aloud", "কণ্ঠ, গতি, স্বর ও কী কী পড়া হবে")
        ) {
            startActivity(Intent(this, VoiceSettingsActivity::class.java))
        }

        val ocrEngine = OcrEngines.selected(this)
        val ocrReady = OcrModels.isInstalled(this, OcrEngines.languages(this))
        val ocrSummary = if (ocrEngine == OcrEngines.KONTHO) {
            OcrEngines.title(this, ocrEngine) + " · " + if (ocrReady) {
                label("Bangla, English, Arabic · downloaded", "বাংলা, English, আরবি · ডাউনলোড করা")
            } else {
                label("Not downloaded yet", "এখনও ডাউনলোড হয়নি")
            }
        } else {
            OcrEngines.title(this, ocrEngine)
        }
        addRow(label("OCR", "OCR"), ocrSummary + "\n" + label(
            "Engine, languages, download and text cache limit",
            "ইঞ্জিন, ভাষা, ডাউনলোড ও লেখার ক্যাশ সীমা"
        )) {
            startActivity(Intent(this, OcrSettingsActivity::class.java))
        }

        addSection(label("STORAGE", "স্টোরেজ"))
        val folders = BookFolders.all(this)
        addRow(
            label("Book folders", "বইয়ের ফোল্ডার"),
            if (folders.isEmpty()) label("None selected · tap to add folders", "কিছু নেই · ফোল্ডার যোগ করতে ট্যাপ করুন")
            else label("${folders.size} folder(s) · add or remove · pull down on the library to refresh",
                "${folders.size}টি ফোল্ডার · যোগ বা বাদ দিন · হালনাগাদ করতে লাইব্রেরিতে নিচে টানুন")
        ) { showFoldersDialog() }
        val allFiles = AllFilesAccess.enabled(this)
        addRow(
            label("All files access", "সব ফাইলের অ্যাক্সেস"),
            if (allFiles) label("On · Kontho finds books anywhere on the phone · tap to turn off",
                "চালু · কণ্ঠ ফোনের যেকোনো জায়গায় বই খোঁজে · বন্ধ করতে ট্যাপ করুন")
            else label("Off · use this if your phone will not let you pick the Downloads folder: Kontho then finds every supported file on internal storage and the SD card · tap to allow",
                "বন্ধ · আপনার ফোনে Downloads ফোল্ডার বাছা না গেলে এটি ব্যবহার করুন: তখন কণ্ঠ ইন্টারনাল স্টোরেজ ও SD কার্ডের সব সমর্থিত ফাইল খুঁজে নেবে · অনুমতি দিতে ট্যাপ করুন")
        ) {
            if (allFiles) {
                AllFilesAccess.setWanted(this, false)
                render()
            } else {
                AllFilesAccess.request(this)
            }
        }
        val download = BookFolders.downloadFolder(this)
        addRow(
            label("Download folder", "ডাউনলোড ফোল্ডার"),
            if (download == null) label("Downloads (default) · tap to choose another folder", "Downloads (ডিফল্ট) · অন্য ফোল্ডার বাছতে ট্যাপ করুন")
            else BookFolders.displayName(this, download) + label(" · tap to change or reset", " · বদলাতে বা ডিফল্টে ফিরতে ট্যাপ করুন")
        ) { showDownloadFolderDialog() }

        addSection(label("UPDATES & ABOUT", "আপডেট ও পরিচিতি"))
        addRow(label("About Kontho", "কণ্ঠ পরিচিতি"), label("Version, license and credits, privacy policy", "সংস্করণ, লাইসেন্স ও কৃতজ্ঞতা, গোপনীয়তা নীতি")) {
            startActivity(Intent(this, AboutActivity::class.java))
        }

        addRow(label("Updates", "আপডেট"), label("Check for updates, automatic checks and the latest changelog", "আপডেট দেখুন, স্বয়ংক্রিয় পরীক্ষা ও সর্বশেষ পরিবর্তন")) {
            startActivity(Intent(this, UpdatesActivity::class.java))
        }

        addRow(
            label("Support Kontho", "কণ্ঠকে সহায়তা করুন"),
            label("Buy a coffee or support the project", "কফি কিনে বা অনুদান দিয়ে প্রকল্পটিকে সহায়তা করুন")
        ) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.supportkori.com/tariquzzaman")))
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    label("Could not open the support page.", "সহায়তার পৃষ্ঠাটি খোলা যায়নি।"),
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        val done = Button(this).apply {
            text = label("Done", "সম্পন্ন")
            setOnClickListener {
                if (firstRun) prefs.edit().putBoolean("setup_done", true).apply()
                finish()
            }
        }
        root.addView(done, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(root)
        installSafeInsets(root, dp(24), dp(20), dp(24), dp(20))
    }
}
