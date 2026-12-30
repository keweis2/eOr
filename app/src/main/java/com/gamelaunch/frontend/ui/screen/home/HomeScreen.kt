package com.gamelaunch.frontend.ui.screen.home

import com.gamelaunch.frontend.ui.component.SoftIconButton
import com.gamelaunch.frontend.ui.component.SoftIconButtonGap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowRightAlt
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.gamelaunch.frontend.ui.component.ButtonHintRow
import com.gamelaunch.frontend.ui.component.PagePopup
import com.gamelaunch.frontend.ui.component.PagePopupCard
import com.gamelaunch.frontend.ui.component.PopupButtonHints
import com.gamelaunch.frontend.ui.component.TopEdgeGap
import com.gamelaunch.frontend.ui.component.topCutoutPadding
import com.gamelaunch.frontend.ui.component.DeviceStatusIcons
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamelaunch.frontend.R
import com.gamelaunch.frontend.domain.lockedmode.LockedModeState
import com.gamelaunch.frontend.ui.component.platformDisplayName
import com.gamelaunch.frontend.ui.screen.search.SearchUiState
import com.gamelaunch.frontend.ui.theme.AmbientBackground
import com.gamelaunch.frontend.ui.theme.BrandBlue
import com.gamelaunch.frontend.ui.theme.IceWhite
import com.gamelaunch.frontend.ui.theme.LightBg
import com.gamelaunch.frontend.ui.theme.LocalDarkMode
import com.gamelaunch.frontend.ui.theme.NavyBg
import com.gamelaunch.frontend.ui.theme.SteelGray
import com.gamelaunch.frontend.ui.theme.TileSub
import com.gamelaunch.frontend.ui.theme.TileText
import com.gamelaunch.frontend.ui.theme.tabSoftColors
import com.gamelaunch.frontend.ui.theme.LayoutMode

