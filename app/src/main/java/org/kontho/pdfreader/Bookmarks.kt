// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Bookmark(val kind: String, val position: String, val label: String, val text: String, val at: Long) {
    val isHighlight: Boolean get() = kind == HIGHLIGHT

    companion object {
        const val MARK = "mark"
        const val HIGHLIGHT = "highlight"
    }
}

object Bookmarks {
    private fun prefs(context: Context) = context.getSharedPreferences("kontho_bookmarks", Context.MODE_PRIVATE)

    fun list(context: Context, bookKey: String): List<Bookmark> {
        val raw = prefs(context).getString("b_$bookKey", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).map {
                val o = array.getJSONObject(it)
                Bookmark(o.optString("k"), o.optString("p"), o.optString("l"), o.optString("t"), o.optLong("a"))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun write(context: Context, bookKey: String, items: List<Bookmark>) {
        val array = JSONArray()
        items.forEach {
            array.put(JSONObject().put("k", it.kind).put("p", it.position).put("l", it.label).put("t", it.text).put("a", it.at))
        }
        prefs(context).edit().putString("b_$bookKey", array.toString()).apply()
    }

    fun add(context: Context, bookKey: String, item: Bookmark) {
        val items = list(context, bookKey).toMutableList()
        val duplicate = items.any { it.kind == item.kind && it.position == item.position && it.text == item.text }
        if (!duplicate) items += item
        write(context, bookKey, items.takeLast(500))
    }

    fun remove(context: Context, bookKey: String, item: Bookmark) {
        write(context, bookKey, list(context, bookKey).filterNot { it == item })
    }

    fun has(context: Context, bookKey: String, position: String): Boolean =
        list(context, bookKey).any { it.kind == Bookmark.MARK && it.position == position }

    fun snippet(text: String, max: Int = 160): String {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        return if (clean.length <= max) clean else clean.take(max - 1) + "…"
    }
}
