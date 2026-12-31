package com.gamelaunch.frontend.ui.screen.settings

import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.net.Uri
import android.provider.Settings
import android.view.Display
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamelaunch.frontend.BuildConfig
import com.gamelaunch.frontend.R
import com.gamelaunch.frontend.domain.lockedmode.LockedModeState
import com.gamelaunch.frontend.launcher.HomeLauncherHelper
import com.gamelaunch.frontend.ui.dualscreen.TopScreenImage
import com.gamelaunch.frontend.ui.lockedmode.LockedModeSettingsViewModel
import com.gamelaunch.frontend.ui.theme.BrandBlue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** System: how eOr fits in with the device, and everything about eOr itself. */
@Composable
internal fun SystemSettings(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    open: (SettingsPage) -> Unit,
    onRunSetupAgain: () -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val locked by hiltViewModel<LockedModeSettingsViewModel>().uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val twoScreens = remember { hasSecondScreen(context) }

    var isHome by remember { mutableStateOf(HomeLauncherHelper.isDefaultHome(context)) }
    val homePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    // Android's own page doesn't say what was chosen, so look again on return.
    LifecycleResumeEffect(context) {
        isHome = HomeLauncherHelper.isDefaultHome(context)
        onPauseOrDispose { }
    }

    SettingsDetailScaffold(SettingsCategory.SYSTEM.title, onBack, snackbar, help = SettingsCategory.SYSTEM.summary) {
        SettingsGroup {
            HomeAppRow(isHome) {
                val opened = runCatching { homePicker.launch(HomeLauncherHelper.selectionIntent(context)) }.isSuccess ||
                    runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }.isSuccess
                if (!opened) scope.launch { snackbar.showSnackbar("This device has no page to choose the Home app") }
            }
            if (twoScreens) {
                LinkRow("Two screens", if (state.dualScreenEnabled) "On" else "Off", help = "What each screen shows.") {
                    open(SettingsPage.TWO_SCREENS)
                }
            }
        }
        SettingsGroup {
            LinkRow(
                "Locked Mode",
                when (locked.lockedModeState) {
                    null -> null
                    LockedModeState.DISABLED -> "Off"
                    LockedModeState.READY -> "On"
                    LockedModeState.LOCKED -> "Locked"
                },
                help = "Home shows only the games and apps you allow. Good for kids and guests.",
            ) { open(SettingsPage.LOCKED_MODE) }
        }
        SettingsGroup {
            LinkRow(
                "Back up and restore", "eOr's settings, not your saves",
                help = "Save eOr's settings to a file, or bring them back.",
            ) { open(SettingsPage.BACKUP) }
            ActionRow(
                "Run setup again", "Start", "Your games and favorites are kept",
                help = "Goes through the first steps again.", onClick = onRunSetupAgain,
            )
            LinkRow("About eOr", "Version ${BuildConfig.VERSION_NAME}", help = "Version, what's new and licenses.") {
                open(SettingsPage.ABOUT)
            }
        }
    }
}

@Composable
internal fun HomeAppRow(isDefault: Boolean, onOpen: () -> Unit) {
    LinkRow(
        "Home app", if (isDefault) "eOr" else "Another app",
        help = "Opens Android's own page to choose the Home app.", onClick = onOpen,
    )
}

private fun hasSecondScreen(context: Context): Boolean =
    (context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)?.displays
        ?.any { it.displayId != Display.DEFAULT_DISPLAY && it.state == Display.STATE_ON } == true

