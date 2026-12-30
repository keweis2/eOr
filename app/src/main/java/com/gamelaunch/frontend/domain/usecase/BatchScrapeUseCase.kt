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
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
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
    /** The latest results, newest last. */
    val results: List<ScrapeResult> = emptyList()
)

enum class ScrapeOutcome { FOUND, NOT_FOUND, ERROR }

/** Lets a long scrape wait for a connection, and go on later where it stopped. */
interface ScrapeCheckpoint {
    /** Games an earlier, interrupted run of the same scrape is done with. */
    val finished: Map<Long, ScrapeOutcome>

    /**
     * Returns when there is a connection. True if there was none, or the device slept, since the
     * last call: games that just ended without a result may only have failed because of that.
     */
    suspend fun awaitReady(): Boolean

    fun onGameFinished(gameId: Long, outcome: ScrapeOutcome)

    object None : ScrapeCheckpoint {
        override val finished = emptyMap<Long, ScrapeOutcome>()
        override suspend fun awaitReady() = false
        override fun onGameFinished(gameId: Long, outcome: ScrapeOutcome) = Unit
    }
}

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
        replace: Boolean = false,
        checkpoint: ScrapeCheckpoint = ScrapeCheckpoint.None
    ): Flow<BatchScrapeState> = flow {
        // Drop paths to media files that were deleted, so those games count as missing again (and
        // can be refilled from the ES-DE folder below before anything is downloaded).
        importEsdeMediaUseCase.pruneMissingFiles()

        // Only scrape games missing something the user has enabled — fully-complete games are
        // skipped so re-running the scrape doesn't re-fetch everything.
        val finished = checkpoint.finished
        suspend fun gamesToScrape(): List<Game> = when {
            !replace -> candidates(config, platformId)
            platformId == null -> gameRepository.getAllGames().first()
            else -> gameRepository.getGamesByPlatform(platformId).first()
        }.filter { it.id !in finished }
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

        val total = finished.size + games.size
        val results = ArrayDeque<ScrapeResult>()
        val counts = finished.values.groupingBy { it }.eachCount().toMutableMap()
        fun state(completed: Int, title: String = "", isFinished: Boolean = false, storageFull: Boolean = false) =
            BatchScrapeState(
                total, completed,
                succeeded = counts[ScrapeOutcome.FOUND] ?: 0,
                notFound = counts[ScrapeOutcome.NOT_FOUND] ?: 0,
                errors = counts[ScrapeOutcome.ERROR] ?: 0,
                title, isFinished, storageFull, results.toList()
            )

        val pending = ArrayDeque(games)
        // The latest games without a result, with the time they ended.
        val unsure = ArrayDeque<UnsureGame>()
        val attempts = HashMap<Long, Int>()

        while (pending.isNotEmpty() || unsure.isNotEmpty()) {
            if (checkpoint.awaitReady()) {
                unsure.asReversed().forEach { (game, result, outcome) ->
                    pending.addFirst(game)
                    results.remove(result)
                    counts[outcome] = (counts[outcome] ?: 1) - 1
                }
                unsure.clear()
            }
            val queued = pending.removeFirstOrNull() ?: break
            val completed = total - pending.size - 1
            // The list can be hours old by now: use the game as it is, and skip it if it's gone.
            val game = gameRepository.getGameById(queued.id) ?: continue
            emit(state(completed, game.title))

            val result = try {
                scrapeGameUseCase(game, config, replace)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Out of disk space: every remaining write will fail too, so stop now and tell
                // the user instead of crashing the app.
                if (e.isOutOfSpace()) {
                    emit(state(completed, isFinished = true, storageFull = true))
                    return@flow
                }
                ScrapeResult.Error(game.id, e)
            }
            // Some sources swallow a cancellation. Don't count that game as looked up.
            currentCoroutineContext().ensureActive()

            results.add(result)
            if (results.size > KEPT_RESULTS) results.removeFirst()
            val outcome = when (result) {
                is ScrapeResult.Success -> ScrapeOutcome.FOUND
                is ScrapeResult.NotFound -> ScrapeOutcome.NOT_FOUND
                is ScrapeResult.RateLimited, is ScrapeResult.Error -> ScrapeOutcome.ERROR
            }
            counts[outcome] = (counts[outcome] ?: 0) + 1
            checkpoint.onGameFinished(queued.id, outcome)

            // Lookups fail at once without a connection, a moment before Android reports it lost.
            val now = System.nanoTime()
            while (unsure.isNotEmpty() && now - unsure.first().endedAt > UNSURE_NS) unsure.removeFirst()
            val attempt = (attempts[queued.id] ?: 0) + 1
            attempts[queued.id] = attempt
            if (outcome != ScrapeOutcome.FOUND && attempt < MAX_ATTEMPTS) unsure.add(UnsureGame(queued, result, outcome, now))
            if (result is ScrapeResult.RateLimited) delay(5000) // back off extra on 429
        }

        emit(state(total, isFinished = true))
    }

    private data class UnsureGame(val game: Game, val result: ScrapeResult, val outcome: ScrapeOutcome, val endedAt: Long)

    private companion object {
        /** Lookups of one game when the connection keeps dropping. */
        const val MAX_ATTEMPTS = 3
        const val UNSURE_NS = 3_000_000_000L
        const val KEPT_RESULTS = 50
    }
}
