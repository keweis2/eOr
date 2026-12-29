package com.gamelaunch.frontend.ui.dualscreen

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.gamelaunch.frontend.ui.navigation.AppNavGraph
import com.gamelaunch.frontend.ui.navigation.isSettingsDestination
import com.gamelaunch.frontend.ui.navigation.Screen

/**
 * Entry point for the interactive panel of the dual-screen interface. Reuses the existing graph
 * until the dual-screen redesign introduces its own navigation and rendering.
 */
@Composable
fun DualScreenUi(
    navController: NavHostController,
    startDestination: String,
    artworkBus: ArtworkBus,
) {
    val coordinator = remember(artworkBus) { DualScreenCoordinator(artworkBus) }
    val preferences: DualScreenPreferences = hiltViewModel()
    val image by preferences.image.collectAsStateWithLifecycle()
    LaunchedEffect(coordinator, image) { coordinator.onImagePreference(image) }
    val session = LocalExternalAppSessionActive.current
    LaunchedEffect(coordinator, session) { coordinator.onExternalAppSession(session) }
    DisposableEffect(navController, coordinator) {
        val listener = NavController.OnDestinationChangedListener { _, destination, args ->
            coordinator.onDestination(destination.route,
                args?.takeIf { it.containsKey(Screen.GameDetail.ARG_GAME_ID) }
                    ?.getLong(Screen.GameDetail.ARG_GAME_ID),
                settingsActive = destination.isSettingsDestination)
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose {
            navController.removeOnDestinationChangedListener(listener)
            coordinator.dispose()
        }
    }
    CompositionLocalProvider(
        LocalSettingsHelp provides artworkBus::setSettingsHelp,
    ) {
        Box(Modifier.nestedScroll(remember(artworkBus) { MenuScrollObserver(artworkBus) })) {
            AppNavGraph(navController, startDestination, coordinator)
        }
    }
}

/** Tells the artwork screen that a list on the menu is moving, so its picture can hold still. */
private class MenuScrollObserver(private val artworkBus: ArtworkBus) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        artworkBus.lastMenuScrollMs = SystemClock.uptimeMillis()
        return Offset.Zero
    }
}

/**
 * Covers the menu while an external app runs on the other panel: the Now Playing panel for a
 * game, otherwise a plain dim.
 */
@Composable
internal fun DualScreenExternalAppOverlay(dimBottomScreen: Boolean, nowPlaying: NowPlayingGame? = null) {
    if (dimBottomScreen && nowPlaying != null) {
        NowPlayingPanel(nowPlaying)
        return
    }
    val dim by animateFloatAsState(
        targetValue = if (dimBottomScreen) 0.82f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "bottomScreenDim",
    )
    if (dim > 0f) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
    }
}
