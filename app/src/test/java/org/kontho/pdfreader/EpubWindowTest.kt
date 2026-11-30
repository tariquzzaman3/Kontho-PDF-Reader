// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubWindowTest {
    private val sizes = listOf(100L, 100L, 100L, 100L, 100L)

    @Test
    fun windowGrowsUntilTheCap() {
        assertEquals(0..2, EpubWindow.range(sizes, 0, true, cap = 300))
        assertEquals(3..4, EpubWindow.range(sizes, 3, true, cap = 300))
        assertEquals(2..2, EpubWindow.range(sizes, 2, false))
        assertEquals(1..1, EpubWindow.range(listOf(10L, 900L, 10L), 1, true, cap = 100))
    }

    @Test
    fun windowCanEndAtAChapter() {
        assertEquals(1..3, EpubWindow.rangeEndingAt(sizes, 3, true, cap = 300))
        assertEquals(0..1, EpubWindow.rangeEndingAt(sizes, 1, true, cap = 300))
    }

    @Test
    fun findsChapterByPosition() {
        val window = 0..3
        assertEquals(0, EpubWindow.chapterAt(sizes, window, 0.0f))
        assertEquals(1, EpubWindow.chapterAt(sizes, window, 0.30f))
        assertEquals(3, EpubWindow.chapterAt(sizes, window, 1.0f))
        assertEquals(0.5f, EpubWindow.startRatio(sizes, window, 2), 0.001f)
    }

    @Test
    fun joinsChaptersAndFixesLinks() {
        val one = EpubWindow.Chapter(0, "OEBPS/a.xhtml",
            "<html><head><link rel=\"stylesheet\" href=\"s.css\"/></head><body><p>One <a href=\"b.xhtml#x\">next</a></p><img src=\"img/p.png\"/><script>bad()</script></body></html>")
        val two = EpubWindow.Chapter(1, "OEBPS/b.xhtml", "<html><body><div/><p id=\"x\">Two</p></body></html>")
        val spine = listOf("OEBPS/a.xhtml", "OEBPS/b.xhtml", "OEBPS/c.xhtml")
        val html = EpubWindow.combine(listOf(one, two), spine, "h.local", "https://h.local/__book__/0-1.html")
        assertTrue(html.contains("id=\"kontho-ch-0\""))
        assertTrue(html.contains("id=\"kontho-ch-1\""))
        assertTrue(html.contains("href=\"https://h.local/OEBPS/s.css\""))
        assertTrue(html.contains("src=\"https://h.local/OEBPS/img/p.png\""))
        assertTrue(html.contains("href=\"https://h.local/__book__/0-1.html#x\""))
        assertTrue(html.contains("<div></div>"))
        assertFalse(html.contains("bad()"))
        assertTrue(html.contains("kontho-end"))
    }

    @Test
    fun linksOutsideTheWindowStayAddresses() {
        val one = EpubWindow.Chapter(0, "a.xhtml", "<body><a href=\"c.xhtml\">far</a></body>")
        val html = EpubWindow.combine(listOf(one), listOf("a.xhtml", "b.xhtml", "c.xhtml"), "h.local", "https://h.local/__book__/0-0.html")
        assertTrue(html.contains("href=\"https://h.local/c.xhtml\""))
    }
}
