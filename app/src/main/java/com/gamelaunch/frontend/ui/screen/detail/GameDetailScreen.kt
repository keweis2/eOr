package com.gamelaunch.frontend.ui.screen.detail

import com.gamelaunch.frontend.ui.screen.home.OptionRow

import androidx.compose.material.icons.filled.SwapVert

import androidx.compose.ui.zIndex

import androidx.compose.foundation.layout.widthIn

import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.foundation.gestures.detectTapGestures



import androidx.compose.material.icons.filled.Check

import com.gamelaunch.frontend.launcher.LaunchScreen
import com.gamelaunch.frontend.ui.dualscreen.LocalDualScreenActive

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.gamelaunch.frontend.ui.component.PlaytimeWeekChart
import com.gamelaunch.frontend.ui.component.formatPlaytime
import com.gamelaunch.frontend.ui.input.GamepadA
import com.gamelaunch.frontend.ui.input.GamepadB
import com.gamelaunch.frontend.ui.input.GamepadY
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamelaunch.frontend.ui.component.AsyncGameArtwork
import com.gamelaunch.frontend.ui.component.boxArtAspectRatio
import com.gamelaunch.frontend.ui.component.platformDisplayName
import com.gamelaunch.frontend.ui.component.VideoPlayer
import com.gamelaunch.frontend.ui.dualscreen.LocalExternalAppSessionActive
import com.gamelaunch.frontend.ui.theme.AmbientBackground
import com.gamelaunch.frontend.ui.theme.ElectricBlue
import com.gamelaunch.frontend.ui.theme.NeonPurple
import com.gamelaunch.frontend.ui.theme.ThemedScreen
import com.gamelaunch.frontend.domain.lockedmode.LockedModeState

private val playGradient: Brush @Composable @ReadOnlyComposable get() = Brush.horizontalGradient(listOf(ElectricBlue, NeonPurple))
private val favoritePink  = Color(0xFFFF6B9D)

