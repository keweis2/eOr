package com.gamelaunch.frontend

import android.view.KeyEvent
import com.gamelaunch.frontend.data.audio.UiSound
import com.gamelaunch.frontend.data.audio.uiSoundFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UiSoundsTest {
    @Test fun `buttons map to the sound of what they do`() {
        assertEquals(UiSound.MOVE, uiSoundFor(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(UiSound.MOVE, uiSoundFor(KeyEvent.KEYCODE_BUTTON_R1))
        assertEquals(UiSound.OPEN, uiSoundFor(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(UiSound.BACK, uiSoundFor(KeyEvent.KEYCODE_BUTTON_B))
        assertEquals(UiSound.BACK, uiSoundFor(KeyEvent.KEYCODE_BACK))
    }

    @Test fun `favorite makes its own sound and volume keys make none`() {
        assertNull(uiSoundFor(KeyEvent.KEYCODE_BUTTON_Y))
        assertNull(uiSoundFor(KeyEvent.KEYCODE_VOLUME_UP))
    }
}
