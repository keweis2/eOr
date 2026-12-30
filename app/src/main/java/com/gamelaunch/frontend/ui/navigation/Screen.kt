package com.gamelaunch.frontend.ui.navigation

import androidx.navigation.NavDestination.Companion.hierarchy

sealed class Screen(val route: String) {
    object Onboarding : Screen("onboarding")
    object Home : Screen("home")
    object Scan : Screen("scan")

    /** Nested graph wrapping the settings index + its drill-in category screens. Navigating here
     * enters [SettingsIndex] (the graph's start). The graph scopes a single shared SettingsViewModel
     * so credentials typed on any category screen survive the first-launch "Library" finish. */
    object Settings : Screen("settings_graph")
    object SettingsIndex : Screen("settings_index")
    // The cards and the pages behind them have their routes in SettingsCategory and SettingsPage.
    /** Theme editor, opened from Look & Sound on a theme (a built-in one starts a new custom theme). */
    object SettingsThemeEditor : Screen("settings_theme_editor?base={base}") {
        fun route(baseThemeId: String) = "settings_theme_editor?base=" + android.net.Uri.encode(baseThemeId)
    }

    object LockedModeGames : Screen("locked_mode_games")
    object LockedModeApps : Screen("locked_mode_apps")
    object EmulatorConfig : Screen("emulator_config?platformId={platformId}") {
        const val ARG_PLATFORM_ID = "platformId"
        /** With a [platformId], the page of that system. Without one, the list of all systems. */
        fun route(platformId: String? = null) =
            if (platformId == null) "emulator_config" else "emulator_config?platformId=" + android.net.Uri.encode(platformId)
    }

    object ScrapeProgress : Screen("scrape_progress?platformId={platformId}&replace={replace}&running={running}") {
        const val ARG_PLATFORM_ID = "platformId"
        const val ARG_REPLACE = "replace"
        const val ARG_RUNNING = "running"
        /** Shows the scrape that is running now instead of starting one. */
        const val RUNNING_ROUTE = "scrape_progress?running=true"
        /**
         * No platformId scrapes the whole library; a platformId scrapes just that system. With
         * [replace], what that system already has is looked up again and swapped for what's found.
         */
        fun route(platformId: String? = null, replace: Boolean = false) =
            if (platformId == null) "scrape_progress" else "scrape_progress?platformId=$platformId&replace=$replace"
    }

    object GameDetail : Screen("game_detail/{gameId}") {
        const val ARG_GAME_ID = "gameId"
        fun route(gameId: Long) = "game_detail/$gameId"
    }
}

/** The settings graph is the authority for settings membership, including nested tools. */
internal val androidx.navigation.NavDestination.isSettingsDestination: Boolean
    get() = hierarchy.any { it.route == Screen.Settings.route }
