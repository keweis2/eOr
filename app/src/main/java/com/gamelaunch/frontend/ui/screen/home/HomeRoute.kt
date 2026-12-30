package com.gamelaunch.frontend.ui.screen.home

import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.gamelaunch.frontend.platform.display.DualScreenDevices

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.activity.compose.BackHandler
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamelaunch.frontend.domain.lockedmode.LockedModeState
import com.gamelaunch.frontend.domain.lockedmode.PinResult
import com.gamelaunch.frontend.domain.lockedmode.message
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.ui.dualscreen.LocalDualScreenActive
import com.gamelaunch.frontend.ui.component.LocalUsingController
import com.gamelaunch.frontend.ui.screen.settings.SettingsPage
import com.gamelaunch.frontend.ui.component.PagePopup
import com.gamelaunch.frontend.ui.component.launchProblemPopup
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.runtime.mutableStateOf
import com.gamelaunch.frontend.ui.input.GamepadA
import com.gamelaunch.frontend.ui.input.GamepadB
import com.gamelaunch.frontend.ui.input.GamepadL1
import com.gamelaunch.frontend.ui.input.GamepadL2
import com.gamelaunch.frontend.ui.input.GamepadR1
import com.gamelaunch.frontend.ui.input.GamepadR2
import com.gamelaunch.frontend.ui.input.GamepadSelect
import com.gamelaunch.frontend.ui.input.GamepadStart
import com.gamelaunch.frontend.ui.input.GamepadX
import com.gamelaunch.frontend.ui.input.isControllerKey
import com.gamelaunch.frontend.ui.screen.search.GameSearchViewModel
import com.gamelaunch.frontend.ui.screen.search.GameSearchWindow
import com.gamelaunch.frontend.ui.theme.LayoutMode
import com.gamelaunch.frontend.ui.lockedmode.LockedModeViewModel

// Carousel has no grid to report a screenful, so bumper page-jumps there step a fixed stride.
private const val CAROUSEL_PAGE = 10