@Composable
internal fun TwoScreensSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsPage.TWO_SCREENS.title, onBack, help = "What each screen shows.") {
        SettingsGroup {
            SwitchRow(
                "Use both screens", state.dualScreenEnabled, viewModel::setDualScreenEnabled,
                help = "The menu on one screen, and artwork on the other.",
            )
            if (state.dualScreenEnabled) {
                SwitchRow(
                    "Swap the screens", state.dualScreenSwap, viewModel::setDualScreenSwap,
                    help = "Puts the menu where the artwork is.",
                )
            }
        }
        if (state.dualScreenEnabled) {
            SettingsGroup {
                PickRow(
                    "Open games and apps on", listOf(true, false), state.gameLaunchOnTop, { if (it) "Artwork screen" else "Menu screen" },
                    viewModel::setGameLaunchOnTop, help = "DS and 3DS emulators choose for themselves.",
                )
                PickRow(
                    "While browsing, show", TopScreenImage.entries, state.topScreenImage, { it.label }, viewModel::setTopScreenImage,
                    help = "What the artwork screen shows for a game. A mix is the box, a screenshot and the logo together.",
                )
                SwitchRow(
                    "Keep the artwork screen dark", state.topScreenBlank, viewModel::setTopScreenBlank, "Saves battery",
                    help = "Games and apps still open there.",
                )
            }
        }
    }
}

@Composable
internal fun BackupSettings(onBack: () -> Unit, viewModel: BackupSettingsViewModel = hiltViewModel()) {
    val message by viewModel.message.collectAsStateWithLifecycle()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::backupTo)
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::restoreFrom) }
    SettingsDetailScaffold(SettingsPage.BACKUP.title, onBack, help = "Save eOr's settings to a file, or bring them back.") {
        SettingsNote("Copy the file to a new device to bring your settings along. Passwords, logins and your PIN are never in it.")
        SettingsGroup {
            ActionRow("Back up settings", "Save", "To a file") { save.launch("eor-settings.json") }
            ActionRow("Restore settings", "Choose", "From a file") {
                load.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        }
        message?.let {
            SettingsNote(it.text, if (it.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
internal fun AboutSettings(onBack: () -> Unit, open: (SettingsPage) -> Unit) {
    val context = LocalContext.current
    fun browse(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
    SettingsDetailScaffold(SettingsPage.ABOUT.title, onBack, help = "eOr is free and open source.") {
        Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_donkey_silhouette), contentDescription = null, tint = BrandBlue, modifier = Modifier.size(64.dp))
        }
        SettingsGroup {
            LinkRow("What's new", "Version ${BuildConfig.VERSION_NAME}", help = "Opens the list of changes in your browser.") {
                browse("https://github.com/keweis2/eOr/releases")
            }
            LinkRow("eOr on GitHub", "Free and open source", help = "Opens the project page in your browser.") {
                browse("https://github.com/keweis2/eOr")
            }
            LinkRow("Licenses", "The work eOr builds on", help = "Who made the icons, the lettering and the tools inside eOr.") {
                open(SettingsPage.LICENSES)
            }
        }
    }
}

@Composable
internal fun LicensesSettings(onBack: () -> Unit) {
    val context = LocalContext.current
    fun browse(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
    var showFont by rememberSaveable { mutableStateOf(false) }
    val fontLicense by produceState("", showFont) {
        if (showFont) value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open("licenses/Nunito-OFL.txt").bufferedReader().use { it.readText() } }.getOrDefault("")
        }
    }
    SettingsDetailScaffold(SettingsPage.LICENSES.title, onBack, help = "Thank you to everyone eOr builds on.") {
        SettingsGroup {
            LinkRow("System icons", "By KyleBing, CC BY 4.0, some changed or added") {
                browse("https://github.com/KyleBing/retro-game-console-icons")
            }
            LinkRow("Syncthing", "Syncs saves and friends, MPL 2.0") { browse("https://github.com/syncthing/syncthing") }
            LinkRow("Shizuku", "Parts used by Locked Mode, Apache 2.0") { browse("https://github.com/RikkaApps/Shizuku") }
            ActionRow("Nunito", if (showFont) "Hide" else "Read", "eOr's lettering, SIL Open Font License 1.1") { showFont = !showFont }
        }
        if (showFont && fontLicense.isNotEmpty()) SettingsNote(fontLicense)
    }
}
