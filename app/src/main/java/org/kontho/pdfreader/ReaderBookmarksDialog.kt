// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

object ReaderBookmarksDialog {
    fun show(
        activity: Activity,
        bookKey: String,
        currentLabel: String,
        currentPosition: String,
        onJump: (Bookmark) -> Unit,
        onClosed: () -> Unit
    ) {
        val bn = Ui.isBangla(activity)
        val palette = Ui.palette(activity)
        fun dp(v: Int) = Ui.dp(activity, v)
        var dialog: android.app.Dialog? = null
        val box = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        fun rebuild() {
            list.removeAllViews()
            val items = Bookmarks.list(activity, bookKey).sortedBy { it.at }
            if (items.isEmpty()) {
                list.addView(
                    Ui.text(
                        activity,
                        if (bn) "এখনও কিছু সংরক্ষণ করা হয়নি। পড়ার সময় মেনু থেকে বুকমার্ক যোগ করুন।"
                        else "Nothing saved yet. Add a bookmark from the menu while reading.",
                        14f, palette.textMuted
                    ).apply { setPadding(dp(4), dp(12), dp(4), dp(12)) }
                )
            }
            items.forEach { item ->
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(4), dp(10), dp(4), dp(10))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        dialog?.dismiss()
                        onJump(item)
                    }
                }
                val texts = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                texts.addView(Ui.text(
                    activity, (if (item.isHighlight) "🖍 " else "🔖 ") + item.label, 14.5f, palette.text, bold = true
                ))
                if (item.text.isNotBlank()) {
                    texts.addView(Ui.text(activity, item.text, 13f, palette.textMuted).apply { maxLines = 3 })
                }
                row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(Ui.text(activity, "✕", 18f, palette.textMuted).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(12), dp(6), dp(6), dp(6))
                    contentDescription = if (bn) "মুছুন" else "Delete"
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        Bookmarks.remove(activity, bookKey, item)
                        rebuild()
                    }
                })
                list.addView(row)
                list.addView(View(activity).apply { setBackgroundColor(palette.outline) },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))
            }
        }
        rebuild()

        box.addView(Ui.primaryButton(activity, palette,
            (if (bn) "＋ বুকমার্ক: " else "＋ Bookmark: ") + currentLabel) {
            Bookmarks.add(activity, bookKey, Bookmark(Bookmark.MARK, currentPosition, currentLabel, "", System.currentTimeMillis()))
            rebuild()
        })
        box.addView(ScrollView(activity).apply { addView(list) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(320)).apply { topMargin = dp(8) })

        dialog = KDialog(activity)
            .setTitle(if (bn) "বুকমার্ক ও হাইলাইট" else "Bookmarks & highlights")
            .setView(box)
            .setOnCancelListener { onClosed() }
            .setNegativeButton(if (bn) "বন্ধ" else "Close") { _, _ -> onClosed() }
            .show()
    }
}
