package com.gamelaunch.frontend.domain.usecase

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gamelaunch.frontend.R
import com.gamelaunch.frontend.data.scrape.ArtworkScrape
import com.gamelaunch.frontend.data.scrape.ArtworkScrapeManager
import com.gamelaunch.frontend.data.scrape.ArtworkScrapeRequest
import com.gamelaunch.frontend.data.scrape.ScrapePhase
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.domain.repository.EmulatorRepository
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** One item on the first-run setup checklist. */
sealed class SetupStep {
    object Pending : SetupStep()
    data class Running(val done: Int = 0, val total: Int = 0, val detail: String = "") : SetupStep()
    data class Done(val summary: String) : SetupStep()
    data class Failed(val message: String) : SetupStep()

    val isSettled: Boolean get() = this is Done || this is Failed
}

/** One row of the finished-setup summary: a system, its game count and the emulator that will run it. */
data class SetupSystemSummary(val platformId: String, val name: String, val games: Int, val emulator: String?)

data class FirstRunSetupState(
    val started: Boolean = false,
    val romScan: SetupStep = SetupStep.Pending,
    val emulatorDetect: SetupStep = SetupStep.Pending,
    val androidScan: SetupStep = SetupStep.Pending,
    val mediaScan: SetupStep = SetupStep.Pending,
    /** False when the user opted out of online artwork downloads (local import only). */
    val downloadingArtwork: Boolean = true,
    /** Systems found, most games first — filled once ROM scan + emulator detection are done. */
    val systems: List<SetupSystemSummary> = emptyList()
) {
    /** The scans the user must wait for before entering the app (everything but media). */
    val requiredStepsSettled: Boolean
        get() = romScan.isSettled && emulatorDetect.isSettled && androidScan.isSettled
}

/**
 * Runs the first-launch setup pipeline: ROM scan → emulator detection → Android games scan →
 * media import/download. Lives in its own application-scoped coroutine (not a viewModelScope) so
 * the media download keeps going when the user leaves onboarding early; if they do, we post a
 * notification when it finishes.
 */
