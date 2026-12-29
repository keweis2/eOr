package com.gamelaunch.frontend.ui.screen.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamelaunch.frontend.domain.usecase.EsdeImportStatus
import com.gamelaunch.frontend.domain.usecase.LbSyncStatus
import com.gamelaunch.frontend.ui.theme.ElectricBlue
import com.gamelaunch.frontend.util.StorageUtils

/** Artwork: getting covers and videos, and where from. */
@Composable
internal fun ArtworkSettings(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    open: (SettingsPage) -> Unit,
    onGetArtwork: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsCategory.ARTWORK.title, onBack, help = SettingsCategory.ARTWORK.summary) {
        SettingsGroup {
            ActionRow(
                "Get missing artwork", "Start", "Skips games that have it",
                help = "Downloads covers, logos and videos for games that have none.", onClick = onGetArtwork,
            )
            val chosen = listOfNotNull(
                "Covers".takeIf { state.scrapeBoxArt },
                "logos".takeIf { state.scrapeWheelLogos },
                "screenshots".takeIf { state.scrapeScreenshots },
                "videos".takeIf { state.scrapeVideos },
                "game info".takeIf { state.scrapeMetadata },
            )
            LinkRow(
                "What to download", chosen.joinToString().replaceFirstChar(Char::uppercase).ifEmpty { "Nothing" },
                help = "Leave out what you don't need to save space.",
            ) { open(SettingsPage.WHAT_TO_DOWNLOAD) }
            PickRow(
                "Cover style", listOf(false, true), state.prefer3dBoxes, { if (it) "3D boxes" else "Flat" },
                viewModel::setPrefer3dBoxes, help = "Flat covers or 3D boxes, where both exist.",
            )
        }
        SettingsGroup {
            LinkRow(
                "ScreenScraper", state.ssSavedId.ifBlank { "Not signed in" },
                help = "The best source for covers, logos and videos. Needs a free account.",
            ) { open(SettingsPage.SCREENSCRAPER) }
            LinkRow(
                "SteamGridDB", if (state.sgdbSaved) "On" else "Off",
                help = "Fills gaps for PC, Android and homebrew games. Needs a free key.",
            ) { open(SettingsPage.STEAMGRIDDB) }
            LinkRow(
                "LaunchBox", if (state.lbGameCount > 0) count(state.lbGameCount, "game") else "Not downloaded, 190 MB",
                help = "Covers and screenshots without an account.",
            ) { open(SettingsPage.LAUNCHBOX) }
        }
        SettingsGroup {
            LinkRow(
                "Artwork folder", state.mediaStoragePath.ifBlank { "Internal storage" },
                help = "Where covers and videos are kept.",
            ) { open(SettingsPage.ARTWORK_FOLDER) }
        }
    }
}

@Composable
internal fun WhatToDownloadSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsPage.WHAT_TO_DOWNLOAD.title, onBack, help = "Leave out what you don't need to save space.") {
        SettingsGroup {
            SwitchRow("Covers", state.scrapeBoxArt, viewModel::setScrapeBoxArt, help = "The box of the game.")
            SwitchRow("Logos", state.scrapeWheelLogos, viewModel::setScrapeWheelLogos, help = "The game's name as a picture.")
            SwitchRow("Screenshots", state.scrapeScreenshots, viewModel::setScrapeScreenshots, help = "A picture from the game.")
            SwitchRow("Videos", state.scrapeVideos, viewModel::setScrapeVideos, "Need the most space", help = "A short clip of the game.")
            SwitchRow("Game info", state.scrapeMetadata, viewModel::setScrapeMetadata, "Description, year and genre", help = "The text on a game's page.")
        }
    }
}

@Composable
internal fun ScreenScraperSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsPage.SCREENSCRAPER.title, onBack, help = "The best source for covers, logos and videos.") {
        SettingsNote(
            "The best source for covers, logos and videos. It needs a free account from screenscraper.fr. " +
                "Without one, eOr uses other free sources."
        )
        SettingsGroup {
            SettingsTextField("Username", state.ssId, viewModel::updateSsId)
            SettingsTextField("Password", state.ssPassword, viewModel::updateSsPassword, password = true)
            ActionRow(
                if (state.ssId.isBlank() && state.ssSavedId.isNotBlank()) "Sign out" else "Sign in",
                if (state.ssId.isBlank() && state.ssSavedId.isNotBlank()) "Sign out" else "Sign in",
                when (state.credentialStatus) {
                    SignInStatus.SIGNED_IN -> "Signed in as ${state.ssSavedId}"
                    SignInStatus.SIGNED_OUT -> "Signed out"
                    SignInStatus.REFUSED -> "ScreenScraper doesn't know this name and password"
                    SignInStatus.UNREACHABLE -> "Saved, but ScreenScraper can't be reached right now"
                    null -> "eOr checks it right away"
                },
                busy = state.credentialValidating,
                help = "Saves your account and checks it.",
            ) { viewModel.signInToScreenScraper() }
        }
    }
}

