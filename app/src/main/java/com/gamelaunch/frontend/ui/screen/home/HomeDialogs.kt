package com.gamelaunch.frontend.ui.screen.home

import androidx.compose.runtime.Composable
import com.gamelaunch.frontend.ui.component.PagePopup
import com.gamelaunch.frontend.ui.lockedmode.LockedModeActivationDialog
import com.gamelaunch.frontend.ui.lockedmode.PinPadDialog

@Composable
internal fun HomeDialogs(
    ui: HomeScreenState,
    onActivate: () -> Unit,
    onUnlock: (String) -> Unit,
) {
    if (ui.showLockConfirm) {
        LockedModeActivationDialog(
            onConfirm = {
                ui.showLockConfirm = false
                onActivate()
            },
            onDismiss = { ui.showLockConfirm = false },
        )
    }
    if (ui.showUnlock) {
        PinPadDialog(
            title = "Unlock eOr",
            error = ui.unlockError,
            onDismiss = { ui.showUnlock = false },
            onPinComplete = onUnlock,
        )
    }
}

/** Asked before "Replace artwork" starts, because the pictures it replaces are gone afterwards. */
internal fun replaceArtworkPopup(system: String, onReplace: () -> Unit, onDismiss: () -> Unit) = PagePopup(
    title = "Replace $system artwork?",
    text = "eOr looks up every game in this system again and swaps in the artwork it finds. " +
        "If it finds nothing new for a game, that game keeps what it has.\n\n" +
        "Pictures you added yourself stay, and the files in your ES-DE folder are not changed.",
    confirmLabel = "Replace",
    onConfirm = onReplace,
    dismissLabel = "Cancel",
    onDismiss = onDismiss,
    confirmFirst = false,
)
