package com.gamelaunch.frontend.domain.usecase

import java.io.File

internal object SwitchFirmwareClassifier {
    /**
     * Switch emulators need the console's firmware, which people often keep as an archive next to
     * their games (for example "Firmware 20.0.1.zip"). It can't be played, so it is not a game.
     *
     * The whole name has to read as firmware: the word itself plus, at most, a version, a few
     * known labels and bracketed notes. A title that merely contains the word stays visible, and
     * so does every NSP and XCI, since those are game formats.
     */
    fun isFirmware(file: File): Boolean =
        file.extension.lowercase() in ARCHIVE_EXTENSIONS &&
            FIRMWARE_NAME.matches(file.nameWithoutExtension.trim())

    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z")

    private const val SEPARATOR = """[\s._-]"""
    private const val LABEL = "(?:nintendo|switch|nx|global|official|latest|update|rebootless|rebootful)"
    private const val VERSION = """v?\d+(?:\.\d+)*"""
    private const val NOTE = """(?:\([^()]*\)|\[[^\[\]]*])"""

    private val FIRMWARE_NAME = Regex(
        "(?:$LABEL$SEPARATOR+)*firmwares?" +
            "(?:$SEPARATOR+(?:$LABEL|$VERSION)|$SEPARATOR*$NOTE)*",
        RegexOption.IGNORE_CASE
    )
}
