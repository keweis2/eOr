package com.gamelaunch.frontend

import com.gamelaunch.frontend.ui.dualscreen.LogoShadow
import org.junit.Assert.assertEquals
import org.junit.Test

class LogoShadowTest {
    @Test fun `blurring spreads a dot evenly and keeps its strength`() {
        val dot = FloatArray(7 * 5).also { it[2 * 7 + 3] = 90f }
        val both = LogoShadow.blurRows(LogoShadow.blurRows(dot, 7, 5, 1), 5, 7, 1)
        assertEquals(90f, both.sum(), 0.01f)
        for (y in 0 until 5) for (x in 0 until 7) {
            assertEquals(if (x in 2..4 && y in 1..3) 10f else 0f, both[y * 7 + x], 0.01f)
        }
    }
}
