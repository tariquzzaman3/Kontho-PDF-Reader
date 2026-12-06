// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.content.Context

object ReadingProgress {
    const val DONE = 0.97f

    private fun prefs(context: Context) = context.getSharedPreferences("kontho_progress", Context.MODE_PRIVATE)

    fun set(context: Context, bookKey: String, fraction: Float, page: Int = -1) {
        val value = fraction.coerceIn(0f, 1f)
        prefs(context).edit()
            .putFloat("f_$bookKey", value)
            .putInt("p_$bookKey", page)
            .putLong("t_$bookKey", System.currentTimeMillis())
            .apply()
    }

    fun fraction(context: Context, bookKey: String): Float = prefs(context).getFloat("f_$bookKey", -1f)

    fun page(context: Context, bookKey: String): Int = prefs(context).getInt("p_$bookKey", -1)

    fun lastRead(context: Context, bookKey: String): Long = prefs(context).getLong("t_$bookKey", 0L)

    fun dismiss(context: Context, bookKey: String) {
        prefs(context).edit().putLong("x_$bookKey", System.currentTimeMillis()).apply()
    }

    fun inContinueList(context: Context, bookKey: String): Boolean {
        val fraction = fraction(context, bookKey)
        if (fraction < 0f || fraction >= DONE) return false
        val read = lastRead(context, bookKey)
        return read > 0L && read > prefs(context).getLong("x_$bookKey", 0L)
    }

    fun percent(fraction: Float): Int = Math.round(fraction.coerceIn(0f, 1f) * 100f)

    fun state(fraction: Float): String = when {
        fraction < 0f -> "unread"
        fraction >= DONE -> "done"
        else -> "progress"
    }

    fun pageFraction(page: Int, count: Int): Float = if (count <= 1) 1f else page.toFloat() / (count - 1)
}
