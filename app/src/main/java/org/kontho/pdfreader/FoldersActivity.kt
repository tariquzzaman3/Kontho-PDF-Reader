// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.net.Uri
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts

/** Settings → Book folders: where Kontho looks for books, and where Download saves them. */
class FoldersActivity : PageActivity() {
    private val addFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            BookFolders.add(this, uri)
            Toast.makeText(this, t("Folder added", "ফোল্ডার যোগ হয়েছে"), Toast.LENGTH_SHORT).show()
            reload()
        }
    }

    private val chooseDownloads = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            BookFolders.setDownloadFolder(this, uri)
            Toast.makeText(
                this,
                t("Download folder saved. Books saved there also show in your library.", "ডাউনলোড ফোল্ডার সংরক্ষিত। সেখানে সংরক্ষিত বই লাইব্রেরিতেও দেখাবে।"),
                Toast.LENGTH_LONG
            ).show()
            reload()
        }
    }

    private val excludeFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val id = try { android.provider.DocumentsContract.getTreeDocumentId(uri) } catch (_: Exception) { null }
            if (id == null) {
                Toast.makeText(this, t("This folder cannot be excluded.", "এই ফোল্ডার বাদ দেওয়া যাবে না।"), Toast.LENGTH_LONG).show()
            } else {
                BookFolders.exclude(this, id)
                Toast.makeText(this, t("Folder excluded. Pull down on the library to refresh.", "ফোল্ডার বাদ দেওয়া হয়েছে। হালনাগাদ করতে লাইব্রেরিতে নিচে টানুন।"), Toast.LENGTH_LONG).show()
                reload()
            }
        }
    }

    override fun pageTitle() = t("Book folders", "বইয়ের ফোল্ডার")

    override fun onResume() {
        super.onResume()
        reload() // the permission screen may have just changed All files access
    }

    private fun reload() {
        if (!built) return
        body.removeAllViews()
        build()
    }

    private var built = false

    override fun build() {
        built = true
        section(t("FOLDERS KONTHO SCANS", "যে ফোল্ডারে কণ্ঠ বই খোঁজে"))
        val folders = BookFolders.all(this)
        if (folders.isEmpty()) {
            paragraph(
                if (AllFilesAccess.enabled(this)) t("No folders chosen. Kontho is scanning all storage.", "কোনো ফোল্ডার বাছা নেই। কণ্ঠ পুরো স্টোরেজ স্ক্যান করছে।")
                else t("No folders chosen yet.", "এখনো কোনো ফোল্ডার বাছা হয়নি।"),
                muted = true
            )
        }
        val download = BookFolders.downloadFolder(this)
        for (folder in folders) addFolderRow(folder, folder == download)

        button(t("Add a folder", "ফোল্ডার যোগ করুন"), primary = true) { addFolder.launch(null) }
        val everywhere = AllFilesAccess.enabled(this)
        button(
            if (everywhere) t("Find all books on storage: ON (tap to turn off)", "স্টোরেজের সব বই খোঁজা: চালু (বন্ধ করতে ট্যাপ করুন)")
            else t("Find all books on storage", "স্টোরেজের সব বই খুঁজুন")
        ) {
            if (everywhere) {
                AllFilesAccess.setWanted(this, false)
                reload()
            } else {
                AllFilesAccess.request(this)
            }
        }
        paragraph(
            t(
                "Pick the folder or folders that hold your books. Some Android versions do not let you pick the Downloads folder itself: use “Find all books on storage” then. It asks Android for All files access and finds every supported file (PDF, EPUB, DOCX, TXT, CBZ, CBR) on the internal storage and SD card. Removing a folder only stops Kontho scanning it; no file is deleted. Pull down on the library to refresh.",
                "যে ফোল্ডার বা ফোল্ডারগুলোতে আপনার বই আছে সেগুলো বাছুন। কিছু অ্যান্ড্রয়েডে Downloads ফোল্ডার নিজে বাছা যায় না: তখন “স্টোরেজের সব বই খুঁজুন” ব্যবহার করুন। এটি অ্যান্ড্রয়েডের কাছে সব ফাইলের অ্যাক্সেস চায় এবং ইন্টারনাল স্টোরেজ ও SD কার্ডের সব সমর্থিত ফাইল (PDF, EPUB, DOCX, TXT, CBZ, CBR) খুঁজে নেয়। ফোল্ডার সরালে শুধু স্ক্যান বন্ধ হয়; কোনো ফাইল মোছা হয় না। হালনাগাদ করতে লাইব্রেরিতে নিচে টানুন।"
            ),
            muted = true
        )

        section(t("FOLDERS TO IGNORE", "যে ফোল্ডার বাদ থাকবে"))
        val excluded = BookFolders.excluded(this)
        if (excluded.isEmpty()) {
            paragraph(t("No folders are ignored.", "কোনো ফোল্ডার বাদ দেওয়া নেই।"), muted = true)
        }
        for (id in excluded) addExcludedRow(id)
        button(t("Ignore a folder", "একটি ফোল্ডার বাদ দিন")) { excludeFolder.launch(null) }
        paragraph(
            t(
                "Kontho will not look for books inside an ignored folder or the folders under it, whichever way the books are found. Books you open yourself still appear in Recent.",
                "বাদ দেওয়া ফোল্ডার ও তার ভেতরের ফোল্ডারে কণ্ঠ বই খুঁজবে না, বই যেভাবেই খোঁজা হোক। আপনি নিজে খোলা বই সাম্প্রতিকে দেখাবে।"
            ),
            muted = true
        )

        section(t("DOWNLOAD FOLDER", "ডাউনলোড ফোল্ডার"))
        paragraph(
            if (download == null) t("Downloads (default)", "Downloads (ডিফল্ট)") else BookFolders.displayName(this, download),
            bold = true
        )
        button(t("Choose a download folder", "ডাউনলোড ফোল্ডার বাছুন")) { chooseDownloads.launch(null) }
        if (download != null) {
            button(t("Use Downloads again", "আবার Downloads ব্যবহার করুন")) {
                BookFolders.setDownloadFolder(this, null)
                reload()
            }
        }
        paragraph(
            t(
                "Where the Download button saves books. Newer Android cannot pick the Downloads folder itself, so choose another folder; books saved there also appear in your library. Without a choice, books go to Downloads and Kontho still finds them.",
                "ডাউনলোড বোতাম বই কোথায় রাখবে। নতুন অ্যান্ড্রয়েডে Downloads ফোল্ডার নিজে বাছা যায় না, তাই অন্য ফোল্ডার বাছুন; সেখানে রাখা বই লাইব্রেরিতেও দেখাবে। কিছু না বাছলে বই Downloads-এ যায় এবং কণ্ঠ সেগুলো খুঁজে পায়।"
            ),
            muted = true
        )
    }

    private fun addExcludedRow(id: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(6), dp(6), dp(6))
            background = Ui.shape(palette.surfaceAlt, dp(14).toFloat())
        }
        val name = LibraryFolders.segmentsFromDocId(id, isFile = false)?.joinToString(" / ") ?: id
        row.addView(
            Ui.text(this, name, 14.5f, palette.text, bold = true).apply { maxLines = 2 },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        row.addView(Ui.text(this, t("Restore", "ফিরিয়ে আনুন"), 13.5f, palette.accent, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                BookFolders.include(this@FoldersActivity, id)
                reload()
            }
        })
        body.addView(row, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) })
    }

    private fun addFolderRow(folder: Uri, isDownload: Boolean) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(6), dp(6), dp(6))
            background = Ui.shape(palette.surfaceAlt, dp(14).toFloat())
        }
        val name = BookFolders.displayName(this, folder) + if (isDownload) t("  (download folder)", "  (ডাউনলোড ফোল্ডার)") else ""
        row.addView(
            Ui.text(this, name, 14.5f, palette.text, bold = true).apply { maxLines = 2 },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        row.addView(Ui.text(this, t("Remove", "সরান"), 13.5f, palette.accent, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                BookFolders.remove(this@FoldersActivity, folder)
                reload()
            }
        })
        body.addView(row, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) })
    }
}
