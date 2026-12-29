package com.gamelaunch.frontend

import android.app.Application
import android.view.KeyEvent
import android.view.View
import com.gamelaunch.frontend.ui.dualscreen.DialogKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@ConscryptMode(ConscryptMode.Mode.OFF)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class DialogKeysTest {
    private val keys = DialogKeys()
    private var dismissed = 0
    private fun key(code: Int, action: Int = KeyEvent.ACTION_DOWN, repeat: Int = 0) =
        keys.dispatch(KeyEvent(0, 0, action, code, repeat))

    @Test fun `without a dialog the page gets every key`() {
        assertFalse(key(KeyEvent.KEYCODE_DPAD_DOWN))
        assertFalse(key(KeyEvent.KEYCODE_BUTTON_B))
    }

    @Test fun `an open dialog gets the keys until it closes`() {
        val dialog = mock<View>()
        keys.add(dialog, dismissOnBack = { true }) { dismissed++ }
        assertTrue(key(KeyEvent.KEYCODE_DPAD_DOWN))
        verify(dialog).dispatchKeyEvent(any())
        assertTrue(key(KeyEvent.KEYCODE_BUTTON_B))
        assertTrue(key(KeyEvent.KEYCODE_BUTTON_B, KeyEvent.ACTION_UP))
        assertEquals(1, dismissed)

        keys.remove(dialog)
        assertFalse(key(KeyEvent.KEYCODE_BUTTON_B))
        assertEquals(1, dismissed)
    }

    @Test fun `L1 and R1 cannot change the page behind a dialog`() {
        val dialog = mock<View>()
        keys.add(dialog, dismissOnBack = { true }) { dismissed++ }
        assertTrue(key(KeyEvent.KEYCODE_BUTTON_L1))
        assertTrue(key(KeyEvent.KEYCODE_BUTTON_R1))
        verify(dialog, never()).dispatchKeyEvent(any())
        assertEquals(0, dismissed)
    }

    @Test fun `Back closes only a dialog that allows it, once per press`() {
        var allowed = false
        keys.add(mock(), dismissOnBack = { allowed }) { dismissed++ }
        assertTrue(key(KeyEvent.KEYCODE_BUTTON_B))
        assertTrue(key(KeyEvent.KEYCODE_BACK))
        assertEquals(0, dismissed)
        allowed = true
        assertTrue(key(KeyEvent.KEYCODE_BUTTON_B))
        assertTrue(key(KeyEvent.KEYCODE_BUTTON_B, repeat = 1))
        assertEquals(1, dismissed)
    }

    @Test fun `a dialog that uses Back itself is not closed as well`() {
        val dialog = mock<View> { on { dispatchKeyEvent(any()) } doReturn true }
        keys.add(dialog, dismissOnBack = { true }) { dismissed++ }
        assertTrue(key(KeyEvent.KEYCODE_BUTTON_B))
        assertEquals(0, dismissed)
    }

    @Test fun `only the newest dialog gets the keys`() {
        val below = mock<View>()
        val top = mock<View>()
        keys.add(below, dismissOnBack = { true }) { error("not on top") }
        keys.add(top, dismissOnBack = { true }) { dismissed++ }
        key(KeyEvent.KEYCODE_BUTTON_B)
        verify(below, never()).dispatchKeyEvent(any())
        assertEquals(1, dismissed)
    }
}
