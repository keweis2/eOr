package com.gamelaunch.frontend

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.gamelaunch.frontend.ui.theme.prefersDarkText
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TileTextContrastTest {

    private fun darkFocused(c: Color) = lerp(c, Color.Black, 0.10f)

    @Test fun `light focused tiles get dark text`() {
        assertTrue(prefersDarkText(darkFocused(Color(0xFFCFD3DB))))   // light grey
        assertTrue(prefersDarkText(darkFocused(Color(0xFFFFC04D))))   // amber
        assertTrue(prefersDarkText(darkFocused(Color(0xFFB5D82A))))   // lime (Game Boy-like)
        assertTrue(prefersDarkText(Color.White))
    }

    @Test fun `dark tiles keep light text`() {
        assertFalse(prefersDarkText(Color.Black))
        assertFalse(prefersDarkText(darkFocused(Color(0xFF7C4DFF))))  // violet
    }
}
