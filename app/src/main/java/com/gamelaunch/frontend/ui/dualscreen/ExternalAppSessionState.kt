package com.gamelaunch.frontend.ui.dualscreen

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tracks whether an external app was just launched onto the top (artwork) panel of a dual-screen device.
 *
 * On these handhelds eOr stays resumed on the bottom while the external app runs on the top (Android
 * multi-resume), so the artwork Presentation isn't torn down by the normal onStop path and would sit
 * *over* the external app. [MainActivity] observes this to suspend the artwork while an external app is on top and
 * restore it when [ExternalAppReturnActivity] observes the external app leaving the top display.
 */
@Singleton
class ExternalAppSessionState @Inject constructor() {
    /** Keep the top screen up when an app opened from the Apps tab covers the menu. */
    var keepArtworkOnTop: Boolean = false

    private val _launchedOnTop = MutableStateFlow(false)
    val launchedOnTop: StateFlow<Boolean> = _launchedOnTop.asStateFlow()

    private val _dimBottomScreen = MutableStateFlow(false)
    val dimBottomScreen: StateFlow<Boolean> = _dimBottomScreen.asStateFlow()

    private val _nowPlaying = MutableStateFlow<NowPlayingGame?>(null)
    /** The game running on the other panel, shown by the menu screen's Now Playing panel. */
    val nowPlaying: StateFlow<NowPlayingGame?> = _nowPlaying.asStateFlow()

    private val _nowPlayingOnBottom = MutableStateFlow<NowPlayingGame?>(null)
    /**
     * A game launched onto the menu panel. The artwork panel stays up and shows Now Playing;
     * set before the game covers the menu, since MainActivity.onStop reads it.
     */
    val nowPlayingOnBottom: StateFlow<NowPlayingGame?> = _nowPlayingOnBottom.asStateFlow()

    fun setNowPlayingOnBottom(game: NowPlayingGame?) { _nowPlayingOnBottom.value = game }

    /** An external app was placed on the top panel — hide the artwork so the app is visible. */
    fun begin(dimBottomScreen: Boolean = false, nowPlaying: NowPlayingGame? = null) {
        _dimBottomScreen.value = dimBottomScreen
        _nowPlaying.value = nowPlaying
        _launchedOnTop.value = true
    }

    /** The external app session ended (user returned to eOr) — restore the artwork screen. */
    fun end() {
        // The same app may be moving to the bottom panel. Its launch must keep the top
        // screen up even though the top session ends; MainActivity clears this on return.
        _launchedOnTop.value = false
        _dimBottomScreen.value = false
        _nowPlaying.value = null
    }
}

/** A game launched onto the other panel, and when it started (for the live session timer). */
data class NowPlayingGame(
    val gameId: Long,
    val title: String,
    val platformId: String,
    /** "package:<pkg>" for Android games, so the panel can fall back to the app icon. */
    val romPath: String,
    val startedAtMs: Long,
)

/**
 * True while an external app is running on the top panel. Read by the bottom-screen UI (e.g. the game-detail
 * preview video) to pause playback while the external app is up. Provided at the root by AppUi.
 */
val LocalExternalAppSessionActive = staticCompositionLocalOf { false }
