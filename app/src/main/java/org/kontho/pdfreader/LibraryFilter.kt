// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

data class LibraryFilter(val query: String = "", val kind: String = ALL) {
    val active: Boolean get() = query.isNotBlank() || kind != ALL

    companion object {
        const val ALL = "all"
        const val FAVOURITES = "fav"
        const val UNREAD = "unread"
        const val IN_PROGRESS = "progress"
        const val FINISHED = "done"
        const val FORMAT_PREFIX = "format:"
        const val COLLECTION_PREFIX = "collection:"

        fun matches(
            filter: LibraryFilter,
            name: String,
            format: String,
            favourite: Boolean,
            progress: Float,
            collections: Set<String>
        ): Boolean {
            val q = filter.query.trim()
            if (q.isNotEmpty() && !name.contains(q, ignoreCase = true)) return false
            val kind = filter.kind
            return when {
                kind == ALL -> true
                kind == FAVOURITES -> favourite
                kind == UNREAD -> ReadingProgress.state(progress) == "unread"
                kind == IN_PROGRESS -> ReadingProgress.state(progress) == "progress"
                kind == FINISHED -> ReadingProgress.state(progress) == "done"
                kind.startsWith(FORMAT_PREFIX) -> format == kind.removePrefix(FORMAT_PREFIX)
                kind.startsWith(COLLECTION_PREFIX) -> kind.removePrefix(COLLECTION_PREFIX) in collections
                else -> true
            }
        }
    }
}
