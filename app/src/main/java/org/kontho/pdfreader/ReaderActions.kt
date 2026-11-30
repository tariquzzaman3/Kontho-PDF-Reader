// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.content.Context

/** Every button the reader's bottom row can hold. The user picks and orders them in Settings. */
enum class ReaderAction(val id: String, val icon: Int, val en: String, val bn: String) {
    READ_ALOUD("read_aloud", R.drawable.ic_read_aloud, "Read aloud", "পড়ে শোনান"),
    ROTATE("rotate", R.drawable.ic_rotate_screen, "Rotate screen", "স্ক্রিন ঘোরান"),
    SHARE("share", R.drawable.ic_share, "Share", "শেয়ার"),
    DOWNLOAD("download", R.drawable.ic_download, "Download", "ডাউনলোড"),
    CONTENTS("contents", R.drawable.ic_book, "Contents", "সূচিপত্র"),
    COMMENTS("comments", R.drawable.ic_comment, "Comments", "মন্তব্য"),
    TEXT_SIZE("text_size", R.drawable.ic_text_size, "Text size / zoom", "লেখার আকার / জুম"),
    THEME("theme", R.drawable.ic_theme, "Reading colours", "পড়ার রং"),
    DIRECTION("direction", R.drawable.ic_swap, "Scroll direction", "স্ক্রল দিক");

    fun label(context: Context): String = if (Ui.isBangla(context)) bn else en

    /** Whether this button makes sense for a given kind of book. */
    fun appliesTo(kind: BookKind): Boolean = when (this) {
        READ_ALOUD -> kind != BookKind.COMIC
        COMMENTS -> kind == BookKind.PDF
        TEXT_SIZE -> kind != BookKind.COMIC
        CONTENTS -> true
        else -> true
    }

    companion object {
        private const val KEY = "reader_buttons"
        val DEFAULT = listOf(READ_ALOUD, ROTATE, SHARE, DOWNLOAD)

        fun byId(id: String): ReaderAction? = values().firstOrNull { it.id == id }

        /** The buttons chosen for the bottom row, in order. */
        fun chosen(context: Context): List<ReaderAction> {
            val saved = context.getSharedPreferences(Ui.PREFS, Context.MODE_PRIVATE).getString(KEY, null)
                ?: return DEFAULT
            return saved.split(',').mapNotNull { byId(it.trim()) }.distinct()
        }

        fun save(context: Context, list: List<ReaderAction>) {
            context.getSharedPreferences(Ui.PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY, list.joinToString(",") { it.id }).apply()
        }

        fun reset(context: Context) {
            context.getSharedPreferences(Ui.PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
        }
    }
}
