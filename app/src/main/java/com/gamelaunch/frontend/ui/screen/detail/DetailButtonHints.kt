package com.gamelaunch.frontend.ui.screen.detail

import com.gamelaunch.frontend.ui.component.ButtonHint
import com.gamelaunch.frontend.ui.component.PagePopup
import com.gamelaunch.frontend.ui.component.PopupButtonHints

/** What the controller buttons do on the game page right now. */
internal fun detailButtonHints(
    popup: PagePopup?,
    launchMenuOpen: Boolean,
    otherButtonFocused: Boolean,
    isFavorite: Boolean,
    dualScreen: Boolean,
): List<ButtonHint> = when {
    popup != null || launchMenuOpen -> PopupButtonHints
    else -> listOfNotNull(
        ButtonHint("A", if (otherButtonFocused) "Select" else "Play"),
        ButtonHint("B", "Back"),
        ButtonHint("Y", if (isFavorite) "Unfavorite" else "Favorite"),
        ButtonHint("Select", "Launch screen").takeIf { dualScreen },
    )
}
