package com.gamelaunch.frontend.ui.navigation

import android.content.Context
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.navigation.HiltViewModelFactory
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.gamelaunch.frontend.domain.lockedmode.LockedModeState
import com.gamelaunch.frontend.ui.lockedmode.LockedModeAppsScreen
import com.gamelaunch.frontend.ui.lockedmode.LockedModeGamesScreen
import com.gamelaunch.frontend.ui.lockedmode.LockedModeViewModel
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion
import com.gamelaunch.frontend.ui.dualscreen.LocalDualScreenActive
import com.gamelaunch.frontend.ui.screen.detail.ART_WASH_FADE_MS
import com.gamelaunch.frontend.ui.screen.detail.GameDetailScreen
import com.gamelaunch.frontend.ui.screen.friends.FriendsViewModel
import com.gamelaunch.frontend.ui.screen.home.HomeRoute
import com.gamelaunch.frontend.ui.screen.home.HomeViewModel
import com.gamelaunch.frontend.ui.screen.onboarding.OnboardingScreen
import com.gamelaunch.frontend.ui.screen.scan.ScanScreen
import com.gamelaunch.frontend.ui.screen.scrape.ScrapeProgressScreen
import com.gamelaunch.frontend.ui.screen.settings.AboutSettings
import com.gamelaunch.frontend.ui.screen.settings.AddFriendSettings
import com.gamelaunch.frontend.ui.screen.settings.AndroidGamesSettings
import com.gamelaunch.frontend.ui.screen.settings.ArtworkFolderSettings
import com.gamelaunch.frontend.ui.screen.settings.ArtworkSettings
import com.gamelaunch.frontend.ui.screen.settings.BackupSettings
import com.gamelaunch.frontend.ui.screen.settings.EmulatorChoiceSettings
import com.gamelaunch.frontend.ui.screen.settings.EmulatorListSettings
import com.gamelaunch.frontend.ui.screen.settings.EmulatorSettings
import com.gamelaunch.frontend.ui.screen.settings.GameFolderSettings
import com.gamelaunch.frontend.ui.screen.settings.GamesSettings
import com.gamelaunch.frontend.ui.screen.settings.HomeSettings
import com.gamelaunch.frontend.ui.screen.settings.LaunchBoxSettings
import com.gamelaunch.frontend.ui.screen.settings.LicensesSettings
import com.gamelaunch.frontend.ui.screen.settings.LocalSettingsPlace
import com.gamelaunch.frontend.ui.screen.settings.LockedModeSettingsScreen
import com.gamelaunch.frontend.ui.screen.settings.LookSettings
import com.gamelaunch.frontend.ui.screen.settings.MoreThemesSettings
import com.gamelaunch.frontend.ui.screen.settings.MyFriendsSettings
import com.gamelaunch.frontend.ui.screen.settings.ObtainiumSettings
import com.gamelaunch.frontend.ui.screen.settings.OwnSyncthingSettings
import com.gamelaunch.frontend.ui.screen.settings.PcGamesSettings
import com.gamelaunch.frontend.ui.screen.settings.ProfileSettings
import com.gamelaunch.frontend.ui.screen.settings.RetroAchievementsSettings
import com.gamelaunch.frontend.ui.screen.settings.SaveSyncSettings
import com.gamelaunch.frontend.ui.screen.settings.SaveSyncViewModel
import com.gamelaunch.frontend.ui.screen.settings.ScreenScraperSettings
import com.gamelaunch.frontend.ui.screen.settings.SettingsCards
import com.gamelaunch.frontend.ui.screen.settings.SettingsCategory
import com.gamelaunch.frontend.ui.screen.settings.SettingsPage
import com.gamelaunch.frontend.ui.screen.settings.SettingsPlace
import com.gamelaunch.frontend.ui.screen.settings.SettingsViewModel
import com.gamelaunch.frontend.ui.screen.settings.ShownSystemsSettings
import com.gamelaunch.frontend.ui.screen.settings.SteamGridDbSettings
import com.gamelaunch.frontend.ui.screen.settings.SyncConflictsSettings
import com.gamelaunch.frontend.ui.screen.settings.SyncDevicesSettings
import com.gamelaunch.frontend.ui.screen.settings.SyncEmulatorsSettings
import com.gamelaunch.frontend.ui.screen.settings.SystemOrderSettings
import com.gamelaunch.frontend.ui.screen.settings.SystemSettings
import com.gamelaunch.frontend.ui.screen.settings.TabsSettings
import com.gamelaunch.frontend.ui.screen.settings.ThemeEditorScreen
import com.gamelaunch.frontend.ui.screen.settings.ThemeEditorViewModel
import com.gamelaunch.frontend.ui.screen.settings.TwoScreensSettings
import com.gamelaunch.frontend.ui.screen.settings.WebTransferSettingsScreen
import com.gamelaunch.frontend.ui.screen.settings.WhatToDownloadSettings

