package com.gamelaunch.frontend.data.repository

import com.gamelaunch.frontend.data.preferences.AppDataStore
import com.gamelaunch.frontend.domain.model.GameSort
import com.gamelaunch.frontend.domain.model.ScraperConfig
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.ui.dualscreen.TopScreenImage
import com.gamelaunch.frontend.ui.theme.CardColorScheme
import com.gamelaunch.frontend.ui.theme.LayoutMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import com.gamelaunch.frontend.domain.platform.SystemSort
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: AppDataStore
) : SettingsRepository {

    override val romRootPath: Flow<String> = dataStore.romRootPath
    override val mediaFolderPath: Flow<String> = dataStore.mediaFolderPath
    override val mediaStoragePath: Flow<String> = dataStore.mediaStoragePath
    override val steamLibraryPath: Flow<String> = dataStore.steamLibraryPath

    override val layoutMode: Flow<LayoutMode> = dataStore.layoutMode.map { name ->
        runCatching { LayoutMode.valueOf(name) }.getOrDefault(LayoutMode.GRID)
    }

    override val scraperConfig: Flow<ScraperConfig> = combine<Any, ScraperConfig>(
        dataStore.ssId,
        dataStore.ssPassword,
        dataStore.preferredRegion,
        dataStore.scrapeMetadata,
        dataStore.scrapeBoxArt,
        dataStore.scrapeScreenshots,
        dataStore.scrapeWheelLogos,
        dataStore.scrapeVideos,
        dataStore.steamGridDbApiKey,
        dataStore.prefer3dBoxes
    ) { values ->
        ScraperConfig(
            ssid = values[0] as String,
            sspassword = values[1] as String,
            preferredRegion = values[2] as String,
            scrapeMetadata = values[3] as Boolean,
            scrapeBoxArt = values[4] as Boolean,
            scrapeScreenshots = values[5] as Boolean,
            scrapeWheelLogos = values[6] as Boolean,
            scrapeVideos = values[7] as Boolean,
            steamGridDbKey = values[8] as String,
            prefer3dBoxes = values[9] as Boolean
        )
    }

    override val videoAutoplayDelayMs: Flow<Long> = dataStore.videoAutoplayDelayMs
    override val videoMuted: Flow<Boolean> = dataStore.videoMuted
    override val isFirstLaunch: Flow<Boolean> = dataStore.isFirstLaunch
    override val showRecentlyPlayed: Flow<Boolean> = dataStore.showRecentlyPlayed
    override val showAllTitles: Flow<Boolean> = dataStore.showAllTitles
    override val showFavorites: Flow<Boolean> = dataStore.showFavorites
    override val showRetroAchievements: Flow<Boolean> = dataStore.showRetroAchievements
    override val showStatusIcons: Flow<Boolean> = dataStore.showStatusIcons
    override val showWelcomeBack: Flow<Boolean> = dataStore.showWelcomeBack
    override val vibration: Flow<Boolean> = dataStore.vibration
    override val menuSounds: Flow<Boolean> = dataStore.menuSounds
    override val prefer3dBoxes: Flow<Boolean> = dataStore.prefer3dBoxes
    override val topScreenImage: Flow<TopScreenImage> = dataStore.topScreenImage.map { TopScreenImage.fromName(it) }
    override val topScreenBlank: Flow<Boolean> = dataStore.topScreenBlank
    override val darkMode: Flow<Boolean> = dataStore.darkMode
    override val themeId: Flow<String> = dataStore.themeId
    override val dualScreenEnabled: Flow<Boolean> = dataStore.dualScreenEnabled
    override val dualScreenSwap: Flow<Boolean> = dataStore.dualScreenSwap
    override val performanceMode: Flow<Boolean> = dataStore.performanceMode
    override val gameLaunchOnTop: Flow<Boolean> = dataStore.gameLaunchOnTop
    override val cardColorScheme: Flow<CardColorScheme> =
        dataStore.cardColorScheme.map { CardColorScheme.fromName(it) }
    override val cardMonoColor: Flow<Int> = dataStore.cardMonoColor
    override val saveSyncEnabled: Flow<Boolean> = dataStore.saveSyncEnabled
    override val usesOwnSyncthing: Flow<Boolean> = dataStore.usesOwnSyncthing
    override val syncWifiOnly: Flow<Boolean> = dataStore.syncWifiOnly
    override val syncChargingOnly: Flow<Boolean> = dataStore.syncChargingOnly
    override val webTransferEnabled: Flow<Boolean> = dataStore.webTransferEnabled
    override val webTransferPort: Flow<Int> = dataStore.webTransferPort
    override val biosFolderPath: Flow<String> = dataStore.biosFolderPath
    override val systemSort: Flow<List<SystemSort>> =
        dataStore.systemSort.map { names -> names.mapNotNull { SystemSort.fromName(it) } }
    override val gameSort: Flow<GameSort> = dataStore.gameSort.map { GameSort.fromName(it) }
    override val gameGridColumnsByPlatform: Flow<Map<String, Int>> = dataStore.gameGridColumnsByPlatform
    override val masterGameGridColumns: Flow<Int> = dataStore.gameGridColumns
    override val raUsername: Flow<String> = dataStore.raUsername
    override val raApiKey: Flow<String> = dataStore.raApiKey
    override val steamGridDbApiKey: Flow<String> = dataStore.steamGridDbApiKey
    override val raToken: Flow<String> = dataStore.raToken
    override val raPoints: Flow<Int> = dataStore.raPoints
    override val raSoftcorePoints: Flow<Int> = dataStore.raSoftcorePoints
    override val emulatorUpdateNotifications: Flow<Boolean> = dataStore.emulatorUpdateNotifications
    override val friendsEnabled: Flow<Boolean> = dataStore.friendsEnabled
    override val friendDisplayName: Flow<String> = dataStore.friendDisplayName
    override val friendShareLastPlayed: Flow<Boolean> = dataStore.friendShareLastPlayed
    override val friendShareRa: Flow<Boolean> = dataStore.friendShareRa
    override val hiddenPlatforms: Flow<Set<String>> = dataStore.hiddenPlatforms
    override val coreHintShownPlatforms: Flow<Set<String>> = dataStore.coreHintShownPlatforms
    override val excludedPaths: Flow<Set<String>> = dataStore.excludedPaths
    override val androidGamesManual: Flow<Boolean> = dataStore.androidGamesManual

    override suspend fun setRomRootPath(path: String) { dataStore.setRomRootPath(path) }
    override suspend fun setMediaFolderPath(path: String) { dataStore.setMediaFolderPath(path) }
    override suspend fun setMediaStoragePath(path: String) { dataStore.setMediaStoragePath(path) }
    override suspend fun setSteamLibraryPath(path: String) { dataStore.setSteamLibraryPath(path) }

    override suspend fun setLayoutMode(mode: LayoutMode) { dataStore.setLayoutMode(mode.name) }

    override suspend fun setSteamGridDbApiKey(apiKey: String) { dataStore.setSteamGridDbApiKey(apiKey) }

    override suspend fun setScraperCredentials(ssid: String, sspassword: String) {
        dataStore.setSsCredentials(ssid, sspassword)
    }

    override suspend fun updateScraperOptions(
        scrapeMetadata: Boolean,
        scrapeBoxArt: Boolean,
        scrapeScreenshots: Boolean,
        scrapeWheelLogos: Boolean,
        scrapeVideos: Boolean
    ) {
        dataStore.setScrapeMetadata(scrapeMetadata)
        dataStore.setScrapeBoxArt(scrapeBoxArt)
        dataStore.setScrapeScreenshots(scrapeScreenshots)
        dataStore.setScrapeWheelLogos(scrapeWheelLogos)
        dataStore.setScrapeVideos(scrapeVideos)
    }

    override suspend fun setPreferredRegion(region: String) { dataStore.setPreferredRegion(region) }
    override suspend fun setVideoAutoplayDelayMs(ms: Long) { dataStore.setVideoAutoplayDelayMs(ms) }
    override suspend fun setVideoMuted(muted: Boolean) { dataStore.setVideoMuted(muted) }
    override suspend fun setFirstLaunchComplete() { dataStore.setFirstLaunchComplete() }
    override suspend fun setShowRecentlyPlayed(enabled: Boolean) { dataStore.setShowRecentlyPlayed(enabled) }
    override suspend fun setShowAllTitles(enabled: Boolean) { dataStore.setShowAllTitles(enabled) }
    override suspend fun setShowFavorites(enabled: Boolean) { dataStore.setShowFavorites(enabled) }
    override suspend fun setShowRetroAchievements(enabled: Boolean) { dataStore.setShowRetroAchievements(enabled) }
    override suspend fun setShowStatusIcons(enabled: Boolean) { dataStore.setShowStatusIcons(enabled) }
    override suspend fun setShowWelcomeBack(enabled: Boolean) { dataStore.setShowWelcomeBack(enabled) }
    override suspend fun setVibration(enabled: Boolean) { dataStore.setVibration(enabled) }
    override suspend fun setMenuSounds(enabled: Boolean) { dataStore.setMenuSounds(enabled) }
    override suspend fun setPrefer3dBoxes(enabled: Boolean) { dataStore.setPrefer3dBoxes(enabled) }
    override suspend fun setTopScreenImage(mode: TopScreenImage) { dataStore.setTopScreenImage(mode.name) }
    override suspend fun setTopScreenBlank(blank: Boolean) { dataStore.setTopScreenBlank(blank) }
    override suspend fun setDarkMode(enabled: Boolean) { dataStore.setDarkMode(enabled) }
    override suspend fun setThemeId(id: String) { dataStore.setThemeId(id) }
    override suspend fun removeLegacyBackgroundBranding() { dataStore.removeLegacyBackgroundBranding() }
    override suspend fun setDualScreenEnabled(enabled: Boolean) { dataStore.setDualScreenEnabled(enabled) }
    override suspend fun setDualScreenSwap(swap: Boolean) { dataStore.setDualScreenSwap(swap) }
    override suspend fun migrateRgDdsLayout() { dataStore.migrateRgDdsLayout() }
    override suspend fun setPerformanceMode(enabled: Boolean) { dataStore.setPerformanceMode(enabled) }
    override suspend fun setGameLaunchOnTop(enabled: Boolean) { dataStore.setGameLaunchOnTop(enabled) }
    override suspend fun setCardColorScheme(scheme: CardColorScheme) { dataStore.setCardColorScheme(scheme.name) }
    override suspend fun setCardMonoColor(argb: Int) { dataStore.setCardMonoColor(argb) }
    override suspend fun setSaveSyncEnabled(enabled: Boolean) { dataStore.setSaveSyncEnabled(enabled) }
    override suspend fun setUsesOwnSyncthing(v: Boolean) { dataStore.setUsesOwnSyncthing(v) }
    override suspend fun setSyncWifiOnly(v: Boolean) { dataStore.setSyncWifiOnly(v) }
    override suspend fun setSyncChargingOnly(v: Boolean) { dataStore.setSyncChargingOnly(v) }
    override suspend fun setWebTransferEnabled(enabled: Boolean) { dataStore.setWebTransferEnabled(enabled) }
    override suspend fun setWebTransferPort(port: Int) { dataStore.setWebTransferPort(port) }
    override suspend fun setBiosFolderPath(path: String) { dataStore.setBiosFolderPath(path) }
    override suspend fun setSystemSort(keys: List<SystemSort>) { dataStore.setSystemSort(keys.map { it.name }) }
    override suspend fun setGameSort(sort: GameSort) { dataStore.setGameSort(sort.name) }
    override suspend fun setGameGridColumns(platformId: String, columns: Int) { dataStore.setGameGridColumns(platformId, columns) }
    override suspend fun setMasterGameGridColumns(columns: Int) { dataStore.setMasterGameGridColumns(columns) }
    override suspend fun setRaApiKey(apiKey: String) { dataStore.setRaApiKey(apiKey) }
    override suspend fun setRaSession(username: String, token: String, points: Int, softcorePoints: Int) {
        dataStore.setRaSession(username, token, points, softcorePoints)
    }
    override suspend fun clearRaCredentials() { dataStore.clearRaCredentials() }
    override suspend fun setPlatformHidden(platformId: String, hidden: Boolean) { dataStore.setPlatformHidden(platformId, hidden) }
    override suspend fun markCoreHintShown(platformId: String) { dataStore.markCoreHintShown(platformId) }
    override suspend fun addExcludedPath(romPath: String) { dataStore.addExcludedPath(romPath) }
    override suspend fun removeExcludedPath(romPath: String) { dataStore.removeExcludedPath(romPath) }
    override suspend fun setAndroidGamesManual(manual: Boolean) { dataStore.setAndroidGamesManual(manual) }
    override suspend fun setEmulatorUpdateNotifications(enabled: Boolean) { dataStore.setEmulatorUpdateNotifications(enabled) }
    override suspend fun setFriendsEnabled(enabled: Boolean) { dataStore.setFriendsEnabled(enabled) }
    override suspend fun setFriendDisplayName(name: String) { dataStore.setFriendDisplayName(name) }
    override suspend fun setFriendShareLastPlayed(enabled: Boolean) { dataStore.setFriendShareLastPlayed(enabled) }
    override suspend fun setFriendShareRa(enabled: Boolean) { dataStore.setFriendShareRa(enabled) }
}
