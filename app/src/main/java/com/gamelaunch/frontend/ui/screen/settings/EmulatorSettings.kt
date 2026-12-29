package com.gamelaunch.frontend.ui.screen.settings

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamelaunch.frontend.domain.model.EmulatorMapping
import com.gamelaunch.frontend.domain.model.InstalledEmulator
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.domain.platform.emulatorChoices
import com.gamelaunch.frontend.domain.platform.BuiltInEmulators

/** Emulators: which one starts each system, and keeping them up to date. */
@Composable
internal fun EmulatorSettings(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    open: (SettingsPage) -> Unit,
    onEmulatorList: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    EmulatorMessages(state, viewModel, snackbar)
    SettingsDetailScaffold(SettingsCategory.EMULATORS.title, onBack, snackbar, help = SettingsCategory.EMULATORS.summary) {
        SettingsGroup {
            ActionRow(
                "Find emulators", "Find", if (state.emulatorsInstalled == 0) "None found yet" else "${state.emulatorsInstalled} installed", busy = state.emulatorDetecting,
                help = "Looks for installed emulators and picks one for each system.",
            ) { viewModel.autoDetectEmulators() }
            LinkRow(
                "Emulator for each system", "Choose them yourself",
                help = "Choose which emulator starts the games of a system.", onClick = onEmulatorList,
            )
        }
        SettingsGroup {
            ActionRow(
                "Check for updates", "Check",
                if (state.emulatorUpdates.isEmpty()) null else count(state.emulatorUpdates.size, "update"),
                busy = state.isCheckingUpdates,
                help = "Looks for newer versions of your emulators.",
            ) { viewModel.checkForEmulatorUpdates() }
            state.emulatorUpdates.forEach { update ->
                ActionRow(
                    update.displayName, "Update", "${update.installedVersion ?: "?"} → ${update.latestVersion}",
                    help = "Opens Obtainium, which installs the update.", key = "update ${update.packageName}",
                ) { viewModel.updateWithObtainium(update) }
            }
            LinkRow(
                "Obtainium", if (state.obtainiumInstalled) "Keeps emulators up to date" else "Not installed",
                help = "A free app that installs emulator updates.",
            ) { open(SettingsPage.OBTAINIUM) }
            SwitchRow(
                "Tell me about updates", state.emulatorUpdateNotifications, viewModel::setEmulatorUpdateNotifications,
                help = "A small banner on Home, once for each new version.",
            )
        }
    }
}

@Composable
internal fun ObtainiumSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    EmulatorMessages(state, viewModel, snackbar)
    SettingsDetailScaffold(
        SettingsPage.OBTAINIUM.title, onBack, snackbar, help = "A free app that installs emulator updates.",
    ) {
        SettingsNote("Obtainium is a free, open-source app that keeps your emulators up to date.")
        SettingsGroup {
            if (state.obtainiumInstalled) {
                ActionRow(
                    "Track my emulators", "Track",
                    help = "Tells Obtainium which emulators you have, so it can update them.",
                ) { viewModel.trackWithObtainium() }
            } else {
                ActionRow(
                    "Get Obtainium", "Get", "Install it, then come back here",
                    help = "Opens the page to install Obtainium.",
                ) { viewModel.trackWithObtainium() }
            }
        }
    }
}

@Composable
private fun EmulatorMessages(state: SettingsUiState, viewModel: SettingsViewModel, snackbar: SnackbarHostState) {
    LaunchedEffect(state.emulatorDetectResult) {
        state.emulatorDetectResult?.let {
            snackbar.showSnackbar(it)
            viewModel.clearEmulatorDetectResult()
        }
    }
}

private fun InstalledEmulator.label() = if (isInstalled) displayName else "$displayName (not installed)"

/** Every system with the emulator that starts it. */
@Composable
internal fun EmulatorListSettings(
    onBack: () -> Unit,
    onOpenSystem: (platformId: String) -> Unit,
    viewModel: EmulatorConfigViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.scanResult) {
        state.scanResult?.let {
            snackbar.showSnackbar(it)
            viewModel.clearScanResult()
        }
    }
    SettingsDetailScaffold(
        "Emulator for each system", onBack, snackbar, help = "Choose which emulator starts the games of a system.",
    ) {
        SettingsGroup {
            // Android games start by themselves, so there is no emulator to pick for them.
            PlatformDefinitions.ALL.filter { it.id != "android" }.forEach { platform ->
                val chosen = state.mappings[platform.id]?.packageName
                LinkRow(
                    platform.displayName,
                    state.installedEmulators.firstOrNull { it.packageName == chosen }?.label() ?: "Not chosen",
                    help = "Which emulator starts these games.",
                ) { onOpenSystem(platform.id) }
            }
        }
    }
}

/** The emulators that can play one system. */
@Composable
internal fun EmulatorChoiceSettings(
    platformId: String,
    onBack: () -> Unit,
    viewModel: EmulatorConfigViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val mapping = state.mappings[platformId]
    val choices = remember(platformId, mapping?.packageName, state.installedEmulators) {
        PlatformDefinitions.catalog.emulatorChoices(platformId, mapping?.packageName, state.installedEmulators)
    }
    var showAll by rememberSaveable { mutableStateOf(false) }

    fun choose(emulator: InstalledEmulator) {
        val retroArch = emulator.packageName in BuiltInEmulators.RETROARCH_PACKAGES
        viewModel.upsertMapping(
            EmulatorMapping(
                id = mapping?.id ?: 0,
                platformId = platformId,
                packageName = emulator.packageName,
                isRetroArch = retroArch,
                // Without a core RetroArch opens but can't start the game.
                retroArchCore = if (!retroArch) null else mapping?.retroArchCore
                    ?: PlatformDefinitions.byId[platformId]?.defaultCoreForRetroArch,
            )
        )
    }

    SettingsDetailScaffold(
        PlatformDefinitions.byId[platformId]?.displayName ?: platformId, onBack,
        help = "Choose which emulator starts these games.",
    ) {
        SettingsGroup {
            choices.relevant.forEach { EmulatorChoice(it, it.packageName == mapping?.packageName) { choose(it) } }
            if (choices.others.isNotEmpty()) {
                ActionRow(
                    "Something else", if (showAll) "Hide" else "Show all", help = "Also shows emulators eOr doesn't know for this system.",
                ) { showAll = !showAll }
            }
        }
        if (showAll && choices.others.isNotEmpty()) {
            SettingsSectionHeader("All emulators")
            SettingsGroup {
                choices.others.forEach { EmulatorChoice(it, it.packageName == mapping?.packageName) { choose(it) } }
            }
        }
        if (mapping?.isRetroArch == true) {
            SettingsGroup {
                var core by remember(mapping.retroArchCore) { mutableStateOf(mapping.retroArchCore.orEmpty()) }
                SettingsTextField(
                    "RetroArch core file", core, { core = it }, placeholder = "snes9x_libretro.so",
                    onDone = {
                        val name = core.trim().ifBlank { null }
                        if (name != mapping.retroArchCore) viewModel.upsertMapping(mapping.copy(retroArchCore = name))
                    },
                )
            }
        }
    }
}

@Composable
private fun EmulatorChoice(emulator: InstalledEmulator, chosen: Boolean, onChoose: () -> Unit) {
    ChoiceRow(
        emulator.displayName, chosen, if (emulator.isInstalled) null else "Not installed",
        help = "Start these games with ${emulator.displayName}.", key = emulator.packageName, onClick = onChoose,
    )
}
