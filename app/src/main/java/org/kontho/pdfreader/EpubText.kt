// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

/** Turns a chapter's HTML into plain paragraphs for reading aloud. Pure text work, no Android needed. */
object EpubText {
    private val dropBlocks = Regex("<(script|style|head|svg|nav)\\b[^>]*>.*?</\\1\\s*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val comments = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    private val breaks = Regex("</(p|div|h[1-6]|li|tr|blockquote|section|article|figcaption|dd|dt)\\s*>|<br\\s*/?>|<hr\\s*/?>", RegexOption.IGNORE_CASE)
    private val tags = Regex("<[^>]*>")
    private val entity = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);")

    fun paragraphs(html: String, maxLength: Int = 240): List<String> {
        var text = comments.replace(html, " ")
        text = dropBlocks.replace(text, " ")
        text = breaks.replace(text, "\n")
        text = tags.replace(text, "")
        text = decode(text)
        val result = ArrayList<String>()
        for (line in text.split('\n')) {
            val clean = line.replace(Regex("[\\s\\u00A0]+"), " ").trim()
            if (clean.isEmpty() || clean.none { it.isLetterOrDigit() }) continue
            result += split(clean, maxLength)
        }
        return result
    }

    /** Splits a long paragraph after sentence endings so each piece is short enough to speak smoothly. */
    fun split(text: String, maxLength: Int): List<String> {
        if (text.length <= maxLength) return listOf(text)
        val pieces = ArrayList<String>()
        val current = StringBuilder()
        for (sentence in Regex("[^।.!?]+[।.!?]*\\s*").findAll(text).map { it.value }) {
            if (current.isNotEmpty() && current.length + sentence.length > maxLength) {
                pieces += current.toString().trim()
                current.setLength(0)
            }
            current.append(sentence)
            while (current.length > maxLength * 2) {
                val cut = current.lastIndexOf(" ", maxLength).let { if (it <= 0) maxLength else it }
                pieces += current.substring(0, cut).trim()
                current.delete(0, cut)
            }
        }
        if (current.isNotBlank()) pieces += current.toString().trim()
        return pieces.filter { it.isNotBlank() }
    }

    private fun decode(text: String): String = entity.replace(text) { match ->
        val name = match.groupValues[1]
        when {
            name.startsWith("#x") || name.startsWith("#X") ->
                name.substring(2).toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: " "
            name.startsWith("#") -> name.substring(1).toIntOrNull()?.let { String(Character.toChars(it)) } ?: " "
            else -> when (name.lowercase()) {
                "nbsp" -> " "
                "amp" -> "&"
                "lt" -> "<"
                "gt" -> ">"
                "quot" -> "\""
                "apos" -> "'"
                "mdash" -> "—"
                "ndash" -> "–"
                "hellip" -> "…"
                "lsquo", "rsquo" -> "'"
                "ldquo", "rdquo" -> "\""
                else -> " "
            }
        }
    }
}
