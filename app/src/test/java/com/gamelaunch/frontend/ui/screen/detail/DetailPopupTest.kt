package com.gamelaunch.frontend.ui.screen.detail

import androidx.compose.ui.input.key.Key
import com.gamelaunch.frontend.ui.input.GamepadA
import com.gamelaunch.frontend.ui.input.GamepadB
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailPopupTest {
    private val calls = mutableListOf<String>()

    private fun popup(dismissLabel: String?) = DetailPopup(
        title = "Remove?", text = "", confirmLabel = "Remove",
        onConfirm = { calls += "confirm" }, onDismiss = { calls += "dismiss" }, dismissLabel = dismissLabel,
    )

    @Test fun `left and right move between the two buttons without choosing`() {
        val popup = popup("Cancel")
        assertFalse(popup.press(Key.DirectionLeft, confirmFocused = true))
        assertTrue(popup.press(Key.DirectionRight, confirmFocused = false))
        assertTrue(calls.isEmpty())
    }

    @Test fun `A chooses the highlighted button`() {
        popup("Cancel").press(GamepadA, confirmFocused = false)
        popup("Cancel").press(GamepadA, confirmFocused = true)
        assertEquals(listOf("dismiss", "confirm"), calls)
    }

    @Test fun `B always dismisses`() {
        popup("Cancel").press(GamepadB, confirmFocused = true)
        assertEquals(listOf("dismiss"), calls)
    }

    @Test fun `a single button stays highlighted`() {
        assertTrue(popup(null).press(Key.DirectionLeft, confirmFocused = true))
    }

    @Test fun `other buttons do nothing`() {
        assertFalse(popup("Cancel").press(Key.ButtonY, confirmFocused = false))
        assertTrue(calls.isEmpty())
    }
}
