package com.gamelaunch.frontend.ui.screen.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.gamelaunch.frontend.domain.sync.SyncReadiness
import com.gamelaunch.frontend.ui.component.QrCode
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

/** Save Sync: keep saves the same on all your devices. */
@Composable
internal fun SaveSyncSettings(vm: SaveSyncViewModel, onBack: () -> Unit, open: (SettingsPage) -> Unit) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.refreshOwnSyncthing()
        onPauseOrDispose { }
    }
    WatchConflicts(vm)
    SettingsDetailScaffold(SettingsCategory.SAVE_SYNC.title, onBack, help = SettingsCategory.SAVE_SYNC.summary) {
        if (ui.loading) {
            // Wait for the saved choice, so eOr's own switch doesn't flash up for someone who opted out.
            SettingsNote("Loading…")
            return@SettingsDetailScaffold
        }
        if (!ui.usesOwnSyncthing) {
            SettingsGroup {
                SwitchRow(
                    "Save Sync", ui.enabled, vm::setEnabled,
                    when {
                        !ui.engineSupported -> "Doesn't work with this device's processor"
                        !ui.enabled -> "Off"
                        ui.engineStarting -> "Starting…"
                        ui.engineError != null -> ui.engineError
                        ui.engineRunning -> "Running"
                        else -> "On"
                    },
                    help = "Keeps your game saves the same on all your devices.",
                    enabled = ui.engineSupported,
                )
                if (ui.enabled) {
                    LinkRow(
                        "My devices", if (ui.deviceId != null) "Link another device" else "Ready once Save Sync runs",
                        help = "Link your other handheld, phone or tablet.",
                    ) { open(SettingsPage.SYNC_DEVICES) }
                }
                val ready = ui.statuses.count { it.readiness == SyncReadiness.READY }
                val other = ui.statuses.size - ready
                LinkRow(
                    "Emulators",
                    when {
                        ui.statuses.isEmpty() -> "None found"
                        other == 0 -> "$ready ready"
                        else -> "$ready ready, $other not yet"
                    },
                    help = "Which emulators eOr can sync on this device.",
                ) { open(SettingsPage.SYNC_EMULATORS) }
                if (ui.conflicts.isNotEmpty()) {
                    LinkRow(
                        "Conflicts", "${count(ui.conflicts.size, "save")} ${if (ui.conflicts.size == 1) "needs" else "need"} your choice",
                        help = "The same save changed on two devices. Pick the one to keep.",
                    ) { open(SettingsPage.SYNC_CONFLICTS) }
                }
            }
            if (ui.enabled) {
                SettingsGroup {
                    SwitchRow("Only on Wi-Fi", ui.wifiOnly, vm::setWifiOnly, help = "Never uses mobile data for saves.")
                    SwitchRow("Only while charging", ui.chargingOnly, vm::setChargingOnly, help = "Saves battery. Your saves sync later.")
                }
                ui.backup?.let { backup ->
                    SettingsNote(
                        when {
                            backup.failed > 0 -> "Couldn't back up ${count(backup.failed, "save folder")}. eOr will try again next time."
                            backup.backedUp > 0 -> "Backed up ${count(backup.backedUp, "save folder")} first."
                            else -> "No existing saves needed backing up."
                        },
                        if (backup.failed > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        SettingsGroup {
            LinkRow(
                "I already use Syncthing", if (ui.usesOwnSyncthing) "On" else "Off",
                help = "For players who sync with the Syncthing-Fork app.",
            ) { open(SettingsPage.OWN_SYNCTHING) }
        }
    }
}

@Composable
internal fun SyncDevicesSettings(vm: SaveSyncViewModel, onBack: () -> Unit) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result -> result.contents?.let(vm::linkDevice) }
    var showCode by rememberSaveable { mutableStateOf(false) }
    var peer by rememberSaveable { mutableStateOf("") }
    SettingsDetailScaffold(SettingsPage.SYNC_DEVICES.title, onBack, help = "Link your other handheld, phone or tablet.") {
        val id = ui.deviceId
        if (id == null) {
            SettingsNote(ui.engineError ?: "Save Sync is starting. This page fills in when it runs.")
            return@SettingsDetailScaffold
        }
        SettingsNote("Open this page on both devices, and add each one's code on the other.")
        SettingsNote(
            "Only link your own devices, because a linked device can change your saves. Never add an ID someone else sent you.",
            MaterialTheme.colorScheme.error,
        )
        ui.linkResult?.let { SettingsNote(it, MaterialTheme.colorScheme.onSurface) }
        SettingsGroup {
            ActionRow("Show my code", if (showCode) "Hide" else "Show", "Scan it with your other device") { showCode = !showCode }
            if (showCode) {
                Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) { QrCode(id, size = 190.dp) }
                Text(
                    id, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            ActionRow("Scan a code", "Scan", "Uses the camera") {
                scanner.launch(
                    ScanOptions().apply {
                        setOrientationLocked(false)
                        setBeepEnabled(false)
                        setPrompt("Point at the code on your other device")
                    }
                )
            }
        }
        SettingsGroup {
            SettingsTextField("Or type a device ID", peer, { peer = it })
            ActionRow("Link this device", "Link", enabled = peer.isNotBlank()) {
                vm.linkDevice(peer)
                peer = ""
            }
        }
    }
}

@Composable
internal fun SyncEmulatorsSettings(vm: SaveSyncViewModel, onBack: () -> Unit) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsPage.SYNC_EMULATORS.title, onBack, help = "Which emulators eOr can sync on this device.") {
        SettingsNote("Android keeps some emulators' saves private, so eOr can't sync those.")
        SettingsGroup {
            if (ui.statuses.isEmpty()) InfoRow("No emulators found that eOr knows how to sync")
            ui.statuses.forEach { status ->
                InfoRow(status.spec.displayName, status.message) {
                    Text(
                        when (status.readiness) {
                            SyncReadiness.READY -> "Ready"
                            SyncReadiness.NEEDS_SETUP -> "Needs setup"
                            SyncReadiness.BLOCKED -> "Blocked"
                        },
                        fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                        color = if (status.readiness == SyncReadiness.READY) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Keeps the list of clashes up to date while the page is on screen. */
@Composable
private fun WatchConflicts(vm: SaveSyncViewModel) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(vm, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { vm.watchConflicts() } }
}

/** Syncthing keeps a copy when the same save changed on two devices. The player picks one. */
@Composable
internal fun SyncConflictsSettings(vm: SaveSyncViewModel, onBack: () -> Unit) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    WatchConflicts(vm)
    SettingsDetailScaffold(
        SettingsPage.SYNC_CONFLICTS.title, onBack, help = "The same save changed on two devices. Pick the one to keep.",
    ) {
        SettingsNote(
            if (ui.conflicts.isEmpty()) "Nothing left to choose."
            else "These saves changed on two devices. Keep the copy below, or throw it away and stay with the save you have."
        )
        ui.conflicts.forEach { conflict ->
            SettingsGroup {
                InfoRow(conflict.name, conflict.folderLabel)
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SoftButton("Keep this copy", { vm.resolveConflict(conflict, true) }, Modifier.weight(1f))
                    SoftButton("Throw it away", { vm.resolveConflict(conflict, false) }, Modifier.weight(1f))
                }
            }
        }
    }
}

/** For players whose saves are already synced by their own Syncthing app. */
@Composable
internal fun OwnSyncthingSettings(vm: SaveSyncViewModel, onBack: () -> Unit) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.refreshOwnSyncthing()
        onPauseOrDispose { }
    }
    SettingsDetailScaffold(SettingsPage.OWN_SYNCTHING.title, onBack, help = "For players who sync with the Syncthing-Fork app.") {
        SettingsNote(
            if (ui.usesOwnSyncthing) "eOr leaves your save folders alone. It asks Syncthing-Fork to run when you open eOr " +
                "and when you come back from a game. The run conditions you set in that app still apply."
            else "For players who sync saves with the Syncthing-Fork app. eOr's own Save Sync turns off, and your folders stay as they are."
        )
        SettingsGroup {
            SwitchRow(
                "Use Syncthing-Fork", ui.usesOwnSyncthing, vm::setUsesOwnSyncthing,
                help = "Turns off eOr's own Save Sync.", enabled = !ui.loading,
            )
            if (ui.usesOwnSyncthing) when {
                !ui.ownSyncthingInstalled -> ActionRow(
                    "Syncthing-Fork isn't installed", "Get", "The version of Syncthing eOr works with",
                ) { vm.openOwnSyncthing() }
                !ui.ownSyncthingCanBeAsked -> ActionRow(
                    "Android won't let eOr start it yet", "Fix", "Open its battery page and choose Unrestricted. You may have to tap Allow background usage first",
                ) { vm.openBatterySettings() }
                else -> {
                    LinkRow("Open Syncthing-Fork") { vm.openOwnSyncthing() }
                    ActionRow(
                        "Check that it runs", "Check",
                        when (ui.ownSyncthingCheck) {
                            SaveSyncViewModel.OwnSyncthingCheck.CHECKING -> "Asking Syncthing-Fork to run…"
                            SaveSyncViewModel.OwnSyncthingCheck.RUNNING -> "Syncthing is running"
                            SaveSyncViewModel.OwnSyncthingCheck.NOT_SEEN -> "eOr didn't see it start. Check the step below"
                            null -> null
                        },
                        busy = ui.ownSyncthingCheck == SaveSyncViewModel.OwnSyncthingCheck.CHECKING,
                    ) { vm.checkOwnSyncthing() }
                }
            }
        }
        if (ui.usesOwnSyncthing && ui.ownSyncthingInstalled && ui.ownSyncthingCanBeAsked) {
            SettingsNote(
                "One step, once: in Syncthing-Fork, open Settings, then Behaviour, and turn on Service Control by Broadcast.",
                MaterialTheme.colorScheme.onSurface,
            )
            SettingsNote("eOr can't see whether a sync has finished. Check in Syncthing-Fork before you switch devices.")
        }
    }
}
