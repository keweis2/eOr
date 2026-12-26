package com.gamelaunch.frontend

import com.gamelaunch.frontend.ui.dualscreen.burnInShiftDp
import com.gamelaunch.frontend.ui.dualscreen.formatSessionClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NowPlayingFormatTest {
    @Test fun `session clock uses minutes and seconds under an hour`() {
        assertEquals("0:00", formatSessionClock(0))
        assertEquals("0:42", formatSessionClock(42_999))
        assertEquals("12:05", formatSessionClock((12 * 60 + 5) * 1000L))
        assertEquals("59:59", formatSessionClock(3_599_000))
    }

    @Test fun `session clock adds hours from one hour on`() {
        assertEquals("1:00:00", formatSessionClock(3_600_000))
        assertEquals("1:02:09", formatSessionClock((3600 + 2 * 60 + 9) * 1000L))
        assertEquals("12:00:00", formatSessionClock(12 * 3_600_000L))
    }

    @Test fun `session clock never shows negative time`() {
        assertEquals("0:00", formatSessionClock(-5_000))
    }

    @Test fun `burn-in shift moves once a minute and stays small`() {
        assertEquals(0 to 0, burnInShiftDp(0))
        assertEquals(0 to 0, burnInShiftDp(59_999))
        assertTrue(burnInShiftDp(60_000) != 0 to 0)
        (0 until 30).forEach { minute ->
            val (x, y) = burnInShiftDp(minute * 60_000L)
            assertTrue(kotlin.math.abs(x) <= 6 && kotlin.math.abs(y) <= 6)
        }
    }
}
