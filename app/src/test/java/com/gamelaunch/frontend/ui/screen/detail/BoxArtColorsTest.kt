package com.gamelaunch.frontend.ui.screen.detail

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoxArtColorsTest {
    private val black = 0xFF000000.toInt()
    private val green = 0xFF00FF00.toInt()
    private val blue = 0xFF0000FF.toInt()

    @Test fun `every hue is readable in light and dark`() {
        for (dark in listOf(false, true)) for (hue in 0 until 360 step 5) for (gap in listOf(30, 120, 180)) {
            val c = boxArtColors(BoxArtHues(hue.toFloat(), ((hue + gap) % 360).toFloat()), dark)
            fun check(name: String, a: Color, b: Color) =
                assertTrue("$name at hue $hue+$gap dark=$dark: ${contrast(a, b)}", contrast(a, b) >= 4.49f)
            check("Play", c.play, c.onPlay)
            for (page in listOf(c.background, c.glowTop, c.glowBottom, c.card)) {
                check("text", c.text, page)
                check("secondary text", c.textSecondary, page)
                check("label", c.label, page)
            }
        }
    }

    @Test fun `a mostly black cover keeps its accent color`() {
        val pixels = IntArray(1000) { if (it < 50) green else black }
        assertEquals(120f, boxArtHues(pixels)!!.main, 1f)
    }

    @Test fun `the biggest color wins and the next one is second`() {
        val hues = boxArtHues(IntArray(100) { if (it < 60) blue else green })!!
        assertEquals(240f, hues.main, 1f)
        assertEquals(120f, hues.second, 1f)
    }

    @Test fun `gray and see-through covers have no colors`() {
        assertNull(boxArtHues(IntArray(100) { 0xFF808080.toInt() }))
        assertNull(boxArtHues(IntArray(100) { 0x00FF0000 }))
        assertNull(boxArtHues(IntArray(0)))
    }

    @Test fun `red wraps around the hue circle`() {
        val hues = boxArtHues(IntArray(100) { if (it % 2 == 0) 0xFFFF0010.toInt() else 0xFFFF1000.toInt() })
        assertNotNull(hues)
        assertTrue(hues!!.main > 340f || hues.main < 20f)
    }
}
