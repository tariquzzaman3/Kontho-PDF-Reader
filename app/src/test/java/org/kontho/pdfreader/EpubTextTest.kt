// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubTextTest {
    @Test
    fun extractsParagraphsAndDropsMarkup() {
        val html = "<html><head><title>T</title><style>p{}</style></head><body><h1>Chapter &amp; one</h1>" +
            "<p>Hello <b>world</b>.</p><script>x()</script><p>Second&nbsp;line<br/>third</p></body></html>"
        assertEquals(listOf("Chapter & one", "Hello world.", "Second line", "third"), EpubText.paragraphs(html))
    }

    @Test
    fun skipsEmptyAndSymbolOnlyLines() {
        assertEquals(listOf("Real text"), EpubText.paragraphs("<p> </p><p>***</p><p>Real text</p>"))
    }

    @Test
    fun splitsLongParagraphsAtSentences() {
        val sentence = "এটি একটি বাক্য। "
        val long = sentence.repeat(40).trim()
        val parts = EpubText.split(long, 100)
        assertTrue(parts.size > 3)
        assertTrue(parts.all { it.length <= 200 })
    }

    @Test
    fun decodesNumericEntities() {
        assertEquals(listOf("A B"), EpubText.paragraphs("<p>A&#32;B</p>"))
        assertEquals(listOf("é"), EpubText.paragraphs("<p>&#xE9;</p>"))
    }
}
