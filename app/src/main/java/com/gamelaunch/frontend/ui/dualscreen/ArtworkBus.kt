package com.gamelaunch.frontend.ui.dualscreen

import com.gamelaunch.frontend.BuildConfig
import com.gamelaunch.frontend.domain.model.GameMedia
import com.gamelaunch.frontend.ui.theme.EorTheme
import com.gamelaunch.frontend.ui.theme.EorThemes
import com.gamelaunch.frontend.ui.screen.detail.ArtWash
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** What the artwork (top) screen is currently showing. */
enum class ArtworkMode {
    /** No game context yet (onboarding, splash, non-Games tab) — show branding or a section icon. */
    IDLE,
    /** Browsing the system grid — show the focused system's preview art. */
    SYSTEM_GRID,
    /** Inside a system — show the selected game's screenshot / video / box art. */
    GAME
}

/**
 * Which home-screen section the bottom screen is on when there's no game art to show (ArtworkMode
 * .IDLE). The top panel mirrors it with the matching tab icon — the same way the Settings area shows
 * a gear — so a dual-screen user always sees what they're browsing on the top panel. [BRANDING] is
 * the neutral fallback (onboarding, splash, the Games tab before any system is focused).
 */
enum class TopScreenSection {
    BRANDING, FAVORITES, RECENTLY_PLAYED, APPS, RETROACHIEVEMENTS, FRIENDS
}

/** Touch commands carry their system so delayed gestures cannot affect another library. */
enum class FanAction { SELECT, LAUNCH, DETAILS }

data class FanTouchAction(val platformId: String, val index: Int, val action: FanAction = FanAction.SELECT)

/** Immutable snapshot the [ArtworkPresentation] renders on the second screen. */
data class ArtworkUiState(
    val gameId: Long? = null,
    val mode: ArtworkMode = ArtworkMode.IDLE,
    val media: GameMedia? = null,
    val shouldPlayVideo: Boolean = false,
    val videoMuted: Boolean = true,
    val fanActive: Boolean = false,
    val fanIndex: Int = 0,
    val fanTitle: String? = null,
    val systemPreviewArt: List<String> = emptyList(),
    /** The focused system id in SYSTEM_GRID mode, so the preview fan uses the right box aspect. */
    val focusedPlatformId: String? = null,
    val title: String? = null,
    /** Which media the top panel renders in GAME mode (marquee / screenshot / miximage). */
    val topImageType: TopScreenImage = TopScreenImage.MARQUEE,
    /** In IDLE mode, which non-game home section is active, so the top panel shows its icon. */
    val idleSection: TopScreenSection = TopScreenSection.BRANDING,
    /** The colors of the open game's page, shown behind the picture; null everywhere else. */
    val wash: ArtWash? = null,
)

/**
 * A process-wide hand-off channel from the interactive UI (bottom screen) to the artwork
 * [ArtworkPresentation] (top screen). DualScreenCoordinator is the sole selection publisher;
 * theme forwarding remains independent.
 */
@Singleton
class ArtworkBus @Inject constructor() {
    private val _fanActions = MutableSharedFlow<FanTouchAction>(extraBufferCapacity = 16)
    val fanActions = _fanActions.asSharedFlow()

    fun touchFan(action: FanTouchAction) {
        if (_state.value.mode == ArtworkMode.SYSTEM_GRID && !_settingsActive.value &&
            _state.value.focusedPlatformId == action.platformId) _fanActions.tryEmit(action)
    }

    private val _state = MutableStateFlow(ArtworkUiState())
    val state: StateFlow<ArtworkUiState> = _state.asStateFlow()

    // Light/dark is tracked separately from [state] because it's driven by the Activity's own
    // settings collector (which stays alive while the user is in Settings toggling the theme),
    // not by the HomeViewModel selection stream that fills [state]. The artwork Presentation reads
    // both so the top-screen gradient re-themes live without tearing down the Presentation.
    private val _darkMode = MutableStateFlow(false)
    val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()

    // Accent theme id, mirrored to the top panel the same way as [darkMode].
    private val _theme = MutableStateFlow(EorThemes.Default)
    val theme: StateFlow<EorTheme> = _theme.asStateFlow()

    // True while the user is in the Settings area. Driven by the Activity's nav observer (not the
    // HomeViewModel selection stream), so the top panel can explain the settings instead of showing the last game art.
    private val _settingsActive = MutableStateFlow(false)
    val settingsActive: StateFlow<Boolean> = _settingsActive.asStateFlow()

    // What the settings page on the menu screen has highlighted; explained on the artwork screen.
    private val _settingsHelp = MutableStateFlow(SettingsHelp())
    val settingsHelp: StateFlow<SettingsHelp> = _settingsHelp.asStateFlow()

    fun setSettingsHelp(help: SettingsHelp) { _settingsHelp.value = help }

    // The user turned the artwork panel off: draw it black.
    private val _screenBlank = MutableStateFlow(false)
    val screenBlank: StateFlow<Boolean> = _screenBlank.asStateFlow()

    fun setScreenBlank(blank: Boolean) { _screenBlank.value = blank }

    // A game is running on the menu panel: the artwork panel shows its Now Playing view.
    private val _nowPlaying = MutableStateFlow<NowPlayingGame?>(null)
    val nowPlaying: StateFlow<NowPlayingGame?> = _nowPlaying.asStateFlow()

    fun setNowPlaying(game: NowPlayingGame?) { _nowPlaying.value = game }

    private val _showStatusIcons = MutableStateFlow(true)
    val showStatusIcons: StateFlow<Boolean> = _showStatusIcons.asStateFlow()

    fun setShowStatusIcons(show: Boolean) { _showStatusIcons.value = show }

    // True in the lite build and with "Reduce effects" on: the picture keeps still.
    private val _reduceMotion = MutableStateFlow(BuildConfig.LOW_POWER)
    val reduceMotion: StateFlow<Boolean> = _reduceMotion.asStateFlow()

    fun setReduceMotion(reduce: Boolean) { _reduceMotion.value = reduce }

    /** When the menu last scrolled by touch, in uptime milliseconds. Not a flow: nothing redraws for it. */
    @Volatile var lastMenuScrollMs = 0L

    fun publish(state: ArtworkUiState) {
        _state.value = state
    }

    fun setDarkMode(dark: Boolean) {
        _darkMode.value = dark
    }

    fun setTheme(theme: EorTheme) {
        _theme.value = theme
    }

    fun setSettingsActive(active: Boolean) {
        _settingsActive.value = active
        if (!active) _settingsHelp.value = SettingsHelp()
    }
}
