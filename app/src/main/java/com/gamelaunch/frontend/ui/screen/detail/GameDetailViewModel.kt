package com.gamelaunch.frontend.ui.screen.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gamelaunch.frontend.data.audio.Haptics
import com.gamelaunch.frontend.data.audio.UiSound
import com.gamelaunch.frontend.data.audio.UiSounds
import com.gamelaunch.frontend.data.preferences.GameLaunchScreenStore
import com.gamelaunch.frontend.launcher.LaunchProblem
import com.gamelaunch.frontend.launcher.launchProblem
import com.gamelaunch.frontend.ui.component.platformDisplayName
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.launcher.LaunchScreen
import com.gamelaunch.frontend.domain.model.GameMedia
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.domain.repository.EmulatorRepository
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.MediaRepository
import com.gamelaunch.frontend.domain.repository.PlaytimeRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.domain.lockedmode.LockedModeRepository
import com.gamelaunch.frontend.domain.lockedmode.LockedModeState
import com.gamelaunch.frontend.domain.usecase.LaunchGameUseCase
import com.gamelaunch.frontend.domain.usecase.ImportEmbeddedArtworkUseCase
import kotlinx.coroutines.Dispatchers
import java.io.File
import com.gamelaunch.frontend.ui.navigation.Screen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One-time tip before the first launch of a catalog-added system that runs in RetroArch. */
data class CoreHint(val systemName: String, val coreName: String)

data class GameDetailUiState(
    val game: Game? = null,
    val media: GameMedia? = null,
    val shouldPlayVideo: Boolean = false,
    val videoMuted: Boolean = true,
    val isFavorite: Boolean = false,
    /** Goes up each time the game is made a favorite here, so Otto can cheer. */
    val favoriteCheers: Int = 0,
    val launchProblem: LaunchProblem? = null,
    val coreHint: CoreHint? = null,
    /** Total recorded play time (ms) and the last 7 days, oldest first. */
    val playtimeMs: Long = 0,
    val playtimeLast7Days: List<Long> = emptyList(),
    val isLoading: Boolean = true,
    val removed: Boolean = false,
    val lockedModeState: LockedModeState? = null,
    val isSavingLockedModeAvailability: Boolean = false,
    val availabilityFeedback: String? = null,
    val unavailableWhileLocked: Boolean = false,
    /** Dual-screen: this game's own launch panel; null follows the global setting. */
    val launchScreen: LaunchScreen? = null
)

