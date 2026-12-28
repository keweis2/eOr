package com.gamelaunch.frontend.domain.usecase

import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.util.StorageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import javax.inject.Inject

/**
 * Adds PC games to the "steam" platform from a folder the user points
 * [SettingsRepository.steamLibraryPath] at. Two folder shapes are understood:
 *
 *  1. **An export folder (preferred):** GameNative's "Export for ES-DE" or DroidDeck's "Frontend
 *     files". Both write one small file per installed game, named `<title>.<ext>` where the extension
 *     is the store (`.steam`, `.epic`, `.gog`, …) and the file's text is the app's numeric id for the
 *     game. This lives on shared storage and is exactly what an ES-DE-style frontend is meant to consume — filename → title,
 *     contents → app id, extension → source.
 *  2. **A raw Steam `steamapps` tree / Steam install root.** Falls back to parsing
 *     `appmanifest_<appid>.acf` manifests (all treated as the STEAM source).
 *
 * Games are stored with romPath "steam:<SOURCE>:<appid>" (SOURCE omitted ⇒ STEAM);
 * [com.gamelaunch.frontend.launcher.EmulatorLauncher] boots them by handing the id + source to the
 * configured frontend (GameNative and DroidDeck launch directly; others open the app).
 *
 * Note: a frontend that keeps its library in private app storage and has no export directory set
 * exposes nothing eOr can read — an export dir on shared storage (or a steamapps tree on a
 * mounted drive) is what makes this find anything.
 */
