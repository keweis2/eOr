package com.gamelaunch.frontend.ui.screen.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemLoopTest {
    @Test fun `from the last system the first one is a single step ahead`() {
        assertEquals(108, nearestLoopPosition(from = 107, index = 0, count = 12))
    }

    @Test fun `from the first system the last one is a single step back`() {
        assertEquals(107, nearestLoopPosition(from = 108, index = 11, count = 12))
    }

    @Test fun `every target is the right system and at most half a lap away`() {
        for (count in 2..13) for (from in 100..(100 + count)) for (index in 0 until count) {
            val position = nearestLoopPosition(from, index, count)
            assertEquals(index, position % count)
            assertTrue(kotlin.math.abs(position - from) <= count / 2 + 1)
        }
    }

    @Test fun `a row only loops when no system would be on screen twice`() {
        assertFalse(systemsLoop(count = 1, card = 150f, gap = 16f, width = 100f))
        assertFalse(systemsLoop(count = 5, card = 150f, gap = 16f, width = 889f))
        assertTrue(systemsLoop(count = 7, card = 150f, gap = 16f, width = 889f))
    }
}
