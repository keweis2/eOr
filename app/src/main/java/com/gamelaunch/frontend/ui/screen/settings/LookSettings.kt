package com.gamelaunch.frontend.ui.screen.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.gamelaunch.frontend.BuildConfig
import com.gamelaunch.frontend.data.theme.ThemeFile
import com.gamelaunch.frontend.ui.theme.EorTheme
import com.gamelaunch.frontend.ui.theme.EorThemes

/** Look & Sound: the first card. */
@Composable
internal fun LookSettings(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    open: (SettingsPage) -> Unit,
    onEditTheme: (themeId: String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val themes = EorThemes.All + state.customThemes
    val theme = themes.firstOrNull { it.id == state.themeId } ?: EorThemes.Default
    val isCustom = theme.id.startsWith(ThemeFile.ID_PREFIX)

    SettingsDetailScaffold(SettingsCategory.LOOK.title, onBack, help = SettingsCategory.LOOK.summary, showTheme = true) {
        SettingsGroup {
            PickRow(
                "Mode", listOf(false, true), state.darkMode, { if (it) "Dark" else "Light" }, viewModel::setDarkMode,
                help = "Light or dark pages, everywhere in eOr.", showTheme = true,
            )
            SwatchRow(
                "Theme", theme.name, "The colors of eOr. They change as you go.",
                onStep = { step -> viewModel.setThemeId(themes[(themes.indexOf(theme) + step).mod(themes.size)].id) },
            ) { ThemeSwatches(themes, theme) { viewModel.setThemeId(it.id) } }
            LinkRow(
                "More themes", "Get new ones, share yours",
                help = "Get themes other players made, or bring your own from a file.",
            ) { open(SettingsPage.MORE_THEMES) }
            LinkRow(
                if (isCustom) "Change your theme" else "Make your own theme",
                if (isCustom) theme.name else "Starts from ${theme.name}",
                help = "Change the colors, the cards and the picture behind Home.",
            ) { onEditTheme(theme.id) }
        }
        SettingsGroup {
            SwitchRow(
                "Menu sounds", state.menuSounds, viewModel::setMenuSounds,
                help = "Soft sounds when you move and choose with the controller.",
            )
            SwitchRow(
                "Vibration", state.vibration, viewModel::setVibration, "On Play and Favorite",
                help = "A small buzz when you start a game or add a favorite.",
            )
            if (BuildConfig.LOW_POWER) {
                // This build always runs that way, so there is nothing to switch.
                InfoRow("Reduce effects", "Always on in the lite version of eOr")
            } else {
                SwitchRow(
                    "Reduce effects", state.performanceMode, viewModel::setPerformanceMode,
                    "Fewer animations, later videos",
                    help = "Less movement and later video previews. Helps slower devices and saves battery.",
                )
            }
        }
    }
}

/** A round sample of every theme. The one in use has a ring, and stays in view. */
@Composable
private fun ThemeSwatches(themes: List<EorTheme>, selected: EorTheme, onSelect: (EorTheme) -> Unit) {
    val scroll = rememberScrollState()
    val step = with(LocalDensity.current) { (SwatchSize + SwatchGap).roundToPx() }
    val index = themes.indexOf(selected)
    LaunchedEffect(index, scroll.maxValue, scroll.viewportSize) {
        scroll.animateScrollTo((step * index + step / 2 - scroll.viewportSize / 2).coerceIn(0, scroll.maxValue))
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(SwatchGap)) {
        themes.forEach { theme ->
            val chosen = theme.id == selected.id
            Box(
                Modifier
                    .size(SwatchSize)
                    .then(if (chosen) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                    .padding(4.dp)
                    // The row takes the controller; a swatch is only for touch.
                    .focusProperties { canFocus = false }
                    .clickable(remember { MutableInteractionSource() }, indication = null) { onSelect(theme) }
                    .semantics { contentDescription = theme.name; this.selected = chosen },
            ) { ThemeSwatch(theme, Modifier.matchParentSize()) }
        }
    }
}

private val SwatchSize = 38.dp
private val SwatchGap = 6.dp

@Composable
private fun ThemeSwatch(theme: EorTheme, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(CircleShape)
            .background(theme.darkSurfaces.background)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
            .padding(4.dp)
            .background(Brush.linearGradient(listOf(theme.accent, theme.accent2)), CircleShape)
    )
}

/** The gallery, the player's own themes, and theme files. */
@Composable
internal fun MoreThemesSettings(viewModel: SettingsViewModel, onBack: () -> Unit, onEditTheme: (String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) { viewModel.loadGallery() }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > ThemeFile.MAX_FILE_BYTES) error("Theme file is too large")
                }
                out.toByteArray()
            }
        }.getOrNull()
        if (bytes == null) viewModel.setThemeMessage("Couldn't open that file") else viewModel.importTheme(bytes)
    }
    var pendingExport by remember { mutableStateOf<EorTheme?>(null) }
    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val theme = pendingExport ?: return@rememberLauncherForActivityResult
        pendingExport = null
        uri ?: return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(viewModel.themeFileBytes(theme)) }
        }.isSuccess
        viewModel.setThemeMessage(if (ok) "Saved \"${theme.name}\"" else "Couldn't save the theme file")
    }

    SettingsDetailScaffold(
        SettingsPage.MORE_THEMES.title, onBack, showTheme = true,
        help = "Themes other players made, and your own.",
        ready = state.galleryThemes.isNotEmpty() || state.galleryError != null,
    ) {
        state.themeMessage?.let { SettingsNote(it) }
        if (state.customThemes.isNotEmpty()) {
            SettingsSectionHeader("Your themes")
            SettingsGroup {
                state.customThemes.forEach { theme ->
                    ActionRow(
                        theme.name, if (theme.id == state.themeId) "In use" else "Use",
                        key = "use ${theme.id}", leading = { ThemeSwatch(theme, Modifier.size(28.dp)) },
                    ) { viewModel.setThemeId(theme.id) }
                    Row(
                        Modifier.fillMaxWidth().padding(start = 50.dp, end = 12.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SoftButton("Change", { onEditTheme(theme.id) }, Modifier.weight(1f))
                        SoftButton(
                            "Delete", { viewModel.deleteTheme(theme) }, Modifier.weight(1f),
                            contentColor = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        SettingsSectionHeader("From other players")
        SettingsGroup {
            when {
                state.galleryLoading -> InfoRow("Loading themes…")
                state.galleryError != null -> ActionRow("Couldn't load the themes", "Try again", state.galleryError) {
                    viewModel.loadGallery()
                }
                state.galleryThemes.isEmpty() -> InfoRow("No themes here yet")
                else -> state.galleryThemes.forEach { theme ->
                    val active = state.themeId == theme.installedId
                    val installed = state.customThemes.any { it.id == theme.installedId }
                    ActionRow(
                        theme.name,
                        button = when {
                            active -> "In use"
                            installed -> "Use"
                            else -> "Get"
                        },
                        status = theme.author?.let { "by $it" },
                        busy = state.galleryInstalling == theme.id,
                        key = "gallery ${theme.id}",
                        leading = {
                            // The colors show while the picture loads, and stay if it can't.
                            Box(
                                Modifier.size(80.dp, 45.dp).clip(RoundedCornerShape(8.dp)).background(theme.background),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier.size(22.dp)
                                        .background(Brush.linearGradient(listOf(theme.accent, theme.accent2)), CircleShape)
                                )
                                theme.previewUrl?.let { url ->
                                    AsyncImage(url, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                                }
                            }
                        },
                    ) { if (!active) viewModel.installGalleryTheme(theme) }
                }
            }
        }
        SettingsSectionHeader("Theme files")
        SettingsGroup {
            ActionRow("Add a theme from a file", "Choose") { importer.launch(arrayOf("*/*")) }
            ActionRow("Save this theme to a file", "Save", viewModel.currentTheme().name) {
                val theme = viewModel.currentTheme()
                pendingExport = theme
                exporter.launch(theme.name.replace(Regex("[^A-Za-z0-9 _-]"), "") + ".eortheme")
            }
        }
    }
}