@Singleton
class FirstRunSetupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanRomsUseCase: ScanRomsUseCase,
    private val scanAndroidGamesUseCase: ScanAndroidGamesUseCase,
    private val artworkScrapes: ArtworkScrapeManager,
    private val importEsdeMediaUseCase: ImportEsdeMediaUseCase,
    private val emulatorRepository: EmulatorRepository,
    private val settingsRepository: SettingsRepository,
    private val gameRepository: GameRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(FirstRunSetupState())
    val state: StateFlow<FirstRunSetupState> = _state

    @Volatile private var notifyWhenMediaDone = false

    // Whether the user agreed to download missing artwork online. When false the media step only
    // imports what already exists in their media folder (e.g. an ES-DE library) — no network.
    @Volatile private var downloadArtwork = true

    @Volatile private var mediaJob: Job? = null
    @Volatile private var mediaStopped = false
    @Volatile private var mediaScrape: ArtworkScrape? = null

    /** Kick off the pipeline. Safe to call more than once — only the first call starts it. */
    fun start(downloadArtwork: Boolean = true) {
        if (_state.value.started) return
        this.downloadArtwork = downloadArtwork
        _state.update { it.copy(started = true, downloadingArtwork = downloadArtwork) }
        scope.launch { runPipeline() }
    }

    /**
     * Forget this run so setup can start over — used when the user steps back from the build screen
     * to change folders, and by "Run setup again" in Settings. Stops any artwork download in flight.
     * Library data isn't touched; the next ROM scan reconciles it with the (possibly new) folder.
     */
    fun reset() {
        mediaJob?.cancel()
        stopMediaScrape()
        mediaJob = null
        mediaStopped = false
        notifyWhenMediaDone = false
        _state.value = FirstRunSetupState()
    }

    /** Stop the online artwork download. Anything already imported or downloaded is kept. */
    fun stopMediaDownload() {
        if (_state.value.mediaScan.isSettled) return
        mediaStopped = true
        mediaJob?.cancel()
        stopMediaScrape()
        _state.update { it.copy(mediaScan = SetupStep.Done(STOPPED)) }
    }

    private fun stopMediaScrape() {
        mediaScrape?.let(artworkScrapes::stop)
        mediaScrape = null
    }

    /**
     * The user entered the app while the media scan was still running: finish it in the
     * background and post a notification when it completes.
     */
    fun notifyWhenMediaScanFinishes() {
        if (_state.value.mediaScan.isSettled) return
        notifyWhenMediaDone = true
    }

    /** Re-run any steps that failed (already-completed steps are left as-is). */
    fun retry() {
        _state.update {
            it.copy(
                romScan = it.romScan.resetIfFailed(),
                emulatorDetect = it.emulatorDetect.resetIfFailed(),
                androidScan = it.androidScan.resetIfFailed(),
                mediaScan = it.mediaScan.resetIfFailed()
            )
        }
        scope.launch { runPipeline() }
    }

    private fun SetupStep.resetIfFailed(): SetupStep = if (this is SetupStep.Failed) SetupStep.Pending else this

    private suspend fun runPipeline() {
        // 1 · ROM library scan
        runCatching {
            if (_state.value.romScan is SetupStep.Done) return@runCatching
            val romPath = settingsRepository.romRootPath.first()
            var added = 0
            scanRomsUseCase(romPath).collect { p ->
                added = p.added
                _state.update { it.copy(romScan = SetupStep.Running(p.scanned, p.total, p.currentFile)) }
            }
            _state.update { it.copy(romScan = SetupStep.Done("Found $added game${if (added == 1) "" else "s"}")) }
        }.onFailure { e ->
            _state.update { it.copy(romScan = SetupStep.Failed(e.message ?: "ROM scan failed")) }
        }

        // 2 · Emulator detection for the scanned systems
        runCatching {
            if (_state.value.emulatorDetect is SetupStep.Done) return@runCatching
            _state.update { it.copy(emulatorDetect = SetupStep.Running(detail = "Looking for installed emulators…")) }
            val configured = emulatorRepository.autoDetectAndAssign()
            val found = emulatorRepository.getInstalledEmulators().count { it.isInstalled }
            _state.update {
                it.copy(emulatorDetect = SetupStep.Done(
                    "Found $found emulator${if (found == 1) "" else "s"} · configured $configured system${if (configured == 1) "" else "s"}"
                ))
            }
        }.onFailure { e ->
            _state.update { it.copy(emulatorDetect = SetupStep.Failed(e.message ?: "Emulator detection failed")) }
        }

        // 3 · Installed Android games
        runCatching {
            if (_state.value.androidScan is SetupStep.Done) return@runCatching
            var added = 0
            scanAndroidGamesUseCase().collect { p ->
                added = p.added
                _state.update { it.copy(androidScan = SetupStep.Running(p.scanned, p.total, p.currentFile)) }
            }
            _state.update { it.copy(androidScan = SetupStep.Done("Found $added Android game${if (added == 1) "" else "s"}")) }
        }.onFailure { e ->
            _state.update { it.copy(androidScan = SetupStep.Failed(e.message ?: "Android game scan failed")) }
        }

        runCatching {
            val systems = summarizeSystems()
            // The scan's own count is games *added* this run, which reads wrong on a re-run (or after
            // an interrupted first run): report the whole library instead.
            val total = systems.sumOf { it.games }
            _state.update {
                it.copy(
                    systems = systems,
                    romScan = if (it.romScan is SetupStep.Done && total > 0)
                        SetupStep.Done("$total game${if (total == 1) "" else "s"} in your library")
                    else it.romScan
                )
            }
        }

        // 4 · Media: import anything already in the media folder, then (only if the user opted in)
        // download the rest. Its own job so the user can stop it from the setup screen.
        if (_state.value.mediaScan !is SetupStep.Done && !mediaStopped && mediaJob?.isActive != true) {
            mediaJob = scope.launch { runMediaStep() }
        }
    }

    private suspend fun runMediaStep() {
        try {
            var imported = 0
            val mediaPath = settingsRepository.mediaStoragePath.first()
            if (mediaPath.isNotBlank()) {
                _state.update { it.copy(mediaScan = SetupStep.Running(detail = "Checking folder for existing media…")) }
                importEsdeMediaUseCase(mediaPath).collect { status ->
                    if (status is EsdeImportStatus.Complete) imported = status.matched
                }
            }

            val summary = if (downloadArtwork) {
                // The same runner as a scrape from Settings, so it goes on during a game and the
                // two never run at once. This class tells the user when it's done.
                val scrape = artworkScrapes.start(ArtworkScrapeRequest(), announce = false)
                mediaScrape = scrape
                val end = scrape.state.first { s ->
                    s.batch?.let { b ->
                        _state.update { it.copy(mediaScan = SetupStep.Running(b.completed, b.total, b.currentGameTitle)) }
                    }
                    s.phase.isOver
                }
                mediaScrape = null
                if (end.phase == ScrapePhase.STOPPED) {  // from the notification or Home
                    _state.update { it.copy(mediaScan = SetupStep.Done(STOPPED)) }
                    return
                }
                if (end.phase == ScrapePhase.FAILED) error("Media download failed")
                val found = end.batch?.succeeded ?: 0
                buildString {
                    append("Downloaded media for $found game${if (found == 1) "" else "s"}")
                    if (imported > 0) append(" · imported $imported")
                }
            } else if (imported > 0) {
                "Imported media for $imported game${if (imported == 1) "" else "s"}"
            } else {
                "Skipped — download artwork anytime in Settings"
            }
            _state.update { it.copy(mediaScan = SetupStep.Done(summary)) }
            if (notifyWhenMediaDone) postMediaDoneNotification(summary)
        } catch (e: CancellationException) {
            throw e  // stopMediaDownload() already recorded the outcome
        } catch (e: Throwable) {
            _state.update { it.copy(mediaScan = SetupStep.Failed(e.message ?: "Media download failed")) }
            if (notifyWhenMediaDone) postMediaDoneNotification("Media download stopped: ${e.message ?: "error"}")
        }
    }

    private suspend fun summarizeSystems(): List<SetupSystemSummary> {
        val counts = gameRepository.getPlatformCounts().first()
        val mappings = emulatorRepository.getAllMappings().first().associateBy { it.platformId }
        val names = emulatorRepository.getInstalledEmulators()
            .filter { it.isInstalled }.associate { it.packageName to it.displayName }
        return counts.filter { (id, n) -> n > 0 && id != "android" }.map { (id, n) ->
            val pkg = mappings[id]?.packageName
            SetupSystemSummary(
                platformId = id,
                name = PlatformDefinitions.byId[id]?.displayName ?: id,
                games = n,
                emulator = pkg?.let { names[it] }  // null = no installed emulator for it yet
            )
        }.sortedByDescending { it.games }
    }

    private fun postMediaDoneNotification(summary: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val nm = NotificationManagerCompat.from(context)
        nm.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName("Setup")
                .setDescription("First-time setup progress")
                .build()
        )
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        runCatching {
            nm.notify(
                NOTIFICATION_ID,
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_donkey_silhouette)
                    .setContentTitle("Your library is ready")
                    .setContentText(summary)
                    .setContentIntent(contentIntent)
                    .setAutoCancel(true)
                    .build()
            )
        }
    }

    private companion object {
        const val STOPPED = "Stopped — download more anytime in Settings"
        const val CHANNEL_ID = "first_run_setup"
        const val NOTIFICATION_ID = 2001
    }
}
