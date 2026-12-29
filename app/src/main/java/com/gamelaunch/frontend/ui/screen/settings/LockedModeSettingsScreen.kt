package com.gamelaunch.frontend.ui.screen.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.gamelaunch.frontend.ui.dualscreen.SettingsAlertDialog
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamelaunch.frontend.domain.lockedmode.LockedModeState
import com.gamelaunch.frontend.systemui.SystemNavigationLockStatus
import com.gamelaunch.frontend.systemui.SystemNavigationSetupProgress
import com.gamelaunch.frontend.ui.input.GamepadA
import com.gamelaunch.frontend.ui.input.GamepadB
import com.gamelaunch.frontend.ui.lockedmode.LockedModeActivationDialog
import com.gamelaunch.frontend.ui.lockedmode.LockedModeDialogStep
import com.gamelaunch.frontend.ui.lockedmode.LockedModeSettingsViewModel
import com.gamelaunch.frontend.ui.lockedmode.PinPadDialog
import com.gamelaunch.frontend.ui.theme.ElectricBlue
import kotlinx.coroutines.launch

@Composable
private fun LockedModeSection(
    onManageAllowedGames: () -> Unit,
    onManageAllowedApps: () -> Unit,
    viewModel: LockedModeSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val state = uiState.lockedModeState
    val enabled = state == LockedModeState.READY || state == LockedModeState.LOCKED
    var showLockConfirm by remember { mutableStateOf(false) }
    var showNavigationSteps by rememberSaveable { mutableStateOf(true) }
    var openSettingsAfterNotificationPermission by remember { mutableStateOf(false) }
    var notificationPermissionRequested by remember { mutableStateOf(false) }
    val pairingContext = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.prepareEmbeddedPairingNotification()
        if (granted && openSettingsAfterNotificationPermission) {
            viewModel.beginEmbeddedPairingSetup()
        }
        openSettingsAfterNotificationPermission = false
    }
    val setupNeedsPairingNotification = !uiState.systemNavigationSetupProgress.paired &&
            uiState.systemNavigationStatus in setOf(
        SystemNavigationLockStatus.WIRELESS_DEBUGGING_REQUIRED,
        SystemNavigationLockStatus.PAIRING_REQUIRED,
    )
    val showSystemNavigationSetupSteps = showNavigationSteps &&
            shouldShowSystemNavigationSetupSteps(uiState.systemNavigationStatus)
    LifecycleResumeEffect(
        viewModel,
        uiState.blockSystemNavigation,
        setupNeedsPairingNotification,
    ) {
        if (uiState.blockSystemNavigation && setupNeedsPairingNotification) {
            val needsPermission = Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                pairingContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
            if (needsPermission && !notificationPermissionRequested) {
                notificationPermissionRequested = true
                openSettingsAfterNotificationPermission = false
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else if (!needsPermission) {
                viewModel.prepareEmbeddedPairingNotification()
            }
        }
        onPauseOrDispose { }
    }
    LaunchedEffect(uiState.systemNavigationSetupProgress.developerOptionsEnabled) {
        // as long as the developer options are not enabled, we poll
        while (!uiState.systemNavigationSetupProgress.developerOptionsEnabled) {
            viewModel.refreshSystemNavigationSetupProgress()
            kotlinx.coroutines.delay(1_000)
        }
    }
    LaunchedEffect(uiState.blockSystemNavigation, showSystemNavigationSetupSteps) {
        while (uiState.blockSystemNavigation && showSystemNavigationSetupSteps) {
            viewModel.refreshSystemNavigationSetupProgress()
            kotlinx.coroutines.delay(1_000)
        }
    }

    if (uiState.showSystemNavigationWarning) {
        // A Dialog is its own focus tree, so give it the settings gamepad plumbing: d-pad moves
        // focus between the two buttons, A fires the focused one, B cancels. Focus starts on Cancel
        // (the safe choice for a warning). Touch on either TextButton still works as before.
        val dialogFocusedAction = remember { mutableStateOf<(() -> Unit)?>(null) }
        val cancelFocusRequester = remember { FocusRequester() }
        val confirmFocusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { cancelFocusRequester.requestFocus() } }

        CompositionLocalProvider(LocalFocusedAction provides dialogFocusedAction) {
            SettingsAlertDialog(
                modifier = Modifier.onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (event.key) {
                        Key.DirectionLeft -> { cancelFocusRequester.requestFocus(); true }
                        Key.DirectionRight -> { confirmFocusRequester.requestFocus(); true }
                        GamepadA, Key.DirectionCenter, Key.Enter ->
                            dialogFocusedAction.value?.let { it(); true } ?: false
                        GamepadB, Key.Back -> { viewModel.dismissSystemNavigationWarning(); true }
                        else -> false
                    }
                },
                onDismissRequest = viewModel::dismissSystemNavigationWarning,
                title = { Text("Enable system navigation blocking?") },
                text = {
                    Text(
                        "This lets eOr use Wireless debugging and low-level Android system " +
                                "commands to block Home, Recents, edge navigation, and the " +
                                "notification shade while Locked Mode is active.\n\n" +
                                "This feature requires low-level system knowledge. Only enable it " +
                                "if you understand what it does and know how to recover system " +
                                "navigation if setup fails."
                    )
                },
                confirmButton = {
                    // TextButton is already focusable via its click; just track focus for the A-button
                    // handler + a highlight ring, and keep its own onClick for touch.
                    var enableFocused by remember { mutableStateOf(false) }
                    TextButton(
                        onClick = viewModel::confirmBlockSystemNavigation,
                        modifier = Modifier
                            .focusRequester(confirmFocusRequester)
                            .onFocusChanged {
                                enableFocused = it.isFocused
                                if (it.isFocused) dialogFocusedAction.value =
                                    viewModel::confirmBlockSystemNavigation
                            }
                            .border(
                                width = if (enableFocused) 2.dp else 0.dp,
                                color = if (enableFocused) ElectricBlue else Color.Transparent,
                                shape = RoundedCornerShape(20.dp)
                            )
                    ) {
                        Text("Enable")
                    }
                },
                dismissButton = {
                    var cancelFocused by remember { mutableStateOf(false) }
                    TextButton(
                        onClick = viewModel::dismissSystemNavigationWarning,
                        modifier = Modifier
                            .focusRequester(cancelFocusRequester)
                            .onFocusChanged {
                                cancelFocused = it.isFocused
                                if (it.isFocused) dialogFocusedAction.value =
                                    viewModel::dismissSystemNavigationWarning
                            }
                            .border(
                                width = if (cancelFocused) 2.dp else 0.dp,
                                color = if (cancelFocused) ElectricBlue else Color.Transparent,
                                shape = RoundedCornerShape(20.dp)
                            )
                    ) {
                        Text("Cancel")
                    }
                },
            )
        }
    }

    SettingsNote(
        "Home shows only the games and apps you allow. Turning this on doesn't lock eOr yet: you choose when, " +
            "here or with the lock button on Home."
    )
    SettingsGroup {
        SwitchRow(
            "Locked Mode", enabled, viewModel::setEnabled,
            when (state) {
                null -> "Loading…"
                LockedModeState.DISABLED -> "Off"
                LockedModeState.READY -> "On, not locked"
                LockedModeState.LOCKED -> "Locked"
            },
            help = "Off also unlocks. Your PIN and your choices are kept.",
            enabled = state != null,
        )
        ActionRow(
            "Lock now", "Lock", help = "Home shows only what you allow, until you unlock it.", enabled = enabled,
        ) { if (uiState.hasPin) showLockConfirm = true else viewModel.lockNow() }
    }
    SettingsGroup {
        LinkRow(
            "Allowed games", help = "Which games Home shows while it is locked.", enabled = enabled, onClick = onManageAllowedGames,
        )
        LinkRow(
            "Allowed apps", help = "Which apps Home shows while it is locked.", enabled = enabled, onClick = onManageAllowedApps,
        )
        ActionRow(
            "PIN", if (uiState.hasPin) "Change" else "Set",
            if (uiState.hasPin) "On" else "Not set, so anyone can unlock",
            help = "Four digits to unlock. Optional.", enabled = enabled,
            onClick = if (uiState.hasPin) viewModel::startChange else viewModel::startSetup,
        )
        if (uiState.hasPin) {
            ActionRow("Remove the PIN", "Remove", help = "Anyone can unlock without it.", enabled = enabled) { viewModel.removePin() }
        }
    }

    // only show option to block system navigation on a developer enabled device
    if (uiState.systemNavigationSetupProgress.developerOptionsEnabled) {
        SettingsSectionHeader("Android's own buttons")
        SettingsGroup {
            SwitchRow(
                "Block Android's buttons while locked", uiState.blockSystemNavigation, viewModel::setBlockSystemNavigation,
                "Home, Recents, edge swipes and notifications",
                help = "Uses Android's Wireless debugging. Needs a one-time setup.", enabled = enabled,
            )
        }
        if (uiState.blockSystemNavigation) {
            SettingsCard {
                Text(
                    "What to expect:\n" +
                            "• While Locked Mode is active, the notification shade, Home, Recent " +
                            "apps, and edge navigation will be unavailable.\n" +
                            "• Unlocking eOr restores normal system navigation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (showSystemNavigationSetupSteps) {
                    Spacer(Modifier.height(12.dp))
                    val setupStepCompletion = systemNavigationSetupStepCompletion(
                        uiState.systemNavigationSetupProgress,
                    )
                    val stepsText = buildAnnotatedString {
                        append("What to do:")
                        fun appendStep(number: Int, complete: Boolean, instruction: String) {
                            append('\n')
                            if (complete) append("✓")
                            else withStyle(SpanStyle(color = Color.Transparent)) { append("✓") }
                            append(" ($number) $instruction")
                        }
                        appendStep(
                            number = 1,
                            complete = setupStepCompletion[0],
                            instruction = "Enable Developer options: open About phone or About " +
                                    "device, find Build number, and tap it seven times.",
                        )
                        appendStep(
                            number = 2,
                            complete = setupStepCompletion[1],
                            instruction = "Open Developer options and enable Wireless debugging.",
                        )
                        if (uiState.systemNavigationSetupProgress.paired) {
                            appendStep(
                                number = 3,
                                complete = setupStepCompletion[2],
                                instruction = "eOr is paired with Wireless debugging.",
                            )
                        } else {
                            appendStep(
                                number = 3,
                                complete = false,
                                instruction = "Open Wireless debugging and choose ‘Pair device " +
                                        "with pairing code’.",
                            )
                            appendStep(
                                number = 4,
                                complete = false,
                                instruction = "Pull down the notification shade and find the eOr " +
                                        "notification, not leaving the pair device screen.",
                            )
                            appendStep(
                                number = 5,
                                complete = false,
                                instruction = "Tap ‘Enter pairing code’ and enter the six-digit code.",
                            )
                            appendStep(
                                number = 6,
                                complete = false,
                                instruction = "Press send and keep the pairing dialog open until " +
                                        "pairing completes.",
                            )
                        }
                    }
                    Text(
                        stepsText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Text(
                            "[hide steps]",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricBlue,
                            modifier = Modifier
                                .dpadFocusable { showNavigationSteps = false }
                                .padding(6.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))
                }
                val statusText = when (uiState.systemNavigationStatus) {
                    SystemNavigationLockStatus.DISABLED -> "Disabled"
                    SystemNavigationLockStatus.UNSUPPORTED -> "Unsupported on Android 8–10"
                    SystemNavigationLockStatus.DEVELOPER_OPTIONS_REQUIRED -> "Enable Developer options"
                    SystemNavigationLockStatus.WIRELESS_DEBUGGING_REQUIRED ->
                        "Enable Wireless debugging"

                    SystemNavigationLockStatus.PAIRING_REQUIRED -> "Pair eOr with Wireless debugging"
                    SystemNavigationLockStatus.DISCOVERING -> "Discovering local ADB endpoint…"
                    SystemNavigationLockStatus.START_REQUIRED -> "Navigation blocking needs setup"
                    SystemNavigationLockStatus.STARTING -> "Waiting for Android…"
                    SystemNavigationLockStatus.READY -> "Ready - activates with Locked Mode"
                    SystemNavigationLockStatus.APPLYING -> "Applying navigation blocking…"
                    SystemNavigationLockStatus.ACTIVE -> "System navigation is blocked"
                    SystemNavigationLockStatus.RESTORE_REQUIRED ->
                        "Restore navigation or reboot Android"

                    SystemNavigationLockStatus.ERROR -> "Could not enable navigation blocking"
                }
                Text(statusText, style = MaterialTheme.typography.bodyMedium)
                val requiresDeveloperOptions = uiState.systemNavigationStatus in setOf(
                    SystemNavigationLockStatus.DEVELOPER_OPTIONS_REQUIRED,
                    SystemNavigationLockStatus.PAIRING_REQUIRED,
                    SystemNavigationLockStatus.WIRELESS_DEBUGGING_REQUIRED,
                )
                if (requiresDeveloperOptions) {
                    Spacer(Modifier.height(10.dp))
                    val developerOptionsRequired =
                        uiState.systemNavigationStatus ==
                                SystemNavigationLockStatus.DEVELOPER_OPTIONS_REQUIRED
                    SoftButton(
                        text = if (developerOptionsRequired) {
                            "Open About device"
                        } else {
                            "Open Developer options"
                        },
                        onClick = {
                            if (developerOptionsRequired) {
                                viewModel.openDeviceInfoSettings()
                                return@SoftButton
                            }
                            val needsNotificationPermission =
                                uiState.systemNavigationStatus ==
                                        SystemNavigationLockStatus.PAIRING_REQUIRED &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(
                                            pairingContext,
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        ) != PackageManager.PERMISSION_GRANTED

                            if (needsNotificationPermission) {
                                notificationPermissionRequested = true
                                openSettingsAfterNotificationPermission = true
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.beginEmbeddedPairingSetup()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showLockConfirm) {
        LockedModeActivationDialog(
            onConfirm = {
                showLockConfirm = false
                viewModel.lockNow()
            },
            onDismiss = { showLockConfirm = false },
        )
    }

    uiState.dialogStep?.let { step ->
        val title = when (step) {
            LockedModeDialogStep.CREATE_PIN -> "Create PIN"
            LockedModeDialogStep.CONFIRM_PIN -> "Confirm PIN"
            LockedModeDialogStep.NEW_PIN -> "New PIN"
            LockedModeDialogStep.CONFIRM_NEW_PIN -> "Confirm new PIN"
        }
        PinPadDialog(
            title = title,
            subtitle = null,
            error = uiState.error,
            onDismiss = viewModel::dismissDialog,
            onPinComplete = viewModel::submitPin,
        )
    }
}

internal fun shouldShowSystemNavigationSetupSteps(status: SystemNavigationLockStatus): Boolean =
    status !in setOf(
        SystemNavigationLockStatus.READY,
        SystemNavigationLockStatus.APPLYING,
        SystemNavigationLockStatus.ACTIVE,
    )

internal fun systemNavigationSetupStepCompletion(
    progress: SystemNavigationSetupProgress,
): List<Boolean> {
    val developerOptionsComplete = progress.developerOptionsEnabled
    val wirelessDebuggingComplete = developerOptionsComplete && progress.wirelessDebuggingEnabled
    val pairingComplete = wirelessDebuggingComplete && progress.paired
    return listOf(developerOptionsComplete, wirelessDebuggingComplete, pairingComplete)
}


// ── Screen ────────────────────────────────────────────────────────────────

@Composable
fun LockedModeSettingsScreen(
    onBack: () -> Unit,
    onManageAllowedGames: () -> Unit,
    onManageAllowedApps: () -> Unit,
) {
    SettingsDetailScaffold(
        SettingsPage.LOCKED_MODE.title, onBack,
        help = "Home shows only the games and apps you allow. Good for kids and guests.",
    ) {
        LockedModeSection(
            onManageAllowedGames = onManageAllowedGames,
            onManageAllowedApps = onManageAllowedApps,
        )
    }
}
