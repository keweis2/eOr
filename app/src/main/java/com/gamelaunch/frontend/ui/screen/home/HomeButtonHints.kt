package com.gamelaunch.frontend.ui.screen.home

import com.gamelaunch.frontend.ui.component.ButtonHint

/**
 * What the controller buttons do on Home right now. Keep in step with the key handler in HomeRoute.
 *
 * @param pageAction label of the button A presses on Achievements, Friends or an empty page, or null.
 */
internal fun homeButtonHints(
    state: HomeUiState,
    dualScreen: Boolean,
    isLocked: Boolean,
    hasApps: Boolean,
    pageAction: String?,
): List<ButtonHint> = buildList {
    val inSystem = state.topTab == TopTab.GAMES && state.gameViewActive
    pageAction?.let { add(ButtonHint("A", it)) }
    when (state.topTab) {
        TopTab.GAMES -> when {
            inSystem -> {
                if (state.games.isNotEmpty()) add(ButtonHint("A", "Details"))
                add(ButtonHint("B", "Back"))
                add(ButtonHint("Select", "Options"))
                if (state.games.isNotEmpty()) add(ButtonHint("L1 R1", "Page"))
                if (state.platforms.size > 1) add(ButtonHint("L2 R2", "System"))
            }
            dualScreen && state.fanActive -> {
                if (state.fanGames.isNotEmpty()) add(ButtonHint("A", "Play"))
                add(ButtonHint("B", "Back"))
            }
            state.platforms.isNotEmpty() -> add(ButtonHint("A", "Open"))
        }
        TopTab.RECENTLY_PLAYED -> if (state.recentlyPlayed.isNotEmpty()) add(ButtonHint("A", "Details"))
        TopTab.FAVORITES -> if (state.favorites.isNotEmpty()) add(ButtonHint("A", "Details"))
        TopTab.APPS -> if (hasApps) add(ButtonHint("A", "Open"))
        TopTab.RETROACHIEVEMENTS, TopTab.FRIENDS -> Unit
    }
    if (!inSystem) add(ButtonHint("L1 R1", "Tabs"))
    add(ButtonHint("X", "Search"))
    add(ButtonHint("Start", if (isLocked) "Unlock" else "Settings"))
}

/** The same for the View options menu. Its first row is the cover size, where A does nothing. */
internal fun viewOptionsButtonHints(row: Int): List<ButtonHint> = listOf(
    if (row == 0) ButtonHint("◀ ▶", "Size") else ButtonHint("A", "Choose"),
    ButtonHint("B", "Close"),
)
