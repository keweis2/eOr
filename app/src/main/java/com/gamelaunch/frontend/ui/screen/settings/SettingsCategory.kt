package com.gamelaunch.frontend.ui.screen.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.ui.graphics.vector.ImageVector

/** The big cards on the first Settings screen, in reading order. L1 and R1 step through them. */
enum class SettingsCategory(
    val title: String,
    val icon: ImageVector,
    /** What is inside, shown on the other screen of a device with two. */
    val summary: String,
) {
    LOOK("Look & Sound", Icons.Filled.Palette, "Light or dark, themes, menu sounds and vibration."),
    HOME("Home", Icons.Filled.Home, "How your games are laid out, and which systems and tabs Home shows."),
    GAMES("Games", Icons.Filled.SportsEsports, "Your game folder, Android and PC games, and sending files from a computer."),
    EMULATORS("Emulators", Icons.Filled.VideogameAsset, "Which emulator starts each system, and emulator updates."),
    ARTWORK("Artwork", Icons.Filled.Image, "Covers, logos and videos, and where they come from."),
    SAVE_SYNC("Save Sync", Icons.Filled.Sync, "Keep your game saves the same on all your devices."),
    PROFILE("Profile", Icons.Filled.Person, "RetroAchievements, your name and your friends."),
    SYSTEM("System", Icons.Filled.Settings, "Home app, two screens, Locked Mode, backup and about eOr.");

    val route: String get() = "settings_category/${name.lowercase()}"

    /** The category [step] places further, starting over at either end. */
    fun next(step: Int): SettingsCategory = entries[(ordinal + step).mod(entries.size)]
}

/** The pages one step deeper, opened from a row of their [category]. */
enum class SettingsPage(val category: SettingsCategory, val title: String) {
    MORE_THEMES(SettingsCategory.LOOK, "More themes"),
    SYSTEM_ORDER(SettingsCategory.HOME, "System order"),
    SHOWN_SYSTEMS(SettingsCategory.HOME, "Shown systems"),
    TABS(SettingsCategory.HOME, "Tabs"),
    GAME_FOLDER(SettingsCategory.GAMES, "Game folder"),
    ANDROID_GAMES(SettingsCategory.GAMES, "Android games"),
    PC_GAMES(SettingsCategory.GAMES, "PC games"),
    WEB_TRANSFER(SettingsCategory.GAMES, "Send files from a computer"),
    OBTAINIUM(SettingsCategory.EMULATORS, "Obtainium"),
    WHAT_TO_DOWNLOAD(SettingsCategory.ARTWORK, "What to download"),
    SCREENSCRAPER(SettingsCategory.ARTWORK, "ScreenScraper"),
    STEAMGRIDDB(SettingsCategory.ARTWORK, "SteamGridDB"),
    LAUNCHBOX(SettingsCategory.ARTWORK, "LaunchBox"),
    ARTWORK_FOLDER(SettingsCategory.ARTWORK, "Artwork folder"),
    SYNC_DEVICES(SettingsCategory.SAVE_SYNC, "My devices"),
    SYNC_EMULATORS(SettingsCategory.SAVE_SYNC, "Emulators"),
    SYNC_CONFLICTS(SettingsCategory.SAVE_SYNC, "Conflicts"),
    OWN_SYNCTHING(SettingsCategory.SAVE_SYNC, "I already use Syncthing"),
    RETRO_ACHIEVEMENTS(SettingsCategory.PROFILE, "RetroAchievements"),
    ADD_FRIEND(SettingsCategory.PROFILE, "Add a friend"),
    MY_FRIENDS(SettingsCategory.PROFILE, "My friends"),
    TWO_SCREENS(SettingsCategory.SYSTEM, "Two screens"),
    LOCKED_MODE(SettingsCategory.SYSTEM, "Locked Mode"),
    BACKUP(SettingsCategory.SYSTEM, "Back up and restore"),
    ABOUT(SettingsCategory.SYSTEM, "About eOr"),
    LICENSES(SettingsCategory.SYSTEM, "Licenses");

    val route: String get() = "settings_page/${name.lowercase()}"
}
