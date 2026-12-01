// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.content.Context
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter

/** The reading colours every reader offers: match the app, light, inverted, sepia or dark. */
object ReaderTheme {
    const val AUTO = "auto"
    const val LIGHT = "light"
    const val INVERTED = "inverted"
    const val SEPIA = "sepia"
    const val DARK = "dark"

    val ALL = listOf(AUTO, LIGHT, INVERTED, SEPIA, DARK)

    fun label(context: Context, theme: String): String {
        val bn = Ui.isBangla(context)
        return when (theme) {
            LIGHT -> if (bn) "হালকা" else "Light"
            INVERTED -> if (bn) "উল্টানো রং" else "Inverted"
            SEPIA -> if (bn) "সেপিয়া" else "Sepia"
            DARK -> if (bn) "গাঢ়" else "Dark"
            else -> if (bn) "অ্যাপের থিম অনুযায়ী" else "Match app"
        }
    }

    /** The saved choice. Old installs that had PDF night view on start with Inverted. */
    fun current(context: Context): String {
        val prefs = context.getSharedPreferences(Ui.PREFS, Context.MODE_PRIVATE)
        val saved = prefs.getString("reader_theme", null)
        if (saved != null && saved in ALL) return saved
        return if (prefs.getBoolean("pdf_invert_colors", false)) INVERTED else LIGHT
    }

    fun save(context: Context, theme: String) {
        context.getSharedPreferences(Ui.PREFS, Context.MODE_PRIVATE).edit()
            .putString("reader_theme", theme)
            .putBoolean("pdf_invert_colors", theme == INVERTED)
            .apply()
    }

    /** "auto" resolves to light or dark depending on the app's own theme. */
    fun effective(context: Context, theme: String = current(context)): String =
        if (theme == AUTO) (if (Ui.isDark(context)) DARK else LIGHT) else theme

    /** Colour filter for page pictures (PDF pages, comic pages); null means show as they are. */
    fun pageFilter(context: Context, theme: String = current(context)): ColorFilter? = when (effective(context, theme)) {
        INVERTED, DARK -> ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )))
        SEPIA -> ColorMatrixColorFilter(ColorMatrix().apply {
            setSaturation(0f)
            postConcat(ColorMatrix(floatArrayOf(
                1.0f, 0.0f, 0.0f, 0f, 14f,
                0.0f, 0.9f, 0.0f, 0f, 6f,
                0.0f, 0.0f, 0.72f, 0f, -18f,
                0f, 0f, 0f, 1f, 0f
            )))
        })
        else -> null
    }

    /** Background shown behind or around a page. */
    fun pageBackground(context: Context, theme: String = current(context)): Int = when (effective(context, theme)) {
        INVERTED, DARK -> Color.BLACK
        SEPIA -> 0xFFF4ECD8.toInt()
        else -> Color.WHITE
    }

    class TextColors(val background: Int, val text: Int, val link: Int, val dark: Boolean)

    /** Colours for flowing text (EPUB). Inverted is white-on-black; Dark is a softer grey. */
    fun textColors(context: Context, theme: String = current(context)): TextColors = when (effective(context, theme)) {
        INVERTED -> TextColors(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF8FE3C4.toInt(), true)
        DARK -> TextColors(0xFF121212.toInt(), 0xFFD8D8D8.toInt(), 0xFF7FD6B8.toInt(), true)
        SEPIA -> TextColors(0xFFF4ECD8.toInt(), 0xFF433422.toInt(), 0xFF8A4B14.toInt(), false)
        else -> TextColors(0xFFFFFFFF.toInt(), 0xFF1B1B1B.toInt(), 0xFF126854.toInt(), false)
    }
}