/** Home rendering shared by single-screen and dual-screen devices. */
@Composable
internal fun HomeScreen(
    state: HomeUiState,
    appsState: AppsUiState,
    ui: HomeScreenState,
    sizing: HomeLayoutSizing,
    lockedModeState: LockedModeState?,
    dualScreen: Boolean,
    packageManagerHelper: com.gamelaunch.frontend.launcher.PackageManagerHelper,
    actions: HomeActions,
    onGameClick: (Long) -> Unit,
    onGameLongClick: (Long) -> Unit,
    onSettingsClick: () -> Unit,
    onScrapeSystem: (platformId: String, replace: Boolean) -> Unit,
    onOpenScrape: () -> Unit = {},
    onEnterLockedMode: () -> Unit,
    onUnlock: () -> Unit,
    emptyPage: HomeEmptyPage? = null,
    popup: PagePopup? = null,
    popupConfirmFocused: Boolean = true,
    searchState: SearchUiState = SearchUiState(),
    onOpenSearch: () -> Unit = {},
    searchWindow: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) = with(ui) {
    val isLocked = lockedModeState == LockedModeState.LOCKED
    val inSystem = state.topTab == TopTab.GAMES && state.gameViewActive
    val showAppsTab = appsState.isLoading || appsState.apps.isNotEmpty()
    val gameGridColumns = sizing.gameGridColumns
    // Square handhelds: the in-system header can't fit the game's name and the status icons too.
    val narrow = LocalConfiguration.current.screenWidthDp < 600
    val tight = LocalConfiguration.current.screenWidthDp < 420 && state.showStatusIcons && !inSystem
    val minGameCols = sizing.minGameCols
    val maxGameCols = sizing.maxGameCols
    val darkMode      = LocalDarkMode.current
    val textPrimary   = if (darkMode) IceWhite else TileText
    val textSecondary = if (darkMode) SteelGray else TileSub
    val bgColor       = if (darkMode) NavyBg else LightBg

    val patternSubdued = state.topTab != TopTab.GAMES || state.gameViewActive
    val softColors = tabSoftColors(patternSubdued)

    val tabBar: @Composable (Modifier) -> Unit = { tabModifier ->
        HomeTabBar(
            tabs = visibleHomeTabs(state, showAppsTab),
            selected = state.topTab,
            colors = softColors,
            onSelect = { tab ->
                actions.selectTopTab(tab)
                if (tab == TopTab.APPS) actions.refreshApps()
            },
            modifier = tabModifier,
            inline = dualScreen,
        )
    }

    Scaffold(containerColor = bgColor) { _ ->
        Box(modifier = modifier) {
            AmbientBackground(
                Modifier.fillMaxSize(),
                // Keep the background crisp only on the main Games tab (console selection); blur &
                // fade it on every other view — game selection, Recent, Apps, RetroAchievements.
                patternSubdued = patternSubdued
            ) {
                Column(Modifier.fillMaxSize()) {

                    // ── Header + mode tabs ─────────────────────────────────
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .topCutoutPadding()
                                .padding(
                                    start = 16.dp, end = 16.dp,
                                    // With the tabs in this row, their 48dp touch area already leaves 4dp above the 40dp buttons.
                                    top = if (dualScreen && !inSystem) TopEdgeGap - 4.dp else TopEdgeGap,
                                    // Inside a system there's no tab bar under the header, so give the
                                    // settings button / breadcrumb more breathing room above the grid.
                                    bottom = if (inSystem) 16.dp else if (dualScreen) 8.dp else 10.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Touch-first back affordance: inside a system the only way back to the
                            // console list was the controller's B button. Mirror the detail screen's
                            // top-left back button so touch users can leave a system too.
                            if (state.topTab == TopTab.GAMES && state.gameViewActive) {
                                SoftIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", { actions.exitToSystems() }, colors = softColors)
                                Spacer(Modifier.width(16.dp))
                            }
                            if (!dualScreen) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_donkey_silhouette),
                                    contentDescription = null,
                                    tint = BrandBlue,
                                    modifier = Modifier.size(26.dp).padding(end = 6.dp)
                                )
                                // The smallest screens need this room for the status icons and buttons.
                                if (!tight) {
                                    Text("e",  fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = BrandBlue, letterSpacing = 2.sp)
                                    Text("Or", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = textPrimary, letterSpacing = 2.sp)
                                }
                            }

                            // With two screens the top one has the logo and status icons, which leaves room here.
                            if (dualScreen && !inSystem) tabBar(Modifier.weight(1f))

                            // Launch auto-scan found new ROMs and is adding them — small live indicator.
                            // Shown only on the system grid / non-game views so it never crowds the
                            // in-system breadcrumb.
                            val showScan = state.isScanningLibrary && !inSystem
                            if (showScan) {
                                Spacer(Modifier.width(12.dp))
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = BrandBlue
                                )
                                if (!narrow) Spacer(Modifier.width(6.dp))
                                if (!narrow) Text(
                                    "Scanning for new games…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textSecondary,
                                    maxLines = 1
                                )
                            }

                            // Artwork on its way in the background. Inside a system it is at the
                            // other end of the row, past the breadcrumb.
                            val artwork = state.artworkProgress
                            if (artwork != null && !showScan && !inSystem) {
                                // With two screens the tabs share this row and need most of it.
                                val roomy = LocalConfiguration.current.screenWidthDp >= 800
                                val artworkLabel = when {
                                    dualScreen && !roomy -> artwork.shortText
                                    narrow -> null
                                    else -> artwork.text
                                }
                                ArtworkProgressIndicator(artwork, onOpenScrape.takeUnless { isLocked }, textSecondary, artworkLabel)
                            }

                            // Inside a system, breadcrumb: eOr · <Console> → <hovered game>
                            if (state.topTab == TopTab.GAMES && state.gameViewActive) {
                                state.selectedPlatform?.let { pid ->
                                    Text(
                                        if (dualScreen) platformDisplayName(pid) else "  ·  " + platformDisplayName(pid),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textPrimary.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        // Narrow screens have no room for the game's name, so the
                                        // system's name takes the space and shortens if it must.
                                        modifier = if (narrow) Modifier.weight(1f) else Modifier
                                    )
                                }
                                val idx = if (state.layoutMode == LayoutMode.CAROUSEL) state.selectedGameIndex else gridFocusIndex
                                val hoveredGame = state.games.getOrNull(idx)
                                if (hoveredGame != null && !dualScreen && !narrow) {
                                    // Arrow as a vector Icon rather than a "→" glyph in the title text:
                                    // the Row centres it vertically, whereas the glyph sat low on the
                                    // text baseline and looked like it was resting on the bottom.
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowRightAlt,
                                        contentDescription = null,
                                        tint = BrandBlue,
                                        modifier = Modifier.padding(horizontal = 6.dp).size(22.dp)
                                    )
                                    Text(
                                        hoveredGame.title,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = BrandBlue,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else if (!narrow) {
                                    Spacer(Modifier.weight(1f))
                                }
                            } else if (dualScreen) {
                                Spacer(Modifier.width(SoftIconButtonGap))
                            } else {
                                Spacer(Modifier.weight(1f))
                            }

                            if (artwork != null && inSystem) {
                                ArtworkProgressIndicator(artwork, onOpenScrape.takeUnless { isLocked }, textSecondary, label = null)
                                Spacer(Modifier.width(SoftIconButtonGap))
                            }
                            if (state.showStatusIcons && !dualScreen && !(narrow && state.topTab == TopTab.GAMES && state.gameViewActive)) {
                                DeviceStatusIcons(tint = textPrimary, modifier = Modifier.padding(end = if (tight) 10.dp else 20.dp))
                            }
                            if (dualScreen && !isLocked) {
                                SoftIconButton(Icons.Default.SwapVert, "Swap screens", actions.swapScreens, colors = softColors)
                                Spacer(Modifier.size(SoftIconButtonGap))
                            }
                            SoftIconButton(Icons.Default.Search, "Search", onOpenSearch, colors = softColors)
                            Spacer(Modifier.size(SoftIconButtonGap))
                            if (lockedModeState == LockedModeState.READY) {
                                SoftIconButton(Icons.Default.LockOpen, "Lock eOr", onEnterLockedMode, colors = softColors)
                                Spacer(Modifier.size(SoftIconButtonGap))
                            }
                            if (isLocked) {
                                SoftIconButton(Icons.Default.Lock, "Unlock eOr", onUnlock, colors = softColors)
                            } else if (lockedModeState != null) {
                                SoftIconButton(Icons.Default.Settings, "Settings", onSettingsClick, colors = softColors)
                            }
                        }

                        // Under the header on a single screen. With two screens they are in it.
                        if (!inSystem && !dualScreen) tabBar(Modifier)
                    }

                    // ── Content ────────────────────────────────────────────
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        HomeTabContent(
                            state = state,
                            appsState = appsState,
                            ui = ui,
                            sizing = sizing,
                            isLocked = isLocked,
                            dualScreen = dualScreen,
                            packageManagerHelper = packageManagerHelper,
                            actions = actions,
                            onGameClick = onGameClick,
                            onGameLongClick = onGameLongClick,
                            emptyPage = emptyPage,
                        )
                    }

                    ButtonHintRow(
                        if (popup != null) PopupButtonHints else if (searchState.open) emptyList() else homeButtonHints(
                            state = state,
                            dualScreen = dualScreen,
                            isLocked = isLocked,
                            hasApps = appsState.apps.isNotEmpty(),
                            pageAction = when (state.topTab) {
                                TopTab.FRIENDS -> friendsControls.primaryLabel
                                TopTab.RETROACHIEVEMENTS -> achievementsControls.primaryLabel
                                else -> emptyPage?.buttonLabel
                            },
                        )
                    )
                }
            }

            if (searchState.open) searchWindow()

            popup?.let { PagePopupCard(it, popupConfirmFocused) }

            if (showGameOptions) {
                GameViewOptions(
                    sort         = state.gameSort,
                    columns      = gameGridColumns,
                    minColumns   = minGameCols,
                    maxColumns   = maxGameCols,
                    focusIndex   = optionsFocusIndex,
                    onSetColumns = actions.setGameGridColumns,
                    onPickSort   = actions.setGameSort,
                    onScrapeArtwork = {
                        showGameOptions = false
                        state.selectedPlatform?.let { onScrapeSystem(it, false) }
                    },
                    onReplaceArtwork = {
                        showGameOptions = false
                        replaceArtworkFor = state.selectedPlatform
                    },
                    onClose      = { showGameOptions = false }
                )
            }
        }
    }
}