@Composable
internal fun SteamGridDbSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(SettingsPage.STEAMGRIDDB.title, onBack, help = "Fills gaps for PC, Android and homebrew games.") {
        SettingsNote(
            "Fills gaps for PC, Android and homebrew games. Sign in at steamgriddb.com with Steam, open " +
                "Preferences, then API, and type your key here. Leave it empty to turn SteamGridDB off."
        )
        SettingsGroup {
            SettingsTextField("Key", state.sgdbApiKey, viewModel::updateSgdbApiKey, password = true)
            ActionRow(
                "Save and check", "Save",
                when (state.sgdbStatus) {
                    SgdbKeyStatus.VALID -> "Saved, and the key works"
                    SgdbKeyStatus.INVALID -> "SteamGridDB doesn't know this key"
                    SgdbKeyStatus.UNREACHABLE -> "Saved, but SteamGridDB can't be reached right now"
                    null -> null
                },
                busy = state.sgdbValidating,
                help = "Saves your key and checks it.",
            ) { viewModel.saveSgdbApiKey() }
        }
    }
}

@Composable
internal fun LaunchBoxSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val status = state.lbSyncStatus
    val busy = status is LbSyncStatus.Downloading || status is LbSyncStatus.Parsing
    SettingsDetailScaffold(SettingsPage.LAUNCHBOX.title, onBack, help = "Covers and screenshots without an account.") {
        SettingsNote("A list of covers and screenshots, kept on this device. No account needed.")
        SettingsGroup {
            ActionRow(
                if (state.lbGameCount > 0) "Download it again" else "Download", "Get",
                when (status) {
                    is LbSyncStatus.Downloading -> "Downloading…"
                    is LbSyncStatus.Parsing -> "Reading… ${count(status.gamesIndexed, "game")} so far"
                    is LbSyncStatus.Complete -> "Done, ${count(status.totalGames, "game")}"
                    is LbSyncStatus.Error -> status.message
                    null -> if (state.lbGameCount > 0) "${count(state.lbGameCount, "game")} on this device" else "About 190 MB, once"
                },
                busy = busy,
                help = "Downloads about 190 MB, once.",
            ) { viewModel.syncLaunchBox() }
            if (busy) {
                LinearProgressIndicator(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), color = ElectricBlue,
                )
            }
        }
    }
}

@Composable
internal fun ArtworkFolderSettings(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.chooseMediaStorageFolder(StorageUtils.resolveTreeUriToPath(it) ?: it.toString()) }
    }
    val own = state.mediaStoragePath.isNotBlank()
    val import = state.esdeImportStatus
    SettingsDetailScaffold(SettingsPage.ARTWORK_FOLDER.title, onBack, help = "Where covers and videos are kept.") {
        SettingsNote(
            "Keep covers and videos in eOr itself, or in a folder such as one on your SD card. Pictures " +
                "already in the folder, for example from ES-DE, are used right away."
        )
        SettingsGroup {
            ActionRow(
                "Folder", if (own) "Change" else "Choose", state.mediaStoragePath.ifBlank { "Internal storage" },
                help = "Where covers and videos are kept.",
            ) { picker.launch(null) }
            if (own) {
                ActionRow(
                    "Look at the folder again", "Look", "After you add or remove pictures",
                    busy = import is EsdeImportStatus.Scanning,
                    help = "Finds pictures you added, and forgets the ones you removed.",
                ) { viewModel.rescanMediaFolder() }
                ActionRow("Go back to internal storage", "Use", help = "Keeps new pictures in eOr itself.") {
                    viewModel.clearMediaStoragePath()
                }
            }
        }
        when (import) {
            is EsdeImportStatus.Scanning -> SettingsNote("Looking for pictures in the folder…")
            is EsdeImportStatus.Complete -> SettingsNote(
                if (import.matched > 0) "Found pictures for ${count(import.matched, "game")}."
                else "No pictures there yet. New ones will be kept in this folder."
            )
            is EsdeImportStatus.Error -> SettingsNote(import.message, MaterialTheme.colorScheme.error)
            else -> Unit
        }
    }
}
