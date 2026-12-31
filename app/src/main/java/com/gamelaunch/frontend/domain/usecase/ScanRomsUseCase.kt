package com.gamelaunch.frontend.domain.usecase

import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.platform.ArcadeNameResolver
import com.gamelaunch.frontend.domain.platform.PlatformDetector
import com.gamelaunch.frontend.domain.platform.Ps3GameNames
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.util.StorageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class ScanProgress(
    val scanned: Int,
    val total: Int,
    val currentFile: String = "",
    val added: Int = 0
)

/** What a quick look at the game folder found. */
enum class LibraryCheck {
    UNCHANGED,
    CHANGED,
    /** A file was written moments ago, so it may still be copying: look again shortly. */
    STILL_COPYING
}

class ScanRomsUseCase @Inject constructor(
    private val gameRepository: GameRepository,
    private val platformDetector: PlatformDetector,
    private val settingsRepository: SettingsRepository,
    private val importEmbeddedArtwork: ImportEmbeddedArtworkUseCase,
    private val prodKeysLocator: ProdKeysLocator,
    private val arcadeNameResolver: ArcadeNameResolver
) {
    // The probe runs each time eOr is opened or returned to. Remember unsuccessful embedded-art
    // attempts so a keyless/malformed NSP is not decoded forever; a changed file (for example a completed upload)
    // gets a new signature and is tried again. A new app process also gets one fresh attempt.
    private val embeddedArtworkAttempts = mutableSetOf<String>()

    private val skipExtensions = setOf(
        ".txt", ".xml", ".nfo", ".jpg", ".png", ".mp4", ".rar",
        ".sav", ".srm", ".state"
    )

    // Emulator data sub-folders (saves, shaders, system files…) that hold no ROMs. Pruning
    // them keeps stray data files (e.g. PSP SAVEDATA/*.bin) out of the library and speeds scans.
    private val skipFolders = setOf(
        "savedata", "save", "saves", "savestates", "states", "savefiles",
        "sdmc", "nand", "shaders", "cache", "log", "logs", "dump", "dumps",
        "screenshots", "cheats", "textures", "texture_cache", "system",
        "memcards", "memory cards", "bios", "firmware", "firmwares", "tmp", "temp", "config", "configs",
        "os0", "vs0", "ur0", "tm0", "ud0", "pd0", "sa0", "gro0", "grw0",
        "license", "appmeta", "ppsspp_state", "private"
    ) + NonGameFileClassifier.EMULATOR_FOLDERS

    /**
     * The library-eligible ROM files under [rootPath] — the walk + cue/m3u de-duplication +
     * platform-exclusion filtering, shared by the full [invoke] scan and the quick [hasLibraryChanges]
     * check so both agree on exactly which files count as games. Returns null when the root folder
     * doesn't exist.
     */
    private suspend fun collectFilteredRomFiles(rootPath: String): List<File>? {
        val resolvedPath = StorageUtils.resolveStoredPath(rootPath)
        val rootDir = File(resolvedPath)
        if (!rootDir.exists() || !rootDir.isDirectory) return null

        // Paths the user has manually removed from the library — never re-add them.
        val excludedPaths = settingsRepository.excludedPaths.first()

        val romFiles = rootDir.walkTopDown()
            // Don't descend into hidden folders or known emulator-data folders.
            .onEnter { !it.name.startsWith(".") && it.name.lowercase() !in skipFolders }
            // Skip hidden files (e.g. macOS "._Foo.chd" AppleDouble files and .DS_Store)
            .filter { it.isFile && !it.name.startsWith(".") && ".${it.extension.lowercase()}" !in skipExtensions }
            .filterNot { it.absolutePath in excludedPaths }
            .toList()

        val referencedPaths = mutableSetOf<String>()
        romFiles.forEach { file ->
            val ext = file.extension.lowercase()
            if (ext == "cue") {
                val tracks = parseCueReferencedFiles(file)
                // Normally the .cue is listed and stands for its tracks. PS2 emulators can't open a
                // .cue, so there the first track, which holds the game, is listed instead.
                val firstTrack = tracks.firstOrNull()
                val listsFirstTrack = firstTrack != null &&
                    platformDetector.detect(firstTrack, firstTrack.parentFile?.name ?: "")?.id == "ps2"
                tracks.drop(if (listsFirstTrack) 1 else 0).forEach { refFile ->
                    referencedPaths.add(getNormalizedPath(refFile))
                }
            } else if (ext == "m3u") {
                parseM3uReferencedFiles(file).forEach { refFile ->
                    referencedPaths.add(getNormalizedPath(refFile))
                }
            }
        }

        return romFiles.filterNot { file ->
            getNormalizedPath(file) in referencedPaths
        }.filterNot { file ->
            val platform = platformDetector.detect(file, file.parentFile?.name ?: "")
            shouldExcludeFromLibrary(file, platform?.id)
        }
    }

    /**
     * A fast check — no hashing or DB writes — for whether the eligible paths on disk differ from
     * the ROM paths in the library. A missing root returns false so an unmounted SD card can never
     * erase the library; an existing empty root is a real change when the database still has ROMs.
     */
    suspend fun hasLibraryChanges(
        rootPath: String,
        minimumFileAgeMs: Long = 0L
    ): Boolean = checkLibrary(rootPath, minimumFileAgeMs) == LibraryCheck.CHANGED

    /** [hasLibraryChanges], but tells a file that is still being copied apart from no change. */
    suspend fun checkLibrary(
        rootPath: String,
        minimumFileAgeMs: Long = 0L
    ): LibraryCheck = withContext(Dispatchers.IO) {
        val files = collectFilteredRomFiles(rootPath) ?: return@withContext LibraryCheck.UNCHANGED
        val detected = files.mapNotNull { file ->
            platformDetector.detect(file, file.parentFile?.name ?: "")?.let { file to it.id }
        }
        val eligibleFiles = detected.map { it.first }

        // FTP clients commonly write directly to the final filename. Do not start a full scan while
        // any candidate is still fresh: that could persist a partial ROM and attempt embedded-art
        // extraction before the relevant bytes have arrived. Waiting until the whole library is
        // quiet also prevents another stable addition from causing an in-progress file to be swept
        // into the same full scan.
        if (minimumFileAgeMs > 0L) {
            val stableBefore = System.currentTimeMillis() - minimumFileAgeMs
            if (eligibleFiles.any { it.lastModified() > stableBefore }) return@withContext LibraryCheck.STILL_COPYING
        }

        // Path → system, so a catalog update that moves an existing path to another system (e.g. a
        // newly recognised "sgb" folder) triggers a scan even though no file was added or removed.
        val onDisk = detected.associate { (file, platformId) -> file.absolutePath to platformId }
        // Compare only against real on-disk ROM paths. Synthetic library entries — Steam games are
        // stored with a "steam:<source>:<appid>" rom_path — never appear in the folder walk, so
        // counting them here would make the sets differ forever and re-run the full scan on every
        // check. Absolute filesystem paths start with '/'; the synthetic ones do not.
        val known = gameRepository.getNonAndroidRomPlatforms().filterKeys { it.startsWith('/') }
        if (onDisk != known) LibraryCheck.CHANGED else LibraryCheck.UNCHANGED
    }

    /**
     * Retry local artwork import for existing packages that still have no box art, without
     * hashing the whole ROM library. This closes the gap where the ROM row was created before its
     * embedded icon could be decoded, for example while keys where unavailable.
     */
    suspend fun retryMissingEmbeddedArtwork(
        rootPath: String,
        minimumFileAgeMs: Long = 0L
    ) = withContext(Dispatchers.IO) {
        val resolvedRoot = File(StorageUtils.resolveStoredPath(rootPath))
        if (!resolvedRoot.isDirectory) return@withContext
        val rootPrefix = resolvedRoot.canonicalFile.path.trimEnd(File.separatorChar) + File.separator
        val stableBefore = System.currentTimeMillis() - minimumFileAgeMs
        val candidates = (gameRepository.getGamesNeedingScrape(
            needMeta = false,
            needBox = true,
            needShot = false,
            needWheel = false,
            needVideo = false
        ) + gameRepository.getGamesByPlatform("3ds").first()).distinctBy { it.id }

        prodKeysLocator.invalidate()
        candidates.asSequence()
            .map { it to File(it.romPath) }
            .filter { (game, file) -> importEmbeddedArtwork.supports(game, file) }
            .filterNot { (game, file) -> shouldExcludeFromLibrary(file, game.platformId) }
            .filter { (_, file) ->
                file.isFile && file.canonicalFile.path.startsWith(rootPrefix) &&
                    (minimumFileAgeMs <= 0L || file.lastModified() <= stableBefore)
            }
            .forEach { (game, file) ->
                val signature = "${file.absolutePath}:${file.length()}:${file.lastModified()}"
                if (embeddedArtworkAttempts.add(signature)) importEmbeddedArtwork(game, file)
            }
    }

    /**
     * Gives games that still show a file name that says nothing their real title: arcade games
     * ("afighter") and some PS3 games ("EBOOT").
     * A scrape doesn't always do that: it skips complete games, and a game that only got artwork
     * keeps the title it had. Titles that came from a scrape stay as they are.
     */
    suspend fun nameGamesShownByFileName() = withContext(Dispatchers.IO) {
        (ArcadeNameResolver.ARCADE_PLATFORM_IDS + "ps3").forEach { platformId ->
            gameRepository.getGamesByPlatform(platformId).first()
                .filter { it.title == titleFromFileName(it.romFilename) }
                .forEach { game ->
                    val name = realName(platformId, File(game.romPath))
                    if (name != null && name != game.title) gameRepository.renameGame(game.id, name)
                }
        }
    }

    private fun realName(platformId: String, file: File): String? =
        arcadeNameResolver.resolve(platformId, file.name) ?: Ps3GameNames.resolve(platformId, file)

    private fun titleFromFileName(fileName: String): String =
        fileName.substringBeforeLast(".")
            .replace(Regex("\\(.*?\\)"), "")
            .replace(Regex("\\[.*?]"), "")
            .trim()

    operator fun invoke(rootPath: String): Flow<ScanProgress> = flow {
        // Refresh the prod.keys search once per scan. The locator memoises its (expensive) storage
        // walk so it runs once for the whole scan rather than once per NSP; invalidating here keeps
        // that cache from hiding a key file the user added since the previous scan.
        prodKeysLocator.invalidate()

        val filteredRomFiles = collectFilteredRomFiles(rootPath)
        if (filteredRomFiles == null) {
            val resolvedPath = StorageUtils.resolveStoredPath(rootPath)
            emit(ScanProgress(0, 0, "Root folder not found: $resolvedPath"))
            return@flow
        }

        val validPaths = mutableListOf<String>()
        var added = 0

        filteredRomFiles.forEachIndexed { index, file ->
            emit(ScanProgress(index, filteredRomFiles.size, file.name, added))

            val platform = platformDetector.detect(file, file.parentFile?.name ?: "") ?: return@forEachIndexed

            validPaths.add(file.absolutePath)

            // Arcade ROMs are named after their MAME/FBNeo romset id (e.g. "afighter"), so map that
            // to the real game title ("Action Fighter") when we know it; otherwise fall back to the
            // cleaned filename like every other platform. Some PS3 files need the same.
            val realName = realName(platform.id, file)
            val fallbackTitle = titleFromFileName(file.name)
            val title = realName ?: fallbackTitle

            val game = Game(
                title = title,
                romPath = file.absolutePath,
                romFilename = file.name,
                platformId = platform.id
                // No hash here: reading 512 KB of every ROM dominated the scan. RomHasher computes it
                // at scrape time, for the games that are actually looked up.
            )

            val insertedId = gameRepository.insertGame(game)
            if (insertedId > 0) added++

            val persistedGame = if (insertedId > 0) {
                game.copy(id = insertedId)
            } else {
                val existing = gameRepository.getGameByRomPath(file.absolutePath)?.let { known ->
                    // Detection can change under a known path when the downloaded platform catalog
                    // adds a system — e.g. .gb files in an "sgb" folder used to fall through to
                    // Game Boy by extension. Follow it, or the game is stuck on the old system.
                    if (known.platformId != platform.id) {
                        gameRepository.updatePlatform(known.id, platform.id)
                        known.copy(platformId = platform.id)
                    } else {
                        known
                    }
                }
                // Backfill real names for games added before we knew them — but only when the entry
                // still shows its raw file name, so we never clobber a scraped title.
                if (existing != null && realName != null &&
                    existing.title == fallbackTitle && existing.title != realName
                ) {
                    gameRepository.renameGame(existing.id, realName)
                    existing.copy(title = realName)
                } else {
                    existing
                }
            }
            persistedGame?.let {
                importEmbeddedArtwork(it, file)
                embeddedArtworkAttempts.add("${file.absolutePath}:${file.length()}:${file.lastModified()}")
            }
        }

        if (validPaths.isEmpty()) {
            gameRepository.deleteAllNonAndroidGames()
        } else {
            gameRepository.deleteGamesNotInPaths(validPaths)
        }

        emit(ScanProgress(filteredRomFiles.size, filteredRomFiles.size, added = added))
    }.flowOn(Dispatchers.IO) // move all file I/O off the main thread

    private fun parseCueReferencedFiles(cueFile: File): List<File> {
        val referencedFiles = mutableListOf<File>()
        val parentDir = cueFile.parentFile ?: return emptyList()
        runCatching {
            cueFile.forEachLine { line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("FILE", ignoreCase = true)) {
                    val quoteStart = trimmed.indexOf('"')
                    val filename = if (quoteStart >= 0) {
                        val quoteEnd = trimmed.indexOf('"', quoteStart + 1)
                        if (quoteEnd > quoteStart) {
                            trimmed.substring(quoteStart + 1, quoteEnd)
                        } else {
                            trimmed.substring(quoteStart + 1)
                        }
                    } else {
                        val parts = trimmed.split(Regex("\\s+"))
                        if (parts.size >= 2) {
                            if (parts.size >= 3) {
                                parts.subList(1, parts.size - 1).joinToString(" ")
                            } else {
                                parts[1]
                            }
                        } else {
                            ""
                        }
                    }
                    if (filename.isNotEmpty()) {
                        referencedFiles.add(File(parentDir, filename))
                    }
                }
            }
        }
        return referencedFiles
    }

    private fun parseM3uReferencedFiles(m3uFile: File): List<File> {
        val referencedFiles = mutableListOf<File>()
        val parentDir = m3uFile.parentFile ?: return emptyList()
        runCatching {
            m3uFile.forEachLine { line ->
                val trimmed = line.trim()
                if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                    referencedFiles.add(File(parentDir, trimmed))
                }
            }
        }
        return referencedFiles
    }

    private fun getNormalizedPath(file: File): String {
        return runCatching { file.canonicalFile.absolutePath }.getOrDefault(file.absolutePath)
    }

    /**
     * Delegate package eligibility to the platform classifiers so both full scans and
     * automatic change detection use the same rules.
     */
    private fun shouldExcludeFromLibrary(file: File, platformId: String?): Boolean =
        NonGameFileClassifier.isNonGame(file, platformId) || when (platformId) {
            "switch" -> NspPackageClassifier.isSupplemental(file) || SwitchFirmwareClassifier.isFirmware(file)
            "3ds" -> ThreeDsPackageClassifier.isSupplemental(file)
            else -> ArcadeBiosClassifier.isBios(file, platformId)
        }
}
