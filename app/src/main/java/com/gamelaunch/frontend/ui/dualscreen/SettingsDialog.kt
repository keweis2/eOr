package com.gamelaunch.frontend.ui.dualscreen

import android.view.KeyEvent
import android.view.View
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * The dialogs open right now. On some devices the controller stays with the artwork screen, which passes
 * its buttons on to the menu Activity. That skips the dialog's own window, so the Activity asks here first.
 */
class DialogKeys {
    private class Open(val view: View, val dismissOnBack: () -> Boolean, val dismiss: () -> Unit)

    private val open = mutableListOf<Open>()

    internal fun add(view: View, dismissOnBack: () -> Boolean, dismiss: () -> Unit) {
        open.add(Open(view, dismissOnBack, dismiss))
    }

    internal fun remove(view: View) {
        open.removeAll { it.view === view }
    }

    /** True when a dialog took the key. */
    fun dispatch(event: KeyEvent): Boolean {
        val top = open.lastOrNull() ?: return false
        val back = event.keyCode == KeyEvent.KEYCODE_BUTTON_B || event.keyCode == KeyEvent.KEYCODE_BACK
        // Other buttons do nothing here, and must not reach the page behind it: L1 and R1 would leave it.
        if (!back && event.keyCode !in dialogKeys) return KeyEvent.isGamepadButton(event.keyCode)
        // Being handed a key doesn't end touch mode by itself.
        if (top.view.isInTouchMode) top.view.requestFocusFromTouch()
        val used = top.view.dispatchKeyEvent(event)
        if (back && !used && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && top.dismissOnBack()) top.dismiss()
        // The page behind a dialog never gets these.
        return true
    }

    private companion object {
        val dialogKeys = setOf(
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
        )
    }
}

val LocalDialogKeys = staticCompositionLocalOf<DialogKeys?> { null }

@Composable
private fun RegisterDialogKeys(dismissOnBackPress: Boolean, onDismissRequest: () -> Unit) {
    val keys = LocalDialogKeys.current
    val view = LocalView.current
    val dismiss by rememberUpdatedState(onDismissRequest)
    val dismissOnBack by rememberUpdatedState(dismissOnBackPress)
    DisposableEffect(keys, view) {
        keys?.add(view, dismissOnBack = { dismissOnBack }) { dismiss() }
        onDispose { keys?.remove(view) }
    }
}

/** A dialog that a controller can use on every device, also one with two screens. */
@Composable
fun SettingsDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest, properties) {
        RegisterDialogKeys(properties.dismissOnBackPress, onDismissRequest)
        content()
    }
}

/** As [SettingsDialog], with a title, a text and buttons. */
@Composable
fun SettingsAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest, confirmButton, modifier, dismissButton = dismissButton, title = title,
        text = {
            RegisterDialogKeys(dismissOnBackPress = true, onDismissRequest)
            text?.invoke()
        },
    )
}