@Composable
fun GameDetailScreen(
    onBack: () -> Unit,
    isLocked: Boolean = false,
    viewModel: GameDetailViewModel = hiltViewModel(),
    onStateObserved: ((GameDetailUiState) -> Unit)? = null
) {
    val state          by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state, onStateObserved) { onStateObserved?.invoke(state) }
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var showLaunchMenu by remember { mutableStateOf(false) }
    var launchMenuIndex by remember { mutableStateOf(0) }
    val dualScreen = LocalDualScreenActive.current
    val focusModifier = rememberDetailFocusModifier(!state.isLoading && state.game != null)

    // Once the game has been removed, leave the detail screen — it no longer exists.
    LaunchedEffect(state.removed) {
        if (state.removed) onBack()
    }
    LaunchedEffect(state.unavailableWhileLocked) {
        if (state.unavailableWhileLocked) onBack()
    }

    ThemedScreen {
    // Carry the branded background through to detail, blurred & faded so it stays subtle.
    AmbientBackground(Modifier.fillMaxSize(), patternSubdued = true) {
    Scaffold(containerColor = Color.Transparent) { _ ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ElectricBlue)
            }
            return@Scaffold
        }

        val game  = state.game  ?: return@Scaffold
        val media = state.media

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(focusModifier)
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    // The Launch on menu is drawn in this screen (not a dialog window, which doesn't
                    // take controller focus on a secondary display), so it is driven from here.
                    if (showLaunchMenu) {
                        when (event.key) {
                            Key.DirectionUp -> launchMenuIndex = (launchMenuIndex - 1).coerceAtLeast(0)
                            Key.DirectionDown -> launchMenuIndex = (launchMenuIndex + 1).coerceAtMost(LaunchMenuOptions.lastIndex)
                            GamepadA, Key.DirectionCenter, Key.Enter -> {
                                viewModel.setLaunchScreen(LaunchMenuOptions[launchMenuIndex].first)
                                showLaunchMenu = false
                            }
                            GamepadB, Key.Back, Key.ButtonSelect -> showLaunchMenu = false
                            else -> Unit
                        }
                        return@onKeyEvent true
                    }
                    when (event.key) {
                        GamepadA, Key.DirectionCenter -> { viewModel.launchGame(); true }
                        GamepadB, Key.Back            -> { onBack(); true }
                        GamepadY                      -> { viewModel.toggleFavorite(); true }
                        // Dual-screen: Select opens the per-game "Launch on" menu.
                        Key.ButtonSelect              -> {
                            if (dualScreen) {
                                launchMenuIndex = LaunchMenuOptions.indexOfFirst { it.first == state.launchScreen }.coerceAtLeast(0)
                                showLaunchMenu = true
                            }
                            dualScreen
                        }
                        else -> false
                    }
                }
        ) {
            Row(Modifier.fillMaxSize().statusBarsPadding()) {

                // ── Left column: back · box art · title · chips · description ──
                Column(
                    modifier = Modifier
                        .weight(0.4f)
                        .fillMaxHeight()
                        .padding(start = 20.dp, top = 16.dp, end = 14.dp, bottom = 20.dp)
                ) {
                    RoundIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack
                    )
                    Spacer(Modifier.height(14.dp))
                    AsyncGameArtwork(
                        localPath          = media?.boxArtLocalPath,
                        remoteUrl          = media?.boxArtRemoteUrl,
                        contentDescription = game.title,
                        modifier = Modifier
                            .height(178.dp)
                            // Match the grid's per-system box shape so the cover isn't cropped
                            // differently here than in the library.
                            .aspectRatio(boxArtAspectRatio(game.platformId))
                            .shadow(14.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp)),
                        packageName        = if (game.platformId == "android") game.romFilename else null,
                        // Detail hero: decode full-res (own cache key) so the compact grid thumbnail
                        // isn't upscaled into this larger view.
                        fullRes            = true
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text  = game.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MetaChip(game.platformId.uppercase())
                        game.releaseYear?.let { MetaChip("$it") }
                        game.genre?.let { MetaChip(it) }
                    }
                    game.rating?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text  = "${"★".repeat(it.toInt().coerceIn(0, 5))} ${"%.1f".format(it)}/5",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFCC44)
                        )
                    }
                    Spacer(Modifier.height(14.dp))

                    // Scrollable description + info so long synopses don't push the layout.
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        game.description?.let { desc ->
                            Text(
                                "About",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                desc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(16.dp))
                        }
                        Text(
                            "Info",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        InfoRow("System", platformDisplayName(game.platformId))
                        game.releaseYear?.let { InfoRow("Released", "$it") }
                        InfoRow("Times played", "${game.playCount}")
                        if (state.playtimeMs > 0) InfoRow("Time played", formatPlaytime(state.playtimeMs))
                        game.lastPlayedMs?.let { InfoRow("Last played", formatDate(it)) }
                        InfoRow("Added", formatDate(game.dateAdded))
                        InfoRow("File", game.romFilename)
                        if (state.playtimeLast7Days.any { it > 0 }) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Last 7 days · ${formatPlaytime(state.playtimeLast7Days.sum())}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(6.dp))
                            PlaytimeWeekChart(state.playtimeLast7Days)
                        }
                        if (state.lockedModeState == LockedModeState.READY) {
                            Spacer(Modifier.height(12.dp))
                            LockedModeAvailabilityRow(
                                checked = game.isAvailableInLockedMode,
                                enabled = !state.isSavingLockedModeAvailability,
                                feedback = state.availabilityFeedback,
                                onToggle = viewModel::toggleLockedModeAvailability
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }

                // ── Right column: mute/favorite · video · play ──
                Column(
                    modifier = Modifier
                        .weight(0.6f)
                        .fillMaxHeight()
                        .padding(start = 14.dp, top = 16.dp, end = 20.dp, bottom = 20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
                    ) {
                        if (media?.effectiveVideo != null) {
                            RoundIconButton(
                                icon = if (state.videoMuted) Icons.AutoMirrored.Filled.VolumeOff
                                       else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Toggle mute",
                                onClick = viewModel::toggleMute
                            )
                        }
                        RoundIconButton(
                            icon = if (state.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (state.isFavorite) "Remove favorite" else "Add favorite",
                            tint = if (state.isFavorite) favoritePink else null,
                            onClick = viewModel::toggleFavorite
                        )
                        if (!isLocked) {
                            RoundIconButton(
                                icon = Icons.Default.DeleteOutline,
                                contentDescription = "Remove from library",
                                onClick = { showRemoveConfirm = true }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    // Video preview (or a screenshot/box-art fallback) fills the column.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (media?.effectiveVideo != null) {
                            VideoPlayer(
                                videoPath  = media.effectiveVideo,
                                // Pause while a game is running on the top panel (DS mode).
                                shouldPlay = state.shouldPlayVideo && !LocalExternalAppSessionActive.current,
                                isMuted    = state.videoMuted,
                                modifier   = Modifier.fillMaxSize()
                            )
                        } else {
                            AsyncGameArtwork(
                                localPath          = media?.effectiveDetailArtwork,
                                remoteUrl          = null,
                                contentScale       = if (media?.detailArtworkIsBanner == true) ContentScale.Fit else ContentScale.Crop,
                                contentDescription = game.title,
                                modifier           = Modifier.fillMaxSize(),
                                packageName        = if (game.platformId == "android") game.romFilename else null,
                                // Full-size hero image — decode full-res, not the compact grid thumbnail.
                                fullRes            = true
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    // Material 3 PLAY button
                    Button(
                        onClick = viewModel::launchGame,
                        shape = RoundedCornerShape(27.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Play",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }

        if (showLaunchMenu) {
            LaunchScreenMenu(
                current = state.launchScreen,
                highlighted = launchMenuIndex,
                onPick = { viewModel.setLaunchScreen(it); showLaunchMenu = false },
                onDismiss = { showLaunchMenu = false },
            )
        }

        state.coreHint?.let { hint ->
            AlertDialog(
                onDismissRequest = viewModel::dismissCoreHint,
                title = { Text("Needs a RetroArch core") },
                text = {
                    Text(
                        "${hint.systemName} games run in RetroArch with the \"${hint.coreName}\" core, " +
                        "which some RetroArch builds don't include. If the game opens to a black " +
                        "screen, install it in RetroArch: Main Menu → Online Updater → Core Downloader."
                    )
                },
                confirmButton = {
                    TextButton(onClick = viewModel::confirmCoreHint) { Text("Launch") }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissCoreHint) { Text("Cancel") }
                }
            )
        }

        state.launchError?.let { error ->
            AlertDialog(
                onDismissRequest = viewModel::dismissError,
                title = { Text("Cannot Launch Game") },
                text  = { Text(error) },
                confirmButton = {
                    TextButton(onClick = viewModel::dismissError) { Text("OK") }
                }
            )
        }

        if (showRemoveConfirm && !isLocked) {
            AlertDialog(
                onDismissRequest = { showRemoveConfirm = false },
                title = { Text("Remove from library?") },
                text  = {
                    Text(
                        "\"${game.title}\" will be removed from your library and won't come back " +
                        "on the next scan. This doesn't delete any files on your device."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showRemoveConfirm = false
                        viewModel.removeFromLibrary()
                    }) { Text("Remove") }
                },
                dismissButton = {
                    TextButton(onClick = { showRemoveConfirm = false }) { Text("Cancel") }
                }
            )
        }
    }
    }
    }
}

private val LaunchMenuOptions = listOf(null to "Default", LaunchScreen.TOP to "Top screen", LaunchScreen.BOTTOM to "Bottom screen")

/**
 * Dual-screen: pick which panel this game launches on. Opened with Select on the detail page and
 * driven by that page's key handler (up/down, A to pick, B or Select to close). Rows use tap
 * gestures rather than clickable so they never take focus away from the page.
 */
@Composable
private fun LaunchScreenMenu(
    current: LaunchScreen?,
    highlighted: Int,
    onPick: (LaunchScreen?) -> Unit,
    onDismiss: () -> Unit,
) {
    // Same look as the game grid's View options popup (scrim, elevated card, OptionRow highlight).
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier
            .fillMaxSize()
            .zIndex(10f)
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center,
    ) {
        ElevatedCard(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 16.dp),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SwapVert, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Launch on", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = textPrimary)
                }
                Spacer(Modifier.height(16.dp))
                LaunchMenuOptions.forEachIndexed { index, (screen, label) ->
                    OptionRow(focused = index == highlighted, onClick = { onPick(screen) }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = textPrimary,
                                fontWeight = if (screen == current) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                            )
                            if (screen == current) {
                                Icon(Icons.Default.Check, contentDescription = "Selected", tint = ElectricBlue, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Default follows your dual-screen setting.",
                    style = MaterialTheme.typography.labelSmall,
                    color = textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "↑↓ Move   Ⓐ Select   Ⓑ Close",
                    style = MaterialTheme.typography.labelSmall,
                    color = textSecondary,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun LockedModeAvailabilityRow(
    checked: Boolean,
    enabled: Boolean,
    feedback: String?,
    onToggle: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = enabled, onClick = onToggle)
            .onKeyEvent { event ->
                if (enabled && event.type == KeyEventType.KeyDown &&
                    (event.key == GamepadA || event.key == Key.Enter || event.key == Key.DirectionCenter)
                ) {
                    onToggle()
                    true
                } else false
            }
            .focusable(enabled)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Available in Locked Mode", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Show and allow this game while eOr is locked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = checked, onCheckedChange = { onToggle() }, enabled = enabled)
        }
        feedback?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color? = null
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = tint ?: MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun MetaChip(label: String) {
    AssistChip(
        onClick = {},
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        border = AssistChipDefaults.assistChipBorder(
            enabled = true,
            borderColor = MaterialTheme.colorScheme.outlineVariant
        )
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier              = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text     = label,
            style    = MaterialTheme.typography.bodyMedium,
            color    = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(104.dp)
        )
        Text(
            text     = value,
            style    = MaterialTheme.typography.bodyMedium,
            color    = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

private val infoDateFormat = java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.getDefault())
private fun formatDate(epochMs: Long): String = infoDateFormat.format(java.util.Date(epochMs))
