// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

object LibraryFolders {
    const val INTERNAL = "Internal storage"

    fun volumeLabel(volume: String): String = if (volume == "primary") INTERNAL else "SD card ($volume)"

    fun segmentsFromDocId(docId: String, isFile: Boolean = true): List<String>? {
        val colon = docId.indexOf(':')
        if (colon <= 0) return null
        val parts = docId.substring(colon + 1).split('/').filter { it.isNotEmpty() }
        val folders = if (isFile && parts.isNotEmpty()) parts.dropLast(1) else parts
        return listOf(volumeLabel(docId.substring(0, colon))) + folders
    }

    fun segmentsFromFilePath(path: String, isFile: Boolean = true): List<String>? {
        val docId = docIdFromPath(path) ?: return null
        return segmentsFromDocId(docId, isFile)
    }

    fun docIdFromPath(path: String): String? {
        val primaryPrefixes = listOf("/storage/emulated/0", "/sdcard", "/storage/self/primary", "/mnt/sdcard")
        for (prefix in primaryPrefixes) {
            if (path == prefix) return "primary:"
            if (path.startsWith("$prefix/")) return "primary:" + path.substring(prefix.length + 1)
        }
        if (path.startsWith("/storage/")) {
            val rest = path.removePrefix("/storage/")
            val volume = rest.substringBefore('/')
            if (volume.isNotEmpty() && volume != "emulated" && volume != "self") {
                return "$volume:" + rest.substringAfter('/', "")
            }
        }
        return null
    }

    fun parentDocId(docId: String): String {
        val slash = docId.lastIndexOf('/')
        return if (slash >= 0) docId.substring(0, slash) else docId.substringBefore(':') + ":"
    }

    fun isExcluded(excluded: Collection<String>, folderDocId: String): Boolean {
        val id = folderDocId.trimEnd('/')
        return excluded.any { e ->
            val x = e.trimEnd('/')
            id == x || id.startsWith("$x/")
        }
    }

    class Group<T>(val segments: List<String>, val items: List<T>) {
        val name: String get() = segments.lastOrNull() ?: ""
        val path: String get() = segments.joinToString(" / ")
    }

    fun <T> flat(items: List<T>, segments: (T) -> List<String>): List<Group<T>> {
        val map = LinkedHashMap<List<String>, MutableList<T>>()
        for (item in items) {
            val s = segments(item)
            if (s.isEmpty()) continue
            map.getOrPut(s) { ArrayList() } += item
        }
        return map.map { Group(it.key, it.value) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.path })
    }

    class SubFolder(val name: String, val path: List<String>, val count: Int)
    class Level<T>(val folders: List<SubFolder>, val files: List<T>)

    fun <T> level(items: List<T>, segments: (T) -> List<String>, path: List<String>): Level<T> {
        val counts = LinkedHashMap<String, Int>()
        val files = ArrayList<T>()
        for (item in items) {
            val s = segments(item)
            if (s.size < path.size || s.subList(0, path.size) != path) continue
            if (s.size == path.size) files += item else counts[s[path.size]] = (counts[s[path.size]] ?: 0) + 1
        }
        val folders = counts.map { SubFolder(it.key, path + it.key, it.value) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        return Level(folders, files)
    }
}
