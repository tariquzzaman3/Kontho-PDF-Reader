// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.content.Context

object ReadAloudFilter {
    private val numberOnly = Regex(
        "^(?:page|pg\\.?|p\\.?|পৃষ্ঠা|পৃ\\.?)?\\s*[-–—(\\[]?\\s*[0-9০-৯]{1,4}\\s*[-–—)\\]]?\\s*(?:(?:of|/|এর)\\s*[0-9০-৯]{1,4})?$",
        RegexOption.IGNORE_CASE
    )

    fun isPageNumber(segment: String): Boolean = numberOnly.matches(segment.trim())

    fun enabled(context: Context): Boolean =
        context.getSharedPreferences(Ui.PREFS, Context.MODE_PRIVATE).getBoolean("read_aloud_skip_page_numbers", true)

    fun clean(context: Context, segments: List<String>): List<String> =
        if (enabled(context)) segments.filterNot { isPageNumber(it) } else segments
}
