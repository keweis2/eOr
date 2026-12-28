package com.gamelaunch.frontend.ui.theme.grid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.GameMedia
import com.gamelaunch.frontend.domain.model.GameSort
import com.gamelaunch.frontend.domain.model.sectionLabel
import com.gamelaunch.frontend.ui.component.ScrollSectionIndicator
import com.gamelaunch.frontend.ui.component.boxArtAspectRatio
import com.gamelaunch.frontend.ui.component.rememberSectionIndicatorState
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion

@Composable
fun GridHomeContent(
    games: List<Game>,
    onGameClick: (Long) -> Unit,
    onGameLongClick: (Long) -> Unit,
    columns: Int,
    mediaForGames: Map<Long, GameMedia> = emptyMap(),
    focusedGameIndex: Int = -1,
    onPageSizeChange: (Int) -> Unit = {},
    // Drives the fast-scroll section popup ("A", "★", "This Week"…) so the token matches the order
    // the games are actually in. Defaults to alphabetical.
    gameSort: GameSort = GameSort.ALPHABETICAL,
    // When set, every tile uses this fixed aspect ratio instead of its system's box shape — used by
    // mixed-system lists (Recently played) so the grid stays a uniform rectangle.
    uniformAspectRatio: Float? = null,
    // The fast-scroll section popup only belongs on the per-system game grid. The home lists
    // (Recently played, Favorites) pass false.
    sectionPopupEnabled: Boolean = true,
    // Optional short text per game id drawn as a corner badge (Recent tab: play time).
    badges: Map<Long, String> = emptyMap(),
    // Titles on every cover, instead of only on the selected one.
    showAllTitles: Boolean = false,
    // True while a direction is held down, so the scroll keeps one steady speed.
    isHeld: () -> Boolean = { false },
    modifier: Modifier = Modifier
) {
    if (games.isEmpty()) return // Home shows its own empty page

    val gridState = rememberLazyGridState()

    // Row/column gap, shared with the scroll below.
    val gridSpacing = 8.dp
    val gridSpacingPx = with(LocalDensity.current) { gridSpacing.roundToPx() }

    // Report a "page" (whole rows currently on screen × columns) up to the caller so L2/R2 can jump
    // the selection by a screenful at a time.
    LaunchedEffect(gridState, columns) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.size }
            .collect { visible ->
                val rows = (visible / columns).coerceAtLeast(1)
                onPageSizeChange(rows * columns)
            }
    }

    GlideToFocusedRow(gridState, focusedGameIndex, columns, gridSpacingPx, isHeld)

    // ── Scroll section popup ─────────────────────────────────────────────────────────────────
    // Once a hold has been sustained, show a big "you are here" token: the letter or bucket the
    // selected game sorts under. Draw-only; it doesn't touch scrolling or input.
    val reduceMotion = LocalReduceMotion.current
    // Arm the popup on VERTICAL movement only: key it on the focused row, so nudging left/right
    // within a row doesn't raise it. When disabled (home lists) pass -1 so it never arms.
    val armRow = if (sectionPopupEnabled && focusedGameIndex >= 0) focusedGameIndex / columns else -1
    val section = rememberSectionIndicatorState(
        focusedIndex = armRow,
        reduceMotion = reduceMotion,
        isScrollInProgress = { gridState.isScrollInProgress }
    )
    val indicatorAlpha = section.alpha

    Box(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns               = GridCells.Fixed(columns),
            state                 = gridState,
            // Extra top padding so a focused top-row card (which scales 1.16× and bobs upward) clears
            // the header instead of being clipped under it.
            contentPadding        = PaddingValues(start = 8.dp, end = 8.dp, top = 30.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(gridSpacing),
            verticalArrangement   = Arrangement.spacedBy(gridSpacing),
            modifier              = Modifier.fillMaxSize()
        ) {
            itemsIndexed(games, key = { _, g -> g.id }) { index, game ->
                GridGameCard(
                    game           = game,
                    media          = mediaForGames[game.id],
                    isFocused      = index == focusedGameIndex,
                    aspectRatio    = uniformAspectRatio ?: boxArtAspectRatio(game.platformId),
                    // Pass the stable callback straight through — the card builds its own click
                    // lambda internally, so no per-item allocation happens here.
                    onGameClick    = onGameClick,
                    onGameLongClick = onGameLongClick,
                    showTitle      = showAllTitles || index == focusedGameIndex,
                    badge          = badges[game.id]
                )
            }
        }

        // Section token, on top of the grid while scrolling.
        if (indicatorAlpha > 0f) {
            ScrollSectionIndicator(
                label    = games.getOrNull(focusedGameIndex)?.sectionLabel(gameSort).orEmpty(),
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer { alpha = indicatorAlpha }
            )
        }
    }
}
