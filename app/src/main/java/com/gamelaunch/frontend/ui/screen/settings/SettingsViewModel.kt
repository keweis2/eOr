package com.gamelaunch.frontend.ui.screen.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gamelaunch.frontend.data.db.dao.LaunchBoxDao
import com.gamelaunch.frontend.data.network.SteamGridDbScraper
import com.gamelaunch.frontend.data.theme.CustomThemeRepository
import com.gamelaunch.frontend.data.theme.GalleryTheme
import com.gamelaunch.frontend.data.theme.ThemeGalleryRepository
import com.gamelaunch.frontend.domain.model.EmulatorUpdate
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.ScraperConfig
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.domain.platform.SystemSort
import com.gamelaunch.frontend.domain.repository.EmulatorRepository
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.ObtainiumPackRepository
import com.gamelaunch.frontend.domain.repository.RetroAchievementsRepository
import com.gamelaunch.frontend.domain.repository.ScraperRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.domain.usecase.CheckEmulatorUpdatesUseCase
import com.gamelaunch.frontend.domain.usecase.EsdeImportStatus
import com.gamelaunch.frontend.domain.usecase.ImportEsdeMediaUseCase
import com.gamelaunch.frontend.domain.usecase.LbSyncStatus
import com.gamelaunch.frontend.domain.usecase.ScanAndroidGamesUseCase
import com.gamelaunch.frontend.domain.usecase.ScanSteamLibraryUseCase
import com.gamelaunch.frontend.domain.usecase.SyncLaunchBoxUseCase
import com.gamelaunch.frontend.launcher.ObtainiumLauncher
import com.gamelaunch.frontend.ui.theme.EorTheme
import com.gamelaunch.frontend.ui.theme.LayoutMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How signing in to a service went. */
enum class SignInStatus { SIGNED_IN, SIGNED_OUT, REFUSED, UNREACHABLE }

