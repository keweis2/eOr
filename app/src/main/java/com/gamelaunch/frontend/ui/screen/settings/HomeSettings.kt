package com.gamelaunch.frontend.ui.screen.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamelaunch.frontend.ui.theme.LayoutMode
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.domain.platform.SystemSort

/** Home: how games are laid out, and what Home shows. */
@Composable
internal fun HomeSettings(viewModel: SettingsViewModel, onBack: () -> Unit, open: (SettingsPage) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsCategory.HOME.title, onBack, help = SettingsCategory.HOME.summary) {
        SettingsGroup {
            PickRow(
                "Games shown as", listOf(LayoutMode.CAROUSEL, LayoutMode.GRID, LayoutMode.LIST), state.layoutMode,
                label = {
                    when (it) {
                        LayoutMode.CAROUSEL -> "Carousel"
                        LayoutMode.GRID -> "Grid"
                        LayoutMode.LIST -> "List"
                    }
                },
                onSelect = viewModel::setLayoutMode,
                help = "How the games of a system are laid out.",
            )
            if (state.layoutMode == LayoutMode.GRID) {
                val sizes = coverSizes(LocalConfiguration.current.screenWidthDp)
                PickRow(
                    "Cover size", sizes, state.masterGridColumns.let { if (it <= 0) 0 else it.coerceIn(sizes.last(), sizes[1]) },
                    label = { if (it == 0) "Automatic" else "$it in a row" },
                    onSelect = viewModel::setMasterGridColumns,
                    help = "How big covers are in the grid. A system can have its own size from its Options menu.",
                )
                SwitchRow(
                    "Titles on every cover", state.showAllTitles, viewModel::setShowAllTitles,
                    help = "Show the name under each cover, not only the selected one.",
                )
            }
        }
        SettingsGroup {
            LinkRow("System order", systemOrderText(state.systemSort), help = "Which system comes first on Home.") {
                open(SettingsPage.SYSTEM_ORDER)
            }
            if (state.libraryPlatforms.isNotEmpty()) {
                val shown = state.libraryPlatforms.count { it !in state.hiddenPlatforms }
                LinkRow(
                    "Shown systems",
                    if (shown == state.libraryPlatforms.size) "All $shown" else "$shown of ${state.libraryPlatforms.size}",
                    help = "Hide a system from Home. Its games are kept.",
                ) { open(SettingsPage.SHOWN_SYSTEMS) }
            }
            val tabs = listOfNotNull(
                "Favorites".takeIf { state.showFavorites },
                "Recent".takeIf { state.showRecentlyPlayed },
                "Achievements".takeIf { state.showRetroAchievements },
            )
            LinkRow("Tabs", tabs.joinToString().ifEmpty { "Only Games" }, help = "Which tabs Home shows.") {
                open(SettingsPage.TABS)
            }
        }
        SettingsGroup {
            SwitchRow(
                "Clock and battery", state.showStatusIcons, viewModel::setShowStatusIcons, "Also Wi-Fi and Bluetooth",
                help = "The small icons at the top of Home.",
            )
            SwitchRow(
                "Welcome-back card", state.showWelcomeBack, viewModel::setShowWelcomeBack, "After a game",
                help = "A card with the cover and your time when you come back from a game.",
            )
        }
    }
}

/**
 * The grid sizes that fit a screen of [screenWidthDp], as columns from the smallest covers to the
 * largest. 0 comes first: eOr picks the size itself. The same sum as the grid on Home.
 */
internal fun coverSizes(screenWidthDp: Int): List<Int> {
    val fewest = 3
    val most = ((screenWidthDp - 2 * 8 + 8) / (92 + 8)).coerceIn(fewest + 1, 12)
    return listOf(0) + (most downTo fewest)
}

private fun systemOrderText(sorts: List<SystemSort>): String = when (sorts.size) {
    0 -> "eOr's own order"
    1 -> sorts[0].label
    else -> "${sorts[0].label}, then ${sorts[1].label.replaceFirstChar(Char::lowercase)}"
}

@Composable
internal fun SystemOrderSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val first = state.systemSort.getOrNull(0)
    val second = state.systemSort.getOrNull(1)
    SettingsDetailScaffold(SettingsPage.SYSTEM_ORDER.title, onBack, help = "Which system comes first on Home.") {
        SettingsGroup {
            PickRow(
                "Sort by", listOf(null) + SystemSort.entries, first, { it?.label ?: "eOr's own order" },
                onSelect = { viewModel.setSystemSort(listOfNotNull(it, second.takeIf { _ -> it != null })) },
                help = "What decides which system comes first.",
            )
            if (first != null) {
                PickRow(
                    "Then by", listOf(null) + (SystemSort.entries - first), second, { it?.label ?: "Nothing" },
                    onSelect = { viewModel.setSystemSort(listOfNotNull(first, it)) },
                    help = "Decides when the first is a tie, such as two systems of the same brand.",
                )
            }
        }
    }
}

@Composable
internal fun ShownSystemsSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsPage.SHOWN_SYSTEMS.title, onBack, help = "Hidden systems keep their games.") {
        SettingsNote("Hidden systems keep their games. You can show them again anytime.")
        SettingsGroup {
            state.libraryPlatforms.forEach { id ->
                SwitchRow(
                    PlatformDefinitions.byId[id]?.displayName ?: id, id !in state.hiddenPlatforms,
                    onCheckedChange = { viewModel.setPlatformHidden(id, !it) },
                    help = "Show or hide this system on Home. Its games are kept.",
                )
            }
        }
    }
}

@Composable
internal fun TabsSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsPage.TABS.title, onBack, help = "Which tabs Home shows.") {
        SettingsNote("Games is always there. Friends appears when you turn on Friends in Profile.")
        SettingsGroup {
            SwitchRow("Favorites", state.showFavorites, viewModel::setShowFavorites, help = "The games you marked with a heart.")
            SwitchRow("Recent", state.showRecentlyPlayed, viewModel::setShowRecentlyPlayed, help = "What you played last.")
            SwitchRow(
                "Achievements", state.showRetroAchievements, viewModel::setShowRetroAchievements,
                help = "Your points and achievements from RetroAchievements.",
            )
        }
    }
}
