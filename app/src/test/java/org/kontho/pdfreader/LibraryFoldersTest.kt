// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryFoldersTest {
    private fun seg(path: String) = LibraryFolders.segmentsFromFilePath(path) ?: emptyList()

    @Test
    fun documentIdsBecomeFolderSegments() {
        assertEquals(listOf("Internal storage", "Download", "CamScanner"), LibraryFolders.segmentsFromDocId("primary:Download/CamScanner/a.pdf"))
        assertEquals(listOf("Internal storage"), LibraryFolders.segmentsFromDocId("primary:a.pdf"))
        assertEquals(listOf("SD card (1234-ABCD)", "Books"), LibraryFolders.segmentsFromDocId("1234-ABCD:Books/a.pdf"))
        assertNull(LibraryFolders.segmentsFromDocId("raw/storage"))
        assertEquals(listOf("Internal storage", "Download", "Old"), LibraryFolders.segmentsFromDocId("primary:Download/Old", isFile = false))
    }

    @Test
    fun filePathsMapToTheSameSegments() {
        assertEquals(listOf("Internal storage", "Download"), seg("/storage/emulated/0/Download/a.pdf"))
        assertEquals(listOf("Internal storage", "Books"), seg("/sdcard/Books/a.pdf"))
        assertEquals(listOf("SD card (1234-ABCD)", "Comics"), seg("/storage/1234-ABCD/Comics/a.cbz"))
        assertNull(LibraryFolders.segmentsFromFilePath("/data/app/a.pdf"))
    }

    @Test
    fun excludingAFolderAlsoExcludesItsSubfolders() {
        val excluded = listOf("primary:Download/Old")
        assertTrue(LibraryFolders.isExcluded(excluded, "primary:Download/Old"))
        assertTrue(LibraryFolders.isExcluded(excluded, "primary:Download/Old/2019"))
        assertFalse(LibraryFolders.isExcluded(excluded, "primary:Download/Older"))
        assertFalse(LibraryFolders.isExcluded(excluded, "primary:Download"))
    }

    private val files = listOf(
        "/storage/emulated/0/Download/a.pdf",
        "/storage/emulated/0/Download/CamScanner/b.pdf",
        "/storage/emulated/0/Download/CamScanner/c.pdf",
        "/storage/emulated/0/Books/d.epub",
        "/somewhere/else/e.pdf"
    )

    @Test
    fun flatListsOnlyFoldersThatHoldBooks() {
        val groups = LibraryFolders.flat(files) { seg(it) }
        assertEquals(
            listOf("Internal storage / Books", "Internal storage / Download", "Internal storage / Download / CamScanner"),
            groups.map { it.path }
        )
        assertEquals(2, groups.last().items.size)
    }

    @Test
    fun treeShowsFoldersFirstAndHidesEmptyOnes() {
        val top = LibraryFolders.level(files, { seg(it) }, emptyList())
        assertEquals(listOf("Internal storage"), top.folders.map { it.name })
        assertEquals(listOf("/somewhere/else/e.pdf"), top.files) // unknown place sits at the top
        val internal = LibraryFolders.level(files, { seg(it) }, listOf("Internal storage"))
        assertEquals(listOf("Books", "Download"), internal.folders.map { it.name })
        assertEquals(4, internal.folders.sumOf { it.count })
        val download = LibraryFolders.level(files, { seg(it) }, listOf("Internal storage", "Download"))
        assertEquals(listOf("CamScanner"), download.folders.map { it.name })
        assertEquals(listOf("/storage/emulated/0/Download/a.pdf"), download.files)
    }
}

class LibraryFoldersParentTest {
    @org.junit.Test fun parentOfFileId() {
        org.junit.Assert.assertEquals("primary:Download/sub", LibraryFolders.parentDocId("primary:Download/sub/a.pdf"))
        org.junit.Assert.assertEquals("primary:", LibraryFolders.parentDocId("primary:a.pdf"))
    }

    @org.junit.Test fun subfolderOfIgnoredFolderIsIgnored() {
        val parent = LibraryFolders.parentDocId("primary:Download/Old/Deep/a.pdf")
        org.junit.Assert.assertTrue(LibraryFolders.isExcluded(listOf("primary:Download/Old"), parent))
        org.junit.Assert.assertFalse(LibraryFolders.isExcluded(listOf("primary:Download/Old"), "primary:Download/New"))
    }
}