private val NavBackStackEntry.isGamePage get() = destination.route == Screen.GameDetail.route

/**
 * Go back one screen, or fall back to Home when there's nothing to pop.
 *
 * MainActivity is a `singleTask` launcher activity, so when eOr is resumed on a sub-screen (e.g. the
 * game detail page) via a launcher intent — after launching a game, or pressing Home and reopening —
 * the nav back stack can come back with that screen as the only entry. Then a plain `popBackStack()`
 * is a no-op and every back affordance (touch arrow, gamepad B, and system Back, which the Retroid's
 * B maps to) dead-ends, trapping the user. Routing to Home in that case guarantees an escape.
 */
fun NavController.backOrHome() {
    if (popBackStack()) return
    if (currentDestination?.route != Screen.Home.route) {
        navigate(Screen.Home.route) { popUpTo(0) { inclusive = true } }
    }
}

/**
 * The device's Home button: close everything on top of eOr's Home and leave the open system, so its
 * list of systems shows. This goes back to the Home that is already there instead of opening a new one,
 * which would start over at the first system.
 */
fun NavController.returnToSystems(context: Context) {
    if (!popBackStack(Screen.Home.route, inclusive = false)) {
        navigate(Screen.Home.route) { popUpTo(0) { inclusive = true } }
        return
    }
    val home = getBackStackEntry(Screen.Home.route)
    ViewModelProvider(home, HiltViewModelFactory(context, home))[HomeViewModel::class.java].exitToSystems()
}

