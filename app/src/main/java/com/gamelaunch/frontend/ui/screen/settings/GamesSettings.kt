package com.gamelaunch.frontend.ui.screen.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamelaunch.frontend.ui.component.SoftIconButton
import com.gamelaunch.frontend.ui.component.AppIcon
import com.gamelaunch.frontend.ui.dualscreen.SettingsDialog
import com.gamelaunch.frontend.ui.input.GamepadA
import com.gamelaunch.frontend.ui.input.GamepadB
import com.gamelaunch.frontend.ui.theme.ElectricBlue
import com.gamelaunch.frontend.util.StorageUtils
import kotlinx.coroutines.launch

/** Games: where they are, and adding more. */
@Composable
internal fun GamesSettings(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    open: (SettingsPage) -> Unit,
    onRescan: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val webTransfer: WebTransferViewModel = hiltViewModel()
    val transfer by webTransfer.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsCategory.GAMES.title, onBack, help = SettingsCategory.GAMES.summary) {
        SettingsGroup {
            LinkRow("Game folder", state.romRootPath.ifBlank { "Not chosen yet" }, help = "Where your games are.") {
                open(SettingsPage.GAME_FOLDER)
            }
            ActionRow(
                "Look for new games", "Look",
                when (val systems = state.libraryPlatforms.size) {
                    0 -> "No games yet"
                    else -> "${count(state.gameCount, "game")} in ${count(systems, "system")}"
                },
                help = "Checks the game folder again and adds what is new.",
                onClick = onRescan,
            )
        }
        SettingsGroup {
            LinkRow(
                "Android games", if (state.androidGamesManual) "Picked by hand" else "Added automatically",
                help = "Games installed on this device.",
            ) { open(SettingsPage.ANDROID_GAMES) }
            LinkRow(
                "PC games", state.steamLibraryPath.ifBlank { "No folder yet" },
                help = "Games from DroidDeck, GameNative, GameHub, Winlator or Steam.",
            ) { open(SettingsPage.PC_GAMES) }
        }
        SettingsGroup {
            LinkRow(
                "Send files from a computer", if (transfer.enabled) "On" else "Off",
                help = "Drag games, BIOS files and artwork from a computer's browser.",
            ) { open(SettingsPage.WEB_TRANSFER) }
        }
    }
}

internal fun count(n: Int, noun: String): String = "%,d %s%s".format(n, noun, if (n == 1) "" else "s")

@Composable
internal fun GameFolderSettings(viewModel: SettingsViewModel, onBack: () -> Unit, onRescan: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val storage = remember { StorageUtils.getStorageVolumes(context) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.setRomRootPath(StorageUtils.resolveTreeUriToPath(it) ?: it.toString()) }
    }
    SettingsDetailScaffold(SettingsPage.GAME_FOLDER.title, onBack, help = "The folder eOr looks in for your games.") {
        SettingsGroup {
            ActionRow(
                "Game folder", if (state.romRootPath.isBlank()) "Choose" else "Change",
                state.romRootPath.ifBlank { "Not chosen yet" },
                help = "The folder eOr looks in for your games.",
            ) { picker.launch(null) }
            if (storage.size > 1) storage.forEach { (label, path) ->
                ActionRow(
                    "Use $label", if (state.romRootPath == path) "In use" else "Use", path,
                    help = "Look for games on this storage.",
                ) { viewModel.setRomRootPath(path) }
            }
            // Kept here while typing, so that half a path is never used as the game folder.
            var path by remember(state.romRootPath) { mutableStateOf(state.romRootPath) }
            SettingsTextField(
                "Or type the folder", path, { path = it }, placeholder = "/storage/XXXX-XXXX/ROMs",
                onDone = { if (path.trim() != state.romRootPath) viewModel.setRomRootPath(path.trim()) },
            )
        }
        SettingsGroup {
            ActionRow(
                "Look for new games", "Look", "After you change the folder",
                help = "Checks the game folder again and adds what is new.", onClick = onRescan,
            )
        }
    }
}

@Composable
internal fun AndroidGamesSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsPage.ANDROID_GAMES.title, onBack, help = "Games installed on this device.") {
        SettingsNote(
            if (state.androidGamesManual) "You picked these by hand, so eOr doesn't add new ones by itself."
            else "eOr adds the games it finds on this device by itself."
        )
        SettingsGroup {
            ActionRow(
                "Look for Android games", "Look",
                state.androidScanResult ?: if (state.androidGamesManual) "Goes back to adding them automatically" else null,
                help = "Adds the installed apps that say they are games.",
            ) { viewModel.scanAndroidGames() }
            LinkRow(
                "Choose games by hand", "${state.checkedPackages.size} chosen",
                help = "Pick which apps show up with your games.",
            ) { viewModel.showAndroidGameSelection(true) }
        }
    }
    if (state.showAndroidGameSelection) AndroidGameSelectionDialog(state, viewModel)
}

