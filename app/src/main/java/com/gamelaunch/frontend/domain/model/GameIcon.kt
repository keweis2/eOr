package com.gamelaunch.frontend.domain.model

import java.io.DataInputStream
import java.io.File

/** Width and height of the icon inside a 3DS game file. */
private const val GAME_ICON_PX = 48

/**
 * True when the only cover is the tiny icon eOr took out of a 3DS game file. It fills the tile until
 * there is real box art, so it must not count as box art, or the scraper would never look for any.
 * Reads the file's first bytes, so call it off the main thread.
 */
internal val GameMedia.boxArtIsGameIcon: Boolean get() = isGameIcon(boxArtLocalPath)

internal fun isGameIcon(path: String?): Boolean {
    if (path == null || !path.startsWith("/") || !path.endsWith(".png", ignoreCase = true)) return false
    return runCatching {
        DataInputStream(File(path).inputStream()).use { png ->
            // PNG signature (8), chunk length (4), "IHDR" (4), then width and height.
            png.readLong() == PNG_SIGNATURE && png.readLong() == IHDR_CHUNK &&
                png.readInt() == GAME_ICON_PX && png.readInt() == GAME_ICON_PX
        }
    }.getOrDefault(false)
}

private const val PNG_SIGNATURE = -0x76afb1b8f2f5e5f6L // 89 50 4E 47 0D 0A 1A 0A
private const val IHDR_CHUNK = 0x0000000D49484452L     // 13 bytes, "IHDR"