@HiltViewModel
class GameDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val gameRepository: GameRepository,
    private val mediaRepository: MediaRepository,
    private val settingsRepository: SettingsRepository,
    private val launchGameUseCase: LaunchGameUseCase,
    private val emulatorRepository: EmulatorRepository,
    private val playtimeRepository: PlaytimeRepository,
    private val importEmbeddedArtwork: ImportEmbeddedArtworkUseCase,
    private val lockedModeRepository: LockedModeRepository,
    private val gameLaunchScreens: GameLaunchScreenStore,
    private val haptics: Haptics,
    private val sounds: UiSounds,
) : ViewModel() {

    private val gameId: Long = checkNotNull(savedStateHandle[Screen.GameDetail.ARG_GAME_ID])

    private val _uiState = MutableStateFlow(GameDetailUiState())
    val uiState: StateFlow<GameDetailUiState> = _uiState

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val lockState = lockedModeRepository.state.first()
            val game = gameRepository.getGameById(gameId)
            if (lockState == LockedModeState.LOCKED && game?.isAvailableInLockedMode != true) {
                _uiState.update { it.copy(isLoading = false, lockedModeState = lockState, unavailableWhileLocked = true) }
                return@launch
            }
            val media = mediaRepository.getMediaForGame(gameId)
            _uiState.update {
                it.copy(
                    game = game,
                    media = media,
                    isFavorite = game?.isFavorite ?: false,
                    isLoading = false,
                    lockedModeState = lockState
                )
            }
            // Covers already present before this feature must still get their device-rendered banner.
            if (game?.platformId == "3ds") {
                viewModelScope.launch(Dispatchers.IO) {
                    importEmbeddedArtwork(game, File(game.romPath))
                }
            }
            // Auto-play video after a brief delay
            delay(1500)
            _uiState.update { it.copy(shouldPlayVideo = true) }
        }
        viewModelScope.launch {
            mediaRepository.observeMediaForGame(gameId).collect { media ->
                _uiState.update { if (it.unavailableWhileLocked) it else it.copy(media = media) }
            }
        }
        // Live, so the total updates as soon as a session closes on returning to this screen.
        viewModelScope.launch {
            playtimeRepository.totalPlaytime(gameId).collect { ms ->
                _uiState.update { it.copy(playtimeMs = ms) }
            }
        }
        viewModelScope.launch {
            playtimeRepository.dailyPlaytime(gameId).collect { days ->
                _uiState.update { it.copy(playtimeLast7Days = days) }
            }
        }
        viewModelScope.launch {
            gameLaunchScreens.observe(gameId).collect { screen ->
                _uiState.update { it.copy(launchScreen = screen) }
            }
        }
        viewModelScope.launch {
            settingsRepository.videoMuted.collect { muted ->
                _uiState.update { it.copy(videoMuted = muted) }
            }
        }
        viewModelScope.launch {
            lockedModeRepository.state.collect { lockState ->
                _uiState.update { state ->
                    if (lockState == LockedModeState.LOCKED && state.game?.isAvailableInLockedMode == false) {
                        state.copy(
                            game = null,
                            media = null,
                            shouldPlayVideo = false,
                            lockedModeState = lockState,
                            unavailableWhileLocked = true
                        )
                    } else state.copy(lockedModeState = lockState)
                }
            }
        }
    }

    fun launchGame() {
        val game = _uiState.value.game ?: return
        viewModelScope.launch {
            val hint = coreHintFor(game)
            if (hint != null) {
                _uiState.update { it.copy(coreHint = hint) }
            } else {
                launchNow(game)
            }
        }
    }

    /** "Launch" on the core tip: remember it was shown for this system, then launch. */
    fun confirmCoreHint() {
        val game = _uiState.value.game ?: return
        _uiState.update { it.copy(coreHint = null) }
        viewModelScope.launch {
            settingsRepository.markCoreHintShown(game.platformId)
            launchNow(game)
        }
    }

    fun dismissCoreHint() = _uiState.update { it.copy(coreHint = null) }

    private suspend fun launchNow(game: Game) {
        launchGameUseCase(game).onFailure { e ->
            _uiState.update { it.copy(launchProblem = launchProblem(game, e, platformDisplayName(game.platformId))) }
        }
    }

    /**
     * Systems added by the downloaded catalog mostly need RetroArch cores that handheld builds
     * don't ship, and RetroArch shows a silent black screen when the core is missing. eOr can't
     * see RetroArch's private cores folder, so the best it can do is name the core up front —
     * once per system.
     */
    private suspend fun coreHintFor(game: Game): CoreHint? {
        if (game.platformId in PlatformDefinitions.BUILT_IN_CATALOG.byId) return null
        val platform = PlatformDefinitions.byId[game.platformId] ?: return null
        if (game.platformId in settingsRepository.coreHintShownPlatforms.first()) return null
        val mapping = emulatorRepository.getMappingForPlatform(game.platformId)
        val core = if (mapping != null) {
            mapping.retroArchCore.takeIf { mapping.isRetroArch }
        } else {
            platform.defaultCoreForRetroArch
        } ?: return null
        return CoreHint(platform.displayName, core.removeSuffix(".so").removeSuffix("_libretro"))
    }

    fun toggleFavorite() {
        val game = _uiState.value.game ?: return
        viewModelScope.launch {
            // From the screen's state: [game] is the copy loaded on opening and does not follow changes.
            val newValue = !_uiState.value.isFavorite
            haptics.favorite(added = newValue)
            sounds.play(if (newValue) UiSound.FAVORITE else UiSound.BACK)
            gameRepository.setFavorite(game.id, newValue)
            _uiState.update {
                it.copy(isFavorite = newValue, favoriteCheers = it.favoriteCheers + if (newValue) 1 else 0)
            }
        }
    }

    /** This game's launch panel; null follows the global dual-screen setting. */
    fun setLaunchScreen(screen: LaunchScreen?) {
        viewModelScope.launch { gameLaunchScreens.set(gameId, screen) }
    }

    fun toggleLockedModeAvailability() {
        val state = _uiState.value
        val game = state.game ?: return
        if (state.lockedModeState != LockedModeState.READY || state.isSavingLockedModeAvailability) return
        val available = !game.isAvailableInLockedMode
        _uiState.update {
            it.copy(
                game = game.copy(isAvailableInLockedMode = available),
                isSavingLockedModeAvailability = true,
                availabilityFeedback = null
            )
        }
        viewModelScope.launch {
            runCatching { gameRepository.setAvailableInLockedMode(game.id, available) }
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSavingLockedModeAvailability = false,
                            availabilityFeedback = if (available) "Available in Locked Mode" else "Hidden in Locked Mode"
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            game = game,
                            isSavingLockedModeAvailability = false,
                            availabilityFeedback = error.message ?: "Couldn't update Locked Mode availability"
                        )
                    }
                }
        }
    }

    /**
     * Remove this game from the library and remember its path so a rescan won't re-add it.
     * Works for both ROM games and Android-category games (whose path is "package:<pkg>").
     */
    fun removeFromLibrary() {
        val game = _uiState.value.game ?: return
        viewModelScope.launch {
            if (lockedModeRepository.isLocked()) return@launch
            settingsRepository.addExcludedPath(game.romPath)
            gameRepository.deleteGame(game.id)
            _uiState.update { it.copy(removed = true) }
        }
    }

    fun toggleMute() {
        viewModelScope.launch {
            val newMuted = !_uiState.value.videoMuted
            settingsRepository.setVideoMuted(newMuted)
            _uiState.update { it.copy(videoMuted = newMuted) }
        }
    }

    fun dismissError() = _uiState.update { it.copy(launchProblem = null) }
}
