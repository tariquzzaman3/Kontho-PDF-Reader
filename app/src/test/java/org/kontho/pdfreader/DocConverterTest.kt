// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocConverterTest {
    @Test
    fun decodesUtf8WithAndWithoutBom() {
        val text = "কণ্ঠ test"
        assertEquals(text, DocConverter.decodeText(text.toByteArray(Charsets.UTF_8)))
        assertEquals(text, DocConverter.decodeText(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun decodesUtf16WithBom() {
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "Hi".toByteArray(Charsets.UTF_16LE)
        assertEquals("Hi", DocConverter.decodeText(bytes))
    }

    @Test
    fun fallsBackToWindows1252() {
        assertEquals("café", DocConverter.decodeText(byteArrayOf(0x63, 0x61, 0x66, 0xE9.toByte())))
    }

    @Test
    fun everyLineIsAParagraphWhenNotHardWrapped() {
        assertEquals(listOf("one", "two", "three"), DocConverter.paragraphs("one\n\ntwo\nthree\n"))
    }

    @Test
    fun hardWrappedLinesAreJoined() {
        val a = "x".repeat(70)
        val b = "y".repeat(65)
        val text = "$a\n$b\n\n$a\n$b\n"
        assertEquals(listOf("$a $b", "$a $b"), DocConverter.paragraphs(text))
    }

    @Test
    fun emptyTextHasNoParagraphs() {
        assertTrue(DocConverter.paragraphs("  \n\n").isEmpty())
    }

    @Test
    fun escapesMarkupAndDropsControlCharacters() {
        assertEquals("a &lt;b&gt; &amp; &quot;c&quot;", DocConverter.escape("a <b> & \"c\"\u0001"))
    }

    @Test
    fun recognisesWordHeadingStyles() {
        assertEquals(1, DocConverter.headingLevel("Heading1"))
        assertEquals(2, DocConverter.headingLevel("heading 2"))
        assertEquals(1, DocConverter.headingLevel("Title"))
        assertEquals(0, DocConverter.headingLevel("Normal"))
        assertEquals(0, DocConverter.headingLevel(null))
    }
}

class DocxPlainTextTest {
    @org.junit.Test fun readsTextWithAnyPrefix() {
        val xml = "<w:document><w:body><w:p><w:r><w:t xml:space=\"preserve\">Hello &amp; </w:t></w:r><w:r><w:t>world</w:t></w:r></w:p><w:p></w:p><w:p><w:r><w:t>Second&#33;</w:t></w:r></w:p></w:body></w:document>"
        org.junit.Assert.assertEquals(listOf("Hello & world", "Second!"), DocConverter.plainParagraphs(xml.toByteArray()))
        val bare = "<document><body><p><r><t>Plain</t></r></p></body></document>"
        org.junit.Assert.assertEquals(listOf("Plain"), DocConverter.plainParagraphs(bare.toByteArray()))
    }
}
