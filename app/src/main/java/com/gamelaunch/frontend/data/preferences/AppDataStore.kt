package com.gamelaunch.frontend.data.preferences

import com.gamelaunch.frontend.platform.display.DualScreenDevices

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gamelaunch.frontend.domain.lockedmode.UNKNOWN_BOOT_COUNT
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_settings")

@Singleton
class AppDataStore @Inject constructor(@ApplicationContext private val context: Context) {

    // Encrypts the handful of genuinely sensitive values (SS password, RA API key + session token)
    // at rest so they aren't plaintext in the DataStore file. See [SecretCipher].
    private val secrets = SecretCipher()

    data class LockedModeRecord(
        val enabled: Boolean,
        val active: Boolean,
        // After reboot, this count differs and locked mode returns to READY
        val activeBootCount: Int,
        val pin: String,
        val blockSystemNavigation: Boolean,
        val systemNavigationWarningAcknowledged: Boolean,
    )

    private object Keys {
        val ROM_ROOT_PATH = stringPreferencesKey("rom_root_path")
        val MEDIA_FOLDER_PATH = stringPreferencesKey("media_folder_path")
        val MEDIA_STORAGE_PATH = stringPreferencesKey("media_storage_path")
        // Folder holding a Steam library (a Winlator/GameNative/GameHub steamapps tree, or a Steam
        // install root). Empty = not configured. Scanned for appmanifest_*.acf to add PC games.
        val STEAM_LIBRARY_PATH = stringPreferencesKey("steam_library_path")
        val LAYOUT_MODE = stringPreferencesKey("layout_mode")
        val SS_ID = stringPreferencesKey("ss_id")
        val SS_PASSWORD = stringPreferencesKey("ss_password")
        val PREFERRED_REGION = stringPreferencesKey("preferred_region")
        val SCRAPE_METADATA = booleanPreferencesKey("scrape_metadata")
        val SCRAPE_BOX_ART = booleanPreferencesKey("scrape_box_art")
        val SCRAPE_SCREENSHOTS = booleanPreferencesKey("scrape_screenshots")
        val SCRAPE_WHEEL_LOGOS = booleanPreferencesKey("scrape_wheel_logos")
        val SCRAPE_VIDEOS = booleanPreferencesKey("scrape_videos")
        val VIDEO_AUTOPLAY_DELAY_MS = longPreferencesKey("video_autoplay_delay_ms")
        val VIDEO_MUTED = booleanPreferencesKey("video_muted")
        val FIRST_LAUNCH = booleanPreferencesKey("first_launch")
        val SHOW_RECENTLY_PLAYED = booleanPreferencesKey("show_recently_played")
        val SHOW_ALL_TITLES = booleanPreferencesKey("show_all_titles")
        val SHOW_FAVORITES = booleanPreferencesKey("show_favorites")
        val SHOW_RETRO_ACHIEVEMENTS = booleanPreferencesKey("show_retro_achievements")
        val SHOW_STATUS_ICONS = booleanPreferencesKey("show_status_icons")
        val SHOW_WELCOME_BACK = booleanPreferencesKey("show_welcome_back")
        val VIBRATION = booleanPreferencesKey("vibration")
        val MENU_SOUNDS = booleanPreferencesKey("menu_sounds")
        val PREFER_3D_BOXES = booleanPreferencesKey("prefer_3d_boxes")
        // Which media the dual-screen top panel shows in game view: MARQUEE / SCREENSHOT / MIXIMAGE.
        val TOP_SCREEN_IMAGE = stringPreferencesKey("top_screen_image")
        val TOP_SCREEN_BLANK = booleanPreferencesKey("top_screen_blank")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val THEME_ID = stringPreferencesKey("theme_id")
        // Dual-screen (Anbernic RG DS / AYN Thor): auto-detect a second display and split the UI.
        val DUAL_SCREEN_ENABLED = booleanPreferencesKey("dual_screen_enabled")
        // Manual override that flips the top/bottom (artwork/menu) assignment on unknown devices.
        val DUAL_SCREEN_SWAP = booleanPreferencesKey("dual_screen_swap")
        /** Set once the RG DDS layout correction has adjusted this install's swap flag. */
        val RG_DDS_LAYOUT_MIGRATED = booleanPreferencesKey("rg_dds_layout_migrated")
        // Full build only: reduce animations + delay preview video for smoother browsing on weak chips.
        val PERFORMANCE_MODE = booleanPreferencesKey("performance_mode")
        // Dual-screen: launch single-screen games on the top panel (vs the default/bottom display).
        val GAME_LAUNCH_ON_TOP = booleanPreferencesKey("game_launch_on_top")
        val CARD_COLOR_SCHEME = stringPreferencesKey("card_color_scheme")
        val CARD_MONO_COLOR = intPreferencesKey("card_mono_color")
        val SAVE_SYNC_ENABLED = booleanPreferencesKey("save_sync_enabled")
        val USES_OWN_SYNCTHING = booleanPreferencesKey("uses_own_syncthing")
        val SYNC_WIFI_ONLY = booleanPreferencesKey("sync_wifi_only")
        val SYNC_CHARGING_ONLY = booleanPreferencesKey("sync_charging_only")
        // Web Transfer — a device-hosted LAN web server for pushing files (ROMs, BIOS, media,
        // background images, settings) from a computer's browser. Off by default; enabling starts a
        // foreground service. Port 0 = use the built-in default port.
        val WEB_TRANSFER_ENABLED = booleanPreferencesKey("web_transfer_enabled")
        val WEB_TRANSFER_PORT = intPreferencesKey("web_transfer_port")
        // Destination for BIOS/firmware uploaded via Web Transfer. Empty = "<romRoot>/bios" default.
        val BIOS_FOLDER_PATH = stringPreferencesKey("bios_folder_path")
        val SYSTEM_SORT = stringPreferencesKey("system_sort")
        val GAME_SORT = stringPreferencesKey("game_sort")
        val GAME_GRID_COLUMNS = intPreferencesKey("game_grid_columns")
        // Per-system grid column overrides, encoded as "platformId:cols,platformId:cols".
        // A platform absent from the map falls back to the legacy GAME_GRID_COLUMNS value (0 = auto).
        val GAME_GRID_COLUMNS_BY_PLATFORM = stringPreferencesKey("game_grid_columns_by_platform")
        val RA_USERNAME = stringPreferencesKey("ra_username")
        val RA_API_KEY = stringPreferencesKey("ra_api_key")
        val SGDB_API_KEY = stringPreferencesKey("steamgriddb_api_key")
        val RA_TOKEN = stringPreferencesKey("ra_token")
        val RA_POINTS = intPreferencesKey("ra_points")
        val RA_SOFTCORE_POINTS = intPreferencesKey("ra_softcore_points")
        // Emulator update notifications (launch banner + system notification). Default on.
        val EMULATOR_UPDATE_NOTIFICATIONS = booleanPreferencesKey("emulator_update_notifications")
        // Friends (P2P social) — all local. Display name is generated once on first use if blank.
        val FRIENDS_ENABLED = booleanPreferencesKey("friends_enabled")
        val FRIEND_DISPLAY_NAME = stringPreferencesKey("friend_display_name")
        val FRIEND_SHARE_LAST_PLAYED = booleanPreferencesKey("friend_share_last_played")
        val FRIEND_SHARE_RA = booleanPreferencesKey("friend_share_ra")
        // Platform ids the user has chosen to hide from the home screen (e.g. "pc", "android").
        val HIDDEN_PLATFORMS = stringSetPreferencesKey("hidden_platforms")
        val CORE_HINT_SHOWN = stringSetPreferencesKey("core_hint_shown_platforms")
        // rom_path identifiers the user removed from the library; scans skip these so they don't
        // come back. Android games use the synthetic path "package:<pkg>".
        val EXCLUDED_PATHS = stringSetPreferencesKey("excluded_paths")
        // Set once the user curates Android games by hand — the on-launch scan then stops
        // auto-adding newly-installed games so it can't undo their manual list.
        val ANDROID_GAMES_MANUAL = booleanPreferencesKey("android_games_manual")
        // Intentionally plaintext: Locked Mode simplifies the UI for kids; it is not a
        // security boundary. A kid extracting it via ADB may bypass it (me proud!).
        // If stronger security is ever needed, harden it here.
        val LOCKED_MODE_ENABLED = booleanPreferencesKey("locked_mode_enabled")
        val LOCKED_MODE_ACTIVE = booleanPreferencesKey("locked_mode_active")
        val LOCKED_MODE_ACTIVE_BOOT_COUNT = intPreferencesKey("locked_mode_active_boot_count")
        val LOCKED_MODE_PIN = stringPreferencesKey("locked_mode_pin")
        // Whether the embedded broker should block Android system navigation in Locked Mode.
        val LOCKED_MODE_BLOCK_SYSTEM_NAVIGATION =
            booleanPreferencesKey("locked_mode_block_system_navigation")
        val LOCKED_MODE_SYSTEM_NAVIGATION_WARNING_ACKNOWLEDGED =
            booleanPreferencesKey("locked_mode_system_navigation_warning_acknowledged")
        // Small allowlist, if more info about apps is needed, move to database
        val LOCKED_MODE_ALLOWED_APP_PACKAGES = stringSetPreferencesKey("locked_mode_allowed_app_packages")
    }

