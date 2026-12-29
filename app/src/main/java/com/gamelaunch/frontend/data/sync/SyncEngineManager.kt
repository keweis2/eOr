package com.gamelaunch.frontend.data.sync

import android.content.Context
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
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
    private val ownSyncthing: OwnSyncthingApp,
    private val runConditions: RunConditions
) {
    private val mutex = Mutex()

    private suspend fun syncsSaves() =
        settingsRepository.saveSyncEnabled.first() && !settingsRepository.usesOwnSyncthing.first()

    /** What should be running right now. [waitingFor] says why save syncing is held back, if it is. */
    data class Plan(val savesOn: Boolean, val waitingFor: String?, val friendsOn: Boolean) {
        val syncSaves get() = savesOn && waitingFor == null
        val runEngine get() = syncSaves || friendsOn
        /** The service stays while saves wait: Android won't let eOr start it again from the background. */
        val runService get() = savesOn || friendsOn
    }

    private suspend fun currentPlan(): Plan {
        val saves = syncsSaves()
        return Plan(
            savesOn = saves,
            waitingFor = if (!saves) null else runConditions.unmetReason(
                settingsRepository.syncWifiOnly.first(), settingsRepository.syncChargingOnly.first()
            ),
            friendsOn = settingsRepository.friendsEnabled.first()
        )
    }

    /** The current plan, then each new one as settings, the network or the charger change. */
    val plans: Flow<Plan> = merge(
        settingsRepository.saveSyncEnabled,
        settingsRepository.usesOwnSyncthing,
        settingsRepository.friendsEnabled,
        settingsRepository.syncWifiOnly,
        settingsRepository.syncChargingOnly,
        runConditions.changes()
    ).map { currentPlan() }.distinctUntilChanged()

    suspend fun ensureRunning() {
        if (syncthingController.isSupported()) SyncthingService.start(context, currentPlan())
    }

    /**
     * Start if any feature needs the daemon, otherwise stop it. Read persisted flags to decide. When
     * only Friends needs it, or saves are waiting for Wi-Fi or a charger, the save folders are paused.
     */
    suspend fun refresh() {
        val started = mutex.withLock {
            val plan = currentPlan()
            val supported = syncthingController.isSupported()
            if (plan.runService && supported) SyncthingService.start(context, plan)
            else SyncthingService.stop(context)
            plan.runEngine && supported
        }
        if (!started || syncthingController.awaitDeviceId() == null) return
        // If it was already running, the start above changed nothing, so tell the live daemon. Read the
        // choice again: the player may have changed it while the daemon was coming up.
        mutex.withLock { syncthingController.setSaveFoldersPaused(!currentPlan().syncSaves) }
    }

    /** eOr opened or a game ended: let the player's own Syncthing app sync, if they chose that. */
    suspend fun askOwnSyncthing() {
        if (settingsRepository.usesOwnSyncthing.first()) ownSyncthing.askToRun()
    }
}
