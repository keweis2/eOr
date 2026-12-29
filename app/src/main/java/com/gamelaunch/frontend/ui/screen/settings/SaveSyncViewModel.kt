package com.gamelaunch.frontend.ui.screen.settings

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gamelaunch.frontend.data.sync.BackupResult
import com.gamelaunch.frontend.data.sync.ConflictFile
import com.gamelaunch.frontend.data.sync.OwnSyncthingApp
import com.gamelaunch.frontend.data.sync.RunConditions
import com.gamelaunch.frontend.data.sync.SaveFilesManager
import com.gamelaunch.frontend.data.sync.SyncEngineManager
import com.gamelaunch.frontend.data.sync.SyncthingController
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.domain.sync.EmulatorSyncStatus
import com.gamelaunch.frontend.domain.sync.SaveLocationRegistry
import com.gamelaunch.frontend.domain.sync.SyncReadiness
import com.gamelaunch.frontend.launcher.PackageManagerHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Save Sync: master on/off toggle, emulator sync-readiness detection, the embedded Syncthing engine
 * (device ID + pairing), auto-registration of Ready save folders, a one-time pre-sync backup,
 * conflict resolution, and run conditions (Wi-Fi only / while charging). Or, for players who already
 * use Syncthing, handing all of that to their own app.
 */