class ScanSteamLibraryUseCase @Inject constructor(
    private val gameRepository: GameRepository,
    private val settingsRepository: SettingsRepository
) {
    operator fun invoke(): Flow<ScanProgress> = flow {
        val rawPath = settingsRepository.steamLibraryPath.first()
        if (rawPath.isBlank()) {
            emit(ScanProgress(0, 0, "No Steam library folder set"))
            return@flow
        }
        val root = File(StorageUtils.resolveStoredPath(rawPath))

        // Prefer export files; only fall back to raw steamapps manifests if none exist.
        val entries = findExportEntries(root).ifEmpty { findManifestEntries(root) }

        emit(ScanProgress(0, entries.size, "Scanning Steam library…"))

        var added = 0
        entries.forEachIndexed { index, entry ->
            emit(ScanProgress(index, entries.size, entry.title, added))
            if (entry.appId in IGNORED_APP_IDS || entry.looksLikeRuntime()) return@forEachIndexed
            // "steam:<appid>" for the default STEAM source keeps the path short; other stores carry
            // their source so the launcher can pass the right game_source.
            val romPath =
                if (entry.source == SOURCE_STEAM) "steam:${entry.appId}"
                else "steam:${entry.source}:${entry.appId}"
            val game = Game(
                title       = entry.title,
                romPath     = romPath,
                romFilename = entry.installDir.ifBlank { entry.title },
                platformId  = "steam"
            )
            // insertGame ignores rows that clash on the unique romPath (returns <= 0), so a rescan
            // only counts genuinely new games — mirrors ScanAndroidGamesUseCase.
            if (gameRepository.insertGame(game) > 0) added++
        }

        emit(ScanProgress(entries.size, entries.size, added = added))
    }.flowOn(Dispatchers.IO)

    // ── Export files (GameNative, DroidDeck) ───────────────────────────────────────────────────────

    /** Reads `<title>.<store-ext>` export files (title = filename, app id = contents). */
    private fun findExportEntries(root: File): List<SteamApp> {
        if (!root.isDirectory) return emptyList()
        // Look in the folder itself and one level down (users may pick a parent of the export dir).
        val files = root.walkTopDown().maxDepth(2)
            .filter { it.isFile && EXPORT_EXTENSIONS.containsKey(it.extension.lowercase()) }
        return files.mapNotNull { file ->
            val source = EXPORT_EXTENSIONS[file.extension.lowercase()] ?: return@mapNotNull null
            val appId = runCatching { file.readText().trim() }.getOrNull()?.let(::gameId)
                ?: return@mapNotNull null
            // DroidDeck adds " (<id>)" when two games share a name.
            val title = file.nameWithoutExtension.removeSuffix(" ($appId)").trim()
            SteamApp(appId, title, installDir = "", source = source)
        }.distinctBy { it.source to it.appId }.toList()
    }

    /** GameNative ids are Ints; DroidDeck's ids for other stores and added games are unsigned 64-bit. */
    private fun gameId(text: String): String? =
        text.toIntOrNull()?.toString() ?: text.toULongOrNull()?.toString()

    // ── Raw steamapps `appmanifest_*.acf` fallback ────────────────────────────────────────────────

    private fun findManifestEntries(root: File): List<SteamApp> =
        findAppManifests(root).mapNotNull { parseManifest(it) }.distinctBy { it.appId }

    private fun findAppManifests(root: File): List<File> {
        if (!root.isDirectory) return emptyList()
        val direct = (root.listAcf() + File(root, "steamapps").listAcf()).distinctBy { it.absolutePath }
        if (direct.isNotEmpty()) return direct
        return root.walkTopDown()
            .maxDepth(6)
            .filter { it.isFile && it.name.startsWith("appmanifest_") && it.extension == "acf" }
            .toList()
    }

    private fun File.listAcf(): List<File> =
        if (isDirectory) {
            listFiles { f -> f.isFile && f.name.startsWith("appmanifest_") && f.extension == "acf" }
                ?.toList() ?: emptyList()
        } else emptyList()

    private fun parseManifest(acf: File): SteamApp? {
        val text = runCatching { acf.readText() }.getOrNull() ?: return null
        val appId = KEY_APPID.find(text)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val name = KEY_NAME.find(text)?.groupValues?.get(1)?.trim().orEmpty()
        val installDir = KEY_INSTALLDIR.find(text)?.groupValues?.get(1)?.trim().orEmpty()
        if (name.isBlank()) return null
        return SteamApp(appId.toString(), name, installDir, SOURCE_STEAM)
    }

    private data class SteamApp(
        val appId: String,
        val title: String,
        val installDir: String,
        val source: String
    ) {
        fun looksLikeRuntime(): Boolean =
            RUNTIME_NAME_PREFIXES.any { title.startsWith(it, ignoreCase = true) }
    }

    private companion object {
        const val SOURCE_STEAM = "STEAM"
        // Export extension → game_source name the launching app expects (GameNative's GameSource,
        // DroidDeck's Store).
        val EXPORT_EXTENSIONS = mapOf(
            "steam" to "STEAM",
            "epic" to "EPIC",
            "gog" to "GOG",
            "amazon" to "AMAZON",
            "pcgame" to "CUSTOM_GAME",
            // DroidDeck only
            "xbox" to "XBOX",
            "ubisoft" to "UBISOFT",
            "ea" to "EA",
            "rockstar" to "ROCKSTAR",
            "battlenet" to "BATTLENET",
            "itch" to "ITCH",
            "gamejolt" to "GAMEJOLT",
            "humble" to "HUMBLE"
        )
        // Steamworks Common Redistributables — GameNative writes this alongside real games.
        val IGNORED_APP_IDS = setOf("228980")
        val RUNTIME_NAME_PREFIXES = listOf(
            "Steamworks Common", "Steam Linux Runtime", "Proton"
        )
        // ACF is Valve's VDF: `"key"\t\t"value"`. Whitespace between key and value varies.
        val KEY_APPID = Regex("\"appid\"\\s+\"(\\d+)\"", RegexOption.IGNORE_CASE)
        val KEY_NAME = Regex("\"name\"\\s+\"([^\"]*)\"", RegexOption.IGNORE_CASE)
        val KEY_INSTALLDIR = Regex("\"installdir\"\\s+\"([^\"]*)\"", RegexOption.IGNORE_CASE)
    }
}
