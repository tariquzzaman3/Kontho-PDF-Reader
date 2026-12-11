// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Note(val id: String, val bookKey: String, val book: String, val position: String, val text: String, val at: Long)

object Notes {
    private fun prefs(context: Context) = context.getSharedPreferences("kontho_notes", Context.MODE_PRIVATE)

    fun all(context: Context): List<Note> {
        migrateHighlights(context)
        val raw = prefs(context).getString("all", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).map {
                val o = array.getJSONObject(it)
                Note(o.optString("id"), o.optString("k"), o.optString("b"), o.optString("p"), o.optString("t"), o.optLong("a"))
            }.sortedByDescending { it.at }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun forBook(context: Context, bookKey: String): List<Note> = all(context).filter { it.bookKey == bookKey }

    private fun write(context: Context, items: List<Note>) {
        val array = JSONArray()
        items.forEach {
            array.put(JSONObject().put("id", it.id).put("k", it.bookKey).put("b", it.book).put("p", it.position).put("t", it.text).put("a", it.at))
        }
        prefs(context).edit().putString("all", array.toString()).apply()
    }

    fun add(context: Context, bookKey: String, book: String, position: String, text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty()) return false
        val items = all(context)
        if (items.any { it.bookKey == bookKey && it.text == clean && it.position == position }) return false
        write(context, items + Note(UUID.randomUUID().toString(), bookKey, book, position, clean, System.currentTimeMillis()))
        return true
    }

    fun update(context: Context, id: String, text: String) {
        write(context, all(context).map { if (it.id == id) it.copy(text = text.trim()) else it })
    }

    fun remove(context: Context, ids: Set<String>) {
        write(context, all(context).filterNot { it.id in ids })
    }

    private fun migrateHighlights(context: Context) {
        val p = prefs(context)
        if (p.getBoolean("migrated_highlights", false)) return
        p.edit().putBoolean("migrated_highlights", true).apply()
        val old = context.getSharedPreferences("kontho_bookmarks", Context.MODE_PRIVATE)
        val moved = ArrayList<Note>()
        val editor = old.edit()
        for ((name, _) in old.all) {
            if (!name.startsWith("b_")) continue
            val key = name.removePrefix("b_")
            val list = Bookmarks.list(context, key)
            val highlights = list.filter { it.isHighlight }
            if (highlights.isEmpty()) continue
            highlights.forEach { moved += Note(UUID.randomUUID().toString(), key, "", it.position, it.text, it.at) }
            val array = JSONArray()
            list.filterNot { it.isHighlight }.forEach {
                array.put(JSONObject().put("k", it.kind).put("p", it.position).put("l", it.label).put("t", it.text).put("a", it.at))
            }
            editor.putString(name, array.toString())
        }
        editor.apply()
        if (moved.isNotEmpty()) {
            val existing = p.getString("all", null)
            val array = if (existing != null) JSONArray(existing) else JSONArray()
            moved.forEach {
                array.put(JSONObject().put("id", it.id).put("k", it.bookKey).put("b", it.book).put("p", it.position).put("t", it.text).put("a", it.at))
            }
            p.edit().putString("all", array.toString()).apply()
        }
    }
}
