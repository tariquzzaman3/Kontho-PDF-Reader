// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import java.net.URLEncoder

/**
 * Continuous scrolling for EPUB: several chapters are joined into one page so reading flows from one chapter
 * into the next without stopping. Only a "window" of chapters (up to about 5 MB of text) is joined at once.
 * This is plain text work, so it is easy to test without a phone.
 */
object EpubWindow {
    const val MAX_BYTES = 5_000_000L

    class Chapter(val index: Int, val path: String, val html: String)

    /** The chapters shown together when the window starts at [start]. Without continuous scrolling it is just one. */
    fun range(sizes: List<Long>, start: Int, continuous: Boolean, cap: Long = MAX_BYTES): IntRange {
        if (sizes.isEmpty()) return 0..0
        val first = start.coerceIn(0, sizes.size - 1)
        if (!continuous) return first..first
        var end = first
        var total = sizes[first]
        while (end + 1 < sizes.size && total + sizes[end + 1] <= cap) {
            end++
            total += sizes[end]
        }
        return first..end
    }

    /** The chapters shown together when the window must finish at [end] (used when scrolling back up). */
    fun rangeEndingAt(sizes: List<Long>, end: Int, continuous: Boolean, cap: Long = MAX_BYTES): IntRange {
        if (sizes.isEmpty()) return 0..0
        val last = end.coerceIn(0, sizes.size - 1)
        if (!continuous) return last..last
        var start = last
        var total = sizes[last]
        while (start > 0 && total + sizes[start - 1] <= cap) {
            start--
            total += sizes[start]
        }
        return start..last
    }

    /** Which chapter of [window] a position (0..1 down the whole window) falls in, judged by text size. */
    fun chapterAt(sizes: List<Long>, window: IntRange, ratio: Float): Int {
        val total = window.sumOf { sizes[it].coerceAtLeast(1L) }.toDouble()
        val target = ratio.coerceIn(0f, 1f) * total
        var running = 0.0
        for (index in window) {
            running += sizes[index].coerceAtLeast(1L)
            if (target < running) return index
        }
        return window.last
    }

    /** Where a chapter starts, as a 0..1 position down the window. */
    fun startRatio(sizes: List<Long>, window: IntRange, chapter: Int): Float {
        val total = window.sumOf { sizes[it].coerceAtLeast(1L) }.toDouble()
        if (total <= 0.0) return 0f
        val before = (window.first until chapter.coerceIn(window.first, window.last + 1)).sumOf { sizes[it].coerceAtLeast(1L) }
        return (before / total).toFloat()
    }

    private val head = Regex("<head\\b[^>]*>(.*?)</head\\s*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val body = Regex("<body\\b[^>]*>(.*)</body\\s*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val headItems = Regex("<link\\b[^>]*>|<style\\b[^>]*>.*?</style\\s*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val scripts = Regex("<script\\b[^>]*>.*?</script\\s*>|<script\\b[^>]*/>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val selfClosing = Regex(
        "<(a|b|i|u|p|div|span|em|strong|section|article|h[1-6]|li|ul|ol|td|th|tr|table|label|button|nav|figure|figcaption|" +
            "header|footer|main|aside|blockquote|pre|code|small|sub|sup)(\\s[^>]*?)?\\s*/>",
        RegexOption.IGNORE_CASE
    )
    private val urlAttribute = Regex("(\\b(?:src|href|poster|xlink:href)\\s*=\\s*)([\"'])(.*?)\\2", RegexOption.IGNORE_CASE)
    private val absolute = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

    /** Percent-encodes each part of an entry path for use in a web address. */
    fun encodePath(path: String): String =
        path.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    fun chapterAnchor(index: Int) = "kontho-ch-$index"

    /**
     * Joins [chapters] into one page. Links and pictures that were relative to their own chapter are rewritten
     * so they still work, and links between chapters of the same window become jumps inside the page.
     */
    fun combine(chapters: List<Chapter>, spine: List<String>, host: String, windowUrl: String): String {
        val inWindow = chapters.associate { it.path to it.index }
        val links = LinkedHashSet<String>()
        val sections = StringBuilder()
        for (chapter in chapters) {
            val dir = EpubPaths.directoryOf(chapter.path)
            fun rewrite(source: String): String = urlAttribute.replace(source) { match ->
                val value = match.groupValues[3].trim()
                val replacement = when {
                    value.isEmpty() || value.startsWith("#") || absolute.containsMatchIn(value) -> value
                    else -> {
                        val resolved = EpubPaths.resolve(dir, value)
                        val fragment = value.substringAfter('#', "")
                        val target = inWindow[resolved]
                        if (target != null && (spine.getOrNull(target) == resolved)) {
                            windowUrl + "#" + fragment.ifEmpty { chapterAnchor(target) }
                        } else {
                            "https://$host/" + encodePath(resolved) + if (fragment.isNotEmpty()) "#$fragment" else ""
                        }
                    }
                }
                match.groupValues[1] + match.groupValues[2] + replacement + match.groupValues[2]
            }

            val headText = head.find(chapter.html)?.groupValues?.get(1).orEmpty()
            headItems.findAll(headText).forEach { links += rewrite(it.value) }

            var inner = body.find(chapter.html)?.groupValues?.get(1)
                ?: chapter.html.replace(head, "").replace(Regex("</?(html|body)\\b[^>]*>", RegexOption.IGNORE_CASE), "")
            inner = scripts.replace(inner, "")
            inner = selfClosing.replace(inner) { "<${it.groupValues[1]}${it.groupValues[2]}></${it.groupValues[1]}>" }
            inner = rewrite(inner)
            sections.append("<section id=\"").append(chapterAnchor(chapter.index)).append("\" data-ch=\"")
                .append(chapter.index).append("\">").append(inner).append("</section>\n")
        }
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\">" +
            "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">" +
            links.joinToString("") + "</head><body>" + sections + "<span id=\"kontho-end\"></span></body></html>"
    }
}
