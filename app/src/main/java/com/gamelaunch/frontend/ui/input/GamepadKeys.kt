package com.gamelaunch.frontend.ui.input

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.ui.input.key.Key

val GamepadA     = Key(AndroidKeyEvent.KEYCODE_BUTTON_A)
val GamepadB     = Key(AndroidKeyEvent.KEYCODE_BUTTON_B)
val GamepadX     = Key(AndroidKeyEvent.KEYCODE_BUTTON_X)
val GamepadY     = Key(AndroidKeyEvent.KEYCODE_BUTTON_Y)
val GamepadL1    = Key(AndroidKeyEvent.KEYCODE_BUTTON_L1)
val GamepadL2    = Key(AndroidKeyEvent.KEYCODE_BUTTON_L2)
val GamepadR1    = Key(AndroidKeyEvent.KEYCODE_BUTTON_R1)
val GamepadR2    = Key(AndroidKeyEvent.KEYCODE_BUTTON_R2)
val GamepadStart = Key(AndroidKeyEvent.KEYCODE_BUTTON_START)
val GamepadSelect = Key(AndroidKeyEvent.KEYCODE_BUTTON_SELECT)

/** Gamepad buttons and the d-pad; not volume, Home or a keyboard. */
fun isControllerKey(keyCode: Int): Boolean =
    keyCode in AndroidKeyEvent.KEYCODE_BUTTON_A..AndroidKeyEvent.KEYCODE_BUTTON_MODE ||
        keyCode in AndroidKeyEvent.KEYCODE_DPAD_UP..AndroidKeyEvent.KEYCODE_DPAD_CENTER