@Composable
fun AppNavGraph(
    navController: NavHostController,
    startDestination: String,
    screenObserver: ScreenStateObserver? = null,
) {
    val lockedModeViewModel: LockedModeViewModel = hiltViewModel()
    val lockedModeUiState by lockedModeViewModel.uiState.collectAsStateWithLifecycle()
    val lockedModeState = lockedModeUiState.state
    val isLocked = lockedModeState == LockedModeState.LOCKED
    // null means DataStore is still loading; deny protected routes until the state is known.
    val canAccessProtectedRoutes = lockedModeState != null && !isLocked

    val reduceMotion = LocalReduceMotion.current
    val twoScreens = LocalDualScreenActive.current
    val chooseEmulator: (String) -> Unit = { platformId ->
        if (canAccessProtectedRoutes) {
            navController.navigate(Screen.EmulatorConfig.route(platformId)) { launchSingleTop = true }
        }
    }
    NavHost(navController = navController, startDestination = startDestination) {

        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                onFinished = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Scan.route) {
            ProtectedRoute(lockedModeState, navController) {
                ScanScreen(
                    onScanComplete = {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(Screen.Scan.route) { inclusive = true }
                        }
                    }
                )
            }
        }

        composable(
            Screen.Home.route,
            exitTransition = { if (twoScreens && targetState.isGamePage) fadeOut(tween(ART_WASH_FADE_MS)) else null },
            popEnterTransition = { if (twoScreens && initialState.isGamePage) fadeIn(tween(ART_WASH_FADE_MS)) else null },
        ) {
            HomeRoute(
                onGameClick = { gameId ->
                    navController.navigate(Screen.GameDetail.route(gameId)) { launchSingleTop = true }
                },
                onSettingsClick = {
                    if (canAccessProtectedRoutes) navController.navigate(Screen.Settings.route)
                },
                onChooseEmulator = chooseEmulator,
                onOpenSettingsPage = { route ->
                    if (canAccessProtectedRoutes) {
                        navController.navigate(route) { launchSingleTop = true }
                    }
                },
                onScrapeSystem = { platformId, replace ->
                    navController.navigate(Screen.ScrapeProgress.route(platformId, replace))
                },
                onOpenScrape = {
                    if (canAccessProtectedRoutes) {
                        navController.navigate(Screen.ScrapeProgress.RUNNING_ROUTE) { launchSingleTop = true }
                    }
                },
                onStateObserved = screenObserver?.let { it::onHomeState },
                lockedModeViewModel = lockedModeViewModel
            )
        }

        composable(
            route = Screen.GameDetail.route,
            arguments = listOf(navArgument(Screen.GameDetail.ARG_GAME_ID) { type = NavType.LongType }),
            // With two screens, open and close as quickly as the colors fade on the artwork screen.
            enterTransition = { if (twoScreens) fadeIn(tween(ART_WASH_FADE_MS)) else null },
            popExitTransition = { if (twoScreens) fadeOut(tween(ART_WASH_FADE_MS)) else null },
        ) {
            GameDetailScreen(
                onBack = { navController.backOrHome() },
                isLocked = isLocked,
                onChooseEmulator = chooseEmulator,
                onStateObserved = screenObserver?.let { it::onDetailState },
                onWashObserved = screenObserver?.let { it::onDetailWash },
            )
        }

        // Settings is a nested graph so that its pages share one view model (scoped to the graph's
        // back-stack entry): what was typed on one page is still there on the next, and the first setup
        // can save it all at the end.
        navigation(
            startDestination = Screen.SettingsIndex.route,
            route = Screen.Settings.route,
            // Quick, because L1 and R1 can step through several pages in a row.
            enterTransition = { if (reduceMotion) EnterTransition.None else fadeIn(tween(160)) },
            exitTransition = { if (reduceMotion) ExitTransition.None else fadeOut(tween(120)) },
        ) {
            val back: () -> Unit = { navController.backOrHome() }
            val open: (SettingsPage) -> Unit = { navController.navigate(it.route) { launchSingleTop = true } }
            val editTheme: (String) -> Unit = { navController.navigate(Screen.SettingsThemeEditor.route(it)) }
            val rescan = { navController.navigate(Screen.Scan.route) }

            composable(Screen.SettingsIndex.route) {
                ProtectedRoute(lockedModeState, navController) {
                    // Nothing beneath this page means first setup: it shows a button to the library
                    // instead of a back button. Remembered, because the page still draws while it leaves.
                    val setup = remember { navController.previousBackStackEntry == null }
                    val settings = navController.sharedSettingsViewModel()
                    SettingsDestination(navController, category = null) {
                        SettingsCards(
                            viewModel = settings,
                            onBack = if (setup) null else back,
                            onGoToLibrary = {
                                navController.navigate(Screen.Home.route) { popUpTo(0) { inclusive = true } }
                            },
                            onOpenCategory = {
                                settings.lastCategory = it
                                navController.navigate(it.route) { launchSingleTop = true }
                            },
                        )
                    }
                }
            }

            SettingsCategory.entries.forEach { category ->
                composable(category.route) {
                    ProtectedRoute(lockedModeState, navController) {
                        val settings = navController.sharedSettingsViewModel()
                        SettingsDestination(navController, category) {
                            when (category) {
                                SettingsCategory.LOOK -> LookSettings(settings, back, open, editTheme)
                                SettingsCategory.HOME -> HomeSettings(settings, back, open)
                                SettingsCategory.GAMES -> GamesSettings(settings, back, open, rescan)
                                SettingsCategory.EMULATORS -> EmulatorSettings(
                                    settings, back, open, onEmulatorList = { navController.navigate(Screen.EmulatorConfig.route()) },
                                )
                                SettingsCategory.ARTWORK -> ArtworkSettings(
                                    settings, back, open, onGetArtwork = { navController.navigate(Screen.ScrapeProgress.route()) },
                                )
                                SettingsCategory.SAVE_SYNC -> SaveSyncSettings(navController.sharedSaveSyncViewModel(), back, open)
                                SettingsCategory.PROFILE -> ProfileSettings(settings, navController.sharedFriendsViewModel(), back, open)
                                SettingsCategory.SYSTEM -> SystemSettings(
                                    settings, back, open,
                                    onRunSetupAgain = {
                                        navController.navigate(Screen.Onboarding.route) { popUpTo(0) { inclusive = true } }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            SettingsPage.entries.forEach { page ->
                composable(page.route) {
                    ProtectedRoute(lockedModeState, navController) {
                        val settings = navController.sharedSettingsViewModel()
                        SettingsDestination(navController, page.category) {
                            when (page) {
                                SettingsPage.MORE_THEMES -> MoreThemesSettings(settings, back, editTheme)
                                SettingsPage.SYSTEM_ORDER -> SystemOrderSettings(settings, back)
                                SettingsPage.SHOWN_SYSTEMS -> ShownSystemsSettings(settings, back)
                                SettingsPage.TABS -> TabsSettings(settings, back)
                                SettingsPage.GAME_FOLDER -> GameFolderSettings(settings, back, rescan)
                                SettingsPage.ANDROID_GAMES -> AndroidGamesSettings(settings, back)
                                SettingsPage.PC_GAMES -> PcGamesSettings(settings, back)
                                SettingsPage.WEB_TRANSFER -> WebTransferSettingsScreen(back)
                                SettingsPage.OBTAINIUM -> ObtainiumSettings(settings, back)
                                SettingsPage.WHAT_TO_DOWNLOAD -> WhatToDownloadSettings(settings, back)
                                SettingsPage.SCREENSCRAPER -> ScreenScraperSettings(settings, back)
                                SettingsPage.STEAMGRIDDB -> SteamGridDbSettings(settings, back)
                                SettingsPage.LAUNCHBOX -> LaunchBoxSettings(settings, back)
                                SettingsPage.ARTWORK_FOLDER -> ArtworkFolderSettings(settings, back)
                                SettingsPage.SYNC_DEVICES -> SyncDevicesSettings(navController.sharedSaveSyncViewModel(), back)
                                SettingsPage.SYNC_EMULATORS -> SyncEmulatorsSettings(navController.sharedSaveSyncViewModel(), back)
                                SettingsPage.SYNC_CONFLICTS -> SyncConflictsSettings(navController.sharedSaveSyncViewModel(), back)
                                SettingsPage.OWN_SYNCTHING -> OwnSyncthingSettings(navController.sharedSaveSyncViewModel(), back)
                                SettingsPage.RETRO_ACHIEVEMENTS -> RetroAchievementsSettings(settings, back)
                                SettingsPage.ADD_FRIEND -> AddFriendSettings(navController.sharedFriendsViewModel(), back)
                                SettingsPage.MY_FRIENDS -> MyFriendsSettings(navController.sharedFriendsViewModel(), back)
                                SettingsPage.TWO_SCREENS -> TwoScreensSettings(settings, back)
                                SettingsPage.LOCKED_MODE -> LockedModeSettingsScreen(
                                    onBack = back,
                                    onManageAllowedGames = { navController.navigate(Screen.LockedModeGames.route) },
                                    onManageAllowedApps = { navController.navigate(Screen.LockedModeApps.route) },
                                )
                                SettingsPage.BACKUP -> BackupSettings(back)
                                SettingsPage.ABOUT -> AboutSettings(back, open)
                                SettingsPage.LICENSES -> LicensesSettings(back)
                            }
                        }
                    }
                }
            }

            composable(
                route = Screen.SettingsThemeEditor.route,
                arguments = listOf(navArgument(ThemeEditorViewModel.ARG_BASE) {
                    type = NavType.StringType
                    defaultValue = ""
                })
            ) {
                ProtectedRoute(lockedModeState, navController) {
                    // No L1 and R1 here: a slip would throw away a half-made theme.
                    SettingsDestination(navController, SettingsCategory.LOOK, switchable = false) {
                        ThemeEditorScreen(onBack = { navController.popBackStack() }, viewModel = hiltViewModel())
                    }
                }
            }

            composable(Screen.LockedModeGames.route) {
                ProtectedRoute(lockedModeState, navController) { LockedModeGamesScreen(onBack = back) }
            }

            composable(Screen.LockedModeApps.route) {
                ProtectedRoute(lockedModeState, navController) { LockedModeAppsScreen(onBack = back) }
            }

            composable(
                route = Screen.EmulatorConfig.route,
                arguments = listOf(navArgument(Screen.EmulatorConfig.ARG_PLATFORM_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                })
            ) { entry ->
                val platformId = entry.arguments?.getString(Screen.EmulatorConfig.ARG_PLATFORM_ID)
                ProtectedRoute(lockedModeState, navController) {
                    SettingsDestination(navController, SettingsCategory.EMULATORS) {
                        if (platformId != null) EmulatorChoiceSettings(platformId, back)
                        else EmulatorListSettings(back, onOpenSystem = { navController.navigate(Screen.EmulatorConfig.route(it)) })
                    }
                }
            }
        }

        composable(
            route = Screen.ScrapeProgress.route,
            arguments = listOf(navArgument(Screen.ScrapeProgress.ARG_PLATFORM_ID) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }, navArgument(Screen.ScrapeProgress.ARG_REPLACE) {
                type = NavType.BoolType
                defaultValue = false
            }, navArgument(Screen.ScrapeProgress.ARG_RUNNING) {
                type = NavType.BoolType
                defaultValue = false
            })
        ) {
            ProtectedRoute(lockedModeState, navController) {
                ScrapeProgressScreen(onBack = { navController.backOrHome() })
            }
        }
    }
}

@Composable
private fun ProtectedRoute(
    lockedModeState: LockedModeState?,
    navController: NavController,
    content: @Composable () -> Unit,
) {
    when (lockedModeState) {
        null -> Unit // Wait for DataStore before rendering or redirecting.
        LockedModeState.LOCKED -> {
            LaunchedEffect(Unit) { navController.navigateHomeClearingStack() }
        }
        else -> content()
    }
}

private fun NavController.navigateHomeClearingStack() {
    navigate(Screen.Home.route) { popUpTo(0) { inclusive = true } }
}

/** Tells a settings page where it is, and lets L1 and R1 switch to another category. */
@Composable
private fun SettingsDestination(
    navController: NavController,
    /** Null for the page with the cards. */
    category: SettingsCategory?,
    switchable: Boolean = category != null,
    content: @Composable () -> Unit,
) {
    val settings = navController.sharedSettingsViewModel()
    val entry = LocalViewModelStoreOwner.current
    val place = remember(entry) {
        val beneath = navController.previousBackStackEntry?.destination?.route
        SettingsPlace(
            category = category ?: settings.lastCategory,
            backLabel = when {
                category == null -> "Home"
                beneath == Screen.SettingsIndex.route -> "Categories"
                else -> "Back"
            },
            isCurrent = { navController.currentBackStackEntry === entry },
            openCategory = if (!switchable) null else { next ->
                settings.lastCategory = next
                // Home can open a page directly. Put the cards beneath it first, so B leads to them.
                if (runCatching { navController.getBackStackEntry(Screen.SettingsIndex.route) }.isFailure) {
                    navController.navigate(Screen.SettingsIndex.route) { popUpTo(Screen.Settings.route) }
                }
                navController.navigate(next.route) {
                    popUpTo(Screen.SettingsIndex.route)
                    launchSingleTop = true
                }
            },
        )
    }
    CompositionLocalProvider(LocalSettingsPlace provides place, content = content)
}

/** The one SettingsViewModel behind every settings page. It lives as long as Settings is open. */
@Composable
private fun NavController.sharedSettingsViewModel(): SettingsViewModel = hiltViewModel(settingsEntry())

/** Shared too, so that opening a page doesn't start the sync engine's checks again. */
@Composable
private fun NavController.sharedSaveSyncViewModel(): SaveSyncViewModel = hiltViewModel(settingsEntry())

@Composable
private fun NavController.sharedFriendsViewModel(): FriendsViewModel = hiltViewModel(settingsEntry())

// Remembered: a page still recomposes while it animates out, when the entry has already left the stack
// and looking it up again would crash.
@Composable
private fun NavController.settingsEntry() = remember { getBackStackEntry(Screen.Settings.route) }
