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
import android.widget.ScrollView

data class SearchHit(val label: String, val snippet: String, val position: String)

object BookSearchUi {
    fun findHits(text: String, query: String, label: String, position: String, limit: Int): List<SearchHit> {
        if (query.isBlank() || limit <= 0) return emptyList()
        val hits = ArrayList<SearchHit>()
        var from = 0
        while (hits.size < limit) {
            val at = text.indexOf(query, from, ignoreCase = true)
            if (at < 0) break
            val start = (at - 40).coerceAtLeast(0)
            val end = (at + query.length + 60).coerceAtMost(text.length)
            val raw = text.substring(start, end).replace(Regex("\\s+"), " ").trim()
            hits += SearchHit(label, (if (start > 0) "…" else "") + raw + (if (end < text.length) "…" else ""), position)
            from = at + query.length
        }
        return hits
    }

    fun promptQuery(activity: Activity, onQuery: (String) -> Unit, onClosed: () -> Unit) {
        val bn = Ui.isBangla(activity)
        val palette = Ui.palette(activity)
        val input = EditText(activity).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            isSingleLine = true
            hint = if (bn) "খুঁজুন…" else "Search in this book…"
            setTextColor(palette.text)
            setHintTextColor(palette.textMuted)
        }
        val dialog = KDialog(activity)
            .setTitle(if (bn) "বইয়ে খুঁজুন" else "Search in book")
            .setView(input)
            .setOnCancelListener { onClosed() }
            .setNegativeButton(if (bn) "বাতিল" else "Cancel") { _, _ -> onClosed() }
            .setPositiveButton(if (bn) "খুঁজুন" else "Search") { _, _ ->
                val query = input.text.toString().trim()
                if (query.length >= 2) onQuery(query) else onClosed()
            }
            .show()
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val query = input.text.toString().trim()
                dialog.dismiss()
                if (query.length >= 2) onQuery(query) else onClosed()
                true
            } else false
        }
        input.requestFocus()
    }

    fun showResults(activity: Activity, query: String, hits: List<SearchHit>, truncated: Boolean, onJump: (SearchHit) -> Unit, onClosed: () -> Unit, onOcr: (() -> Unit)? = null) {
        val bn = Ui.isBangla(activity)
        val palette = Ui.palette(activity)
        fun dp(v: Int) = Ui.dp(activity, v)
        var dialog: android.app.Dialog? = null
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        if (hits.isEmpty()) {
            list.addView(Ui.text(
                activity,
                if (bn) "“$query” পাওয়া যায়নি।" else "No matches for “$query”.",
                14f, palette.textMuted
            ).apply { setPadding(dp(4), dp(12), dp(4), dp(12)) })
        }
        hits.forEach { hit ->
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(10), dp(4), dp(10))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    dialog?.dismiss()
                    onJump(hit)
                }
            }
            row.addView(Ui.text(activity, hit.label, 13.5f, palette.accent, bold = true))
            row.addView(Ui.text(activity, hit.snippet, 13.5f, palette.text).apply { maxLines = 3 })
            list.addView(row)
            list.addView(View(activity).apply { setBackgroundColor(palette.outline) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))
        }
        val note = if (truncated) (if (bn) " · প্রথম ${hits.size}টি দেখানো হচ্ছে" else " · showing the first ${hits.size}") else ""
        val builder = KDialog(activity)
            .setTitle((if (bn) "ফলাফল: " else "Results: ") + hits.size + note)
            .setView(ScrollView(activity).apply { addView(list) })
            .setOnCancelListener { onClosed() }
            .setNegativeButton(if (bn) "বন্ধ" else "Close") { _, _ -> onClosed() }
        if (onOcr != null) {
            builder.setNeutralButton(if (bn) "স্ক্যান করা লেখায় খুঁজুন" else "Search scanned text") { _, _ -> onOcr() }
        }
        dialog = builder.show()
    }
}
