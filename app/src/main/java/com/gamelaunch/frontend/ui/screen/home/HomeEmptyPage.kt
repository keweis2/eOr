package com.gamelaunch.frontend.ui.screen.home

import com.gamelaunch.frontend.ui.component.MascotMood

/** Where the button on an empty Home page leads. */
internal enum class EmptyPageAction { CHOOSE_FOLDER, ADD_FROM_COMPUTER, SHOW_SYSTEMS, UNLOCK, FIND_GAME, BACK_TO_SYSTEMS }

internal data class HomeEmptyPage(
    val message: String,
    val buttonLabel: String? = null,
    val action: EmptyPageAction? = null,
    val mood: MascotMood = MascotMood.IDLE,
)

/**
 * What Home shows when the current tab has no games, or null when it has some or is still loading.
 * Friends, Achievements and Apps look after their own.
 */
internal fun homeEmptyPage(state: HomeUiState, isLocked: Boolean, usingController: Boolean): HomeEmptyPage? {
    if (state.isLoading) return null
    val empty = when (state.topTab) {
        TopTab.GAMES -> state.platforms.isEmpty() || (state.gameViewActive && state.games.isEmpty())
        TopTab.RECENTLY_PLAYED -> state.recentlyPlayed.isEmpty()
        TopTab.FAVORITES -> state.favorites.isEmpty()
        else -> false
    }
    if (!empty) return null
    return when {
        state.platforms.isEmpty() -> when {
            isLocked -> HomeEmptyPage("No games to play while eOr is locked", "Unlock", EmptyPageAction.UNLOCK)
            state.isScanningLibrary -> HomeEmptyPage("Looking for your games…", mood = MascotMood.THINKING)
            state.platformCounts.values.sum() > 0 ->
                HomeEmptyPage("All your systems are hidden", "Show systems", EmptyPageAction.SHOW_SYSTEMS)
            // New files in the folder are picked up by themselves, so the useful step is adding some.
            state.hasGamesFolder ->
                HomeEmptyPage("No games here yet", "Add from a computer", EmptyPageAction.ADD_FROM_COMPUTER)
            else -> HomeEmptyPage("No games here yet", "Choose games folder", EmptyPageAction.CHOOSE_FOLDER)
        }
        state.topTab == TopTab.RECENTLY_PLAYED ->
            HomeEmptyPage("Games you play will show up here", "Find a game", EmptyPageAction.FIND_GAME)
        state.topTab == TopTab.FAVORITES -> HomeEmptyPage(
            if (usingController) "No favorites yet. Press Y on a game's page to add one."
            else "No favorites yet. Tap the heart on a game's page to add one.",
            "Find a game", EmptyPageAction.FIND_GAME,
        )
        // The count says there are games, so they are only just loading.
        (state.platformCounts[state.selectedPlatform] ?: 0) > 0 -> null
        else -> HomeEmptyPage("No games in here", "Back to systems", EmptyPageAction.BACK_TO_SYSTEMS)
    }
}