data class SettingsUiState(
    val androidScanResult: String? = null,
    val romRootPath: String = "",
    val steamLibraryPath: String = "",
    val steamScanResult: String? = null,
    val steamScanning: Boolean = false,
    val ssId: String = "",
    val ssPassword: String = "",
    val raUsername: String = "",
    val raPassword: String = "",
    val raApiKey: String = "",
    val raLoggingIn: Boolean = false,
    val raLoginResult: String? = null,   // success or error message to surface
    val raLoggedIn: Boolean = false,     // a token is stored
    val layoutMode: LayoutMode = LayoutMode.GRID,
    val masterGridColumns: Int = 0,      // default game-grid size for all systems (0 = auto-fit)
    val scrapeMetadata: Boolean = true,
    val scrapeBoxArt: Boolean = true,
    val scrapeScreenshots: Boolean = true,
    val scrapeWheelLogos: Boolean = true,
    val scrapeVideos: Boolean = true,
    val preferredRegion: String = "us",
    val credentialValidating: Boolean = false,
    val credentialStatus: SignInStatus? = null,
    /** The stored ScreenScraper name, unlike [ssId], which follows what is being typed. */
    val ssSavedId: String = "",
    val sgdbApiKey: String = "",
    val sgdbSaved: Boolean = false,
    val sgdbValidating: Boolean = false,
    /** Result of the last SteamGridDB key check, as shown to the user; null = not checked. */
    val sgdbStatus: SgdbKeyStatus? = null,
    val videoDelayMs: Long = 1500L,
    val videoMuted: Boolean = true,
    val emulatorDetecting: Boolean = false,
    val emulatorDetectResult: String? = null,
    // Obtainium emulator-update tracking (surfaced in the Emulators section)
    val obtainiumInstalled: Boolean = false,
    val isCheckingUpdates: Boolean = false,
    val emulatorUpdates: List<EmulatorUpdate> = emptyList(),
    val emulatorUpdateNotifications: Boolean = true,
    val lbSyncStatus: LbSyncStatus? = null,
    val lbGameCount: Int = 0,
    val mediaFolderPath: String = "",
    val mediaStoragePath: String = "",
    val esdeImportStatus: EsdeImportStatus? = null,
    val showRecentlyPlayed: Boolean = true,
    val showAllTitles: Boolean = false,
    val showFavorites: Boolean = true,
    val showRetroAchievements: Boolean = true,
    val showStatusIcons: Boolean = true,
    val showWelcomeBack: Boolean = true,
    val vibration: Boolean = true,
    val menuSounds: Boolean = true,
    val prefer3dBoxes: Boolean = false,
    val topScreenImage: com.gamelaunch.frontend.ui.dualscreen.TopScreenImage =
        com.gamelaunch.frontend.ui.dualscreen.TopScreenImage.MARQUEE,
    val friendsEnabled: Boolean = false,
    val darkMode: Boolean = false,
    val themeId: String = "",
    /** Themes the user imported, shown after the built-ins. */
    val customThemes: List<EorTheme> = emptyList(),
    /** Result of the last theme import / export / delete, shown under the theme tools. */
    val themeMessage: String? = null,
    /** Online theme gallery (Appearance → Get more themes). */
    val galleryLoading: Boolean = false,
    val galleryThemes: List<GalleryTheme> = emptyList(),
    val galleryError: String? = null,
    /** Gallery theme currently downloading, by gallery id. */
    val galleryInstalling: String? = null,
    val dualScreenEnabled: Boolean = true,
    val dualScreenSwap: Boolean = false,
    val gameLaunchOnTop: Boolean = true,
    val topScreenBlank: Boolean = false,
    val performanceMode: Boolean = false,
    val cardColorScheme: com.gamelaunch.frontend.ui.theme.CardColorScheme =
        com.gamelaunch.frontend.ui.theme.CardColorScheme.RAINBOW,
    val cardMonoColor: Int = 0xFF3E7BFF.toInt(),
    val systemSort: List<SystemSort> = emptyList(),
    // Systems currently in the library (platform ids) and which of them the user has hidden,
    // for the "Hide Systems" settings section.
    val libraryPlatforms: List<String> = emptyList(),
    val gameCount: Int = 0,
    val emulatorsInstalled: Int = 0,
    val hiddenPlatforms: Set<String> = emptySet(),
    val showAndroidGameSelection: Boolean = false,
    val installedApps: List<com.gamelaunch.frontend.domain.model.InstalledApp> = emptyList(),
    val checkedPackages: Set<String> = emptySet(),
    val androidGamesManual: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val scraperRepository: ScraperRepository,
    private val emulatorRepository: EmulatorRepository,
    private val syncLaunchBoxUseCase: SyncLaunchBoxUseCase,
    private val importEsdeMediaUseCase: ImportEsdeMediaUseCase,
    private val scanAndroidGamesUseCase: ScanAndroidGamesUseCase,
    private val scanSteamLibraryUseCase: ScanSteamLibraryUseCase,
    private val raRepository: RetroAchievementsRepository,
    private val gameRepository: GameRepository,
    private val friendRepository: com.gamelaunch.frontend.domain.repository.FriendRepository,
    private val launchBoxDao: LaunchBoxDao,
    private val obtainiumPackRepository: ObtainiumPackRepository,
    private val checkEmulatorUpdatesUseCase: CheckEmulatorUpdatesUseCase,
    private val obtainiumLauncher: ObtainiumLauncher,
    val packageManagerHelper: com.gamelaunch.frontend.launcher.PackageManagerHelper,
    private val steamGridDbScraper: SteamGridDbScraper,
    private val customThemeRepository: CustomThemeRepository,
    private val themeGalleryRepository: ThemeGalleryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState

    /** The card to come back to on the first page. */
    var lastCategory = SettingsCategory.LOOK

    init {
        // Pre-fill from the shared cache (populated by the launch check) — no network call on open.
        // A fresh GitHub check only happens when the user taps "Check for updates".
        _uiState.update {
            it.copy(
                obtainiumInstalled = obtainiumLauncher.isInstalled(),
                emulatorUpdates = checkEmulatorUpdatesUseCase.cachedUpdates()
            )
        }

        viewModelScope.launch {
            settingsRepository.steamGridDbApiKey.collect { key ->
                _uiState.update { it.copy(sgdbApiKey = key, sgdbSaved = key.isNotBlank()) }
            }
        }
        viewModelScope.launch {
            combine(
                settingsRepository.romRootPath,
                settingsRepository.layoutMode,
                settingsRepository.scraperConfig,
                settingsRepository.videoAutoplayDelayMs,
                settingsRepository.videoMuted
            ) { romPath, layout, config, delay, muted ->
                SettingsUiState(
                    romRootPath = romPath,
                    ssId = config.ssid,
                    ssPassword = config.sspassword,
                    layoutMode = layout,
                    scrapeMetadata = config.scrapeMetadata,
                    scrapeBoxArt = config.scrapeBoxArt,
                    scrapeScreenshots = config.scrapeScreenshots,
                    scrapeWheelLogos = config.scrapeWheelLogos,
                    scrapeVideos = config.scrapeVideos,
                    preferredRegion = config.preferredRegion,
                    videoDelayMs = delay,
                    videoMuted = muted
                )
            }.collect { owned ->
                // Merge only the fields this combine owns; everything else (darkMode, systemSort,
                // RA creds, etc.) is collected separately and must be preserved.
                _uiState.update { current ->
                    current.copy(
                        romRootPath = owned.romRootPath,
                        ssId = owned.ssId,
                        ssSavedId = owned.ssId,
                        ssPassword = owned.ssPassword,
                        layoutMode = owned.layoutMode,
                        scrapeMetadata = owned.scrapeMetadata,
                        scrapeBoxArt = owned.scrapeBoxArt,
                        scrapeScreenshots = owned.scrapeScreenshots,
                        scrapeWheelLogos = owned.scrapeWheelLogos,
                        scrapeVideos = owned.scrapeVideos,
                        preferredRegion = owned.preferredRegion,
                        videoDelayMs = owned.videoDelayMs,
                        videoMuted = owned.videoMuted
                    )
                }
            }
        }
        viewModelScope.launch {
            launchBoxDao.getGameCount().collect { count ->
                _uiState.update { it.copy(lbGameCount = count) }
            }
        }
        viewModelScope.launch {
            settingsRepository.mediaFolderPath.collect { path ->
                _uiState.update { it.copy(mediaFolderPath = path) }
            }
        }
        viewModelScope.launch {
            settingsRepository.mediaStoragePath.collect { path ->
                _uiState.update { it.copy(mediaStoragePath = path) }
            }
        }
        viewModelScope.launch {
            settingsRepository.steamLibraryPath.collect { path ->
                _uiState.update { it.copy(steamLibraryPath = path) }
            }
        }
        viewModelScope.launch {
            settingsRepository.showAllTitles.collect { show -> _uiState.update { it.copy(showAllTitles = show) } }
        }
        viewModelScope.launch {
            settingsRepository.showRecentlyPlayed.collect { show ->
                _uiState.update { it.copy(showRecentlyPlayed = show) }
            }
        }
        viewModelScope.launch {
            settingsRepository.showFavorites.collect { show ->
                _uiState.update { it.copy(showFavorites = show) }
            }
        }
        viewModelScope.launch {
            settingsRepository.showWelcomeBack.collect { show -> _uiState.update { it.copy(showWelcomeBack = show) } }
        }
        viewModelScope.launch {
            settingsRepository.vibration.collect { on -> _uiState.update { it.copy(vibration = on) } }
        }
        viewModelScope.launch {
            settingsRepository.menuSounds.collect { on -> _uiState.update { it.copy(menuSounds = on) } }
        }
        viewModelScope.launch {
            settingsRepository.showStatusIcons.collect { show ->
                _uiState.update { it.copy(showStatusIcons = show) }
            }
        }
        viewModelScope.launch {
            settingsRepository.prefer3dBoxes.collect { v -> _uiState.update { it.copy(prefer3dBoxes = v) } }
        }
        viewModelScope.launch {
            settingsRepository.showRetroAchievements.collect { show ->
                _uiState.update { it.copy(showRetroAchievements = show) }
            }
        }
        viewModelScope.launch {
            settingsRepository.topScreenBlank.collect { blank ->
                _uiState.update { it.copy(topScreenBlank = blank) }
            }
        }
        viewModelScope.launch {
            settingsRepository.topScreenImage.collect { mode ->
                _uiState.update { it.copy(topScreenImage = mode) }
            }
        }
        viewModelScope.launch {
            settingsRepository.friendsEnabled.collect { on ->
                _uiState.update { it.copy(friendsEnabled = on) }
            }
        }
        viewModelScope.launch {
            settingsRepository.emulatorUpdateNotifications.collect { on ->
                _uiState.update { it.copy(emulatorUpdateNotifications = on) }
            }
        }
        viewModelScope.launch {
            settingsRepository.themeId.collect { id ->
                _uiState.update { it.copy(themeId = id) }
            }
        }
        viewModelScope.launch {
            customThemeRepository.themes.collect { themes ->
                _uiState.update { it.copy(customThemes = themes) }
            }
        }
        viewModelScope.launch {
            settingsRepository.darkMode.collect { dark ->
                _uiState.update { it.copy(darkMode = dark) }
            }
        }
        viewModelScope.launch {
            settingsRepository.masterGameGridColumns.collect { cols ->
                _uiState.update { it.copy(masterGridColumns = cols) }
            }
        }
        viewModelScope.launch {
            settingsRepository.dualScreenEnabled.collect { on ->
                _uiState.update { it.copy(dualScreenEnabled = on) }
            }
        }
        viewModelScope.launch {
            settingsRepository.dualScreenSwap.collect { swap ->
                _uiState.update { it.copy(dualScreenSwap = swap) }
            }
        }
        viewModelScope.launch {
            settingsRepository.performanceMode.collect { on ->
                _uiState.update { it.copy(performanceMode = on) }
            }
        }
        viewModelScope.launch {
            settingsRepository.gameLaunchOnTop.collect { on ->
                _uiState.update { it.copy(gameLaunchOnTop = on) }
            }
        }
        viewModelScope.launch {
            settingsRepository.systemSort.collect { sorts ->
                _uiState.update { it.copy(systemSort = sorts) }
            }
        }
        viewModelScope.launch {
            // The platforms present in the library, ordered by display name, for the hide list.
            gameRepository.getDistinctPlatformIds().collect { ids ->
                val ordered = ids.sortedBy { PlatformDefinitions.byId[it]?.displayName ?: it }
                _uiState.update { it.copy(libraryPlatforms = ordered) }
            }
        }
        viewModelScope.launch {
            gameRepository.getPlatformCounts().collect { counts ->
                _uiState.update { it.copy(gameCount = counts.values.sum()) }
            }
        }
        countEmulators()
        viewModelScope.launch {
            settingsRepository.hiddenPlatforms.collect { hidden ->
                _uiState.update { it.copy(hiddenPlatforms = hidden) }
            }
        }
        viewModelScope.launch {
            settingsRepository.cardColorScheme.collect { scheme ->
                _uiState.update { it.copy(cardColorScheme = scheme) }
            }
        }
        viewModelScope.launch {
            settingsRepository.cardMonoColor.collect { argb ->
                _uiState.update { it.copy(cardMonoColor = argb) }
            }
        }
        viewModelScope.launch {
            settingsRepository.raUsername.collect { u ->
                _uiState.update { it.copy(raUsername = u) }
            }
        }
        viewModelScope.launch {
            settingsRepository.raApiKey.collect { k ->
                _uiState.update { it.copy(raApiKey = k) }
            }
        }
        viewModelScope.launch {
            settingsRepository.raToken.collect { t ->
                _uiState.update { it.copy(raLoggedIn = t.isNotBlank()) }
            }
        }
        viewModelScope.launch {
            gameRepository.getGamesByPlatform("android").collect { games ->
                val pkgs = games.map { it.romFilename }.toSet()
                _uiState.update { it.copy(checkedPackages = pkgs) }
            }
        }
        viewModelScope.launch {
            settingsRepository.androidGamesManual.collect { manual ->
                _uiState.update { it.copy(androidGamesManual = manual) }
            }
        }
    }

    fun setShowAllTitles(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowAllTitles(enabled) }
    }

    fun setShowRecentlyPlayed(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowRecentlyPlayed(enabled) }
    }

    fun setShowFavorites(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowFavorites(enabled) }
    }

    fun setShowWelcomeBack(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowWelcomeBack(enabled) }
    }

    fun setVibration(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setVibration(enabled) }
    }

    fun setMenuSounds(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setMenuSounds(enabled) }
    }

    fun setShowStatusIcons(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowStatusIcons(enabled) }
    }

    fun setShowRetroAchievements(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowRetroAchievements(enabled) }
    }

    fun setTopScreenBlank(blank: Boolean) {
        viewModelScope.launch { settingsRepository.setTopScreenBlank(blank) }
    }

    fun setTopScreenImage(mode: com.gamelaunch.frontend.ui.dualscreen.TopScreenImage) {
        viewModelScope.launch { settingsRepository.setTopScreenImage(mode) }
    }

    /** Master opt-in/out for the Friends feature; routes through the repo so the P2P engine and
     *  profile sharing are brought up or fully torn down. */
    fun setFriendsEnabled(enabled: Boolean) {
        viewModelScope.launch { friendRepository.setEnabled(enabled) }
    }

    fun setCardColorScheme(scheme: com.gamelaunch.frontend.ui.theme.CardColorScheme) {
        viewModelScope.launch { settingsRepository.setCardColorScheme(scheme) }
    }

    fun setCardMonoColor(argb: Int) {
        viewModelScope.launch { settingsRepository.setCardMonoColor(argb) }
    }

    fun setDualScreenEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDualScreenEnabled(enabled) }
    }

    fun setDualScreenSwap(swap: Boolean) {
        viewModelScope.launch { settingsRepository.setDualScreenSwap(swap) }
    }

    fun setPerformanceMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPerformanceMode(enabled) }
    }

    fun setGameLaunchOnTop(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setGameLaunchOnTop(enabled) }
    }

    /** The active theme (built-in or imported). */
    fun currentTheme(): EorTheme = customThemeRepository.resolve(_uiState.value.themeId)

    /** Installs a theme file and switches to it. */
    fun importTheme(bytes: ByteArray) {
        viewModelScope.launch {
            val message = runCatching { customThemeRepository.import(bytes) }.fold(
                onSuccess = { theme ->
                    settingsRepository.setThemeId(theme.id)
                    "Installed \"${theme.name}\""
                },
                onFailure = { it.message ?: "Couldn't read that theme file" }
            )
            _uiState.update { it.copy(themeMessage = message) }
        }
    }

    fun deleteTheme(theme: EorTheme) {
        viewModelScope.launch {
            // Deleting the active theme falls back to Default.
            if (_uiState.value.themeId == theme.id) settingsRepository.setThemeId("")
            customThemeRepository.delete(theme.id)
            _uiState.update { it.copy(themeMessage = "Deleted \"${theme.name}\"") }
        }
    }

    fun themeFileBytes(theme: EorTheme): ByteArray = customThemeRepository.export(theme)

    fun setThemeMessage(message: String?) = _uiState.update { it.copy(themeMessage = message) }

    /** Shows or hides the gallery; (re)loads the list each time it opens. */
    fun loadGallery() {
        if (_uiState.value.galleryLoading || _uiState.value.galleryThemes.isNotEmpty()) return
        _uiState.update { it.copy(galleryLoading = true, galleryError = null) }
        viewModelScope.launch {
            runCatching { themeGalleryRepository.list() }.fold(
                onSuccess = { list -> _uiState.update { it.copy(galleryLoading = false, galleryThemes = list) } },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(galleryLoading = false, galleryError = e.message ?: "Couldn't load the theme gallery")
                    }
                }
            )
        }
    }

    /** Downloads and applies a gallery theme (or just applies it if it's already installed). */
    fun installGalleryTheme(theme: GalleryTheme) {
        if (_uiState.value.galleryInstalling != null) return
        if (_uiState.value.customThemes.any { it.id == theme.installedId }) {
            setThemeId(theme.installedId)
            return
        }
        _uiState.update { it.copy(galleryInstalling = theme.id) }
        viewModelScope.launch {
            val message = runCatching { themeGalleryRepository.install(theme) }.fold(
                onSuccess = { installed ->
                    settingsRepository.setThemeId(installed.id)
                    "Installed \"${installed.name}\""
                },
                onFailure = { it.message ?: "Couldn't install that theme" }
            )
            _uiState.update { it.copy(galleryInstalling = null, themeMessage = message) }
        }
    }

    fun setThemeId(id: String) {
        viewModelScope.launch { settingsRepository.setThemeId(id) }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDarkMode(enabled) }
    }

    fun setPlatformHidden(platformId: String, hidden: Boolean) {
        viewModelScope.launch { settingsRepository.setPlatformHidden(platformId, hidden) }
    }

    /** The order of the systems: up to two keys, where the second decides a tie. Empty is eOr's own order. */
    fun setSystemSort(sorts: List<SystemSort>) {
        viewModelScope.launch { settingsRepository.setSystemSort(sorts.distinct().take(2)) }
    }

    fun updateRaUsername(value: String) = _uiState.update { it.copy(raUsername = value, raLoginResult = null) }
    fun updateRaPassword(value: String) = _uiState.update { it.copy(raPassword = value, raLoginResult = null) }
    fun updateRaApiKey(value: String) = _uiState.update { it.copy(raApiKey = value, raLoginResult = null) }

    /**
     * Log in to RetroAchievements with username + password via the Connect API.
     * On success we persist the username + token (never the raw password) plus the optional
     * Web API key, which unlocks the full recently-played dashboard.
     */
    fun saveRaCredentials() {
        val s = _uiState.value
        val username = s.raUsername.trim()
        val password = s.raPassword
        if (username.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(raLoginResult = "Enter both username and password") }
            return
        }
        _uiState.update { it.copy(raLoggingIn = true, raLoginResult = null) }
        viewModelScope.launch {
            // Persist the optional Web API key first so the dashboard can use it after login.
            settingsRepository.setRaApiKey(s.raApiKey.trim())

            val result = raRepository.login(username, password)
            result.onSuccess { session ->
                settingsRepository.setRaSession(
                    username       = session.username,
                    token          = session.token,
                    points         = session.points,
                    softcorePoints = session.softcorePoints
                )
                _uiState.update {
                    it.copy(
                        raLoggingIn  = false,
                        raPassword   = "",   // clear from memory once exchanged for a token
                        raLoginResult = "Signed in as ${session.username}"
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(raLoggingIn = false, raLoginResult = e.message ?: "Login failed")
                }
            }
        }
    }

    /** The optional web key on its own, so that adding one doesn't need the password again. */
    fun saveRaApiKey() {
        val key = _uiState.value.raApiKey.trim()
        viewModelScope.launch { settingsRepository.setRaApiKey(key) }
    }

    fun signOutRa() {
        viewModelScope.launch {
            settingsRepository.clearRaCredentials()
            _uiState.update { it.copy(raPassword = "", raApiKey = "", raLoginResult = null) }
        }
    }

    fun clearRaLoginResult() {
        _uiState.update { it.copy(raLoginResult = null) }
    }

    fun updateSsId(value: String) = _uiState.update { it.copy(ssId = value, credentialStatus = null) }
    fun updateSsPassword(value: String) = _uiState.update { it.copy(ssPassword = value, credentialStatus = null) }

    fun updateSgdbApiKey(value: String) = _uiState.update { it.copy(sgdbApiKey = value, sgdbStatus = null) }

    /** Saves the SteamGridDB key and checks it. An empty key turns SteamGridDB off. */
    fun saveSgdbApiKey() {
        val key = _uiState.value.sgdbApiKey.trim()
        viewModelScope.launch { settingsRepository.setSteamGridDbApiKey(key) }
        if (key.isEmpty()) {
            _uiState.update { it.copy(sgdbStatus = null) }
            return
        }
        _uiState.update { it.copy(sgdbValidating = true, sgdbStatus = null) }
        viewModelScope.launch {
            val status = runCatching { steamGridDbScraper.validate(key) }.fold(
                onSuccess = { ok -> if (ok) SgdbKeyStatus.VALID else SgdbKeyStatus.INVALID },
                onFailure = { SgdbKeyStatus.UNREACHABLE }
            )
            _uiState.update { it.copy(sgdbValidating = false, sgdbStatus = status) }
        }
    }

    /** Saves the ScreenScraper account and checks it. With both fields empty it signs out. */
    fun signInToScreenScraper() {
        val s = _uiState.value
        if (s.credentialValidating) return
        val id = s.ssId.trim()
        _uiState.update { it.copy(ssId = id, credentialValidating = true, credentialStatus = null) }
        viewModelScope.launch {
            // Saved first: without a connection it can't be checked, but it is still what they typed.
            settingsRepository.setScraperCredentials(id, s.ssPassword)
            val status = if (id.isEmpty() && s.ssPassword.isEmpty()) SignInStatus.SIGNED_OUT else {
                val config = settingsRepository.scraperConfig.firstOrNull() ?: ScraperConfig()
                scraperRepository.validateCredentials(config.copy(ssid = id, sspassword = s.ssPassword)).fold(
                    onSuccess = { if (it) SignInStatus.SIGNED_IN else SignInStatus.REFUSED },
                    onFailure = { SignInStatus.UNREACHABLE },
                )
            }
            _uiState.update { it.copy(credentialValidating = false, credentialStatus = status) }
        }
    }

    fun setRomRootPath(path: String) {
        viewModelScope.launch { settingsRepository.setRomRootPath(path) }
    }

    fun setMediaFolderPath(path: String) {
        viewModelScope.launch { settingsRepository.setMediaFolderPath(path) }
    }

    /**
     * Persist the chosen media-storage folder and, if it already contains an ES-DE media library,
     * import that media automatically so the user doesn't need a separate import step.
     */
    fun chooseMediaStorageFolder(path: String) {
        viewModelScope.launch {
            settingsRepository.setMediaStoragePath(path)
            importEsdeMediaUseCase(path).collect { status ->
                _uiState.update { it.copy(esdeImportStatus = status) }
            }
        }
    }

    fun clearMediaStoragePath() {
        viewModelScope.launch { settingsRepository.setMediaStoragePath("") }
        _uiState.update { it.copy(esdeImportStatus = null) }
    }

    /**
     * Re-read the chosen media folder: forget art whose file was deleted, then pick up anything new
     * (e.g. art scraped in ES-DE since). Same as re-picking the folder, without the picker.
     */
    fun rescanMediaFolder() {
        val path = _uiState.value.mediaStoragePath
        if (path.isEmpty()) return
        if (_uiState.value.esdeImportStatus is EsdeImportStatus.Scanning) return
        viewModelScope.launch {
            importEsdeMediaUseCase(path).collect { status ->
                _uiState.update { it.copy(esdeImportStatus = status) }
            }
        }
    }

    /** Switch between 2D covers and 3D boxes, then re-read the media folder so it applies right away. */
    fun setPrefer3dBoxes(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setPrefer3dBoxes(enabled)
            _uiState.update { it.copy(prefer3dBoxes = enabled) }
            rescanMediaFolder()
        }
    }

    fun clearEsdeImportStatus() {
        _uiState.update { it.copy(esdeImportStatus = null) }
    }

    fun setLayoutMode(mode: LayoutMode) {
        viewModelScope.launch { settingsRepository.setLayoutMode(mode) }
    }

    /** Set the master (default) game-grid size; per-system overrides still win. 0 = auto-fit. */
    fun setMasterGridColumns(columns: Int) {
        viewModelScope.launch { settingsRepository.setMasterGameGridColumns(columns) }
    }

    fun setScrapeMetadata(v: Boolean) = _uiState.update { it.copy(scrapeMetadata = v) }.also { saveOptions() }
    fun setScrapeBoxArt(v: Boolean) = _uiState.update { it.copy(scrapeBoxArt = v) }.also { saveOptions() }
    fun setScrapeScreenshots(v: Boolean) = _uiState.update { it.copy(scrapeScreenshots = v) }.also { saveOptions() }
    fun setScrapeWheelLogos(v: Boolean) = _uiState.update { it.copy(scrapeWheelLogos = v) }.also { saveOptions() }
    fun setScrapeVideos(v: Boolean) = _uiState.update { it.copy(scrapeVideos = v) }.also { saveOptions() }

    private fun saveOptions() {
        val s = _uiState.value
        viewModelScope.launch {
            settingsRepository.updateScraperOptions(
                s.scrapeMetadata, s.scrapeBoxArt, s.scrapeScreenshots, s.scrapeWheelLogos, s.scrapeVideos
            )
        }
    }

    fun setPreferredRegion(region: String) {
        viewModelScope.launch { settingsRepository.setPreferredRegion(region) }
    }

    fun setVideoDelayMs(ms: Long) {
        viewModelScope.launch { settingsRepository.setVideoAutoplayDelayMs(ms) }
    }

    private fun countEmulators() {
        viewModelScope.launch(Dispatchers.IO) {
            val found = emulatorRepository.getInstalledEmulators().count { it.isInstalled }
            _uiState.update { it.copy(emulatorsInstalled = found) }
        }
    }

    fun autoDetectEmulators() {
        if (_uiState.value.emulatorDetecting) return
        _uiState.update { it.copy(emulatorDetecting = true, emulatorDetectResult = null) }
        viewModelScope.launch {
            val configured = emulatorRepository.autoDetectAndAssign()
            val found = emulatorRepository.getInstalledEmulators().count { it.isInstalled }
            _uiState.update {
                it.copy(
                    emulatorDetecting = false,
                    emulatorsInstalled = found,
                    emulatorDetectResult = "Found $found emulator${if (found != 1) "s" else ""}, " +
                        "set up $configured system${if (configured != 1) "s" else ""}"
                )
            }
        }
    }

    fun clearEmulatorDetectResult() {
        _uiState.update { it.copy(emulatorDetectResult = null) }
    }

    fun setEmulatorUpdateNotifications(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setEmulatorUpdateNotifications(enabled) }
    }

    /** Explicit user check of installed, GitHub-tracked emulators for newer releases. */
    fun checkForEmulatorUpdates() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdates = true) }
            val updates = runCatching { checkEmulatorUpdatesUseCase(force = true) }.getOrDefault(emptyList())
            _uiState.update { it.copy(isCheckingUpdates = false, emulatorUpdates = updates) }
        }
    }

    /**
     * Hand the user's installed emulators to Obtainium so it tracks and installs their updates.
     * Routes to Obtainium's install page when it isn't installed yet. Status is surfaced through
     * the shared emulator snackbar (emulatorDetectResult).
     */
    fun trackWithObtainium() {
        viewModelScope.launch {
            if (!obtainiumLauncher.isInstalled()) {
                obtainiumLauncher.openInstallPage()
                _uiState.update { it.copy(emulatorDetectResult = "Install Obtainium, then choose “Track” again") }
                return@launch
            }
            val entries = emulatorRepository.getInstalledEmulators()
                .filter { it.isInstalled }
                .mapNotNull { obtainiumPackRepository.entryForPackage(it.packageName) }
                .distinctBy { it.id }
            val ok = obtainiumLauncher.importApps(entries)
            _uiState.update {
                it.copy(
                    obtainiumInstalled = true,
                    emulatorDetectResult = when {
                        entries.isEmpty() -> "No installed emulators are tracked by the Obtainium pack yet"
                        ok -> "Opening Obtainium to track ${entries.size} emulator${if (entries.size != 1) "s" else ""}…"
                        else -> "Couldn't open Obtainium"
                    }
                )
            }
        }
    }

    /**
     * The emulator is already tracked in Obtainium. Obtainium exposes no per-app install and its
     * refresh-all call is what trips GitHub's rate limit, so just open Obtainium — the update it
     * already tracks installs from there in one tap, without provoking a bulk re-poll.
     */
    fun updateWithObtainium(@Suppress("UNUSED_PARAMETER") update: EmulatorUpdate) {
        obtainiumLauncher.open()
    }

    fun syncLaunchBox() {
        if (_uiState.value.lbSyncStatus is LbSyncStatus.Downloading ||
            _uiState.value.lbSyncStatus is LbSyncStatus.Parsing) return
        viewModelScope.launch {
            syncLaunchBoxUseCase().collect { status ->
                _uiState.update { it.copy(lbSyncStatus = status) }
            }
        }
    }

    fun dismissLbSyncStatus() {
        _uiState.update { it.copy(lbSyncStatus = null) }
    }

    fun scanAndroidGames() {
        viewModelScope.launch {
            // An explicit scan is the user opting back into auto-detection, so leave manual mode.
            settingsRepository.setAndroidGamesManual(false)
            scanAndroidGamesUseCase().collect { progress ->
                if (progress.scanned == progress.total) {
                    _uiState.update { it.copy(androidScanResult = "Found ${progress.added} new Android game${if (progress.added != 1) "s" else ""}") }
                }
            }
        }
    }

    fun clearAndroidScanResult() {
        _uiState.update { it.copy(androidScanResult = null) }
    }

    fun setSteamLibraryPath(path: String) {
        viewModelScope.launch { settingsRepository.setSteamLibraryPath(path) }
    }

    fun clearSteamLibraryPath() {
        viewModelScope.launch { settingsRepository.setSteamLibraryPath("") }
        _uiState.update { it.copy(steamScanResult = null) }
    }

    fun scanSteamLibrary() {
        if (_uiState.value.steamScanning) return
        _uiState.update { it.copy(steamScanning = true, steamScanResult = null) }
        viewModelScope.launch {
            scanSteamLibraryUseCase().collect { progress ->
                if (progress.scanned == progress.total) {
                    val n = progress.added
                    _uiState.update {
                        it.copy(
                            steamScanning = false,
                            steamScanResult = "Found $n new PC game${if (n != 1) "s" else ""}"
                        )
                    }
                }
            }
        }
    }

    fun clearSteamScanResult() {
        _uiState.update { it.copy(steamScanResult = null) }
    }

    private var completingSetup = false

    /** Persist before navigation destroys this graph-scoped ViewModel and cancels its jobs. */
    fun completeSetup(onFinished: () -> Unit) {
        if (completingSetup) return
        completingSetup = true
        val state = _uiState.value
        viewModelScope.launch {
            try {
                settingsRepository.setScraperCredentials(state.ssId, state.ssPassword)
                settingsRepository.setFirstLaunchComplete()
                onFinished()
            } finally {
                completingSetup = false
            }
        }
    }

    fun showAndroidGameSelection(show: Boolean) {
        if (show) {
            val apps = packageManagerHelper.getInstalledApps()
            _uiState.update { it.copy(showAndroidGameSelection = true, installedApps = apps) }
        } else {
            _uiState.update { it.copy(showAndroidGameSelection = false) }
        }
    }

    fun toggleAndroidGameSelection(app: com.gamelaunch.frontend.domain.model.InstalledApp, isChecked: Boolean) {
        viewModelScope.launch {
            // Curating by hand switches Android games to manual mode, so the on-launch scan stops
            // auto-adding new games and undoing this list. Re-enable auto-add via "Look for Android games".
            settingsRepository.setAndroidGamesManual(true)
            val romPath = "package:${app.packageName}"
            if (isChecked) {
                // Clear any prior manual-removal marker so the app isn't filtered back out of scans.
                settingsRepository.removeExcludedPath(romPath)
                val exists = _uiState.value.checkedPackages.contains(app.packageName)
                if (!exists) {
                    val game = Game(
                        title       = app.label,
                        romPath     = romPath,
                        romFilename = app.packageName,
                        platformId  = "android"
                    )
                    gameRepository.insertGame(game)
                }
            } else {
                // Record the removal so a rescan never brings it back (the actual bug: unchecking
                // only deleted the row, and the launch scan re-added it).
                settingsRepository.addExcludedPath(romPath)
                val games = gameRepository.getGamesByPlatform("android").first()
                val game = games.find { it.romFilename == app.packageName }
                if (game != null) {
                    gameRepository.deleteGame(game.id)
                }
            }
        }
    }
}

enum class SgdbKeyStatus { VALID, INVALID, UNREACHABLE }