    val romRootPath: Flow<String> = context.dataStore.data.map { it[Keys.ROM_ROOT_PATH] ?: "" }
    val mediaFolderPath: Flow<String> = context.dataStore.data.map { it[Keys.MEDIA_FOLDER_PATH] ?: "" }
    // Where scraped media is saved. Empty = app's internal default folder.
    val mediaStoragePath: Flow<String> = context.dataStore.data.map { it[Keys.MEDIA_STORAGE_PATH] ?: "" }
    val steamLibraryPath: Flow<String> = context.dataStore.data.map { it[Keys.STEAM_LIBRARY_PATH] ?: "" }
    /**
     * Grid is the default for new installs (it's saved explicitly when first-run setup finishes).
     * An install that finished setup without ever saving a layout predates that change and was
     * looking at the old Carousel default, so it keeps Carousel rather than switching on update.
     */
    val layoutMode: Flow<String> = context.dataStore.data.map {
        it[Keys.LAYOUT_MODE] ?: if (it[Keys.FIRST_LAUNCH] == false) "CAROUSEL" else "GRID"
    }
    val ssId: Flow<String> = context.dataStore.data.map { it[Keys.SS_ID] ?: "" }
    val ssPassword: Flow<String> = context.dataStore.data.map { secrets.decrypt(it[Keys.SS_PASSWORD] ?: "") }
    val preferredRegion: Flow<String> = context.dataStore.data.map { it[Keys.PREFERRED_REGION] ?: "us" }
    val scrapeMetadata: Flow<Boolean> = context.dataStore.data.map { it[Keys.SCRAPE_METADATA] ?: true }
    val scrapeBoxArt: Flow<Boolean> = context.dataStore.data.map { it[Keys.SCRAPE_BOX_ART] ?: true }
    val scrapeScreenshots: Flow<Boolean> = context.dataStore.data.map { it[Keys.SCRAPE_SCREENSHOTS] ?: true }
    val scrapeWheelLogos: Flow<Boolean> = context.dataStore.data.map { it[Keys.SCRAPE_WHEEL_LOGOS] ?: true }
    val scrapeVideos: Flow<Boolean> = context.dataStore.data.map { it[Keys.SCRAPE_VIDEOS] ?: true }
    val videoAutoplayDelayMs: Flow<Long> = context.dataStore.data.map { it[Keys.VIDEO_AUTOPLAY_DELAY_MS] ?: 1500L }
    val videoMuted: Flow<Boolean> = context.dataStore.data.map { it[Keys.VIDEO_MUTED] ?: true }
    val isFirstLaunch: Flow<Boolean> = context.dataStore.data.map { it[Keys.FIRST_LAUNCH] ?: true }
    val showRecentlyPlayed: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHOW_RECENTLY_PLAYED] ?: true }
    val showAllTitles: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHOW_ALL_TITLES] ?: false }
    val showFavorites: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHOW_FAVORITES] ?: true }
    val showRetroAchievements: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHOW_RETRO_ACHIEVEMENTS] ?: true }
    val showStatusIcons: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHOW_STATUS_ICONS] ?: true }
    val showWelcomeBack: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHOW_WELCOME_BACK] ?: true }
    val vibration: Flow<Boolean> = context.dataStore.data.map { it[Keys.VIBRATION] ?: true }
    val menuSounds: Flow<Boolean> = context.dataStore.data.map { it[Keys.MENU_SOUNDS] ?: true }
    val prefer3dBoxes: Flow<Boolean> = context.dataStore.data.map { it[Keys.PREFER_3D_BOXES] ?: false }
    val topScreenImage: Flow<String> = context.dataStore.data.map { it[Keys.TOP_SCREEN_IMAGE] ?: "MARQUEE" }
    val topScreenBlank: Flow<Boolean> = context.dataStore.data.map { it[Keys.TOP_SCREEN_BLANK] ?: false }
    val darkMode: Flow<Boolean> = context.dataStore.data.map { it[Keys.DARK_MODE] ?: false }
    /** Accent theme id (see EorThemes); blank means the default. */
    val themeId: Flow<String> = context.dataStore.data.map { it[Keys.THEME_ID] ?: "" }
    // Dual-screen is on by default: it only ever activates when a second display is actually present.
    val dualScreenEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.DUAL_SCREEN_ENABLED] ?: true }
    val dualScreenSwap: Flow<Boolean> = context.dataStore.data.map { it[Keys.DUAL_SCREEN_SWAP] ?: false }
    val performanceMode: Flow<Boolean> = context.dataStore.data.map { it[Keys.PERFORMANCE_MODE] ?: false }
    // Default true: in dual-screen mode single-screen games open on the top panel.
    val gameLaunchOnTop: Flow<Boolean> = context.dataStore.data.map { it[Keys.GAME_LAUNCH_ON_TOP] ?: true }
    // Home-card colour scheme: "RAINBOW" (default), "BLACK_WHITE" or "MONOCHROME". The mono seed is a
    // packed ARGB int (default 0xFF3E7BFF, BrandBlue), only meaningful in the MONOCHROME scheme.
    val cardColorScheme: Flow<String> = context.dataStore.data.map { it[Keys.CARD_COLOR_SCHEME] ?: "RAINBOW" }
    val cardMonoColor: Flow<Int> = context.dataStore.data.map { it[Keys.CARD_MONO_COLOR] ?: 0xFF3E7BFF.toInt() }
    val saveSyncEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.SAVE_SYNC_ENABLED] ?: false }
    val usesOwnSyncthing: Flow<Boolean> = context.dataStore.data.map { it[Keys.USES_OWN_SYNCTHING] ?: false }
    val syncWifiOnly: Flow<Boolean> = context.dataStore.data.map { it[Keys.SYNC_WIFI_ONLY] ?: false }
    val syncChargingOnly: Flow<Boolean> = context.dataStore.data.map { it[Keys.SYNC_CHARGING_ONLY] ?: false }
    val webTransferEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.WEB_TRANSFER_ENABLED] ?: false }
    val webTransferPort: Flow<Int> = context.dataStore.data.map { it[Keys.WEB_TRANSFER_PORT] ?: 0 }
    val biosFolderPath: Flow<String> = context.dataStore.data.map { it[Keys.BIOS_FOLDER_PATH] ?: "" }
    // Up to two sort keys, comma-joined (e.g. "RELEASE_DATE,BRAND"). Empty = default order.
    val systemSort: Flow<List<String>> = context.dataStore.data.map {
        it[Keys.SYSTEM_SORT]?.split(",")?.filter { s -> s.isNotBlank() } ?: emptyList()
    }
    // Game-grid view options (set from the Select-button quick menu on the game grid).
    val gameSort: Flow<String> = context.dataStore.data.map { it[Keys.GAME_SORT] ?: "ALPHABETICAL" }
    // 0 = auto-fit columns to screen; > 0 = user-chosen fixed column count.
    val gameGridColumns: Flow<Int> = context.dataStore.data.map { it[Keys.GAME_GRID_COLUMNS] ?: 0 }
    // Per-system column overrides. A legacy single GAME_GRID_COLUMNS value (from before per-system
    // sizing existed) is folded in under the "" key so existing users keep their chosen size as a
    // default for any system they haven't resized individually yet.
    val gameGridColumnsByPlatform: Flow<Map<String, Int>> = context.dataStore.data.map { prefs ->
        val map = prefs[Keys.GAME_GRID_COLUMNS_BY_PLATFORM]
            ?.split(",")
            ?.mapNotNull { entry ->
                val i = entry.lastIndexOf(':')
                if (i <= 0) return@mapNotNull null
                val platform = entry.substring(0, i)
                val cols = entry.substring(i + 1).toIntOrNull() ?: return@mapNotNull null
                platform to cols
            }
            ?.toMap()
            ?: emptyMap()
        val legacy = prefs[Keys.GAME_GRID_COLUMNS] ?: 0
        if (legacy > 0 && "" !in map) map + ("" to legacy) else map
    }
    val raUsername: Flow<String> = context.dataStore.data.map { it[Keys.RA_USERNAME] ?: "" }
    val raApiKey: Flow<String> = context.dataStore.data.map { secrets.decrypt(it[Keys.RA_API_KEY] ?: "") }
    val steamGridDbApiKey: Flow<String> = context.dataStore.data.map { secrets.decrypt(it[Keys.SGDB_API_KEY] ?: "") }
    val raToken: Flow<String> = context.dataStore.data.map { secrets.decrypt(it[Keys.RA_TOKEN] ?: "") }
    val raPoints: Flow<Int> = context.dataStore.data.map { it[Keys.RA_POINTS] ?: 0 }
    val raSoftcorePoints: Flow<Int> = context.dataStore.data.map { it[Keys.RA_SOFTCORE_POINTS] ?: 0 }
    // Friends feature is opt-in (off by default): enabling it starts the P2P sync engine.
    val emulatorUpdateNotifications: Flow<Boolean> = context.dataStore.data.map { it[Keys.EMULATOR_UPDATE_NOTIFICATIONS] ?: true }
    val friendsEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.FRIENDS_ENABLED] ?: false }
    // Empty until first generated (see FriendRepository); never blank once the feature is used.
    val friendDisplayName: Flow<String> = context.dataStore.data.map { it[Keys.FRIEND_DISPLAY_NAME] ?: "" }
    val friendShareLastPlayed: Flow<Boolean> = context.dataStore.data.map { it[Keys.FRIEND_SHARE_LAST_PLAYED] ?: true }
    val friendShareRa: Flow<Boolean> = context.dataStore.data.map { it[Keys.FRIEND_SHARE_RA] ?: true }
    val hiddenPlatforms: Flow<Set<String>> = context.dataStore.data.map { it[Keys.HIDDEN_PLATFORMS] ?: emptySet() }
    val coreHintShownPlatforms: Flow<Set<String>> = context.dataStore.data.map { it[Keys.CORE_HINT_SHOWN] ?: emptySet() }
    val excludedPaths: Flow<Set<String>> = context.dataStore.data.map { it[Keys.EXCLUDED_PATHS] ?: emptySet() }
    val androidGamesManual: Flow<Boolean> = context.dataStore.data.map { it[Keys.ANDROID_GAMES_MANUAL] ?: false }
    val lockedMode: Flow<LockedModeRecord> = context.dataStore.data.map {
        val enabled = it[Keys.LOCKED_MODE_ENABLED] ?: false
        val active = it[Keys.LOCKED_MODE_ACTIVE] ?: false
        val activeBootCount = it[Keys.LOCKED_MODE_ACTIVE_BOOT_COUNT] ?: UNKNOWN_BOOT_COUNT
        val pin = it[Keys.LOCKED_MODE_PIN] ?: ""
        val blockSystemNavigation = it[Keys.LOCKED_MODE_BLOCK_SYSTEM_NAVIGATION] ?: false
        val systemNavigationWarningAcknowledged =
            it[Keys.LOCKED_MODE_SYSTEM_NAVIGATION_WARNING_ACKNOWLEDGED] ?: false
        LockedModeRecord(
            enabled = enabled,
            active = active,
            activeBootCount = activeBootCount,
            pin = pin,
            blockSystemNavigation = blockSystemNavigation,
            systemNavigationWarningAcknowledged = systemNavigationWarningAcknowledged,
        )
    }
    val lockedModeAllowedAppPackages: Flow<Set<String>> = context.dataStore.data.map {
        it[Keys.LOCKED_MODE_ALLOWED_APP_PACKAGES] ?: emptySet()
    }
    suspend fun setRomRootPath(path: String) = context.dataStore.edit { it[Keys.ROM_ROOT_PATH] = path }
    suspend fun setMediaFolderPath(path: String) = context.dataStore.edit { it[Keys.MEDIA_FOLDER_PATH] = path }
    suspend fun setMediaStoragePath(path: String) = context.dataStore.edit { it[Keys.MEDIA_STORAGE_PATH] = path }
    suspend fun setSteamLibraryPath(path: String) = context.dataStore.edit { it[Keys.STEAM_LIBRARY_PATH] = path }
    suspend fun setLayoutMode(mode: String) = context.dataStore.edit { it[Keys.LAYOUT_MODE] = mode }
    suspend fun setSsCredentials(id: String, password: String) = context.dataStore.edit {
        it[Keys.SS_ID] = id
        it[Keys.SS_PASSWORD] = secrets.encrypt(password)
    }
    suspend fun setPreferredRegion(region: String) = context.dataStore.edit { it[Keys.PREFERRED_REGION] = region }
    suspend fun setScrapeMetadata(enabled: Boolean) = context.dataStore.edit { it[Keys.SCRAPE_METADATA] = enabled }
    suspend fun setScrapeBoxArt(enabled: Boolean) = context.dataStore.edit { it[Keys.SCRAPE_BOX_ART] = enabled }
    suspend fun setScrapeScreenshots(enabled: Boolean) = context.dataStore.edit { it[Keys.SCRAPE_SCREENSHOTS] = enabled }
    suspend fun setScrapeWheelLogos(enabled: Boolean) = context.dataStore.edit { it[Keys.SCRAPE_WHEEL_LOGOS] = enabled }
    suspend fun setScrapeVideos(enabled: Boolean) = context.dataStore.edit { it[Keys.SCRAPE_VIDEOS] = enabled }
    suspend fun setVideoAutoplayDelayMs(ms: Long) = context.dataStore.edit { it[Keys.VIDEO_AUTOPLAY_DELAY_MS] = ms }
    suspend fun setVideoMuted(muted: Boolean) = context.dataStore.edit { it[Keys.VIDEO_MUTED] = muted }
    suspend fun setFirstLaunchComplete() = context.dataStore.edit {
        it[Keys.FIRST_LAUNCH] = false
        // Pin the new-install default so it doesn't fall back to the pre-Grid default above.
        if (it[Keys.LAYOUT_MODE] == null) it[Keys.LAYOUT_MODE] = "GRID"
    }
    suspend fun setShowRecentlyPlayed(enabled: Boolean) = context.dataStore.edit { it[Keys.SHOW_RECENTLY_PLAYED] = enabled }
    suspend fun setShowAllTitles(enabled: Boolean) = context.dataStore.edit { it[Keys.SHOW_ALL_TITLES] = enabled }
    suspend fun setShowFavorites(enabled: Boolean) = context.dataStore.edit { it[Keys.SHOW_FAVORITES] = enabled }
    suspend fun setShowRetroAchievements(enabled: Boolean) = context.dataStore.edit { it[Keys.SHOW_RETRO_ACHIEVEMENTS] = enabled }
    suspend fun setShowStatusIcons(enabled: Boolean) = context.dataStore.edit { it[Keys.SHOW_STATUS_ICONS] = enabled }
    suspend fun setShowWelcomeBack(enabled: Boolean) = context.dataStore.edit { it[Keys.SHOW_WELCOME_BACK] = enabled }
    suspend fun setVibration(enabled: Boolean) = context.dataStore.edit { it[Keys.VIBRATION] = enabled }
    suspend fun setMenuSounds(enabled: Boolean) = context.dataStore.edit { it[Keys.MENU_SOUNDS] = enabled }
    suspend fun setPrefer3dBoxes(enabled: Boolean) = context.dataStore.edit { it[Keys.PREFER_3D_BOXES] = enabled }
    suspend fun setTopScreenImage(mode: String) = context.dataStore.edit { it[Keys.TOP_SCREEN_IMAGE] = mode }
    suspend fun setTopScreenBlank(blank: Boolean) = context.dataStore.edit { it[Keys.TOP_SCREEN_BLANK] = blank }
    suspend fun setDarkMode(enabled: Boolean) = context.dataStore.edit { it[Keys.DARK_MODE] = enabled }
    suspend fun setThemeId(id: String) = context.dataStore.edit { it[Keys.THEME_ID] = id }
    suspend fun setDualScreenEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.DUAL_SCREEN_ENABLED] = enabled }
    suspend fun setDualScreenSwap(swap: Boolean) = context.dataStore.edit { it[Keys.DUAL_SCREEN_SWAP] = swap }

    /** One-time, atomic: keep an existing RG DDS owner's screens where they were (see DualScreenDevices). */
    suspend fun migrateRgDdsLayout() = context.dataStore.edit { prefs ->
        if (prefs[Keys.RG_DDS_LAYOUT_MIGRATED] == true) return@edit
        val existingUser = prefs[Keys.FIRST_LAUNCH] == false
        DualScreenDevices.migratedRgDdsSwap(existingUser, prefs[Keys.DUAL_SCREEN_SWAP] ?: false)
            ?.let { prefs[Keys.DUAL_SCREEN_SWAP] = it }
        prefs[Keys.RG_DDS_LAYOUT_MIGRATED] = true
    }
    suspend fun setPerformanceMode(enabled: Boolean) = context.dataStore.edit { it[Keys.PERFORMANCE_MODE] = enabled }
    suspend fun setGameLaunchOnTop(enabled: Boolean) = context.dataStore.edit { it[Keys.GAME_LAUNCH_ON_TOP] = enabled }
    suspend fun setCardColorScheme(scheme: String) = context.dataStore.edit { it[Keys.CARD_COLOR_SCHEME] = scheme }
    suspend fun setCardMonoColor(argb: Int) = context.dataStore.edit { it[Keys.CARD_MONO_COLOR] = argb }
    suspend fun setSaveSyncEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.SAVE_SYNC_ENABLED] = enabled }
    /** Two sync apps on the same saves cause conflicts, so turning this on turns Save Sync off with it. */
    suspend fun setUsesOwnSyncthing(v: Boolean) = context.dataStore.edit {
        it[Keys.USES_OWN_SYNCTHING] = v
        if (v) it[Keys.SAVE_SYNC_ENABLED] = false
    }
    suspend fun setSyncWifiOnly(v: Boolean) = context.dataStore.edit { it[Keys.SYNC_WIFI_ONLY] = v }
    suspend fun setSyncChargingOnly(v: Boolean) = context.dataStore.edit { it[Keys.SYNC_CHARGING_ONLY] = v }
    suspend fun setWebTransferEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.WEB_TRANSFER_ENABLED] = enabled }
    suspend fun setWebTransferPort(port: Int) = context.dataStore.edit { it[Keys.WEB_TRANSFER_PORT] = port }
    suspend fun setBiosFolderPath(path: String) = context.dataStore.edit { it[Keys.BIOS_FOLDER_PATH] = path }
    // The branded-silhouette background was removed (themes have background photos now); clears
    // its leftover settings from existing installs.
    suspend fun removeLegacyBackgroundBranding() = context.dataStore.edit { prefs ->
        prefs.remove(booleanPreferencesKey("background_image_enabled"))
        prefs.remove(stringPreferencesKey("background_image_path"))
        prefs.remove(stringPreferencesKey("background_image_mode"))
        prefs.remove(floatPreferencesKey("background_image_opacity"))
    }
    suspend fun setSystemSort(keys: List<String>) = context.dataStore.edit { it[Keys.SYSTEM_SORT] = keys.joinToString(",") }
    suspend fun setGameSort(sort: String) = context.dataStore.edit { it[Keys.GAME_SORT] = sort }
    // Set (or clear, when columns == 0) the column override for a single system, leaving every other
    // system's choice untouched. Encoded back into the "platformId:cols,..." string.
    suspend fun setGameGridColumns(platformId: String, columns: Int) = context.dataStore.edit { prefs ->
        val current = prefs[Keys.GAME_GRID_COLUMNS_BY_PLATFORM]
            ?.split(",")
            ?.mapNotNull { entry ->
                val i = entry.lastIndexOf(':')
                if (i <= 0) return@mapNotNull null
                val cols = entry.substring(i + 1).toIntOrNull() ?: return@mapNotNull null
                entry.substring(0, i) to cols
            }
            ?.toMap()
            ?.toMutableMap()
            ?: mutableMapOf()
        if (columns > 0) current[platformId] = columns else current.remove(platformId)
        prefs[Keys.GAME_GRID_COLUMNS_BY_PLATFORM] = current.entries.joinToString(",") { "${it.key}:${it.value}" }
    }
    // Master (default) grid size for every system's game grid. Stored in the legacy single-value key,
    // which [gameGridColumnsByPlatform] already surfaces under the "" key as the per-system fallback —
    // so a system with its own override keeps it, and everyone else follows this. 0 = auto-fit.
    suspend fun setMasterGameGridColumns(columns: Int) = context.dataStore.edit { prefs ->
        if (columns > 0) prefs[Keys.GAME_GRID_COLUMNS] = columns else prefs.remove(Keys.GAME_GRID_COLUMNS)
    }
    suspend fun setRaApiKey(apiKey: String) = context.dataStore.edit {
        it[Keys.RA_API_KEY] = secrets.encrypt(apiKey)
    }
    suspend fun setSteamGridDbApiKey(apiKey: String) = context.dataStore.edit {
        it[Keys.SGDB_API_KEY] = secrets.encrypt(apiKey.trim())
    }
    suspend fun setRaSession(username: String, token: String, points: Int, softcorePoints: Int) = context.dataStore.edit {
        it[Keys.RA_USERNAME] = username
        it[Keys.RA_TOKEN] = secrets.encrypt(token)
        it[Keys.RA_POINTS] = points
        it[Keys.RA_SOFTCORE_POINTS] = softcorePoints
    }
    suspend fun clearRaCredentials() = context.dataStore.edit {
        it.remove(Keys.RA_USERNAME)
        it.remove(Keys.RA_API_KEY)
        it.remove(Keys.RA_TOKEN)
        it.remove(Keys.RA_POINTS)
        it.remove(Keys.RA_SOFTCORE_POINTS)
    }

    suspend fun setEmulatorUpdateNotifications(enabled: Boolean) = context.dataStore.edit { it[Keys.EMULATOR_UPDATE_NOTIFICATIONS] = enabled }
    suspend fun setFriendsEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.FRIENDS_ENABLED] = enabled }
    suspend fun setFriendDisplayName(name: String) = context.dataStore.edit { it[Keys.FRIEND_DISPLAY_NAME] = name }
    suspend fun setFriendShareLastPlayed(enabled: Boolean) = context.dataStore.edit { it[Keys.FRIEND_SHARE_LAST_PLAYED] = enabled }
    suspend fun setFriendShareRa(enabled: Boolean) = context.dataStore.edit { it[Keys.FRIEND_SHARE_RA] = enabled }

    suspend fun setPlatformHidden(platformId: String, hidden: Boolean) = context.dataStore.edit {
        val current = it[Keys.HIDDEN_PLATFORMS] ?: emptySet()
        it[Keys.HIDDEN_PLATFORMS] = if (hidden) current + platformId else current - platformId
    }

    suspend fun markCoreHintShown(platformId: String) = context.dataStore.edit {
        it[Keys.CORE_HINT_SHOWN] = (it[Keys.CORE_HINT_SHOWN] ?: emptySet()) + platformId
    }

    suspend fun addExcludedPath(romPath: String) = context.dataStore.edit {
        it[Keys.EXCLUDED_PATHS] = (it[Keys.EXCLUDED_PATHS] ?: emptySet()) + romPath
    }

    suspend fun removeExcludedPath(romPath: String) = context.dataStore.edit {
        it[Keys.EXCLUDED_PATHS] = (it[Keys.EXCLUDED_PATHS] ?: emptySet()) - romPath
    }

    suspend fun setAndroidGamesManual(manual: Boolean) = context.dataStore.edit {
        it[Keys.ANDROID_GAMES_MANUAL] = manual
    }

    suspend fun setLockedModeEnabled(enabled: Boolean) = context.dataStore.edit {
        it[Keys.LOCKED_MODE_ENABLED] = enabled
        if (!enabled) it[Keys.LOCKED_MODE_ACTIVE] = false
    }

    suspend fun setLockedModeActive(active: Boolean, bootCount: Int) = context.dataStore.edit {
        val enabled = it[Keys.LOCKED_MODE_ENABLED] ?: false
        it[Keys.LOCKED_MODE_ACTIVE] = active && enabled
        if (active && enabled) it[Keys.LOCKED_MODE_ACTIVE_BOOT_COUNT] = bootCount
        else it.remove(Keys.LOCKED_MODE_ACTIVE_BOOT_COUNT)
    }

    suspend fun configureLockedMode(pin: String) = context.dataStore.edit {
        it[Keys.LOCKED_MODE_PIN] = pin
    }

    suspend fun removeLockedModePin() = context.dataStore.edit {
        it.remove(Keys.LOCKED_MODE_PIN)
    }

    suspend fun setLockedModeBlockSystemNavigation(enabled: Boolean) = context.dataStore.edit {
        it[Keys.LOCKED_MODE_BLOCK_SYSTEM_NAVIGATION] = enabled
    }

    suspend fun acknowledgeSystemNavigationWarning() = context.dataStore.edit {
        it[Keys.LOCKED_MODE_SYSTEM_NAVIGATION_WARNING_ACKNOWLEDGED] = true
    }

    suspend fun setLockedModeAppAllowed(packageName: String, allowed: Boolean) = context.dataStore.edit {
        val current = it[Keys.LOCKED_MODE_ALLOWED_APP_PACKAGES] ?: emptySet()
        it[Keys.LOCKED_MODE_ALLOWED_APP_PACKAGES] = if (allowed) current + packageName else current - packageName
    }

    suspend fun clearLockedModeAllowedApps() = context.dataStore.edit {
        it[Keys.LOCKED_MODE_ALLOWED_APP_PACKAGES] = emptySet()
    }

    /**
     * One-time migration: re-store any pre-encryption plaintext secrets (from installs that predate
     * [SecretCipher]) in encrypted form. Idempotent and cheap — after everything is already prefixed
     * it does nothing and never touches disk. Safe to call on every launch.
     */
    suspend fun migrateSecretsIfNeeded() {
        val prefs = context.dataStore.data.first()
        val sensitive = listOf(Keys.SS_PASSWORD, Keys.RA_API_KEY, Keys.RA_TOKEN, Keys.SGDB_API_KEY)
        if (sensitive.none { key -> prefs[key]?.let { secrets.needsReencrypt(it) } == true }) return
        context.dataStore.edit { store ->
            for (key in sensitive) {
                val current = store[key] ?: continue
                if (secrets.needsReencrypt(current)) store[key] = secrets.encrypt(current)
            }
        }
    }

}