@Composable
internal fun PcGamesSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.setSteamLibraryPath(StorageUtils.resolveTreeUriToPath(it) ?: it.toString()) }
    }
    SettingsDetailScaffold(
        SettingsPage.PC_GAMES.title, onBack, help = "Games from DroidDeck, GameNative, GameHub, Winlator or Steam.",
    ) {
        SettingsNote("Pick the folder your PC games app exports to. A Steam \"steamapps\" folder works too.")
        SettingsGroup {
            val chosen = state.steamLibraryPath.isNotBlank()
            ActionRow(
                "Folder", if (chosen) "Change" else "Choose", state.steamLibraryPath.ifBlank { "Not chosen yet" },
                help = "The folder your PC games app exports to.",
            ) { picker.launch(null) }
            if (chosen) {
                ActionRow(
                    "Look for PC games", "Look", state.steamScanResult, busy = state.steamScanning,
                    help = "Reads the folder and adds the games in it.",
                ) { viewModel.scanSteamLibrary() }
                ActionRow("Stop using this folder", "Clear", help = "Forgets the folder.") { viewModel.clearSteamLibraryPath() }
            }
        }
        SettingsNote(
            "In DroidDeck, tap the sync button at the top of the Games page (\"Frontend files\"). In GameNative, " +
                "turn on \"Export for ES-DE\". Pick a folder on shared storage there, and the same one here. " +
                "Games start in the app you chose for PC / Steam under Emulators."
        )
    }
}

@Composable
private fun AndroidGameSelectionDialog(
    state: SettingsUiState,
    viewModel: SettingsViewModel
) {
    // A Dialog is its own focus tree / window, so it needs the same gamepad plumbing the settings
    // scaffold provides: d-pad moves focus, A fires the focused control, B closes. Give it a private
    // LocalFocusedAction (isolated from the scaffold behind it) and grab initial focus onto the list.
    val dialogFocusedAction = remember { mutableStateOf<(() -> Unit)?>(null) }
    val listFocusRequester = remember { FocusRequester() }

    // Grab focus onto the list as soon as the apps load, so the d-pad has a target on open.
    LaunchedEffect(state.installedApps.isNotEmpty()) {
        if (state.installedApps.isNotEmpty()) runCatching { listFocusRequester.requestFocus() }
    }

    SettingsDialog(
        onDismissRequest = { viewModel.showAndroidGameSelection(false) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
      // The dialog's own; the one outside moves the highlight on the page behind it.
      val focusManager = LocalFocusManager.current
      CompositionLocalProvider(LocalFocusedAction provides dialogFocusedAction) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (event.key) {
                        Key.DirectionDown -> { focusManager.moveFocus(FocusDirection.Down); true }
                        Key.DirectionUp -> { focusManager.moveFocus(FocusDirection.Up); true }
                        Key.DirectionLeft -> { focusManager.moveFocus(FocusDirection.Left); true }
                        Key.DirectionRight -> { focusManager.moveFocus(FocusDirection.Right); true }
                        GamepadA, Key.DirectionCenter, Key.Enter ->
                            dialogFocusedAction.value?.let { it(); true } ?: false
                        GamepadB, Key.Back -> { viewModel.showAndroidGameSelection(false); true }
                        else -> false
                    }
                },
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Choose Android games",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "The apps you check show up with your games",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SoftIconButton(Icons.Default.Close, "Close", { viewModel.showAndroidGameSelection(false) })
                }

                Spacer(Modifier.height(16.dp))

                // Scrollable list of apps
                Box(modifier = Modifier.weight(1f)) {
                    if (state.installedApps.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ElectricBlue)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .focusRequester(listFocusRequester)
                                .focusGroup()
                        ) {
                            items(state.installedApps, key = { it.packageName }) { app ->
                                val isChecked = state.checkedPackages.contains(app.packageName)
                                var isFocused by remember { mutableStateOf(false) }
                                val toggle by rememberUpdatedState { viewModel.toggleAndroidGameSelection(app, !isChecked) }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isFocused) MaterialTheme.colorScheme.surfaceVariant
                                            else Color.Transparent
                                        )
                                        .border(
                                            width = if (isFocused) 2.dp else 1.dp,
                                            color = if (isFocused) ElectricBlue else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .onFocusChanged {
                                            isFocused = it.isFocused
                                            // Register with the dialog's A-button handler while focused.
                                            if (it.isFocused) dialogFocusedAction.value = { toggle() }
                                        }
                                        .clickable { toggle() }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        AppIcon(
                                            packageName = app.packageName,
                                            packageManagerHelper = viewModel.packageManagerHelper,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = app.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = app.packageName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = null, // Handled by row clickable
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = ElectricBlue,
                                            checkmarkColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Done Button
                AccentButton(
                    text = "Done",
                    onClick = { viewModel.showAndroidGameSelection(false) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
      }
    }
}
