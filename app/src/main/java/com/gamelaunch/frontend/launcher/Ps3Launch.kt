package com.gamelaunch.frontend.launcher

/**
 * An unpacked PS3 game is listed as its `<game>/PS3_GAME/USRDIR/EBOOT.BIN`, but aPS3e and ARMSX3 want
 * the `<game>` folder. Returns the extra to send (name to folder), or null when [romPath] isn't such a
 * game or [pkg] is another emulator.
 */
internal fun ps3FolderExtra(pkg: String, romPath: String): Pair<String, String>? {
    val key = when (pkg) {
        "aenu.aps3e" -> "game_dir"
        "com.armsx3" -> "path"
        else -> return null
    }
    val end = romPath.lastIndexOf("/PS3_GAME/", ignoreCase = true)
    return if (end > 0) key to romPath.substring(0, end) else null
}
