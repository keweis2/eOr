package com.gamelaunch.frontend.domain.usecase

import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.image.StorageArrival
import com.gamelaunch.frontend.util.StorageUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Each time eOr is opened or returned to (returning users only — the very first run goes through
 * [FirstRunSetupManager]), quietly pick up newly-installed Android games, new Steam-library
 * entries, and new ROMs. The ROM folder uses a fast, no-hash probe first
 * ([ScanRomsUseCase.checkLibrary]), so the expensive full ROM scan only runs when there's actually something new on disk.
 *
 * Home reflects additions live because its lists are Room-backed.
 */
@Singleton
class LaunchLibraryScanner @Inject constructor(
    private val scanRomsUseCase: ScanRomsUseCase,
    private val scanAndroidGamesUseCase: ScanAndroidGamesUseCase,
    private val scanSteamLibraryUseCase: ScanSteamLibraryUseCase,
    private val settingsRepository: SettingsRepository
) {
    // True only while the (potentially slow) full ROM scan runs, so Home can show a lightweight
    // "scanning for new games" indicator. The sub-second Android/Steam refreshes don't flip it.
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

    private var gamesNamed = false

    /**
     * Run one library refresh. The foreground lifecycle owner calls this sequentially, so this
     * class does not need to own a polling job or synchronize overlapping scans.
     */
    suspend fun scan() {
        // Never fight the first-run setup pipeline — onboarding owns the initial full scan.
        if (settingsRepository.isFirstLaunch.first()) return

        // Once per launch is enough: a game that's added later gets its name in the scan.
        if (!gamesNamed) {
            gamesNamed = runCatching { scanRomsUseCase.nameGamesShownByFileName() }.isSuccess
        }

        // Android + Steam: cheap and idempotent — refresh quietly to catch new installs / entries.
        runCatching { scanAndroidGamesUseCase().collect { } }
        scanSteam()

        // ROMs: only run the hashing full scan when the disk and database path sets differ.
        val romPath = settingsRepository.romRootPath.first()
        // Right after the device starts, the SD card may not be there yet. This is the only check
        // until the player leaves eOr and comes back, so wait for the card.
        val storedPath = StorageUtils.resolveStoredPath(romPath)
        if (StorageArrival.isAwaited(storedPath)) {
            StorageArrival.await(storedPath)
            scanSteam()
        }
        val romLibraryChanged = romPath.isNotBlank() && romLibraryChanged(romPath)
        if (romLibraryChanged) {
            _isScanning.value = true
            try {
                runCatching { scanRomsUseCase(romPath).collect { } }
            } finally {
                _isScanning.value = false
            }
        } else if (romPath.isNotBlank()) {
            // A ROM may already be known even though its embedded cover could not be read earlier
            // (partial upload, missing keys, transient I/O). Retry those misses without hashing the
            // entire library merely because its path set is unchanged.
            runCatching {
                scanRomsUseCase.retryMissingEmbeddedArtwork(romPath, ROM_UPLOAD_QUIET_PERIOD_MS)
            }
        }
    }

    private suspend fun scanSteam() {
        if (settingsRepository.steamLibraryPath.first().isBlank()) return
        runCatching { scanSteamLibraryUseCase().collect { } }
    }

    /** Looks again while a game is still being copied, but not forever: a file's date can be wrong. */
    private suspend fun romLibraryChanged(romPath: String): Boolean {
        repeat(MAX_COPY_CHECKS) { check ->
            if (check > 0) delay(ROM_UPLOAD_QUIET_PERIOD_MS)
            val result = runCatching { scanRomsUseCase.checkLibrary(romPath, ROM_UPLOAD_QUIET_PERIOD_MS) }
                .getOrDefault(LibraryCheck.UNCHANGED)
            if (result != LibraryCheck.STILL_COPYING) return result == LibraryCheck.CHANGED
        }
        return false
    }

    private companion object {
        // Long enough to avoid importing a file between the write bursts of a copy.
        const val ROM_UPLOAD_QUIET_PERIOD_MS = 10_000L
        const val MAX_COPY_CHECKS = 12
    }
}
