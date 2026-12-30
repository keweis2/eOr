package com.gamelaunch.frontend.domain.usecase

import android.database.sqlite.SQLiteFullException
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.ScraperConfig
import com.gamelaunch.frontend.domain.model.boxArtIsGameIcon
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.MediaRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

data class BatchScrapeState(
    val total: Int,
    val completed: Int,
    val succeeded: Int,
    val notFound: Int,
    val errors: Int,
    val currentGameTitle: String = "",
    val isFinished: Boolean = false,
    val storageFull: Boolean = false,
    val results: List<ScrapeResult> = emptyList()
)

/** True when a throwable (or any of its causes) is an out-of-disk-space error. */
private fun Throwable.isOutOfSpace(): Boolean {
    var t: Throwable? = this
    while (t != null) {
        if (t is SQLiteFullException) return true
        if (t is IOException && (t.message?.contains("ENOSPC", true) == true ||
                                 t.message?.contains("No space left", true) == true)) return true
        t = t.cause
    }
    return false
}

class BatchScrapeUseCase @Inject constructor(
    private val gameRepository: GameRepository,
    private val scrapeGameUseCase: ScrapeGameUseCase,
    private val importEsdeMediaUseCase: ImportEsdeMediaUseCase,
    private val settingsRepository: SettingsRepository,
    private val mediaRepository: MediaRepository
) {
    /** Games still missing enabled artwork/metadata, optionally scoped to one [platformId]. */
    private suspend fun candidates(config: ScraperConfig, platformId: String?): List<Game> {
        val all = gameRepository.getGamesNeedingScrape(
            needMeta  = config.scrapeMetadata,
            needBox   = config.scrapeBoxArt,
            needShot  = config.scrapeScreenshots,
            needWheel = config.scrapeWheelLogos,
            needVideo = config.scrapeVideos
        )
        val icons = if (config.scrapeBoxArt) gamesShowingOnlyAnIcon() else emptyList()
        return (all + icons)
            .filter { platformId == null || it.platformId == platformId }
            .distinctBy { it.id }
            .sortedBy { it.title }
    }

    /** 3DS games whose cover is still the small icon from the game file, see [boxArtIsGameIcon]. */
    private suspend fun gamesShowingOnlyAnIcon(): List<Game> {
        val games = gameRepository.getGamesByPlatform("3ds").first().ifEmpty { return emptyList() }
        val media = mediaRepository.observeAllMedia().first()
        return withContext(Dispatchers.IO) { games.filter { media[it.id]?.boxArtIsGameIcon == true } }
    }

    /**
     * @param platformId when non-null, only that system's games are scraped (the game grid's
     *   Select-menu "Scrape artwork" action); null scrapes the whole library.
     * @param replace also looks up games that already have artwork, and swaps in what it finds.
     */
    operator fun invoke(
        config: ScraperConfig,
        platformId: String? = null,
        replace: Boolean = false
    ): Flow<BatchScrapeState> = flow {
        // Drop paths to media files that were deleted, so those games count as missing again (and
        // can be refilled from the ES-DE folder below before anything is downloaded).
        importEsdeMediaUseCase.pruneMissingFiles()

        // Only scrape games missing something the user has enabled — fully-complete games are
        // skipped so re-running the scrape doesn't re-fetch everything.
        suspend fun gamesToScrape(): List<Game> = when {
            !replace -> candidates(config, platformId)
            platformId == null -> gameRepository.getAllGames().first()
            else -> gameRepository.getGamesByPlatform(platformId).first()
        }
        var games = gamesToScrape()

        // Before hitting the network, satisfy artwork that already exists in the user's ES-DE media
        // library (either configured folder). Anything ES-DE fills in is then dropped from the scrape
        // list, so a game that already has art on the ES-DE filesystem is never needlessly re-scraped.
        if (games.isNotEmpty()) {
            val esdeFolders = listOf(
                settingsRepository.mediaFolderPath.first(),
                settingsRepository.mediaStoragePath.first()
            ).filter { it.isNotBlank() }.distinct()
            var importedAny = false
            for (folder in esdeFolders) {
                if (importEsdeMediaUseCase.importForGames(folder, games).isNotEmpty()) importedAny = true
            }
            if (importedAny) games = gamesToScrape()
        }

        val total = games.size
        val results = mutableListOf<ScrapeResult>()
        var succeeded = 0
        var notFound = 0
        var errors = 0

        if (total == 0) {
            emit(BatchScrapeState(0, 0, 0, 0, 0, isFinished = true))
            return@flow
        }

        games.forEachIndexed { index, game ->
            emit(BatchScrapeState(total, index, succeeded, notFound, errors, game.title, results = results.toList()))

            val result = try {
                scrapeGameUseCase(game, config, replace)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Out of disk space: every remaining write will fail too, so stop now and tell
                // the user instead of crashing the app.
                if (e.isOutOfSpace()) {
                    emit(BatchScrapeState(total, index, succeeded, notFound, errors,
                        isFinished = true, storageFull = true, results = results.toList()))
                    return@flow
                }
                ScrapeResult.Error(game.id, e)
            }
            results.add(result)

            when (result) {
                is ScrapeResult.Success -> succeeded++
                is ScrapeResult.NotFound -> notFound++
                is ScrapeResult.RateLimited -> {
                    errors++
                    delay(5000) // back off extra on 429
                }
                is ScrapeResult.Error -> errors++
            }
        }

        emit(BatchScrapeState(total, total, succeeded, notFound, errors, isFinished = true, results = results.toList()))
    }
}
