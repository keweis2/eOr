package com.gamelaunch.frontend.ui.screen.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.ui.theme.LayoutMode
import kotlinx.coroutines.delay

/** Resolve each tab's cursor once, independently of how its games are rendered. */
internal fun HomeUiState.focusedGame(
    gridIndex: Int,
    favoriteIndex: Int,
    recentIndex: Int,
): Game? = when (topTab) {
    TopTab.GAMES -> if (gameViewActive) {
        games.getOrNull(if (layoutMode == LayoutMode.CAROUSEL) selectedGameIndex else gridIndex)
    } else null
    TopTab.FAVORITES -> favorites.getOrNull(favoriteIndex)
    TopTab.RECENTLY_PLAYED -> recentlyPlayed.getOrNull(recentIndex)
    else -> null
}

/** Only resolve an id within the visible collection, so hidden tabs cannot leak artwork. */
internal fun HomeUiState.artworkGame(): Game? {
    val visibleGames = when (topTab) {
        TopTab.GAMES -> games
        TopTab.FAVORITES -> favorites
        TopTab.RECENTLY_PLAYED -> recentlyPlayed
        else -> return null
    }
    return focusedGameId?.let { id -> visibleGames.find { it.id == id } }
        ?: if (topTab == TopTab.GAMES) games.getOrNull(selectedGameIndex) else null
}

/** How long the selection rests before the second screen follows it. Longer than one held step. */
internal const val SELECTION_SETTLE_MS = 150L

/** What the second screen last showed, to tell moving through a list from going somewhere else. */
internal data class ShownSelection(val tab: TopTab, val inSystem: Boolean, val platform: String?, val gameId: Long?)

internal fun HomeUiState.shownSelection(gameId: Long?) =
    ShownSelection(topTab, gameViewActive, selectedPlatform, gameId)

/** True for a move from one game to another within the same list. */
internal fun ShownSelection?.isStepTo(next: ShownSelection): Boolean =
    this != null && gameId != null && next.gameId != null && gameId != next.gameId && copy(gameId = next.gameId) == next

/**
 * Tells the second screen what is selected. It waits for the selection to rest: loading and drawing
 * new artwork for every row passed shares the main thread with the scroll and makes it stutter.
 * Anything else, such as opening a system or changing tabs, shows at once.
 */
@Composable
internal fun ObserveSelection(state: HomeUiState, focusedGameId: Long?, onStateObserved: ((HomeUiState) -> Unit)?) {
    val shown = remember { arrayOfNulls<ShownSelection>(1) }
    LaunchedEffect(state, focusedGameId, onStateObserved) {
        if (onStateObserved == null) return@LaunchedEffect
        val next = state.shownSelection(focusedGameId)
        if (shown[0].isStepTo(next)) delay(SELECTION_SETTLE_MS)
        shown[0] = next
        onStateObserved(state.copy(focusedGameId = focusedGameId))
    }
}
