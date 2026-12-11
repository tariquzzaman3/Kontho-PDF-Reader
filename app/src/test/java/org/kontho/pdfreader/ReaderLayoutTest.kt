// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderLayoutTest {
    @Test
    fun defaultKeepsSideButtonsWhereTheyWere() {
        val d = ReaderLayout.DEFAULT
        assertEquals(listOf(ReaderAction.THEME, ReaderAction.DIRECTION, ReaderAction.LONG_PRESS), d.inZone(ReaderZone.RIGHT))
        assertEquals(ReaderAction.CONTENTS, d.inZone(ReaderZone.LEFT).first())
        assertEquals(ReaderAction.READ_ALOUD, d.inZone(ReaderZone.BOTTOM).first())
    }

    @Test
    fun placeMovesAndRemoves() {
        val moved = ReaderLayout.DEFAULT.place(ReaderAction.SHARE, ReaderZone.LEFT)
        assertEquals(ReaderZone.LEFT, moved.zoneOf(ReaderAction.SHARE))
        assertEquals(ReaderAction.SHARE, moved.inZone(ReaderZone.LEFT).last())
        assertNull(moved.place(ReaderAction.SHARE, null).zoneOf(ReaderAction.SHARE))
    }

    @Test
    fun nudgeReordersInsideAZone() {
        val l = ReaderLayout.DEFAULT.nudge(ReaderAction.ROTATE, -2)
        assertEquals(ReaderAction.ROTATE, l.inZone(ReaderZone.BOTTOM).first())
        assertEquals(l.serialize(), l.nudge(ReaderAction.ROTATE, -1).serialize())
    }

    @Test
    fun serializeRoundTrips() {
        val l = ReaderLayout.DEFAULT.place(ReaderAction.PRINT, ReaderZone.RIGHT).place(ReaderAction.KEEP_AWAKE, ReaderZone.BOTTOM)
        assertEquals(l.serialize(), ReaderLayout.parse(l.serialize()).serialize())
    }

    @Test
    fun aButtonIsNeverInTwoZones() {
        val l = ReaderLayout.parse("L:share,rotate;B:share,print;R:rotate,theme")
        assertEquals(listOf(ReaderAction.SHARE, ReaderAction.ROTATE), l.inZone(ReaderZone.LEFT))
        assertEquals(listOf(ReaderAction.PRINT), l.inZone(ReaderZone.BOTTOM))
        assertEquals(listOf(ReaderAction.THEME), l.inZone(ReaderZone.RIGHT))
    }

    @Test
    fun oldBottomRowIsMigrated() {
        val l = ReaderLayout.fromLegacyBottom("download,read_aloud")
        assertEquals(listOf(ReaderAction.DOWNLOAD, ReaderAction.READ_ALOUD), l.inZone(ReaderZone.BOTTOM))
        assertEquals(ReaderLayout.DEFAULT.inZone(ReaderZone.LEFT), l.inZone(ReaderZone.LEFT))
    }

    @Test
    fun junkFallsBackToDefault() {
        assertEquals(ReaderLayout.DEFAULT.serialize(), ReaderLayout.parse("").serialize())
    }
}

class PageTurnTest {
    @Test
    fun verticalTapsUseTopAndBottom() {
        assertEquals(-1, PageTurn.tapStep(ScrollMode.VERTICAL, 500f, 10f, 1000, 2000))
        assertEquals(1, PageTurn.tapStep(ScrollMode.VERTICAL, 500f, 1900f, 1000, 2000))
        assertEquals(0, PageTurn.tapStep(ScrollMode.VERTICAL, 500f, 1000f, 1000, 2000))
    }

    @Test
    fun sidewaysTapsFollowReadingDirection() {
        assertEquals(1, PageTurn.tapStep(ScrollMode.RTL, 950f, 10f, 1000, 2000))
        assertEquals(-1, PageTurn.tapStep(ScrollMode.LTR, 950f, 10f, 1000, 2000))
        assertEquals(1, PageTurn.tapStep(ScrollMode.LTR, 50f, 10f, 1000, 2000))
    }

    @Test
    fun swipesTurnPagesOnlyInSidewaysModes() {
        assertEquals(1, PageTurn.swipeStep(ScrollMode.RTL, -300f, 20f, 100f))
        assertEquals(-1, PageTurn.swipeStep(ScrollMode.RTL, 300f, 20f, 100f))
        assertEquals(1, PageTurn.swipeStep(ScrollMode.LTR, 300f, 20f, 100f))
        assertEquals(0, PageTurn.swipeStep(ScrollMode.VERTICAL, -300f, 0f, 100f))
        assertEquals(0, PageTurn.swipeStep(ScrollMode.RTL, -300f, 400f, 100f))
        assertEquals(0, PageTurn.swipeStep(ScrollMode.RTL, -50f, 0f, 100f))
    }
}

class BookFoldersTest {
    @Test
    fun parseDropsBlanksAndDuplicates() {
        assertEquals(listOf("a", "b"), BookFolders.parse("a\n\n b \na\n"))
        assertEquals(emptyList<String>(), BookFolders.parse(null))
    }
}

class ReaderLayoutNewButtonsTest {
    @Test
    fun defaultHasBookmarksSleepTimerAndDirection() {
        val d = ReaderLayout.DEFAULT
        assertEquals(ReaderZone.LEFT, d.zoneOf(ReaderAction.BOOKMARKS))
        assertEquals(ReaderZone.BOTTOM, d.zoneOf(ReaderAction.SLEEP_TIMER))
        assertEquals(ReaderZone.RIGHT, d.zoneOf(ReaderAction.DIRECTION))
    }
}

class ReaderLayoutNotesTest {
    @Test
    fun defaultHasNotesAndLongPress() {
        val d = ReaderLayout.DEFAULT
        assertEquals(ReaderZone.LEFT, d.zoneOf(ReaderAction.NOTES))
        assertEquals(ReaderZone.RIGHT, d.zoneOf(ReaderAction.LONG_PRESS))
    }
}
