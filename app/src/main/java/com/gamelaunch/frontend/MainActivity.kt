package com.gamelaunch.frontend

import android.Manifest
import android.app.ActivityOptions
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent as AndroidKeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Scale
import com.gamelaunch.frontend.data.playtime.PlaySessionTracker
import com.gamelaunch.frontend.data.theme.CustomThemeRepository
import com.gamelaunch.frontend.data.theme.WallpaperImages
import com.gamelaunch.frontend.domain.lockedmode.LockedModeRepository
import com.gamelaunch.frontend.domain.model.EmulatorUpdate
import com.gamelaunch.frontend.domain.model.hasUnseen
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.domain.platform.sortedBySystems
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.MediaRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.domain.usecase.AppUpdate
import com.gamelaunch.frontend.domain.usecase.CheckEmulatorUpdatesUseCase
import com.gamelaunch.frontend.domain.usecase.CheckForUpdateUseCase
import com.gamelaunch.frontend.domain.usecase.UpdateCheck
import com.gamelaunch.frontend.image.BoxArtThumbnailStore
import com.gamelaunch.frontend.image.boxArtThumbnail
import com.gamelaunch.frontend.image.pregenerateBoxArtThumbnails
import com.gamelaunch.frontend.launcher.ObtainiumLauncher
import com.gamelaunch.frontend.platform.display.DualScreenDevices
import com.gamelaunch.frontend.platform.display.DualScreenManager
import com.gamelaunch.frontend.ui.component.LocalUsingController
import com.gamelaunch.frontend.ui.input.isControllerKey
import com.gamelaunch.frontend.ui.app.AppUi
import com.gamelaunch.frontend.ui.component.BOX_ART_TILE_PX
import com.gamelaunch.frontend.ui.dualscreen.ArtworkBus
import com.gamelaunch.frontend.ui.dualscreen.ExternalAppSessionState
import com.gamelaunch.frontend.ui.dualscreen.DialogKeys
import com.gamelaunch.frontend.ui.dualscreen.LocalDialogKeys
import com.gamelaunch.frontend.ui.dualscreen.TopScreenSection
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion
import com.gamelaunch.frontend.ui.perf.PerformanceState
import com.gamelaunch.frontend.ui.theme.AppTheme
import com.gamelaunch.frontend.ui.theme.CardColorScheme
import com.gamelaunch.frontend.ui.theme.EorThemes
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.lang.ref.WeakReference
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val dialogKeys = DialogKeys()
    // Whether the last input was the controller or a touch; the button hints follow it.
    private val usingController = mutableStateOf(false)

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        usingController.value = false
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: AndroidKeyEvent): Boolean {
        if (event.action == AndroidKeyEvent.ACTION_DOWN && isControllerKey(event.keyCode)) usingController.value = true
        backUnused = false
        val handled = dialogKeys.dispatch(event) || super.dispatchKeyEvent(event)
        if (handled && !backUnused) uiSounds.onKey(event)
        return handled
    }

    // Set when no page used a Back press. Android still reports it as handled and goes back on release,
    // through AppUi's BackHandler, which makes the sound itself if there was somewhere to go.
    private var backUnused = false

    override fun onKeyDown(keyCode: Int, event: AndroidKeyEvent): Boolean {
        if (keyCode == AndroidKeyEvent.KEYCODE_BACK) backUnused = true
        return super.onKeyDown(keyCode, event)
    }

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var gameRepository: GameRepository
    @Inject lateinit var mediaRepository: MediaRepository
    @Inject lateinit var lockedModeRepository: LockedModeRepository
    @Inject lateinit var checkForUpdateUseCase: CheckForUpdateUseCase
    @Inject lateinit var checkEmulatorUpdatesUseCase: CheckEmulatorUpdatesUseCase
    @Inject lateinit var obtainiumLauncher: ObtainiumLauncher
    @Inject lateinit var launchLibraryScanner: com.gamelaunch.frontend.domain.usecase.LaunchLibraryScanner
    @Inject lateinit var artworkScrapeManager: com.gamelaunch.frontend.data.scrape.ArtworkScrapeManager
    @Inject lateinit var syncthingController: com.gamelaunch.frontend.data.sync.SyncthingController
    @Inject lateinit var syncEngineManager: com.gamelaunch.frontend.data.sync.SyncEngineManager
    @Inject lateinit var friendRepository: com.gamelaunch.frontend.domain.repository.FriendRepository
    @Inject lateinit var pendingFriendLink: com.gamelaunch.frontend.domain.friends.PendingFriendLink
    @Inject lateinit var artworkBus: ArtworkBus
    @Inject lateinit var performanceState: PerformanceState
    @Inject lateinit var externalAppSessionState: ExternalAppSessionState
    @Inject lateinit var playSessionTracker: PlaySessionTracker
    @Inject lateinit var uiSounds: com.gamelaunch.frontend.data.audio.UiSounds
    @Inject lateinit var playtimeRepository: com.gamelaunch.frontend.domain.repository.PlaytimeRepository
    @Inject lateinit var customThemeRepository: CustomThemeRepository

    // Drives the second (artwork) screen on dual-screen handhelds; a no-op on single-screen devices.
    private lateinit var dualScreenManager: DualScreenManager
    private var menuRelaunchPending = false
    private var menuPreferencesReady = false
    private var menuUiInitialized = false

    /**
     * True when this is Android's home instance on a display that shows artwork, not the menu. It
     * stays behind the artwork and passes Home presses to the real menu. It must not finish:
     * Android always keeps a home activity on the default display, so it would start eOr as home
     * again right away, which would move the menu again, and so on without end.
     */
    private var homeAnchor = false

    // Set when a newer GitHub release is found; drives the in-app update banner.
    private val updateState = mutableStateOf<AppUpdate?>(null)
    // Monotonic timestamps that throttle the eOr self-update check. A *completed* check (a newer
    // release found, or a clean "up to date") only re-runs after UPDATE_CHECK_INTERVAL_MS, so returning
    // to the app doesn't hammer GitHub's API (unauthenticated: 60 req/hr). A *failed* attempt (no
    // network yet at launch, a rate-limit) only holds off UPDATE_RETRY_MIN_INTERVAL_MS, so the banner
    // still surfaces reliably on the next foreground instead of waiting out the full interval. 0 = never.
    private var lastUpdateSuccessMs = 0L
    private var lastUpdateAttemptMs = 0L

    // Set when installed emulators have newer releases; drives the emulator-update banner.
    private val emulatorUpdatesState = mutableStateOf<List<EmulatorUpdate>>(emptyList())
    // Throttles the emulator-update GitHub checks the same way [lastUpdateCheckMs] does for eOr.
    private var lastEmulatorUpdateCheckMs = 0L

    // MainActivity is singleTask, so pressing the system Home button while eOr is already running
    // delivers a new MAIN/HOME intent instead of recreating the Activity. Incrementing this value
    // lets Compose reset its otherwise-preserved navigation stack to the library root.
    private val homeNavigationRequest = mutableIntStateOf(0)

    // The branded splash stays up until cold-start data is loaded and the first screen's box art
    // is warmed in Coil's cache, so Home appears populated instead of grey-then-crossfading in.
    // Compose-observable so the in-app loading screen can react, not just the system splash.
    private val splashReady = mutableStateOf(false)

    // Track last axis values so we only fire once per threshold crossing
    private var lastAxisX   = 0f
    private var lastAxisY   = 0f
    private var lastHatX    = 0f
    private var lastHatY    = 0f

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* storage permissions handled — ROM folder picker and all-files access are the fallback */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        dualScreenManager = DualScreenManager(this, artworkBus)

        // Resolve persisted placement before moving the task or attaching either screen.
        observeDualScreenPreferences()
    }

    private fun initializeMenuUi() {
        if (menuUiInitialized) return
        menuUiInitialized = true
        currentMenu = WeakReference(this)

        // No SplashScreen API: on API 31+ it forces the system splash (which doesn't render on some
        // devices, e.g. the Retroid) and suppresses the window's starting background. Instead the
        // activity theme's windowBackground (@drawable/splash_bg — logo on navy) covers the
        // cold-start gap on every device, and the in-app LoadingScreen covers artwork warm-up.
        warmFirstScreen()

        // Edge-to-edge + full immersive: hide status bar and nav bar
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()

        // First launch: onboarding asks for storage access itself, with an explanation, instead of
        // Android's prompts appearing before the user has seen anything.
        lifecycleScope.launch {
            if (!settingsRepository.isFirstLaunch.first()) {
                requestStoragePermissions()
                requestAllFilesAccessIfNeeded()
            }
        }
        // Update check runs from onStart() so it fires on every return to the foreground, not just
        // cold start — otherwise an update that lands while the app is open is only noticed after a
        // force-close and reopen.
        startSaveSyncIfEnabled()
        startLibraryRefreshWhileForeground()
        startUpdateChecksWhileForeground()
        handleFriendDeepLink(intent)

        setContent {
            val darkMode by settingsRepository.darkMode.collectAsStateWithLifecycle(initialValue = false)
            val themeId by settingsRepository.themeId.collectAsStateWithLifecycle(initialValue = "")
            val customThemes by customThemeRepository.themes.collectAsStateWithLifecycle()
            val eorTheme = remember(themeId, customThemes) { customThemeRepository.resolve(themeId) }

            // The theme's background image, decoded and blurred once per theme/blur change.
            val wallpaperFile = remember(eorTheme) { customThemeRepository.wallpaperFile(eorTheme) }
            val wallpaperBlur = eorTheme.wallpaper?.blur ?: 0f
            val themeWallpaper by produceState<ImageBitmap?>(null, wallpaperFile, wallpaperFile?.lastModified(), wallpaperBlur) {
                value = wallpaperFile?.let { f ->
                    withContext(Dispatchers.IO) { WallpaperImages.loadForDisplay(f, wallpaperBlur)?.asImageBitmap() }
                }
            }

            val uiMode by dualScreenManager.uiMode.collectAsStateWithLifecycle()
            val dualScreenActive by dualScreenManager.active.collectAsStateWithLifecycle()
            val reduceMotion by performanceState.reduced.collectAsStateWithLifecycle()
            val externalAppSessionActive by externalAppSessionState.launchedOnTop.collectAsStateWithLifecycle()
            val dimBottomScreen by externalAppSessionState.dimBottomScreen.collectAsStateWithLifecycle()
            val nowPlaying by externalAppSessionState.nowPlaying.collectAsStateWithLifecycle()

            AppTheme(darkMode = darkMode, theme = eorTheme, wallpaper = themeWallpaper) {
                CompositionLocalProvider(
                    LocalReduceMotion provides reduceMotion,
                    LocalUsingController provides usingController.value,
                    LocalDialogKeys provides dialogKeys,
                ) {
                    val isFirstLaunch by settingsRepository.isFirstLaunch.collectAsStateWithLifecycle(initialValue = null)
                    AppUi(
                        mode = uiMode,
                        artworkActive = dualScreenActive,
                        externalAppSessionActive = externalAppSessionActive,
                        dimBottomScreen = dimBottomScreen,
                        nowPlaying = nowPlaying,
                        artworkBus = artworkBus,
                        ready = splashReady.value,
                        isFirstLaunch = isFirstLaunch,
                        homeNavigationRequest = homeNavigationRequest.intValue,
                        onHomeNavigationHandled = { homeNavigationRequest.intValue = 0 },
                        update = updateState.value,
                        onOpenUpdate = { up ->
                            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(up.releaseUrl))) }
                            updateState.value = null
                        },
                        onDismissUpdate = { updateState.value = null },
                        emulatorUpdates = emulatorUpdatesState.value,
                        onOpenEmulatorUpdates = {
                            if (!obtainiumLauncher.refresh()) obtainiumLauncher.open()
                            emulatorUpdatesState.value = emptyList()
                        },
                        onEmulatorUpdatesShown = ::markEmulatorUpdatesSeen,
                        onDismissEmulatorUpdates = { emulatorUpdatesState.value = emptyList() },
                        onWentBack = { uiSounds.play(com.gamelaunch.frontend.data.audio.UiSound.BACK) },
                    )
                }
            }
        }
    }

    /**
     * Warm the cold-start path behind the splash: resolve the launch destination and, for returning
     * users landing on Home, prefetch the box art of the first systems shown so the carousel/grid
     * renders with art already resident. Bounded by a hard timeout so a slow disk or huge library
     * never leaves the user staring at the logo.
     */
    private fun warmFirstScreen() {
        lifecycleScope.launch {
            withTimeoutOrNull(1200L) {
                if (!settingsRepository.isFirstLaunch.first()) {
                    prewarmFirstScreenArt()
                }
            }
            splashReady.value = true
        }
        pregenerateThumbnails()
    }

    /**
     * After launch, thumbnail the WHOLE library in the background so even the first
     * visit to a never-opened system is fast — not just repeat visits. The covers are big PNGs on the
     * SD card; this pays each slow decode once and leaves a tiny thumbnail behind. Throttled and
     * skips covers that already have a thumbnail, so it's cheap on every launch after the first.
     * Runs again once covers have been added by a scan or an import.
     */
    @OptIn(FlowPreview::class)
    private fun pregenerateThumbnails() {
        lifecycleScope.launch(Dispatchers.IO) {
            val store = BoxArtThumbnailStore(applicationContext)
            mediaRepository.observeBoxArtLocalPaths()
                .distinctUntilChanged()
                // Covers arrive one by one during an import: wait for a quiet moment.
                .debounce(3_000)
                .collectLatest { paths ->
                    pregenerateBoxArtThumbnails(imageLoader, applicationContext, store, paths)
                }
        }
    }

    private suspend fun prewarmFirstScreenArt() {
        val locked = lockedModeRepository.isLocked()
        val ids = gameRepository.getDistinctPlatformIds(locked).first()
        if (ids.isEmpty()) return
        val counts = gameRepository.getPlatformCounts(locked).first()
        val sorts  = settingsRepository.systemSort.first()
        val playtime = playtimeRepository.totalsByPlatform().first()
        // Same ordering Home uses, so we warm the systems that actually appear first.
        val firstSystems = ids.sortedBySystems(
            sorts = sorts,
            displayName = { PlatformDefinitions.byId[it]?.displayName ?: it },
            gameCount   = { counts[it] ?: 0 },
            playtime    = { playtime[it] ?: 0L }
        ).take(8)

        // Full covers are cheap (compact) to decode and hold, so warm a fuller set of the first
        // systems' box art on launch — the user asked for Home to come up already filled instead of
        // trickling in. Lite keeps its original lightweight 4-per-system prewarm.
        val perSystemSamples = if (BuildConfig.LOW_POWER) 4 else 12
        val paths = firstSystems
            .flatMap { mediaRepository.boxArtSampleForPlatform(it, perSystemSamples, locked) }
            .filter { it.isNotBlank() }
            .distinct()

        val loader = imageLoader
        coroutineScope {
            paths.map { path ->
                async {
                    runCatching {
                        val builder = ImageRequest.Builder(this@MainActivity)
                            .data(File(path))
                            // Match AsyncGameArtwork's key so the warmed bitmap is a cache hit
                            // (and paints with no grey placeholder) when Home composes.
                            .memoryCacheKey(path)
                        // Decode at the same compact tile size the grid/carousel use, so the
                        // warmed bitmap is the exact one the tiles read.
                        builder.size(BOX_ART_TILE_PX, BOX_ART_TILE_PX).scale(Scale.FILL).boxArtThumbnail()
                        loader.execute(builder.build())
                    }
                }
            }.awaitAll()
        }
    }

    /** Feed the persisted dual-screen prefs (enable + manual swap) and dark-mode into the manager. */
    private fun observeDualScreenPreferences() {
        lifecycleScope.launch(Dispatchers.IO) {
            // The branded-silhouette background was removed: drop its settings and saved images.
            settingsRepository.removeLegacyBackgroundBranding()
            File(filesDir, "branding").deleteRecursively()
        }
        lifecycleScope.launch {
            // Before the layout is first applied, so an updating RG DDS owner's screens never
            // flip over and back.
            if (DualScreenDevices.isRgDds()) runCatching { settingsRepository.migrateRgDdsLayout() }
            combine(
                settingsRepository.dualScreenEnabled,
                settingsRepository.dualScreenSwap
            ) { enabled, swap -> enabled to swap }
                .collect { (enabled, swap) ->
                    if (menuRelaunchPending || isFinishing) return@collect
                    dualScreenManager.setPreferences(enabled, swap)
                    menuPreferencesReady = true
                    // The menu moves itself when these settings change.
                    if (homeAnchor) return@collect
                    if (!relaunchOnMenuDisplayIfNeeded()) {
                        initializeMenuUi()
                        dualScreenManager.refresh()
                    }
                }
        }
        lifecycleScope.launch {
            settingsRepository.showStatusIcons.collect { artworkBus.setShowStatusIcons(it) }
        }
        lifecycleScope.launch {
            settingsRepository.topScreenBlank.collect { artworkBus.setScreenBlank(it) }
        }
        lifecycleScope.launch {
            externalAppSessionState.nowPlayingOnBottom.collect { artworkBus.setNowPlaying(it) }
        }
        lifecycleScope.launch {
            settingsRepository.darkMode.collect { artworkBus.setDarkMode(it) }
        }
        lifecycleScope.launch {
            // Card colors used to be their own setting; themes now carry them. Someone who chose
            // B & W or a Monochrome colour before themes existed gets the closest theme, once.
            if (settingsRepository.themeId.first().isBlank()) {
                val scheme = settingsRepository.cardColorScheme.first()
                if (scheme != CardColorScheme.RAINBOW) {
                    val mono = settingsRepository.cardMonoColor.first()
                    settingsRepository.setThemeId(EorThemes.forLegacyCardColors(scheme, mono).id)
                }
            }
        }
        lifecycleScope.launch {
            combine(settingsRepository.themeId, customThemeRepository.themes) { id, _ ->
                customThemeRepository.resolve(id)
            }.collect { artworkBus.setTheme(it) }
        }
        // "Run lighter" signal: the lite build (LOW_POWER) targets low-power chipsets (RK3568/RK3566
        // and similar) and is always reduced; the full build reduces only when the user enables
        // Performance mode. Deliberately NOT tied to dual-screen presence — a dual-screen device is
        // not necessarily low-powered (e.g. AYN Thor), and the RG DS already runs the lite build.
        lifecycleScope.launch {
            settingsRepository.performanceMode
                .collect { pref ->
                    val reduced = BuildConfig.LOW_POWER || pref
                    performanceState.set(reduced)
                    artworkBus.setReduceMotion(reduced)
                }
        }
        // Hide the top artwork overlay while an external app is running on the top panel so it doesn't cover
        // the app; ExternalAppReturnActivity clears the session when the app leaves the top panel.
        lifecycleScope.launch {
            externalAppSessionState.launchedOnTop.collect { onTop ->
                dualScreenManager.setArtworkSuspended(onTop)
            }
        }
    }

    /**
     * Move the menu to the display selected by the loaded preferences, including the default
     * display when swapping screens or disabling dual-screen mode. Also checked on warm opens
     * because a launcher may reparent the existing task before delivering its intent.
     */
    private fun relaunchOnMenuDisplayIfNeeded(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false  // setLaunchDisplayId is 8+
        if (!menuPreferencesReady || menuRelaunchPending || isFinishing) return false
        val target = dualScreenManager.requiredMenuDisplayId()
        if (DualScreenManager.currentDisplayId(this) == target) return false
        // This instance was already relaunched toward [target] and still landed elsewhere: the
        // platform is not honouring the requested display. Stay put instead of relaunching forever.
        if (intent.getIntExtra(EXTRA_MENU_RELAUNCH_TARGET, NO_RELAUNCH_TARGET) == target) return false
        // A home instance that already shows the menu still finishes below. Android then starts a
        // new, empty one, which stays.
        if (intent.hasCategory(Intent.CATEGORY_HOME) && !menuUiInitialized) {
            dualScreenManager.stop()
            homeAnchor = openMenuFromHome()
            if (!homeAnchor && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                dualScreenManager.start()
            }
            return homeAnchor
        }
        return runCatching {
            val options = ActivityOptions.makeBasic().setLaunchDisplayId(target)
            val relaunch = Intent(intent).apply {
                setClass(this@MainActivity, MainActivity::class.java)
                // HOME intents stay in the default display's home task on Thor, ignoring
                // launchDisplayId. Use a regular app task for explicit placement.
                // Preserve VIEW so the replacement can still handle an incoming friend link.
                if (action != Intent.ACTION_VIEW) action = Intent.ACTION_MAIN
                removeCategory(Intent.CATEGORY_HOME)
                if (action == Intent.ACTION_MAIN) addCategory(Intent.CATEGORY_LAUNCHER)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                putExtra(EXTRA_MENU_RELAUNCH_TARGET, target)
            }
            // Tear down this host before its replacement attaches artwork. Otherwise this
            // activity's later onStop can dismiss the replacement's shared artwork activity.
            menuRelaunchPending = true
            dualScreenManager.stop()
            startActivity(relaunch, options.toBundle())
            finish()
            true
        }.getOrElse {
            menuRelaunchPending = false
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                dualScreenManager.start()
            }
            false
        }
    }

    /**
     * Bring the menu to the front on its own display, or start it if it isn't running. An existing
     * menu is reused as it is, so pressing Home never reloads eOr.
     */
    private fun openMenuFromHome(): Boolean = runCatching {
        val target = dualScreenManager.requiredMenuDisplayId()
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                // Not CATEGORY_HOME: home intents stay on the default display.
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .putExtra(EXTRA_MENU_RELAUNCH_TARGET, target)
                .putExtra(EXTRA_FROM_HOME, true),
            ActivityOptions.makeBasic().setLaunchDisplayId(target).toBundle(),
        )
        true
    }.getOrDefault(false)

    /** Stop standing in for the menu and show it here, because it can't be opened elsewhere. */
    private fun showMenuInsteadOfAnchor() {
        homeAnchor = false
        initializeMenuUi()
        dualScreenManager.start()
    }

    /** If the user left Save Sync on, bring the Syncthing daemon back up when eOr launches. */
    private fun startSaveSyncIfEnabled() {
        lifecycleScope.launch {
            // Starts the daemon if Save Sync OR Friends is enabled; then bring friends up to date.
            syncEngineManager.refresh()
            if (settingsRepository.friendsEnabled.first() && syncthingController.isSupported()) {
                runCatching { friendRepository.publishMyProfile() }
                runCatching { friendRepository.refreshFriends() }
            }
        }
    }

    /** Parse an incoming eor://friend/... deep link and stage it for a user-confirmed add. */
    private fun handleFriendDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (intent.action != Intent.ACTION_VIEW) return
        if (!data.scheme.equals(com.gamelaunch.frontend.domain.friends.FriendCode.SCHEME, ignoreCase = true)) return
        com.gamelaunch.frontend.domain.friends.FriendCode.parse(data.toString())?.let { pendingFriendLink.offer(it) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (homeAnchor) {
            // Anything but a Home press here is our own request for the menu coming back to us.
            if (!intent.hasCategory(Intent.CATEGORY_HOME) || !openMenuFromHome()) showMenuInsteadOfAnchor()
            return
        }
        // A launcher can move our existing singleTask activity back onto its own display.
        // onCreate is skipped in that case, so enforce menu placement for warm opens too.
        if (relaunchOnMenuDisplayIfNeeded()) return
        val fromHome = intent.getBooleanExtra(EXTRA_FROM_HOME, false)
        if (fromHome) {
            // Home covered whatever was on the artwork display, a game included.
            externalAppSessionState.end()
            lifecycleScope.launch { runCatching { playSessionTracker.onReturnedToEor() } }
            dualScreenManager.bringArtworkToFront()
        } else if (intent.action == Intent.ACTION_MAIN &&
            (intent.hasCategory(Intent.CATEGORY_HOME) || intent.hasCategory(Intent.CATEGORY_LAUNCHER))
        ) {
            // Home can cover the artwork task without stopping the menu on the other display.
            // Reattach it on an explicit launcher return, even if menu placement did not change.
            dualScreenManager.dismiss()
            dualScreenManager.refresh()
        }
        // Android may deliver the intent before completing the task's display move.
        // Check again after that lifecycle transaction has finished.
        window.decorView.post {
            if (!isFinishing && !isDestroyed) relaunchOnMenuDisplayIfNeeded()
        }
        handleFriendDeepLink(intent)
        if (fromHome || intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            homeNavigationRequest.intValue++
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (homeAnchor) return
        // Display reparenting can finish after onNewIntent, delivering a configuration change.
        window.decorView.post {
            if (!isFinishing && !isDestroyed) relaunchOnMenuDisplayIfNeeded()
        }
    }

    override fun onStart() {
        super.onStart()
        if (homeAnchor) return
        externalAppSessionState.keepArtworkOnTop = false
        externalAppSessionState.setNowPlayingOnBottom(null)
        // Go on with artwork that was still on its way when Android closed eOr.
        lifecycleScope.launch(Dispatchers.IO) {
            if (!settingsRepository.isFirstLaunch.first()) artworkScrapeManager.resume()
        }
        // Back in eOr after a game on a single screen (or a cold start) — close any play session.
        lifecycleScope.launch { runCatching { playSessionTracker.onReturnedToEor() } }
        lifecycleScope.launch { runCatching { syncEngineManager.askOwnSyncthing() } }
        // Attach the artwork screen (if a second display is present). Skipped on the finishing
        // instance during a MENU_ON_SECONDARY relaunch.
        if (::dualScreenManager.isInitialized && !menuRelaunchPending && !isFinishing) {
            dualScreenManager.start()
        }
    }

    override fun onResume() {
        super.onResume()
        // Seen only while an app on the menu's display has made the artwork step aside. With no
        // content of its own, this instance then shows the plain splash background.
        if (homeAnchor) hideSystemBars()
        // The menu is gone (closed, or its display was removed): being home, bring it back. While it
        // is only covered by an app on its own display, leave that app alone.
        if (homeAnchor && currentMenu?.get() == null && !openMenuFromHome()) showMenuInsteadOfAnchor()
    }

    override fun onDestroy() {
        if (currentMenu?.get() === this) currentMenu = null
        if (::dualScreenManager.isInitialized) dualScreenManager.stop()
        super.onDestroy()
    }

    override fun onStop() {
        super.onStop()
        // Release the second screen while eOr is backgrounded (e.g. a game/emulator launched) so it
        // can take over the top panel; re-attached in onStart.
        if (::dualScreenManager.isInitialized) {
            val onAppsTab = artworkBus.state.value.idleSection ==
                TopScreenSection.APPS
            // A game on this (menu) panel keeps the artwork panel up for its Now Playing view.
            val gameOnMenuPanel = externalAppSessionState.nowPlayingOnBottom.value != null
            if (!(onAppsTab && externalAppSessionState.keepArtworkOnTop) && !gameOnMenuPanel) {
                dualScreenManager.stop()
            }
        }
    }

    /**
     * Keep the library in sync with FTP/SD-card additions while this Activity is visible.
     *
     * Full build polls every [FOREGROUND_LIBRARY_SCAN_INTERVAL_MS] so uploads appear live without
     * leaving Home. The lite build (LOW_POWER — weak RK356x chipsets) scans once per foreground
     * entry instead: continuous polling isn't worth the wakeups there, and additions are still
     * picked up on the next launch or resume.
     */
    private fun startLibraryRefreshWhileForeground() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                if (BuildConfig.LOW_POWER) {
                    launchLibraryScanner.scan()
                } else {
                    while (isActive) {
                        launchLibraryScanner.scan()
                        // The probe does no hashing or DB writes unless it finds a new path. Thirty
                        // seconds keeps FTP additions responsive without continuously walking the card.
                        delay(FOREGROUND_LIBRARY_SCAN_INTERVAL_MS)
                    }
                }
            }
        }
    }

    /**
     * Check for eOr and emulator updates on every return to the foreground (cold start included) AND
     * periodically while eOr stays in front. eOr is often the home app and can sit in the foreground
     * for hours, so a check that only ran in onStart could miss a release until the next app switch.
     * The loop ticks every [UPDATE_RETRY_MIN_INTERVAL_MS]; the throttles inside each check decide
     * whether it actually hits the network (a failed check retries on the next tick).
     */
    private fun startUpdateChecksWhileForeground() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    checkForUpdate()
                    checkEmulatorUpdates()
                    delay(UPDATE_RETRY_MIN_INTERVAL_MS)
                }
            }
        }
    }

    /**
     * Ask GitHub whether a newer release exists. If so, surface an in-app banner and — once per new
     * version — a system notification so users hear about it even outside the app.
     */
    private fun checkForUpdate() {
        val now = SystemClock.elapsedRealtime()
        // Hold off a full interval after a completed check, but only a short floor after a bare attempt
        // so a transient failure retries on the next foreground rather than burning the whole interval.
        if (now - lastUpdateSuccessMs < UPDATE_CHECK_INTERVAL_MS) return
        if (now - lastUpdateAttemptMs < UPDATE_RETRY_MIN_INTERVAL_MS) return
        lastUpdateAttemptMs = now
        lifecycleScope.launch {
            when (val result = checkForUpdateUseCase()) {
                is UpdateCheck.Available -> {
                    lastUpdateSuccessMs = now
                    updateState.value = result.update
                    val prefs = getSharedPreferences("app_updates", MODE_PRIVATE)
                    // Post the one-shot system notification once per version — but only mark the version
                    // notified if it actually posted, so a notification suppressed for a missing
                    // POST_NOTIFICATIONS grant still fires once the user grants it.
                    if (prefs.getString("notified_version", null) != result.update.versionName &&
                        notifyUpdate(result.update)
                    ) {
                        prefs.edit().putString("notified_version", result.update.versionName).apply()
                    }
                }
                UpdateCheck.UpToDate -> lastUpdateSuccessMs = now
                UpdateCheck.Failed -> Unit // leave the interval unarmed; the retry floor still applies
            }
        }
    }

    private fun checkEmulatorUpdates() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastEmulatorUpdateCheckMs < UPDATE_CHECK_INTERVAL_MS) return
        lastEmulatorUpdateCheckMs = now
        lifecycleScope.launch {
            // Respect the user's "Update notifications" toggle: when off, don't surface the launch
            // banner or post a system notification. (The Settings card still checks on demand.)
            val notificationsOn = settingsRepository.emulatorUpdateNotifications.first()
            val updates = runCatching { checkEmulatorUpdatesUseCase() }.getOrDefault(emptyList())
            // The banner shows once per new release, not on every start. Settings always lists them.
            val seen = getSharedPreferences(SEEN_EMULATOR_UPDATES, MODE_PRIVATE)
            val showBanner = notificationsOn && updates.hasUnseen { seen.getString(it, null) }
            emulatorUpdatesState.value = if (showBanner) updates else emptyList()
            if (!notificationsOn || updates.isEmpty()) return@launch
            // De-dupe the system notification by the exact set of pending package→version pairs, so
            // we only nag once per new batch of emulator releases.
            val signature = updates.sortedBy { it.packageName }
                .joinToString(",") { "${it.packageName}:${it.latestVersion}" }
            val prefs = getSharedPreferences("app_updates", MODE_PRIVATE)
            if (prefs.getString("notified_emulator_sig", null) != signature) {
                notifyEmulatorUpdates(updates)
                prefs.edit().putString("notified_emulator_sig", signature).apply()
            }
        }
    }

    private fun markEmulatorUpdatesSeen() {
        getSharedPreferences(SEEN_EMULATOR_UPDATES, MODE_PRIVATE).edit().apply {
            emulatorUpdatesState.value.forEach { putString(it.packageName, it.latestVersion) }
        }.apply()
    }

    private fun notifyEmulatorUpdates(updates: List<EmulatorUpdate>) {
        // The notification's job is to send the user into Obtainium to update — only post it when
        // Obtainium is installed (the in-app banner still handles the "set up Obtainium" case).
        if (!obtainiumLauncher.isInstalled()) return
        val channelId = "emulator_updates"
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Emulator updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val pending = PendingIntent.getActivity(
            this, 0,
            Intent(Intent.ACTION_VIEW, Uri.parse("obtainium://refresh")),
            PendingIntent.FLAG_IMMUTABLE
        )
        val title = "Emulator update${if (updates.size != 1) "s" else ""} available"
        val text = if (updates.size == 1) {
            "${updates[0].displayName} ${updates[0].latestVersion} — tap to update in Obtainium"
        } else {
            "${updates.size} emulators have updates — tap to update in Obtainium"
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_donkey_silhouette)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        nm.notify(1002, notification)
    }

    /** Posts the update notification; returns whether it was actually shown (false = suppressed). */
    private fun notifyUpdate(update: AppUpdate): Boolean {
        val channelId = "app_updates"
        val nm = getSystemService(NotificationManager::class.java) ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "App updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        // Android 13+ requires the runtime POST_NOTIFICATIONS grant to post.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false

        val pending = PendingIntent.getActivity(
            this, 0,
            Intent(Intent.ACTION_VIEW, Uri.parse(update.releaseUrl)),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_donkey_silhouette)
            .setContentTitle("Update available")
            .setContentText("eOr ${update.versionName} is available — tap to download")
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        nm.notify(1001, notification)
        return true
    }

    // Re-hide bars if Android temporarily shows them (e.g. swipe-from-edge)
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        } else {
            // Reset joystick tracking when we lose focus (e.g. launching a game) so a stale
            // non-neutral axis value can't leave a synthesized DPAD direction "held" on return.
            lastAxisX = 0f; lastAxisY = 0f; lastHatX = 0f; lastHatY = 0f
        }
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }


    /**
     * Convert left-stick and D-pad hat axis motion to discrete DPAD key events so
     * every screen's onKeyEvent handler gets a unified input stream regardless of
     * whether the user uses the physical D-pad or the analog stick.
     */
    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (ev.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
            && ev.action == MotionEvent.ACTION_MOVE) {

            val axisX = ev.getAxisValue(MotionEvent.AXIS_X)
            val axisY = ev.getAxisValue(MotionEvent.AXIS_Y)
            val hatX  = ev.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hatY  = ev.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val dead  = 0.5f

            injectIfCrossed(axisX, lastAxisX, dead, AndroidKeyEvent.KEYCODE_DPAD_RIGHT, AndroidKeyEvent.KEYCODE_DPAD_LEFT)
            injectIfCrossed(axisY, lastAxisY, dead, AndroidKeyEvent.KEYCODE_DPAD_DOWN,  AndroidKeyEvent.KEYCODE_DPAD_UP)
            injectIfCrossed(hatX,  lastHatX,  dead, AndroidKeyEvent.KEYCODE_DPAD_RIGHT, AndroidKeyEvent.KEYCODE_DPAD_LEFT)
            injectIfCrossed(hatY,  lastHatY,  dead, AndroidKeyEvent.KEYCODE_DPAD_DOWN,  AndroidKeyEvent.KEYCODE_DPAD_UP)

            lastAxisX = axisX; lastAxisY = axisY
            lastHatX  = hatX;  lastHatY  = hatY
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    /**
     * Emit DPAD key events for an axis as it crosses the dead zone. Critically this also injects
     * ACTION_UP when the axis returns to (or passes through) neutral, so a released D-pad/stick
     * produces a real KeyUp — without it the hold-to-scroll repeat would never be cancelled and the
     * UI would scroll forever. A direction flip (e.g. right → left) releases the old direction and
     * presses the new one in the same step.
     */
    private fun injectIfCrossed(cur: Float, prev: Float, dead: Float, posCode: Int, negCode: Int) {
        val curDir  = if (cur  > dead) 1 else if (cur  < -dead) -1 else 0
        val prevDir = if (prev > dead) 1 else if (prev < -dead) -1 else 0
        if (curDir == prevDir) return

        val now = SystemClock.uptimeMillis()
        fun send(action: Int, dir: Int) {
            val code = if (dir > 0) posCode else negCode
            dispatchKeyEvent(AndroidKeyEvent(now, now, action, code, 0))
        }
        // Release whatever direction was held, then press the new one (either may be neutral).
        if (prevDir != 0) send(AndroidKeyEvent.ACTION_UP, prevDir)
        if (curDir  != 0) send(AndroidKeyEvent.ACTION_DOWN, curDir)
    }

    private fun requestStoragePermissions() {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.POST_NOTIFICATIONS
            )
        } else if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
            // Android 6–10 also need the write grant to save media / create folders on shared storage.
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        permissionLauncher.launch(permissions)
    }

    /**
     * On Android 11+ (API 30), direct file access to SD cards requires
     * MANAGE_EXTERNAL_STORAGE ("All files access"). We send the user to the
     * system settings page once if it hasn't been granted yet.
     */
    private fun requestAllFilesAccessIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            !Environment.isExternalStorageManager()
        ) {
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                        data = Uri.parse("package:$packageName")
                    }
                )
            }.onFailure {
                // Fallback for devices that don't support the per-app page
                runCatching {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            }
        }
    }

    companion object {
        // The display a menu relaunch was aimed at; one attempt per target prevents a relaunch loop.
        private const val EXTRA_MENU_RELAUNCH_TARGET = "menu_relaunch_target"
        private const val NO_RELAUNCH_TARGET = Int.MIN_VALUE
        // Set when a Home press on the artwork display is passed on to the menu.
        private const val EXTRA_FROM_HOME = "from_home"
        // The instance showing the menu, so the home instance behind the artwork knows it is there.
        private var currentMenu: WeakReference<MainActivity>? = null
        private const val FOREGROUND_LIBRARY_SCAN_INTERVAL_MS = 30_000L
        private const val SEEN_EMULATOR_UPDATES = "seen_emulator_updates"

        // Minimum gap between foreground update checks. Long enough to spare GitHub's API during
        // rapid game-launch/return cycles, short enough to notice a new release soon after returning.
        private const val UPDATE_CHECK_INTERVAL_MS = 15 * 60 * 1000L
        // After a failed check, retry on the next foreground but no more often than this.
        private const val UPDATE_RETRY_MIN_INTERVAL_MS = 60 * 1000L
    }
}
