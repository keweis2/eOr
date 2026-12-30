package com.gamelaunch.frontend.domain.usecase

import java.io.File

/**
 * Files an emulator keeps next to the games. They sit in a system's folder and have an extension
 * that system uses, but there is nothing in them to play.
 */
internal object NonGameFileClassifier {
    /**
     * Folders emulators create for themselves that can hold archives: memory card backups and
     * downloaded graphics drivers. Never searched for games.
     */
    val EMULATOR_FOLDERS = setOf("memcard-backups", "gpu_drivers")

    fun isNonGame(file: File, platformId: String?, nowMs: Long = System.currentTimeMillis()): Boolean =
        isEmulatorData(file, platformId) || isLeftEmpty(file, nowMs)

    private fun isEmulatorData(file: File, platformId: String?): Boolean {
        val name = file.name.lowercase()
        return when {
            name.endsWith(GPU_DRIVER_SUFFIX) -> true
            platformId == "ps2" -> name in PCSX2_PATCH_ARCHIVES || isPs2SystemFile(file)
            platformId == "ps3" -> name != PS3_PROGRAM && isInsidePs3GameFolder(file)
            else -> false
        }
    }

    /**
     * PS2 games on CD and dumps of the console's own BIOS are both .bin files, and people name BIOS
     * dumps in many ways. The size tells them apart: a BIOS is about 4 MB, a CD game hundreds.
     */
    private fun isPs2SystemFile(file: File): Boolean =
        file.extension.equals("bin", ignoreCase = true) && file.length() < PS2_SMALLEST_DISC_BYTES

    /** An unpacked PS3 game is a whole folder of data files; only its EBOOT.BIN starts it. */
    private fun isInsidePs3GameFolder(file: File): Boolean =
        generateSequence(file.parentFile) { it.parentFile }.any { it.name.equals("PS3_GAME", ignoreCase = true) }

    /**
     * A file with nothing in it, such as a copy that failed. A file being copied or replaced can be
     * empty for a moment, and dropping it then would lose the game's favorite and play time, so it
     * has to have stayed empty for a while. An unknown date (0) never counts as old.
     */
    private fun isLeftEmpty(file: File, nowMs: Long): Boolean {
        if (file.extension.lowercase() in MAY_BE_EMPTY || file.length() != 0L) return false
        val modified = file.lastModified()
        return modified > 0L && nowMs - modified >= EMPTY_FILE_AGE_MS && file.isFile
    }

    private const val EMPTY_FILE_AGE_MS = 10 * 60 * 1000L
    private const val PS2_SMALLEST_DISC_BYTES = 16 * 1024 * 1024L
    private const val GPU_DRIVER_SUFFIX = ".adpkg.zip"
    private const val PS3_PROGRAM = "eboot.bin"

    // Patch collections that PCSX2 and the emulators based on it ship in their "resources" folder.
    private val PCSX2_PATCH_ARCHIVES = setOf("patches.zip", "cheats_ws.zip", "cheats_ni.zip")

    // Shortcuts and markers, where the file name alone can stand for the game.
    private val MAY_BE_EMPTY = setOf("scummvm", "svm", "easyrpg", "idtech", "lnk", "url")
}
