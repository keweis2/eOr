package com.gamelaunch.frontend.domain.repository

import com.gamelaunch.frontend.domain.model.GameSort
import com.gamelaunch.frontend.domain.model.ScraperConfig
import com.gamelaunch.frontend.domain.platform.SystemSort
import com.gamelaunch.frontend.ui.dualscreen.TopScreenImage
import com.gamelaunch.frontend.ui.theme.CardColorScheme
import com.gamelaunch.frontend.ui.theme.LayoutMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val romRootPath: Flow<String>
    val mediaFolderPath: Flow<String>
    val mediaStoragePath: Flow<String>
    val steamLibraryPath: Flow<String>
    val layoutMode: Flow<LayoutMode>
    val scraperConfig: Flow<ScraperConfig>
    val videoAutoplayDelayMs: Flow<Long>
    val videoMuted: Flow<Boolean>
    val isFirstLaunch: Flow<Boolean>
    val showRecentlyPlayed: Flow<Boolean>
    /** Titles on every cover in the game grid, instead of only on the selected one. */
    val showAllTitles: Flow<Boolean>
    val showFavorites: Flow<Boolean>
    val showRetroAchievements: Flow<Boolean>
    val showStatusIcons: Flow<Boolean>
    /** The card with your play time after a game. */
    val showWelcomeBack: Flow<Boolean>
    /** Small buzzes on Play and Favorite. */
    val vibration: Flow<Boolean>
    val menuSounds: Flow<Boolean>
    /** Use ES-DE's 3D box renders (`3dboxes`) as box art before 2D covers. */
    val prefer3dBoxes: Flow<Boolean>
    val topScreenImage: Flow<TopScreenImage>
    /** Dual-screen: keep the artwork panel black (saves battery; OLED pixels stay off). */
    val topScreenBlank: Flow<Boolean>
    val darkMode: Flow<Boolean>
    /** Accent theme id; blank = default. */
    val themeId: Flow<String>
    val dualScreenEnabled: Flow<Boolean>
    val dualScreenSwap: Flow<Boolean>
    val performanceMode: Flow<Boolean>
    val gameLaunchOnTop: Flow<Boolean>
    val cardColorScheme: Flow<CardColorScheme>
    /** Packed ARGB seed colour for the monochrome card scheme. */
    val cardMonoColor: Flow<Int>
    val saveSyncEnabled: Flow<Boolean>
    /** The player syncs saves with their own Syncthing app; eOr leaves the save folders alone. */
    val usesOwnSyncthing: Flow<Boolean>
    val syncWifiOnly: Flow<Boolean>
    val syncChargingOnly: Flow<Boolean>
    val webTransferEnabled: Flow<Boolean>
    val webTransferPort: Flow<Int>
    /** Destination for BIOS/firmware uploaded via Web Transfer. Empty = "<romRoot>/bios". */
    val biosFolderPath: Flow<String>
    val systemSort: Flow<List<SystemSort>>
    val gameSort: Flow<GameSort>
    /** Per-system grid column overrides, keyed by platform id (0/absent = auto-fit). */
    val gameGridColumnsByPlatform: Flow<Map<String, Int>>
    /** Master (default) game-grid column count applied to any system without its own override (0 = auto-fit). */
    val masterGameGridColumns: Flow<Int>
    val raUsername: Flow<String>
    val raApiKey: Flow<String>
    /** The user's SteamGridDB API key (blank = SteamGridDB off). Stored encrypted. */
    val steamGridDbApiKey: Flow<String>
    val raToken: Flow<String>
    val raPoints: Flow<Int>
    val raSoftcorePoints: Flow<Int>
    val emulatorUpdateNotifications: Flow<Boolean>
    val friendsEnabled: Flow<Boolean>
    val friendDisplayName: Flow<String>
    val friendShareLastPlayed: Flow<Boolean>
    val friendShareRa: Flow<Boolean>
    val hiddenPlatforms: Flow<Set<String>>
    /** Systems whose one-time "this needs a RetroArch core" tip has been shown. */
    val coreHintShownPlatforms: Flow<Set<String>>
    val excludedPaths: Flow<Set<String>>
    val androidGamesManual: Flow<Boolean>

    suspend fun setRomRootPath(path: String)
    suspend fun setMediaFolderPath(path: String)
    suspend fun setMediaStoragePath(path: String)
    suspend fun setSteamLibraryPath(path: String)
    suspend fun setLayoutMode(mode: LayoutMode)
    suspend fun setScraperCredentials(ssid: String, sspassword: String)
    suspend fun setSteamGridDbApiKey(apiKey: String)
    suspend fun updateScraperOptions(
        scrapeMetadata: Boolean,
        scrapeBoxArt: Boolean,
        scrapeScreenshots: Boolean,
        scrapeWheelLogos: Boolean,
        scrapeVideos: Boolean
    )
    suspend fun setPreferredRegion(region: String)
    suspend fun setVideoAutoplayDelayMs(ms: Long)
    suspend fun setVideoMuted(muted: Boolean)
    suspend fun setFirstLaunchComplete()
    suspend fun setShowRecentlyPlayed(enabled: Boolean)
    suspend fun setShowAllTitles(enabled: Boolean)
    suspend fun setShowFavorites(enabled: Boolean)
    suspend fun setShowRetroAchievements(enabled: Boolean)
    suspend fun setShowStatusIcons(enabled: Boolean)
    suspend fun setShowWelcomeBack(enabled: Boolean)
    suspend fun setVibration(enabled: Boolean)
    suspend fun setMenuSounds(enabled: Boolean)
    suspend fun setPrefer3dBoxes(enabled: Boolean)
    suspend fun setTopScreenImage(mode: TopScreenImage)
    suspend fun setTopScreenBlank(blank: Boolean)
    suspend fun setDarkMode(enabled: Boolean)
    suspend fun setThemeId(id: String)
    /** One-time cleanup of the removed branded-background settings. */
    suspend fun removeLegacyBackgroundBranding()
    suspend fun setDualScreenEnabled(enabled: Boolean)
    suspend fun setDualScreenSwap(swap: Boolean)
    /** One-time swap correction for RG DDS owners after its default layout was fixed. */
    suspend fun migrateRgDdsLayout()
    suspend fun setPerformanceMode(enabled: Boolean)
    suspend fun setGameLaunchOnTop(enabled: Boolean)
    suspend fun setCardColorScheme(scheme: CardColorScheme)
    suspend fun setCardMonoColor(argb: Int)
    suspend fun setSaveSyncEnabled(enabled: Boolean)
    /** Turning this on also turns [saveSyncEnabled] off. */
    suspend fun setUsesOwnSyncthing(v: Boolean)
    suspend fun setSyncWifiOnly(v: Boolean)
    suspend fun setSyncChargingOnly(v: Boolean)
    suspend fun setWebTransferEnabled(enabled: Boolean)
    suspend fun setWebTransferPort(port: Int)
    suspend fun setBiosFolderPath(path: String)
    suspend fun setSystemSort(keys: List<SystemSort>)
    suspend fun setGameSort(sort: GameSort)
    suspend fun setGameGridColumns(platformId: String, columns: Int)
    suspend fun setMasterGameGridColumns(columns: Int)
    suspend fun setRaApiKey(apiKey: String)
    suspend fun setRaSession(username: String, token: String, points: Int, softcorePoints: Int)
    suspend fun clearRaCredentials()
    suspend fun setPlatformHidden(platformId: String, hidden: Boolean)
    suspend fun markCoreHintShown(platformId: String)
    suspend fun addExcludedPath(romPath: String)
    suspend fun removeExcludedPath(romPath: String)
    suspend fun setAndroidGamesManual(manual: Boolean)
    suspend fun setEmulatorUpdateNotifications(enabled: Boolean)
    suspend fun setFriendsEnabled(enabled: Boolean)
    suspend fun setFriendDisplayName(name: String)
    suspend fun setFriendShareLastPlayed(enabled: Boolean)
    suspend fun setFriendShareRa(enabled: Boolean)
}
