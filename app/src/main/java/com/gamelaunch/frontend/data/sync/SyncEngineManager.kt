package com.gamelaunch.frontend.data.sync

import android.content.Context
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single owner of the embedded Syncthing daemon's run state. Both Save Sync and Friends need the same
 * daemon, so neither may stop it unilaterally — the service should run whenever *either* feature is on.
 * Callers persist their enabled flag first, then call [refresh]; [ensureRunning] is an idempotent start.
 */
@Singleton
class SyncEngineManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val syncthingController: SyncthingController,
    private val ownSyncthing: OwnSyncthingApp
) {
    private val mutex = Mutex()

    private suspend fun syncsSaves() =
        settingsRepository.saveSyncEnabled.first() && !settingsRepository.usesOwnSyncthing.first()

    suspend fun ensureRunning() {
        if (syncthingController.isSupported()) SyncthingService.start(context, syncsSaves())
    }

    /**
     * Start if any feature needs the daemon, otherwise stop it. Read persisted flags to decide. When
     * only Friends needs it, the save folders are paused so they stop syncing too.
     */
    suspend fun refresh() {
        val started = mutex.withLock {
            val saves = syncsSaves()
            val needed = saves || settingsRepository.friendsEnabled.first()
            if (needed && syncthingController.isSupported()) SyncthingService.start(context, saves)
            else SyncthingService.stop(context)
            needed && syncthingController.isSupported()
        }
        if (!started || syncthingController.awaitDeviceId() == null) return
        // If it was already running, the start above changed nothing, so tell the live daemon. Read the
        // choice again: the player may have changed it while the daemon was coming up.
        mutex.withLock { syncthingController.setSaveFoldersPaused(!syncsSaves()) }
    }

    /** eOr opened or a game ended: let the player's own Syncthing app sync, if they chose that. */
    suspend fun askOwnSyncthing() {
        if (settingsRepository.usesOwnSyncthing.first()) ownSyncthing.askToRun()
    }
}
