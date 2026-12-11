package org.kontho.pdfreader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryFilterTest {
    private fun m(f: LibraryFilter, name: String = "Poems.pdf", fmt: String = "pdf", fav: Boolean = false, p: Float = -1f, c: Set<String> = emptySet()) =
        LibraryFilter.matches(f, name, fmt, fav, p, c)

    @Test fun queryIgnoresCase() {
        assertTrue(m(LibraryFilter("poem")))
        assertFalse(m(LibraryFilter("novel")))
    }

    @Test fun kinds() {
        assertTrue(m(LibraryFilter(kind = LibraryFilter.FAVOURITES), fav = true))
        assertFalse(m(LibraryFilter(kind = LibraryFilter.FAVOURITES)))
        assertTrue(m(LibraryFilter(kind = LibraryFilter.UNREAD)))
        assertTrue(m(LibraryFilter(kind = LibraryFilter.IN_PROGRESS), p = 0.4f))
        assertTrue(m(LibraryFilter(kind = LibraryFilter.FINISHED), p = 0.99f))
        assertTrue(m(LibraryFilter(kind = LibraryFilter.FORMAT_PREFIX + "pdf")))
        assertFalse(m(LibraryFilter(kind = LibraryFilter.FORMAT_PREFIX + "epub")))
        assertTrue(m(LibraryFilter(kind = LibraryFilter.COLLECTION_PREFIX + "Bangla"), c = setOf("Bangla")))
    }
}

class ReaderComfortWindowTest {
    @Test fun sameDayWindow() {
        assertTrue(ReaderComfort.inWindow(600, 480, 720))
        assertFalse(ReaderComfort.inWindow(720, 480, 720))
    }

    @Test fun overnightWindow() {
        assertTrue(ReaderComfort.inWindow(22 * 60, 20 * 60, 6 * 60))
        assertTrue(ReaderComfort.inWindow(2 * 60, 20 * 60, 6 * 60))
        assertFalse(ReaderComfort.inWindow(12 * 60, 20 * 60, 6 * 60))
        assertFalse(ReaderComfort.inWindow(100, 300, 300))
    }
}

class ReadAloudFilterTest {
    @Test fun pageNumbersDetected() {
        assertTrue(ReadAloudFilter.isPageNumber("12"))
        assertTrue(ReadAloudFilter.isPageNumber(" Page 3 of 10 "))
        assertTrue(ReadAloudFilter.isPageNumber("১২"))
        assertTrue(ReadAloudFilter.isPageNumber("- 7 -"))
    }

    @Test fun sentencesKept() {
        assertFalse(ReadAloudFilter.isPageNumber("In 1999 he left."))
        assertFalse(ReadAloudFilter.isPageNumber("Chapter 1"))
    }
}

class BookSearchTest {
    @Test fun findsAllHitsWithLimit() {
        val hits = BookSearchUi.findHits("cat and Cat and cat", "cat", "p1", "0", 2)
        assertEquals(2, hits.size)
        assertEquals("0", hits[0].position)
    }

    @Test fun blankQueryNoHits() {
        assertTrue(BookSearchUi.findHits("abc", " ", "p", "0", 5).isEmpty())
    }
}

class ProgressAndSnippetTest {
    @Test fun states() {
        assertEquals("unread", ReadingProgress.state(-1f))
        assertEquals("progress", ReadingProgress.state(0.5f))
        assertEquals("done", ReadingProgress.state(1f))
    }

    @Test fun pageFractionAndPercent() {
        assertEquals(1f, ReadingProgress.pageFraction(0, 1), 0f)
        assertEquals(0.5f, ReadingProgress.pageFraction(1, 3), 0.001f)
        assertEquals(50, ReadingProgress.percent(0.5f))
    }

    @Test fun snippetTrims() {
        assertEquals("a b", Bookmarks.snippet("  a \n b "))
        assertEquals(5, Bookmarks.snippet("abcdefghij", 5).length)
    }
}

class CommentsJsonTest {
    @Test fun escapesQuotesAndNewlines() {
        val json = DocConverter.commentsJson(listOf(DocConverter.DocComment(1, "A \"B\"", "2026-01-02", "line1\nline2", 0, "kc1")))
        assertTrue(json.startsWith("[{\"n\":1"))
        assertTrue(json.contains("A \\\"B\\\""))
        assertTrue(json.contains("line1\\nline2"))
        assertTrue(json.contains("\"i\":\"kc1\""))
    }
}
