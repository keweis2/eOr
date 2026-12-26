package com.gamelaunch.frontend.ui.screen.home

import org.junit.Assert.assertEquals
import org.junit.Test

class FanCenterTest {
    @Test fun `a fresh fan starts on the middle of the first five covers`() {
        assertEquals(2, fanCenterIndex(0, 43))
        assertEquals(2, fanCenterIndex(1, 43))
    }

    @Test fun `a cursor in the middle of the list is already centred`() {
        assertEquals(20, fanCenterIndex(20, 43))
    }

    @Test fun `the last covers centre on the final window`() {
        assertEquals(40, fanCenterIndex(42, 43))
        assertEquals(40, fanCenterIndex(41, 43))
    }

    @Test fun `short lists centre on what is shown`() {
        assertEquals(0, fanCenterIndex(0, 1))
        assertEquals(0, fanCenterIndex(1, 2))
        assertEquals(1, fanCenterIndex(0, 3))
        assertEquals(1, fanCenterIndex(0, 4))
        assertEquals(0, fanCenterIndex(0, 0))
    }

    @Test fun `window keeps the cursor in view and stays in bounds`() {
        assertEquals(0, fanWindowStart(0, 43))
        assertEquals(18, fanWindowStart(20, 43))
        assertEquals(38, fanWindowStart(42, 43))
        assertEquals(0, fanWindowStart(2, 3))
    }
}
