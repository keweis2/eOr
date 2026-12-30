package com.gamelaunch.frontend.domain.platform

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Names for PS3 games whose file name says nothing about the game: an unpacked game is started by a
 * file that is always called EBOOT.BIN, and store packages (.pkg) often have a long random name.
 */
internal object Ps3GameNames {
    /** The game's real name, or null when [file] isn't such a game or nothing better is known. */
    fun resolve(platformId: String?, file: File): String? {
        if (platformId != "ps3") return null
        val stored = contentFolder(file)?.let { readTitle(File(it, "PARAM.SFO")) }
        return stored ?: folderName(file)?.let(::withoutTags)?.takeIf { it.isNotEmpty() }
    }

    /**
     * The name to look the game up by when scraping, in the form of a file name. The folder's name
     * is preferred because it usually still has the region in it, which the artwork sources use.
     */
    fun scrapeFileName(platformId: String, romPath: String, romFilename: String, title: String): String {
        if (platformId != "ps3") return romFilename
        val file = File(romPath)
        if (!hasMeaninglessName(file)) return romFilename
        val name = folderName(file) ?: title
        return "$name.${file.extension}"
    }

    private fun hasMeaninglessName(file: File): Boolean =
        contentFolder(file) != null ||
            (file.extension.equals("pkg", ignoreCase = true) &&
                (RANDOM_NAME.matches(file.nameWithoutExtension) || CONTENT_ID.containsMatchIn(file.name)))

    /** The folder with the game's PARAM.SFO: the parent of USRDIR/EBOOT.BIN. */
    private fun contentFolder(file: File): File? {
        if (!file.name.equals("EBOOT.BIN", ignoreCase = true)) return null
        return file.parentFile?.takeIf { it.name.equals("USRDIR", ignoreCase = true) }?.parentFile
    }

    /** The folder a person would have named after the game. Never the system's own folder. */
    private fun folderName(file: File): String? {
        if (!hasMeaninglessName(file)) return null
        val content = contentFolder(file)
        val folder = when {
            content == null -> file.parentFile
            content.name.equals("PS3_GAME", ignoreCase = true) -> content.parentFile
            else -> content
        }
        return folder?.name?.takeIf {
            it.isNotEmpty() && it.lowercase() !in PlatformDefinitions.byFolderName && !GAME_CODE.containsMatchIn(it)
        }
    }

    private fun withoutTags(name: String): String =
        name.replace(Regex("\\(.*?\\)|\\[.*?]"), "").replace(Regex("\\s+"), " ").trim()

    /** TITLE from a PARAM.SFO: a table of keys, each pointing to its value in a second table. */
    private fun readTitle(sfo: File): String? = runCatching {
        if (sfo.length() !in 1..MAX_SFO_BYTES) return null
        val bytes = sfo.readBytes()
        val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (data.getInt(0) != SFO_MAGIC) return null
        val keys = data.getInt(8)
        val values = data.getInt(12)
        for (index in 0 until data.getInt(16)) {
            val entry = 20 + index * 16
            if (textAt(bytes, keys + data.getShort(entry), bytes.size) != "TITLE") continue
            val start = values + data.getInt(entry + 12)
            val title = textAt(bytes, start, start + data.getInt(entry + 4))
            return title.replace(Regex("[®™©]"), "").replace(Regex("\\s+"), " ").trim().takeIf { it.isNotEmpty() }
        }
        null
    }.getOrNull()

    private fun textAt(bytes: ByteArray, start: Int, limit: Int): String {
        var end = start
        while (end < limit && bytes[end] != 0.toByte()) end++
        return String(bytes, start, end - start, Charsets.UTF_8)
    }

    private const val SFO_MAGIC = 0x46535000 // "\0PSF"
    private const val MAX_SFO_BYTES = 256 * 1024L

    // No spaces or punctuation at all in 32 or more characters: not a name someone gave the file.
    private val RANDOM_NAME = Regex("[A-Za-z0-9]{32,}")

    // The store's own id for a package, e.g. UP4040-NPUB30943_00-TERRARIA00000001.
    private val CONTENT_ID = Regex("^[A-Z]{2}\\d{4}-[A-Z]{4}\\d{5}_\\d{2}-")

    // A folder named after the game's code, e.g. BLUS30464 or BLUS30464-[Skate 3].
    private val GAME_CODE = Regex("^[A-Z]{4}-?\\d{5}")
}
