package com.gamelaunch.frontend.data.scrape

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.gamelaunch.frontend.data.sync.RunConditions
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.domain.usecase.BatchScrapeState
import com.gamelaunch.frontend.domain.usecase.BatchScrapeUseCase
import com.gamelaunch.frontend.domain.usecase.ScrapeCheckpoint
import com.gamelaunch.frontend.domain.usecase.ScrapeOutcome
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

enum class ScrapePhase {
    /** Another scrape is running; this one is next in line. */
    QUEUED,
    RUNNING,
    /** No internet connection. Goes on by itself. */
    OFFLINE,
    DONE,
    STOPPED,
    FAILED;

    val isOver: Boolean get() = this == DONE || this == STOPPED || this == FAILED
}

data class ArtworkScrapeState(
    val phase: ScrapePhase = ScrapePhase.QUEUED,
    /** Null until the list of games is ready. */
    val batch: BatchScrapeState? = null,
)

/** One scrape the user asked for, from waiting in line until it's over. */
class ArtworkScrape internal constructor(
    val request: ArtworkScrapeRequest,
    /** False when whoever started it tells the user about the result. */
    @Volatile internal var announce: Boolean,
) {
    private val _state = MutableStateFlow(ArtworkScrapeState())
    val state: StateFlow<ArtworkScrapeState> = _state

    /** Once a scrape is over it stays that way, also when a last download trickles in after a stop. */
    internal fun update(change: (ArtworkScrapeState) -> ArtworkScrapeState) =
        _state.update { if (it.phase.isOver) it else change(it) }
}

/**
 * Runs artwork scrapes for as long as eOr's process lives, whichever screen is open. Only one runs
 * at a time and the others wait. [ArtworkScrapeService] keeps the process alive while the user is
 * in a game, and [ScrapeJournal] lets [resume] go on if Android closed eOr anyway.
 */
@Singleton
class ArtworkScrapeManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val batchScrape: BatchScrapeUseCase,
    private val settingsRepository: SettingsRepository,
    private val conditions: RunConditions,
    private val journal: ScrapeJournal,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()

    // The running scrape stays at the front until it's over. All four are guarded by [lock].
    private val queue = ArrayDeque<ArtworkScrape>()
    private var restored = false
    private var worker: Job? = null
    private var currentJob: Job? = null

    private val _current = MutableStateFlow<ArtworkScrape?>(null)
    /** The scrape that's running now, or null. */
    val current: StateFlow<ArtworkScrape?> = _current

    /** The scrape whose progress is on screen. The user sees it finish, so it needs no notification. */
    @Volatile var watched: ArtworkScrape? = null

    /** Starts this scrape, or lines it up behind the running one. Asking twice gives the same scrape. */
    fun start(request: ArtworkScrapeRequest, announce: Boolean = true): ArtworkScrape {
        val scrape = synchronized(lock) {
            restore()
            val known = queue.find { it.request == request }?.also { it.announce = announce }
            known ?: ArtworkScrape(request, announce).also { queue.add(it); save() }
        }
        work()
        return scrape
    }

    /** Goes on with what was unfinished when eOr's process ended. */
    fun resume() {
        synchronized(lock) { restore() }
        work()
    }

    /** Stops one scrape. Artwork that already arrived is kept. */
    fun stop(scrape: ArtworkScrape) = synchronized(lock) {
        scrape.update { it.copy(phase = ScrapePhase.STOPPED) }
        if (!queue.remove(scrape)) return@synchronized
        save()
        if (scrape === _current.value) {
            currentJob?.cancel()
            journal.clearFinishedGames()
            if (queue.isEmpty()) _current.value = null
        }
    }

    fun stopAll() = synchronized(lock) { queue.toList().forEach(::stop) }

    private fun restore() {
        if (restored) return
        restored = true
        journal.requests().distinct().forEach { queue.add(ArtworkScrape(it, announce = true)) }
        if (queue.isEmpty()) journal.clearFinishedGames()
    }

    private fun save() = journal.saveRequests(queue.map { it.request })

    private fun work() {
        synchronized(lock) {
            if (queue.isEmpty()) return
            if (worker == null) {
                _current.value = queue.first()
                worker = scope.launch { runQueue() }
            }
        }
        ArtworkScrapeService.start(context)
    }

    private suspend fun runQueue() {
        while (true) {
            val (scrape, job) = synchronized(lock) {
                val next = queue.firstOrNull()
                _current.value = next
                if (next == null) {
                    worker = null
                    return
                }
                val job = scope.launch(start = CoroutineStart.LAZY) { run(next) }
                currentJob = job
                next to job
            }
            job.join()
            synchronized(lock) {
                journal.clearFinishedGames()
                if (queue.remove(scrape)) save()
            }
            if (scrape.announce && watched !== scrape) ArtworkScrapeNotifications.postResult(context, scrape)
        }
    }

    private suspend fun run(scrape: ArtworkScrape) {
        try {
            scrape.update { it.copy(phase = ScrapePhase.RUNNING) }
            // Without a ScreenScraper account the free sources are used.
            val config = settingsRepository.scraperConfig.first()
            val request = scrape.request
            batchScrape(config, request.platformId, request.replace, Checkpoint(scrape)).collect { batch ->
                scrape.update { it.copy(batch = batch) }
            }
            scrape.update { it.copy(phase = ScrapePhase.DONE) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.e(TAG, "Artwork scrape failed", e)
            scrape.update { it.copy(phase = ScrapePhase.FAILED) }
        }
    }

    private inner class Checkpoint(private val scrape: ArtworkScrape) : ScrapeCheckpoint {
        override val finished = journal.finishedGames()
        private var asleepMs = timeAsleep()

        override suspend fun awaitReady(): Boolean {
            val offline = !conditions.isOnline()
            if (offline) {
                scrape.update { it.copy(phase = ScrapePhase.OFFLINE) }
                conditions.changes().first { conditions.isOnline() }
                scrape.update { it.copy(phase = ScrapePhase.RUNNING) }
            }
            val slept = timeAsleep() - asleepMs > SLEEP_MS
            asleepMs = timeAsleep()
            return offline || slept
        }

        override fun onGameFinished(gameId: Long, outcome: ScrapeOutcome) = journal.addFinishedGame(gameId, outcome)

        /** Only one of these clocks runs while the device sleeps. */
        private fun timeAsleep() = SystemClock.elapsedRealtime() - SystemClock.uptimeMillis()
    }

    private companion object {
        const val TAG = "ArtworkScrape"
        const val SLEEP_MS = 1000L
    }
}