@HiltViewModel
class SaveSyncViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val packageManagerHelper: PackageManagerHelper,
    private val settingsRepository: SettingsRepository,
    private val syncthingController: SyncthingController,
    private val saveFilesManager: SaveFilesManager,
    private val syncEngineManager: SyncEngineManager,
    private val runConditions: RunConditions,
    private val ownSyncthing: OwnSyncthingApp
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val statuses: List<EmulatorSyncStatus> = emptyList(),
        val enabled: Boolean = false,
        val engineSupported: Boolean = true,
        val engineRunning: Boolean = false,
        val engineStarting: Boolean = false,
        val deviceId: String? = null,
        val engineError: String? = null,
        val linkResult: String? = null,
        val backup: BackupResult? = null,
        val conflicts: List<ConflictFile> = emptyList(),
        val wifiOnly: Boolean = false,
        val chargingOnly: Boolean = false,
        val usesOwnSyncthing: Boolean = false,
        val ownSyncthingInstalled: Boolean = false,
        val ownSyncthingCanBeAsked: Boolean = true,
        val ownSyncthingCheck: OwnSyncthingCheck? = null
    )

    enum class OwnSyncthingCheck { CHECKING, RUNNING, NOT_SEEN }

    private var engineJob: Job? = null

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    init {
        viewModelScope.launch {
            val enabled = settingsRepository.saveSyncEnabled.first()
            val wifi = settingsRepository.syncWifiOnly.first()
            val charging = settingsRepository.syncChargingOnly.first()
            val own = settingsRepository.usesOwnSyncthing.first()
            val statuses = computeStatuses()
            _uiState.update {
                it.copy(
                    loading = false,
                    usesOwnSyncthing = own,
                    engineSupported = syncthingController.isSupported(),
                    enabled = enabled,
                    wifiOnly = wifi,
                    chargingOnly = charging,
                    statuses = statuses
                )
            }
            // Follow the settings, Wi-Fi and the charger for as long as this page is open.
            if (syncthingController.isSupported()) syncEngineManager.plans.collect { plan ->
                if (!plan.savesOn || !_uiState.value.enabled) return@collect
                if (plan.waitingFor == null) startEngine() else waitFor(plan.waitingFor)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }
            val statuses = computeStatuses()
            _uiState.update { it.copy(loading = false, statuses = statuses) }
        }
    }

    private suspend fun computeStatuses(): List<EmulatorSyncStatus> = withContext(Dispatchers.IO) {
        val installed = SaveLocationRegistry.specs
            .flatMap { it.packages }
            .filter { packageManagerHelper.isPackageInstalled(it) }
            .toSet()
        val appDataBlocked = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        SaveLocationRegistry.resolve(installed, appDataBlocked)
    }

    /** Master toggle: persist, then start or stop the engine accordingly. */
    fun setEnabled(on: Boolean) {
        _uiState.update { it.copy(enabled = on, engineError = null) }
        if (!on) return stopEngine { settingsRepository.setSaveSyncEnabled(false) }
        viewModelScope.launch {
            settingsRepository.setSaveSyncEnabled(true) // first: the engine manager reads it back
            startEngine()
        }
    }

    /** "I already use Syncthing": eOr's own save syncing stops before the player's app takes over. */
    fun setUsesOwnSyncthing(on: Boolean) {
        _uiState.update {
            it.copy(usesOwnSyncthing = on, enabled = false, engineError = null, conflicts = emptyList(), ownSyncthingCheck = null)
        }
        stopEngine { settingsRepository.setUsesOwnSyncthing(on) }
    }

    /** The player may have just installed the app or changed its battery setting, and come back. */
    fun refreshOwnSyncthing() {
        _uiState.update {
            it.copy(ownSyncthingInstalled = ownSyncthing.isInstalled(), ownSyncthingCanBeAsked = ownSyncthing.canBeAsked())
        }
    }

    fun openOwnSyncthing() = ownSyncthing.open()

    fun openBatterySettings() = ownSyncthing.openBatterySettings()

    fun checkOwnSyncthing() {
        if (_uiState.value.ownSyncthingCheck == OwnSyncthingCheck.CHECKING) return
        _uiState.update { it.copy(ownSyncthingCheck = OwnSyncthingCheck.CHECKING) }
        viewModelScope.launch {
            val running = ownSyncthing.askAndWaitUntilRunning()
            _uiState.update {
                it.copy(ownSyncthingCheck = if (running) OwnSyncthingCheck.RUNNING else OwnSyncthingCheck.NOT_SEEN)
            }
        }
    }

    fun setWifiOnly(on: Boolean) {
        _uiState.update { it.copy(wifiOnly = on) }
        viewModelScope.launch { settingsRepository.setSyncWifiOnly(on) }
    }

    fun setChargingOnly(on: Boolean) {
        _uiState.update { it.copy(chargingOnly = on) }
        viewModelScope.launch { settingsRepository.setSyncChargingOnly(on) }
    }

    private fun waitFor(reason: String) {
        stopEngine()
        _uiState.update { it.copy(engineError = reason) }
    }

    private fun startEngine() {
        val s = _uiState.value
        if (s.engineStarting || s.engineRunning) return
        if (!syncthingController.isSupported()) {
            _uiState.update { it.copy(engineError = "Sync engine isn't available for this device.") }
            return
        }
        runConditions.unmetReason(s.wifiOnly, s.chargingOnly)?.let { return waitFor(it) }
        _uiState.update { it.copy(engineStarting = true, engineError = null) }
        engineJob = viewModelScope.launch {
            syncEngineManager.ensureRunning()
            val id = syncthingController.awaitDeviceId()
            if (id == null) {
                _uiState.update { it.copy(engineStarting = false, engineError = "Engine didn't respond in time.") }
                return@launch
            }
            val folders = readyFolders(_uiState.value.statuses)
            var backup = _uiState.value.backup
            if (folders.isNotEmpty()) {
                // Safety backup of each folder before its first sync could touch existing saves.
                withContext(Dispatchers.IO) { saveFilesManager.backupNewFolders(folders) }
                    ?.let { backup = it }
                syncthingController.configureFolders(folders)
            }
            val conflicts = withContext(Dispatchers.IO) { saveFilesManager.findConflicts(folders) }
            _uiState.update {
                it.copy(
                    engineStarting = false,
                    engineRunning = true,
                    deviceId = id,
                    backup = backup,
                    conflicts = conflicts
                )
            }
        }
    }

    /** [saveChoice] runs first, because the engine manager decides from the saved settings. */
    private fun stopEngine(saveChoice: suspend () -> Unit = {}) {
        // Only actually stops the daemon if Friends isn't using it too.
        val job = engineJob // a later start has its own job, which this mustn't cancel
        viewModelScope.launch {
            // Finish even if the player leaves this page: a half-stopped engine could keep syncing.
            withContext(NonCancellable) {
                saveChoice()
                job?.cancelAndJoin()
                syncEngineManager.refresh()
            }
        }
        _uiState.update { it.copy(engineRunning = false, engineStarting = false, deviceId = null) }
    }

    /** Link another device by its Syncthing ID (scanned or pasted) so folders sync with it. */
    fun linkDevice(deviceId: String) {
        val id = deviceId.trim()
        if (id.isBlank()) return
        viewModelScope.launch {
            val ok = syncthingController.addPeer(id)
            _uiState.update {
                it.copy(linkResult = if (ok) "Device linked — sync will begin when it's online." else "Couldn't link that device ID.")
            }
        }
    }

    /** A save can clash at any moment while syncing, so the open page looks again now and then. */
    suspend fun watchConflicts() {
        while (true) {
            delay(CONFLICT_CHECK_MS)
            val ui = _uiState.value
            if (ui.loading || !ui.enabled || ui.usesOwnSyncthing) continue
            val conflicts = withContext(Dispatchers.IO) { saveFilesManager.findConflicts(readyFolders(ui.statuses)) }
            _uiState.update { if (it.enabled && !it.usesOwnSyncthing) it.copy(conflicts = conflicts) else it }
        }
    }

    fun resolveConflict(conflict: ConflictFile, keep: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { saveFilesManager.resolveConflict(conflict.path, keep) }
            val folders = readyFolders(_uiState.value.statuses)
            val conflicts = withContext(Dispatchers.IO) { saveFilesManager.findConflicts(folders) }
            _uiState.update { it.copy(conflicts = conflicts) }
        }
    }

    /** Ready shared-storage folders → Syncthing folders with stable IDs shared across devices. */
    private fun readyFolders(statuses: List<EmulatorSyncStatus>): List<SyncthingController.SyncFolder> =
        statuses.filter { it.readiness == SyncReadiness.READY }.flatMap { st ->
            st.syncableDirs.map { dir ->
                val base = dir.substringAfterLast('/')
                val slug = "${st.spec.displayName}-$base"
                    .lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                SyncthingController.SyncFolder(
                    id = "${SyncthingController.EOR_FOLDER_PREFIX}$slug",
                    label = "${st.spec.displayName} $base",
                    path = dir
                )
            }
        }

    private companion object {
        const val CONFLICT_CHECK_MS = 5_000L
    }
}