@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
fun HomeRoute(
    onGameClick: (Long) -> Unit,
    onSettingsClick: () -> Unit,
    onChooseEmulator: (platformId: String) -> Unit = {},
    onOpenSettingsPage: (route: String) -> Unit = {},
    onScrapeSystem: (platformId: String, replace: Boolean) -> Unit = { _, _ -> },
    onOpenScrape: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
    appsViewModel: AppsViewModel = hiltViewModel(),
    lockedModeViewModel: LockedModeViewModel = hiltViewModel(),
    onStateObserved: ((HomeUiState) -> Unit)? = null
) {
    val state     by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnGameClick by rememberUpdatedState(onGameClick)
    LaunchedEffect(viewModel) {
        viewModel.fanTouchActions.collect { action ->
            val game = viewModel.selectFan(action.platformId, action.index)
            if (game != null) when (action.action) {
                com.gamelaunch.frontend.ui.dualscreen.FanAction.SELECT -> Unit
                com.gamelaunch.frontend.ui.dualscreen.FanAction.LAUNCH -> viewModel.launchGame(game.id)
                com.gamelaunch.frontend.ui.dualscreen.FanAction.DETAILS -> currentOnGameClick(game.id)
            }
        }
    }
    val appsState by appsViewModel.uiState.collectAsStateWithLifecycle()
    val lockedModeUiState by lockedModeViewModel.uiState.collectAsStateWithLifecycle()
    val lockedModeState = lockedModeUiState.state
    val lockedModeHasPin = lockedModeUiState.hasPin
    val isLocked = lockedModeState == LockedModeState.LOCKED
    val scope = rememberCoroutineScope()
    val ui = rememberHomeScreenState()
    with(ui) {
        val focusedGame = state.focusedGame(gridFocusIndex, favFocusIndex, recentFocusIndex)
        ObserveSelection(state, focusedGame?.id, onStateObserved)

        // Move to AppNavGraph if unlocking later becomes a route or app-wide overlay.
        fun openUnlockDialog() {
            unlockError = null
            when (lockedModeHasPin) {
                true -> showUnlock = true
                false -> scope.launch { lockedModeViewModel.unlock() }
                null -> Unit
            }
        }

        fun enterLockedMode() {
            when (lockedModeHasPin) {
                true -> showLockConfirm = true
                false -> scope.launch { lockedModeViewModel.activate() }
                null -> Unit
            }
        }

        fun openSettingsPage(route: String) {
            if (isLocked) openUnlockDialog() else onOpenSettingsPage(route)
        }

        val emptyPage = homeEmptyPage(state, isLocked, LocalUsingController.current)
        fun onEmptyPage(action: EmptyPageAction) = when (action) {
            EmptyPageAction.CHOOSE_FOLDER -> openSettingsPage(SettingsPage.GAME_FOLDER.route)
            EmptyPageAction.ADD_FROM_COMPUTER -> openSettingsPage(SettingsPage.WEB_TRANSFER.route)
            EmptyPageAction.SHOW_SYSTEMS -> openSettingsPage(SettingsPage.SHOWN_SYSTEMS.route)
            EmptyPageAction.UNLOCK -> openUnlockDialog()
            EmptyPageAction.FIND_GAME -> viewModel.selectTopTab(TopTab.GAMES)
            EmptyPageAction.BACK_TO_SYSTEMS -> viewModel.exitToSystems()
        }

        // On dual-screen devices the game artwork/video is rendered on the top panel (ArtworkPresentation),
        // so the interactive content here drops its own full-screen backdrop.
        val dualScreen = onStateObserved != null || LocalDualScreenActive.current

        val sizing = homeLayoutSizing(state, LocalConfiguration.current.screenWidthDp)
        // Live values: a held direction keeps calling the first moveDirection it was given, so a plain
        // val would go on moving by the column count of whichever system was open first.
        val gameGridColumns by rememberUpdatedState(sizing.gameGridColumns)
        val recentGridColumns by rememberUpdatedState(sizing.recentGridColumns)
        val appColumns by rememberUpdatedState(sizing.appColumns)
        val minGameCols = sizing.minGameCols
        val maxGameCols = sizing.maxGameCols

        // Keep focus in bounds when lists change
        LaunchedEffect(appsState.apps.size) {
            appFocusIndex = if (appsState.apps.isEmpty()) 0 else appFocusIndex.coerceIn(0, appsState.apps.size - 1)
        }
        val showAppsTab = appsState.isLoading || appsState.apps.isNotEmpty()
        LaunchedEffect(showAppsTab, state.topTab) {
            if (!showAppsTab && state.topTab == TopTab.APPS) {
                appFocusIndex = 0
                viewModel.selectTopTab(TopTab.GAMES)
            }
        }
        LaunchedEffect(state.games.size) {
            if (state.games.isNotEmpty())
                gridFocusIndex = gridFocusIndex.coerceAtMost(state.games.size - 1)
        }
        LaunchedEffect(state.recentlyPlayed.size) {
            if (state.recentlyPlayed.isNotEmpty())
                recentFocusIndex = recentFocusIndex.coerceAtMost(state.recentlyPlayed.size - 1)
        }
        LaunchedEffect(state.favorites.size) {
            if (state.favorites.isNotEmpty())
                favFocusIndex = favFocusIndex.coerceAtMost(state.favorites.size - 1)
        }
        // Dual-screen: the grid layout tracks focus in local state (gridFocusIndex) and doesn't drive
        // the shared selection the way the carousel does, so mirror it into the ViewModel to keep the
        // artwork (top) screen in sync. No effect on single-screen devices (grid draws no backdrop).
        if (onStateObserved != null) {
            LaunchedEffect(state.gameViewActive, state.layoutMode) {
                if (state.gameViewActive && state.layoutMode != LayoutMode.CAROUSEL) {
                    // Only sync the top (artwork) screen once the cursor settles: publishing on every
                    // held-scroll step makes the Presentation decode a new marquee each step, on the same
                    // main thread as the scroll. Waiting for ~150ms of no movement holds the last marquee
                    // while fast-scrolling and loads the focused game's art when the scroll stops.
                    snapshotFlow { gridFocusIndex }
                        .debounce(SELECTION_SETTLE_MS)
                        .collect { viewModel.onGameSelected(it) }
                }
            }
        }

        fun cyclePlatform(delta: Int) {
            val idx  = state.platforms.indexOf(state.selectedPlatform)
            val next = state.platforms.getOrNull((idx + delta).coerceIn(0, state.platforms.size - 1))
            next?.let {
                focusedSystem = it
                viewModel.selectPlatform(it)
            }
        }

        // Jump the game selection a whole page in the given direction, for whichever layout is active.
        // Carousel drives the shared selectedGameIndex; grid/list drive the local gridFocusIndex. The
        // page size is a screenful reported by the grid/list (rows×cols / rows); carousel has no reported
        // size, so it uses a sensible fixed stride.
        fun pageJumpGames(dir: Int) {
            val n = state.games.size
            if (n == 0) return
            if (state.layoutMode == LayoutMode.CAROUSEL) {
                val next = (state.selectedGameIndex + dir * CAROUSEL_PAGE).coerceIn(0, n - 1)
                if (next != state.selectedGameIndex) viewModel.onGameSelected(next)
            } else {
                val page = gridPageSize.takeIf { it > 0 } ?: gameGridColumns
                gridFocusIndex = (gridFocusIndex + dir * page).coerceIn(0, n - 1)
            }
        }

        // The same list the tab bar draws, so L1/R1 can never reach a hidden tab.
        val visibleTabs = visibleHomeTabs(state, showAppsTab)

        fun cycleTab(delta: Int) {
            val cur  = visibleTabs.indexOf(state.topTab).coerceAtLeast(0)
            val next = visibleTabs[(cur + delta + visibleTabs.size) % visibleTabs.size]
            viewModel.selectTopTab(next)
            if (next == TopTab.APPS) appsViewModel.refresh()
        }

        // ── Directional movement (shared by single presses and hold-to-scroll) ──
        // Applies one step in the given direction for whichever grid/carousel is active and
        // returns whether it was handled.
        // Up reaches the fan when its panel is physically above the menu, down when it's below.
        val artworkOnTop = remember(state.dualScreenSwap) { DualScreenDevices.artworkOnTop(state.dualScreenSwap) }
        val towardArtwork by rememberUpdatedState(if (artworkOnTop) Key.DirectionUp else Key.DirectionDown)
        val towardMenu by rememberUpdatedState(if (artworkOnTop) Key.DirectionDown else Key.DirectionUp)

        val scrollStepPx = with(LocalDensity.current) { 72.dp.toPx() }
        // Left/Right are consumed too, so focus never wanders onto a button that A can't press.
        fun scrollTab(controls: ScrollTabControls, key: Key): Boolean {
            when (key) {
                Key.DirectionUp   -> scope.launch { controls.scroll(-1, scrollStepPx) }
                Key.DirectionDown -> scope.launch { controls.scroll(+1, scrollStepPx) }
            }
            return true
        }

        fun moveDirection(key: Key): Boolean = when (state.topTab) {
            TopTab.GAMES -> if (!state.gameViewActive) {
                when {
                    dualScreen && state.fanActive -> when (key) {
                        Key.DirectionLeft -> { viewModel.moveFan(-1); true }
                        Key.DirectionRight -> { viewModel.moveFan(1); true }
                        towardMenu -> { viewModel.setFanActive(false); true }
                        towardArtwork -> true
                        else -> false
                    }
                    dualScreen && key == towardArtwork -> { viewModel.setFanActive(true); true }
                    else -> when (key) {
                    Key.DirectionLeft  -> { moveSystem(state.platforms, -1); true }
                    Key.DirectionRight -> { moveSystem(state.platforms, +1); true }
                    else -> false
                    }
                }
            } else {
                when (state.layoutMode) {
                    LayoutMode.CAROUSEL -> when (key) {
                        Key.DirectionLeft  -> {
                            val nextIdx = (state.selectedGameIndex - 1).coerceAtLeast(0)
                            if (nextIdx != state.selectedGameIndex) {
                                viewModel.onGameSelected(nextIdx)
                                true
                            } else false
                        }
                        Key.DirectionRight -> {
                            val nextIdx = (state.selectedGameIndex + 1).coerceAtMost(state.games.size - 1)
                            if (nextIdx != state.selectedGameIndex) {
                                viewModel.onGameSelected(nextIdx)
                                true
                            } else false
                        }
                        else -> false
                    }
                    LayoutMode.GRID -> when (key) {
                        Key.DirectionLeft  -> { gridFocusIndex = (gridFocusIndex - 1).coerceAtLeast(0); true }
                        Key.DirectionRight -> { gridFocusIndex = (gridFocusIndex + 1).coerceAtMost(state.games.size - 1); true }
                        Key.DirectionUp    -> { (gridFocusIndex - gameGridColumns).let { if (it >= 0) gridFocusIndex = it }; true }
                        Key.DirectionDown  -> { (gridFocusIndex + gameGridColumns).let { if (it < state.games.size) gridFocusIndex = it }; true }
                        else -> false
                    }
                    // Single vertical column: Up/Down step one title; Left/Right are unused.
                    LayoutMode.LIST -> when (key) {
                        Key.DirectionUp   -> { gridFocusIndex = (gridFocusIndex - 1).coerceAtLeast(0); true }
                        Key.DirectionDown -> { gridFocusIndex = (gridFocusIndex + 1).coerceAtMost(state.games.size - 1); true }
                        else -> false
                    }
                }
            }
            TopTab.RECENTLY_PLAYED -> {
                val n = state.recentlyPlayed.size
                when (key) {
                    Key.DirectionLeft  -> { recentFocusIndex = (recentFocusIndex - 1).coerceAtLeast(0); true }
                    Key.DirectionRight -> { recentFocusIndex = (recentFocusIndex + 1).coerceAtMost(n - 1); true }
                    Key.DirectionUp    -> { (recentFocusIndex - recentGridColumns).let { if (it >= 0) recentFocusIndex = it }; true }
                    Key.DirectionDown  -> { (recentFocusIndex + recentGridColumns).let { if (it < n) recentFocusIndex = it }; true }
                    else -> false
                }
            }
            TopTab.FAVORITES -> {
                val n = state.favorites.size
                when (key) {
                    Key.DirectionLeft  -> { favFocusIndex = (favFocusIndex - 1).coerceAtLeast(0); true }
                    Key.DirectionRight -> { favFocusIndex = (favFocusIndex + 1).coerceAtMost(n - 1); true }
                    Key.DirectionUp    -> { (favFocusIndex - recentGridColumns).let { if (it >= 0) favFocusIndex = it }; true }
                    Key.DirectionDown  -> { (favFocusIndex + recentGridColumns).let { if (it < n) favFocusIndex = it }; true }
                    else -> false
                }
            }
            TopTab.APPS -> {
                val n = appsState.apps.size
                when (key) {
                    Key.DirectionLeft  -> { appFocusIndex = (appFocusIndex - 1).coerceAtLeast(0); true }
                    Key.DirectionRight -> { appFocusIndex = (appFocusIndex + 1).coerceAtMost(n - 1); true }
                    Key.DirectionUp    -> { (appFocusIndex - appColumns).let { if (it >= 0) appFocusIndex = it }; true }
                    Key.DirectionDown  -> { (appFocusIndex + appColumns).let { if (it < n) appFocusIndex = it }; true }
                    else -> false
                }
            }
            TopTab.RETROACHIEVEMENTS -> scrollTab(achievementsControls, key)
            TopTab.FRIENDS -> scrollTab(friendsControls, key)
        }

        // Hold a direction to keep moving: first press fires immediately, then after a short delay
        // the move repeats until the key is released.
        // Read the latest selection during a hold, including after carousel recompositions.
        val currentMove by rememberUpdatedState<(Key) -> Boolean>(::moveDirection)
        fun startHold(key: Key) = ui.startHold(scope, key) { currentMove(it) }
        DisposableEffect(ui) {
            onDispose { ui.stopRepeat() }
        }

        // Grab (and re-grab) controller focus on every resume — e.g. after returning from a game.
        // Without this the focusable Box can stay unfocused after a heavy emulator session, so the
        // launcher renders but ignores the gamepad and looks frozen. Retry briefly because window focus
        // can lag ON_RESUME, and clear any stuck hold-to-scroll state.
        // Focus can also be taken again just after that: with two screens, the settings page being closed
        // still claims it for a moment. So keep asking for as long as Home is in front without it.
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                stopRepeat()
                snapshotFlow { isFocused }.collectLatest { focused ->
                    if (!focused) repeat(15) {
                        runCatching { focusRequester.requestFocus() }
                        delay(80)
                    }
                }
            }
        }

        // Drawn in the page, like the game page's popups, so the controller works on either screen.
        val launchProblem = state.launchProblem
        val appError = appsState.launchError.takeUnless { dualScreen } // the artwork screen reports its own
        val popup = when {
            launchProblem != null -> launchProblemPopup(
                launchProblem, onChooseEmulator.takeUnless { isLocked }, viewModel::dismissLaunchProblem,
            )
            appError != null -> PagePopup(
                "App didn't open", appError, "OK", appsViewModel::clearLaunchError, appsViewModel::clearLaunchError,
            )
            else -> replaceArtworkFor?.let { platformId ->
                replaceArtworkPopup(
                    system = PlatformDefinitions.byId[platformId]?.displayName ?: "this system",
                    onReplace = { replaceArtworkFor = null; onScrapeSystem(platformId, true) },
                    onDismiss = { replaceArtworkFor = null },
                )
            }
        }
        var popupConfirmFocused by remember(popup?.title) { mutableStateOf(popup?.confirmFirst ?: true) }

        val search: GameSearchViewModel = hiltViewModel()
        val searchState by search.uiState.collectAsStateWithLifecycle()
        val keyboard = LocalSoftwareKeyboardController.current
        val keyboardShown = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        BackHandler(enabled = searchState.open) { search.close() }
        fun openSearch() {
            stopRepeat()
            search.open()
        }
        /** Goes from the text to the results. Taking the focus back closes the keyboard. */
        fun showSearchResults() {
            if (searchState.results.isEmpty()) return
            search.update { it.move(+1) }
        }
        LaunchedEffect(searchState.open, searchState.inResults) {
            if (searchState.inResults) focusRequester.requestFocus()
        }

        /** Handles one press while the search window is open. False leaves it to the text field. */
        fun pressSearch(event: KeyEvent): Boolean {
            val key = event.key
            val step = when (key) {
                Key.DirectionUp -> -1
                Key.DirectionDown -> +1
                else -> null
            }
            // Letters, Enter and so on from a plugged-in keyboard belong to the text field.
            val forText = !searchState.inResults && step == null && !isControllerKey(event.nativeKeyEvent.keyCode)
            if (event.type != KeyEventType.KeyDown) {
                if (step != null && key == heldDirection) stopRepeat()
                return !forText
            }
            if (step != null) {
                if (key == heldDirection) return true
                search.update { it.move(step) }
                // Holding up stops at the first result instead of opening the keyboard.
                if (searchState.inResults) ui.startHold(scope, key) {
                    search.update { if (step < 0 && it.resultIndex == 0) it else it.move(step) }; true
                }
                return true
            }
            val repeated = event.nativeKeyEvent.repeatCount > 0
            when (key) {
                GamepadA, Key.DirectionCenter -> if (!repeated) when {
                    searchState.inResults -> {
                        stopRepeat()
                        searchState.results.getOrNull(searchState.resultIndex)?.let { onGameClick(it.id) }
                    }
                    keyboardShown || searchState.results.isNotEmpty() -> showSearchResults()
                    else -> keyboard?.show()
                }
                GamepadB -> if (!repeated) {
                    if (searchState.inResults) search.update { it.typing() } else search.close()
                }
                GamepadX, Key.Back, Key.Escape -> if (!repeated) search.close()
                else -> return !forText
            }
            return true
        }

        val controllerModifier = Modifier
            .fillMaxSize()
            // An open popup gets every press, before anything behind it can react.
            .onPreviewKeyEvent { event ->
                if (popup == null) return@onPreviewKeyEvent searchState.open && pressSearch(event)
                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                    stopRepeat()
                    popupConfirmFocused = popup.press(event.key, popupConfirmFocused)
                }
                true
            }
            .focusRequester(focusRequester)
            .onFocusChanged { isFocused = it.hasFocus }
            .focusable()
            .onKeyEvent { event ->
                val key = event.key
                val isDirection = key == Key.DirectionLeft || key == Key.DirectionRight ||
                                  key == Key.DirectionUp || key == Key.DirectionDown

                // Release of a held direction stops auto-repeat.
                if (event.type == KeyEventType.KeyUp) {
                    if (isDirection && key == heldDirection) { stopRepeat(); return@onKeyEvent true }
                    return@onKeyEvent false
                }
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                // Holding a button is one press: repeats would stack several copies of the game page.
                if (event.nativeKeyEvent.repeatCount > 0 && (key == GamepadA || key == Key.DirectionCenter ||
                        key == Key.Enter || key == GamepadStart)) return@onKeyEvent true

                // ── Game-grid quick menu (opened with Select): it captures all input ──
                if (showGameOptions) {
                    when (key) {
                        Key.DirectionUp   -> optionsFocusIndex = (optionsFocusIndex - 1 + GAME_OPTIONS_ROWS) % GAME_OPTIONS_ROWS
                        Key.DirectionDown -> optionsFocusIndex = (optionsFocusIndex + 1) % GAME_OPTIONS_ROWS
                        // Size row: left = smaller (more columns), right = larger (fewer columns).
                        Key.DirectionLeft  -> if (optionsFocusIndex == 0)
                            viewModel.setGameGridColumns((gameGridColumns + 1).coerceAtMost(maxGameCols))
                        Key.DirectionRight -> if (optionsFocusIndex == 0)
                            viewModel.setGameGridColumns((gameGridColumns - 1).coerceAtLeast(minGameCols))
                        GamepadA, Key.DirectionCenter, Key.Enter -> {
                            val sortIdx = optionsFocusIndex - 1
                            when {
                                sortIdx in gameSortOptions.indices ->
                                    viewModel.setGameSort(gameSortOptions[sortIdx])
                                optionsFocusIndex == GAME_OPTIONS_SCRAPE_ROW -> {
                                    showGameOptions = false
                                    state.selectedPlatform?.let { onScrapeSystem(it, false) }
                                }
                                optionsFocusIndex == GAME_OPTIONS_REPLACE_ROW -> {
                                    showGameOptions = false
                                    replaceArtworkFor = state.selectedPlatform
                                }
                            }
                        }
                        GamepadB, Key.Back, GamepadSelect -> showGameOptions = false
                        else -> {}
                    }
                    return@onKeyEvent true
                }

                // Directional input: ignore the OS's own auto-repeat while we already drive a
                // hold; on first press move once and start our own steady repeat.
                if (isDirection) {
                    if (emptyPage != null) return@onKeyEvent true // one button, nowhere to move
                    if (key == heldDirection) return@onKeyEvent true
                    val handled = moveDirection(key)
                    if (handled) startHold(key)
                    return@onKeyEvent handled
                }

                // ── Global shortcuts ──────────────────────────────────
                // Bumpers (LB/RB): at the top level they move between the top tabs;
                // inside a system they cycle systems (handled in the game-view block below).
                val inGameView = state.topTab == TopTab.GAMES && state.gameViewActive
                when (key) {
                    GamepadL1 -> if (!inGameView) { cycleTab(-1); return@onKeyEvent true }
                    GamepadR1 -> if (!inGameView) { cycleTab(+1); return@onKeyEvent true }
                    GamepadX -> {
                        if (event.nativeKeyEvent.repeatCount == 0) openSearch()
                        return@onKeyEvent true
                    }
                    GamepadStart -> {
                        if (isLocked) {
                            openUnlockDialog()
                        } else {
                            onSettingsClick()
                        }
                        return@onKeyEvent true
                    }
                }

                if (emptyPage != null && (key == GamepadA || key == Key.DirectionCenter || key == Key.Enter)) {
                    emptyPage.action?.let(::onEmptyPage)
                    return@onKeyEvent true
                }

                when (state.topTab) {
                    // ══ GAMES ════════════════════════════════════════
                    TopTab.GAMES -> if (!state.gameViewActive) {
                        when (key) {
                            GamepadB, Key.Back -> if (state.fanActive) {
                                viewModel.setFanActive(false); true
                            } else false
                            GamepadA, Key.DirectionCenter, Key.Enter -> {
                                if (dualScreen && state.fanActive) {
                                    state.fanGames.getOrNull(state.fanIndex)?.let { viewModel.launchGame(it.id) }
                                } else state.platforms.getOrNull(systemIndex(state.platforms))?.let {
                                    focusedSystem = it
                                    gridFocusIndex = 0
                                    viewModel.enterSystem(it)
                                }; true
                            }
                            else -> false
                        }
                    } else {
                        when (key) {
                            GamepadA, Key.DirectionCenter, Key.Enter -> {
                                val idx = if (state.layoutMode == LayoutMode.CAROUSEL) state.selectedGameIndex else gridFocusIndex
                                state.games.getOrNull(idx)?.let { onGameClick(it.id) }; true
                            }
                            // Bumpers (L1/R1) skip a full page of games — in grid, carousel, and
                            // list alike. Triggers (L2/R2) move between systems.
                            GamepadL1 -> { pageJumpGames(-1); true }
                            GamepadR1 -> { pageJumpGames(+1); true }
                            GamepadL2 -> { cyclePlatform(-1); true }
                            GamepadR2 -> { cyclePlatform(+1); true }
                            GamepadB, Key.Back -> { viewModel.exitToSystems(); true }
                            GamepadSelect -> {
                                optionsFocusIndex = 0
                                showGameOptions = true
                                true
                            }
                            else -> false
                        }
                    }

                    // ══ RECENTLY PLAYED ══════════════════════════════
                    TopTab.RECENTLY_PLAYED -> when (key) {
                        GamepadA, Key.DirectionCenter, Key.Enter -> {
                            state.recentlyPlayed.getOrNull(recentFocusIndex)?.let { onGameClick(it.id) }; true
                        }
                        else -> false
                    }

                    // ══ FAVORITES ════════════════════════════════════
                    TopTab.FAVORITES -> when (key) {
                        GamepadA, Key.DirectionCenter, Key.Enter -> {
                            state.favorites.getOrNull(favFocusIndex)?.let { onGameClick(it.id) }; true
                        }
                        else -> false
                    }

                    // ══ APPS ═════════════════════════════════════════
                    TopTab.APPS -> when (key) {
                        GamepadA, Key.DirectionCenter, Key.Enter -> {
                            appsState.apps.getOrNull(appFocusIndex)?.let { appsViewModel.launchApp(it.packageName) }; true
                        }
                        else -> false
                    }

                    // ══ RETROACHIEVEMENTS / FRIENDS ══════════════════
                    TopTab.RETROACHIEVEMENTS, TopTab.FRIENDS -> when (key) {
                        GamepadA, Key.DirectionCenter, Key.Enter -> {
                            val controls = if (state.topTab == TopTab.FRIENDS) friendsControls else achievementsControls
                            controls.primaryAction?.invoke()
                            true
                        }
                        else -> false
                    }
                }
            }
        HomeScreen(
            state = state,
            appsState = appsState,
            ui = ui,
            sizing = sizing,
            lockedModeState = lockedModeState,
            dualScreen = dualScreen,
            packageManagerHelper = appsViewModel.packageManagerHelper,
            actions = HomeActions(
                enterSystem = viewModel::enterSystem,
                exitToSystems = viewModel::exitToSystems,
                focusSystem = viewModel::focusSystem,
                onGameSelected = viewModel::onGameSelected,
                toggleMute = viewModel::toggleMute,
                selectTopTab = viewModel::selectTopTab,
                setGameGridColumns = viewModel::setGameGridColumns,
                setGameSort = viewModel::setGameSort,
                refreshApps = appsViewModel::refresh,
                launchApp = appsViewModel::launchApp,
                swapScreens = viewModel::swapScreens,
                onEmptyPage = ::onEmptyPage,
                openSettings = ::openSettingsPage,
            ),
            onGameClick = viewModel::launchGame,
            onGameLongClick = onGameClick,
            onSettingsClick = onSettingsClick,
            onScrapeSystem = onScrapeSystem,
            onOpenScrape = onOpenScrape,
            onEnterLockedMode = ::enterLockedMode,
            onUnlock = ::openUnlockDialog,
            emptyPage = emptyPage,
            popup = popup,
            searchState = searchState,
            onOpenSearch = ::openSearch,
            searchWindow = {
                GameSearchWindow(
                    state = searchState,
                    media = state.mediaForGames,
                    onQuery = { text -> search.update { it.withQuery(text) } },
                    onTyping = { search.update { it.typing() } },
                    onResults = ::showSearchResults,
                    onGame = { id -> search.update { it.at(id) }; onGameClick(id) },
                    onClose = search::close,
                )
            },
            popupConfirmFocused = popupConfirmFocused,
            modifier = controllerModifier,
        )

        HomeDialogs(
            ui = ui,
            onActivate = { scope.launch { lockedModeViewModel.activate() } },
            onUnlock = { pin ->
                scope.launch {
                    val result = lockedModeViewModel.unlock(pin)
                    unlockError = result.message()
                    if (result == PinResult.Success) showUnlock = false
                }
            },
        )
    }
}
