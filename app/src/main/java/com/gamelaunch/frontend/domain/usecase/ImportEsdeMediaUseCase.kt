package com.gamelaunch.frontend.domain.usecase

import android.util.Xml
import androidx.room.withTransaction
import com.gamelaunch.frontend.data.db.AppDatabase
import com.gamelaunch.frontend.data.db.dao.GameMediaDao
import com.gamelaunch.frontend.data.db.entity.GameMediaEntity
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.isGameIcon
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.util.StorageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import javax.inject.Inject

sealed class EsdeImportStatus {
    object Scanning  : EsdeImportStatus()
    data class Complete(val matched: Int, val total: Int) : EsdeImportStatus()
    data class Error(val message: String) : EsdeImportStatus()
}

// Index built once per folder: (platformDir_lc, typeDir_lc, nameWithoutExt) → absolutePath.
internal typealias MediaIndex = HashMap<Triple<String, String, String>, String>

class ImportEsdeMediaUseCase @Inject constructor(
    private val gameRepository: GameRepository,
    private val gameMediaDao: GameMediaDao,
    private val settingsRepository: SettingsRepository,
    private val appDatabase: AppDatabase
) {

    /** The media files ES-DE holds for one game (any subset may be present). */
    internal data class ResolvedEsdeMedia(
        val boxArt: String?,
        val screenshot: String?,
        val video: String?,
        val background: String?,
        val wheelLogo: String?,
        val miximage: String?
    ) {
        val hasAny: Boolean
            get() = boxArt != null || screenshot != null || video != null ||
                    background != null || wheelLogo != null || miximage != null
    }

    // Maps our internal platformId → the directory names ES-DE uses (try in order)
    private val platformDirMap = mapOf(
        "nes"       to listOf("nes", "famicom"),
        "snes"      to listOf("snes", "sfc", "snesna"),
        "n64"       to listOf("n64"),
        "gb"        to listOf("gb"),
        "gbc"       to listOf("gbc"),
        "gba"       to listOf("gba"),
        "nds"       to listOf("nds"),
        "ps1"       to listOf("psx", "ps1"),
        "ps2"       to listOf("ps2"),
        "ps3"       to listOf("ps3", "playstation3"),
        "psp"       to listOf("psp"),
        "dc"        to listOf("dreamcast"),
        "genesis"   to listOf("megadrive", "genesis", "megadrivejp"),
        "sms"       to listOf("mastersystem"),
        "gg"        to listOf("gamegear"),
        "saturn"    to listOf("saturn", "saturnjp"),
        "32x"       to listOf("sega32x", "sega32xjp", "sega32xna"),
        // ES-DE's 3DS system is "n3ds".
        "3ds"       to listOf("n3ds", "3ds"),
        "switch"    to listOf("switch"),
        "atari2600" to listOf("atari2600"),
        "mame"      to listOf("mame", "arcade"),
        "xbox360"   to listOf("xbox360", "xbox 360"),
        "cps1"      to listOf("cps1", "arcade"),
        "cps2"      to listOf("cps2", "arcade"),
        "cps3"      to listOf("cps3", "arcade"),
        "c64"       to listOf("c64"),
        "pico8"     to listOf("pico8"),
    )

    /** Look a game's media up in [index] (see [resolveEsdeMedia]). */
    private fun resolve(game: Game, index: MediaIndex, prefer3dBoxes: Boolean): ResolvedEsdeMedia {
        val platformDirs = PlatformDefinitions.byId[game.platformId]?.esdeDirs?.takeIf { it.isNotEmpty() }
            ?: platformDirMap[game.platformId] ?: listOf(game.platformId)
        return resolveEsdeMedia(game, platformDirs, index, prefer3dBoxes)
    }

    /**
     * Merge resolved ES-DE paths into the game's media row, keeping anything ES-DE doesn't have. With
     * [onlyMissing] the game's own files win too, so a scrape can't undo artwork that was replaced.
     */
    private suspend fun upsert(gameId: Long, found: ResolvedEsdeMedia, onlyMissing: Boolean) {
        val existing = gameMediaDao.getMediaForGame(gameId)
        val media = if (!onlyMissing || existing == null) found else ResolvedEsdeMedia(
            boxArt     = found.boxArt.takeIf { existing.boxArtLocalPath == null || isGameIcon(existing.boxArtLocalPath) },
            screenshot = found.screenshot.takeIf { existing.screenshotLocalPath == null },
            video      = found.video.takeIf { existing.videoLocalPath == null },
            background = found.background.takeIf { existing.backgroundLocalPath == null },
            wheelLogo  = found.wheelLogo.takeIf { existing.wheelLogoLocalPath == null },
            miximage   = found.miximage.takeIf { existing.miximageLocalPath == null },
        )
        val updated  = (existing ?: GameMediaEntity(gameId = gameId)).copy(
            boxArtLocalPath     = media.boxArt     ?: existing?.boxArtLocalPath,
            screenshotLocalPath = media.screenshot ?: existing?.screenshotLocalPath,
            videoLocalPath      = media.video      ?: existing?.videoLocalPath,
            backgroundLocalPath = media.background ?: existing?.backgroundLocalPath,
            wheelLogoLocalPath  = media.wheelLogo  ?: existing?.wheelLogoLocalPath,
            miximageLocalPath   = media.miximage   ?: existing?.miximageLocalPath,
        )
        gameMediaDao.upsertMedia(updated)
    }

    /**
     * Apply resolved ES-DE media and gamelist descriptions to [games]; returns ids that got either.
     * All writes run inside a single transaction — without it, a large library was thousands of
     * individually-committed UPDATE/UPSERTs, each fsync'ing, which made the scrape's prep phase crawl.
     */
    private suspend fun applyToGames(
        games: List<Game>,
        index: MediaIndex,
        descIndex: Map<String, String>,
        prefer3dBoxes: Boolean,
        onlyMissing: Boolean = false
    ): Set<Long> = appDatabase.withTransaction {
        val matched = mutableSetOf<Long>()
        games.forEach { game ->
            var got = false
            if (index.isNotEmpty()) {
                val media = resolve(game, index, prefer3dBoxes)
                if (media.hasAny) {
                    upsert(game.id, media, onlyMissing)
                    got = true
                }
            }
            if (descIndex.isNotEmpty()) {
                val desc = descIndex[game.romFilename.substringBeforeLast(".")]
                if (!desc.isNullOrBlank()) {
                    gameRepository.fillDescriptionIfMissing(game.id, desc)
                    got = true
                }
            }
            if (got) matched += game.id
        }
        matched
    }

    /**
     * Import ES-DE media (and gamelist descriptions) for just [games] from [mediaFolderPath],
     * returning the ids that matched something. Used by the scraper to satisfy artwork/metadata from
     * an existing ES-DE library before making any network request. A no-op (empty set) when the
     * folder is unset/missing and no gamelist descriptions are found.
     */
    suspend fun importForGames(mediaFolderPath: String, games: List<Game>): Set<Long> =
        withContext(Dispatchers.IO) {
            val index = buildIndex(mediaRoots(mediaFolderPath))
            val descIndex = buildDescriptionIndex(mediaFolderPath)
            if (index.isEmpty() && descIndex.isEmpty()) return@withContext emptySet()
            applyToGames(games, index, descIndex, settingsRepository.prefer3dBoxes.first(), onlyMissing = true)
        }

    /**
     * Forget local media paths whose file no longer exists (e.g. the user deleted a folder of scraped
     * art). Without this a dead path still counts as "has art": the tile shows blank, the scraper skips
     * the game, and an ES-DE import never gets a chance to fill it back in. Returns rows cleaned.
     */
    suspend fun pruneMissingFiles(): Int = withContext(Dispatchers.IO) {
        // Only absolute filesystem paths are checked; anything else (a URI) is left alone. A folder
        // is no picture either: before 4.0.0 eOr could store one, see [indexFiles].
        fun alive(path: String?): String? =
            if (path == null || !path.startsWith("/") || File(path).isFile) path else null

        val stale = gameMediaDao.getAllMedia().mapNotNull { m ->
            val cleaned = m.copy(
                boxArtLocalPath     = alive(m.boxArtLocalPath),
                screenshotLocalPath = alive(m.screenshotLocalPath),
                wheelLogoLocalPath  = alive(m.wheelLogoLocalPath),
                videoLocalPath      = alive(m.videoLocalPath),
                backgroundLocalPath = alive(m.backgroundLocalPath),
                miximageLocalPath   = alive(m.miximageLocalPath),
            )
            cleaned.takeIf { it != m }
        }
        if (stale.isNotEmpty()) appDatabase.withTransaction { stale.forEach { gameMediaDao.upsertMedia(it) } }
        stale.size
    }

    operator fun invoke(mediaFolderPath: String): Flow<EsdeImportStatus> = flow {
        emit(EsdeImportStatus.Scanning)
        pruneMissingFiles()

        val roots = mediaRoots(mediaFolderPath)
        if (roots.isEmpty()) {
            emit(EsdeImportStatus.Error("Folder not accessible: $mediaFolderPath"))
            return@flow
        }

        val index = buildIndex(roots)
        val descIndex = buildDescriptionIndex(mediaFolderPath)
        if (index.isEmpty() && descIndex.isEmpty()) {
            // No existing media or descriptions — not an error; the folder is just empty (e.g. picked
            // for future storage). Report nothing matched.
            emit(EsdeImportStatus.Complete(matched = 0, total = 0))
            return@flow
        }

        val games = gameRepository.getAllGames().first()
        val matched = applyToGames(games, index, descIndex, settingsRepository.prefer3dBoxes.first())
        emit(EsdeImportStatus.Complete(matched = matched.size, total = games.size))
    }.flowOn(Dispatchers.IO)

    /**
     * Build a `romNameWithoutExtension → description` map from every ES-DE gamelist.xml reachable
     * from the media folder: the standard `<ES-DE root>/gamelists/<system>/gamelist.xml`, plus any
     * gamelist.xml inside the ROM tree (legacy / in-place layout). Empty when none are found.
     */
    private suspend fun buildDescriptionIndex(mediaFolderPath: String): Map<String, String> {
        val roots = LinkedHashSet<File>()
        if (mediaFolderPath.isNotBlank()) {
            val picked = File(mediaFolderPath)
            // The ES-DE root is the folder holding downloaded_media (the picked folder, or its parent
            // when the user pointed straight at downloaded_media).
            val esdeRoot = if (picked.name.equals("downloaded_media", ignoreCase = true)) picked.parentFile else picked
            esdeRoot?.let { File(it, "gamelists").takeIf(File::isDirectory)?.let(roots::add) }
            File(picked, "gamelists").takeIf(File::isDirectory)?.let(roots::add)
        }
        // Legacy: gamelist.xml living inside the ROM system folders.
        val romRoot = settingsRepository.romRootPath.first()
        if (romRoot.isNotBlank()) {
            File(StorageUtils.resolveStoredPath(romRoot)).takeIf(File::isDirectory)?.let(roots::add)
        }
        if (roots.isEmpty()) return emptyMap()

        // ES-DE keeps exactly one gamelist.xml per system: <root>/<system>/gamelist.xml (and some
        // setups put one at <root>/gamelist.xml). Look those up directly — a handful of stat calls
        // per root — instead of walking the whole (potentially enormous) ROM tree to find them.
        val out = HashMap<String, String>()
        roots.flatMap(::gamelistFilesIn).distinctBy { it.absolutePath }
            .forEach { parseGamelistDescriptions(it, out) }
        return out
    }

    /** gamelist.xml files directly under [root] and each of its immediate sub-folders. */
    private fun gamelistFilesIn(root: File): List<File> {
        val found = ArrayList<File>()
        File(root, "gamelist.xml").takeIf(File::isFile)?.let(found::add)
        root.listFiles()?.forEach { child ->
            if (child.isDirectory) File(child, "gamelist.xml").takeIf(File::isFile)?.let(found::add)
        }
        return found
    }

    /** Read `<game><path>…</path><desc>…</desc></game>` entries into [out], keyed by rom base name. */
    private fun parseGamelistDescriptions(file: File, out: HashMap<String, String>) {
        runCatching {
            file.inputStream().use { stream ->
                val parser = Xml.newPullParser().apply {
                    setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                    setInput(stream, null)
                }
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "game") {
                        var path: String? = null
                        var desc: String? = null
                        var e = parser.next()
                        while (!(e == XmlPullParser.END_TAG && parser.name == "game")) {
                            if (e == XmlPullParser.START_TAG) {
                                when (parser.name) {
                                    "path" -> path = parser.nextText().trim()
                                    "desc" -> desc = parser.nextText().trim()
                                    else   -> { /* skip other fields */ }
                                }
                            }
                            e = parser.next()
                        }
                        val key = path?.let { File(it).nameWithoutExtension }
                        if (!key.isNullOrBlank() && !desc.isNullOrBlank()) out.putIfAbsent(key, desc)
                    }
                    event = parser.next()
                }
            }
        }
    }

    companion object {
        /**
         * Folders under [mediaFolderPath] that hold ES-DE media, best first; empty if inaccessible.
         * Both a `downloaded_media` inside the picked folder and the picked folder itself count: a
         * library can end up with one `downloaded_media` inside another, with different systems in each.
         */
        internal fun mediaRoots(mediaFolderPath: String): List<File> {
            if (mediaFolderPath.isBlank()) return emptyList()
            val picked = File(mediaFolderPath)
            return listOf(File(picked, "downloaded_media"), picked).filter { it.isDirectory }
        }

        /** One index over [roots]; where two hold the same file, the earlier one wins. */
        internal fun buildIndex(roots: List<File>): MediaIndex =
            MediaIndex().apply { roots.asReversed().forEach { putAll(buildIndex(it)) } }

        /**
         * Build the (platformDir, typeDir, name) → path index once for the whole folder, avoiding
         * per-game filesystem traversal (O(files) once vs O(games*files)).
         */
        internal fun buildIndex(root: File): MediaIndex {
            val index = MediaIndex()
            root.listFiles()?.forEach { platformDir ->
                if (!platformDir.isDirectory) return@forEach
                val pKey = platformDir.name.lowercase()
                platformDir.listFiles()?.forEach { typeDir ->
                    if (!typeDir.isDirectory) return@forEach
                    val tKey = typeDir.name.lowercase()
                    indexFiles(typeDir, SUBFOLDER_LEVELS) { file ->
                        index.putIfAbsent(Triple(pKey, tKey, file.nameWithoutExtension), file.absolutePath)
                    }
                }
            }
            return index
        }

        /**
         * Calls [add] for the files in [dir], then for those in its folders. ES-DE copies the folders
         * of the games: `covers/Halo.png` can sit next to a folder `covers/Halo` with another
         * `Halo.png` in it. The folder is no picture, and the one on top is the better match.
         */
        private fun indexFiles(dir: File, levels: Int, add: (File) -> Unit) {
            // Asking the SD card about every file is slow, so the extension answers for most of them.
            val (folders, files) = dir.listFiles().orEmpty().sortedBy { it.name }
                .partition { it.extension.lowercase() !in MEDIA_EXTENSIONS && it.isDirectory }
            files.forEach(add)
            if (levels > 0) folders.forEach { indexFiles(it, levels - 1, add) }
        }

        private const val SUBFOLDER_LEVELS = 3
        private val MEDIA_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "mp4", "mkv", "avi", "webm")

        /**
         * ES-DE folders to search for [game], best first. ES-DE stores a system's media under the
         * same name as its ROM folder (`ROMs/n3ds/x.3ds` → `downloaded_media/n3ds/`), so the folders
         * the ROM actually sits in come first — that covers ES-DE names eOr has never heard of
         * (`n3ds`, `famicom`, `megadrivejp`, custom systems…). Up to three levels, for games kept
         * in their own sub-folder. [platformDirs] (catalog / built-in names) follow as a fallback.
         */
        internal fun candidateDirs(game: Game, platformDirs: List<String>): List<String> {
            val fromPath = generateSequence(File(game.romPath).parentFile) { it.parentFile }
                .take(3)
                .map { it.name.lowercase() }
                .filter { it.isNotBlank() }
                .toList()
            return (fromPath + platformDirs.map { it.lowercase() }).distinct()
        }

        // Box art, best first. ES-DE's 2D front cover is `covers` (`box2dfront` in older layouts);
        // `3dboxes` is ScreenScraper's 3D box render — used when there's no 2D cover, or first when
        // the user prefers 3D boxes.
        private val BOX_2D = listOf("covers", "box2dfront")
        private val BOX_3D = listOf("3dboxes")

        internal fun resolveEsdeMedia(
            game: Game,
            platformDirs: List<String>,
            index: MediaIndex,
            prefer3dBoxes: Boolean
        ): ResolvedEsdeMedia {
            val dirs = candidateDirs(game, platformDirs)
            val nameKey = game.romFilename.substringBeforeLast(".")
            fun find(vararg types: String): String? {
                for (dir in dirs) for (type in types) index[Triple(dir, type, nameKey)]?.let { return it }
                return null
            }
            val boxOrder = if (prefer3dBoxes) BOX_3D + BOX_2D else BOX_2D + BOX_3D
            return ResolvedEsdeMedia(
                boxArt     = find(*boxOrder.toTypedArray()),
                screenshot = find("screenshots", "titlescreens"),
                video      = find("videos"),
                background = find("fanart", "backgrounds"),
                // ES-DE stores the wheel/logo art in `marquees` (plural). Older ES-DE builds and
                // other frontends use `marquee`/`wheel`/`logos`, so try those too.
                wheelLogo  = find("marquees", "marquee", "wheel", "logos"),
                // ES-DE composites live in `miximages`.
                miximage   = find("miximages", "miximage")
            )
        }
    }
}
