// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object BookShelf {
    private const val FAVOURITES = "shelf_favourites"
    private const val COLLECTIONS = "shelf_collections"

    private fun prefs(context: Context) = context.getSharedPreferences(Ui.PREFS, Context.MODE_PRIVATE)

    fun favourites(context: Context): Set<String> = prefs(context).getStringSet(FAVOURITES, emptySet()) ?: emptySet()

    fun isFavourite(context: Context, bookKey: String) = bookKey in favourites(context)

    fun toggleFavourite(context: Context, bookKey: String): Boolean {
        val set = favourites(context).toMutableSet()
        val now = if (bookKey in set) { set.remove(bookKey); false } else { set.add(bookKey); true }
        prefs(context).edit().putStringSet(FAVOURITES, set).apply()
        return now
    }

    fun collections(context: Context): Map<String, Set<String>> {
        val raw = prefs(context).getString(COLLECTIONS, null) ?: return emptyMap()
        return try {
            val json = JSONObject(raw)
            val out = LinkedHashMap<String, Set<String>>()
            json.keys().forEach { name ->
                val array = json.getJSONArray(name)
                out[name] = (0 until array.length()).map { array.getString(it) }.toSet()
            }
            out
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun save(context: Context, map: Map<String, Set<String>>) {
        val json = JSONObject()
        map.forEach { (name, keys) -> json.put(name, JSONArray(keys.toList())) }
        prefs(context).edit().putString(COLLECTIONS, json.toString()).apply()
    }

    fun create(context: Context, name: String): Boolean {
        val clean = name.trim().take(40)
        if (clean.isEmpty()) return false
        val map = LinkedHashMap(collections(context))
        if (clean !in map) map[clean] = emptySet()
        save(context, map)
        return true
    }

    fun delete(context: Context, name: String) {
        val map = LinkedHashMap(collections(context))
        map.remove(name)
        save(context, map)
    }

    fun setMember(context: Context, name: String, bookKey: String, member: Boolean) {
        val map = LinkedHashMap(collections(context))
        val set = (map[name] ?: emptySet()).toMutableSet()
        if (member) set.add(bookKey) else set.remove(bookKey)
        map[name] = set
        save(context, map)
    }

    fun collectionsOf(context: Context, bookKey: String): Set<String> =
        collections(context).filterValues { bookKey in it }.keys
}
