package com.gamelaunch.frontend

import android.app.Application
import com.gamelaunch.frontend.data.scrape.ArtworkScrape
import com.gamelaunch.frontend.data.scrape.ArtworkScrapeManager
import com.gamelaunch.frontend.data.scrape.ArtworkScrapeNotifications
import com.gamelaunch.frontend.data.scrape.ArtworkScrapeRequest
import com.gamelaunch.frontend.data.scrape.ArtworkScrapeState
import com.gamelaunch.frontend.data.scrape.ScrapeJournal
import com.gamelaunch.frontend.data.scrape.ScrapePhase
import com.gamelaunch.frontend.data.sync.RunConditions
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.ScraperConfig
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.MediaRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.domain.usecase.BatchScrapeState
import com.gamelaunch.frontend.domain.usecase.BatchScrapeUseCase
import com.gamelaunch.frontend.domain.usecase.ScrapeGameUseCase
import com.gamelaunch.frontend.domain.usecase.ScrapeOutcome
import com.gamelaunch.frontend.domain.usecase.ScrapeResult
import com.gamelaunch.frontend.ui.screen.home.ArtworkProgress
import com.gamelaunch.frontend.ui.screen.home.toProgress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.io.File
import java.util.Collections

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class BackgroundScrapeTest {
    @get:Rule val temp = TemporaryFolder()

    private val games: GameRepository = mock()
    private val media: MediaRepository = mock()
    private val scrapeGame: ScrapeGameUseCase = mock()
    private val settings: SettingsRepository = mock {
        on { mediaFolderPath } doReturn flowOf("")
        on { mediaStoragePath } doReturn flowOf("")
        on { scraperConfig } doReturn flowOf(ScraperConfig(ssid = "", sspassword = ""))
    }
    @Volatile private var online = true
    private val networkChanges = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }
    private val conditions: RunConditions = mock {
        on { isOnline() }.thenAnswer { online }
        on { changes() } doReturn networkChanges
    }

    private val lookedUp: MutableList<Long> = Collections.synchronizedList(mutableListOf())
    /** What looking up a game does; tests replace it. */
    @Volatile private var lookup: suspend (Game) -> ScrapeResult = { ScrapeResult.Success(it.id, it.title) }

    private lateinit var folder: File

    @Before fun setUp() = runBlocking {
        folder = temp.newFolder()
        whenever(media.observeAllMedia()).thenReturn(flowOf(emptyMap()))
        whenever(games.getGamesNeedingScrape(any(), any(), any(), any(), any())).thenReturn(emptyList())
        whenever(games.getGamesByPlatform(any(), any())).thenReturn(flowOf(emptyList()))
        library("nes", 1, 2, 3)
        library("snes", 11)
        whenever(scrapeGame.invoke(any(), any(), any())).thenAnswer { call ->
            val game = call.getArgument<Game>(0)
            lookedUp += game.id
            runBlocking { lookup(game) }
        }
        Unit
    }

    private suspend fun library(platform: String, vararg ids: Long) {
        val list = ids.map { Game(id = it, title = "Game $it", romPath = "/r/$it", romFilename = "$it.rom", platformId = platform) }
        whenever(games.getGamesByPlatform(eq(platform), any())).thenReturn(flowOf(list))
        list.forEach { whenever(games.getGameById(it.id)).thenReturn(it) }
    }

    /** A new manager on the same folder is what a restarted eOr has. */
    private fun manager() = ArtworkScrapeManager(
        RuntimeEnvironment.getApplication(), BatchScrapeUseCase(games, scrapeGame, mock(), settings, media),
        settings, conditions, ScrapeJournal(folder),
    )

    private val nes = ArtworkScrapeRequest("nes", replace = true)
    private val snes = ArtworkScrapeRequest("snes", replace = true)

    private suspend fun ArtworkScrape.reach(phase: ScrapePhase) =
        withTimeout(10_000) { state.first { it.phase == phase } }

    @Test fun `runs to the end and leaves nothing behind`() = runBlocking {
        val manager = manager()
        val batch = manager.start(nes).reach(ScrapePhase.DONE).batch!!
        withTimeout(10_000) { manager.current.first { it == null } }

        assertEquals(listOf(1L, 2L, 3L), lookedUp)
        assertEquals(3, batch.succeeded)
        assertEquals(emptyList<ArtworkScrapeRequest>(), ScrapeJournal(folder).requests())
        assertEquals(emptyMap<Long, ScrapeOutcome>(), ScrapeJournal(folder).finishedGames())
    }

    @Test fun `a second scrape waits and asking twice gives the same one`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        lookup = { gate.await(); ScrapeResult.Success(it.id, it.title) }
        val manager = manager()
        val first = manager.start(nes)
        first.reach(ScrapePhase.RUNNING)
        val second = manager.start(snes)

        assertSame(first, manager.start(nes))
        assertSame(first, manager.current.value)
        assertEquals(ScrapePhase.QUEUED, second.state.value.phase)

        gate.complete(Unit)
        second.reach(ScrapePhase.DONE)
        assertEquals(listOf(1L, 2L, 3L, 11L), lookedUp)
    }

    @Test fun `stopping one lets the next start, and it can be started again`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        lookup = { if (it.id == 1L) gate.await(); ScrapeResult.Success(it.id, it.title) }
        val manager = manager()
        val first = manager.start(nes)
        withTimeout(10_000) { while (lookedUp.isEmpty()) kotlinx.coroutines.delay(5) }
        val second = manager.start(snes)
        manager.stop(first)
        gate.complete(Unit)

        second.reach(ScrapePhase.DONE)
        assertEquals(ScrapePhase.STOPPED, first.state.value.phase)
        assertEquals(listOf(1L, 11L), lookedUp)

        val again = manager.start(nes)
        assertNotSame(first, again)
        again.reach(ScrapePhase.DONE)
        assertEquals(listOf(1L, 11L, 1L, 2L, 3L), lookedUp)
    }

    @Test fun `goes on where it stopped after eOr was closed`() = runBlocking {
        ScrapeJournal(folder).apply {
            saveRequests(listOf(nes, ArtworkScrapeRequest()))
            addFinishedGame(1, ScrapeOutcome.FOUND)
            addFinishedGame(2, ScrapeOutcome.NOT_FOUND)
        }
        val manager = manager()
        manager.resume()
        val resumed = manager.current.value!!
        val batch = resumed.reach(ScrapePhase.DONE).batch!!

        assertEquals(nes, resumed.request)
        assertEquals(listOf(3L), lookedUp)
        assertEquals(listOf(3, 2, 1), listOf(batch.total, batch.succeeded, batch.notFound))
        withTimeout(10_000) { manager.current.first { it == null } }
        assertEquals(emptyList<ArtworkScrapeRequest>(), ScrapeJournal(folder).requests())
    }

    @Test fun `without a connection it waits, and looks up the interrupted game again`() = runBlocking {
        lookup = {
            if (it.id == 2L && lookedUp.count { id -> id == 2L } == 1) {
                online = false
                ScrapeResult.NotFound(it.id, it.romFilename)
            } else ScrapeResult.Success(it.id, it.title)
        }
        val scrape = manager().start(nes)
        scrape.reach(ScrapePhase.OFFLINE)
        assertEquals(listOf(1L, 2L), lookedUp)

        online = true
        networkChanges.emit(Unit)
        val batch = scrape.reach(ScrapePhase.DONE).batch!!
        assertEquals(listOf(1L, 2L, 2L, 3L), lookedUp)
        assertEquals(listOf(3, 0), listOf(batch.succeeded, batch.notFound))
    }

    @Test fun `games that failed just before the loss was noticed are looked up again`() = runBlocking {
        var broken = true
        lookup = {
            if (it.id == 3L && broken) online = false
            if (it.id != 1L && broken) ScrapeResult.NotFound(it.id, it.romFilename) else ScrapeResult.Success(it.id, it.title)
        }
        val scrape = manager().start(nes)
        scrape.reach(ScrapePhase.OFFLINE)
        broken = false
        online = true
        networkChanges.emit(Unit)
        val batch = scrape.reach(ScrapePhase.DONE).batch!!
        assertEquals(listOf(1L, 2L, 3L, 2L, 3L), lookedUp)
        assertEquals(listOf(3, 3, 0), listOf(batch.total, batch.succeeded, batch.notFound))
        assertEquals(3, batch.results.size)
    }

    @Test fun `a game removed during the scrape is skipped`() = runBlocking {
        whenever(games.getGameById(2)).thenReturn(null)
        manager().start(nes).reach(ScrapePhase.DONE)
        assertEquals(listOf(1L, 3L), lookedUp)
    }

    @Test fun `the journal ignores lines it cannot read`() {
        File(folder, "queue").writeText("nes\treplace\nbroken\n\tmissing")
        File(folder, "done").writeText("5\tFOUND\nx\tFOUND\n6\tFOU")
        val journal = ScrapeJournal(folder)
        assertEquals(listOf(nes, ArtworkScrapeRequest()), journal.requests())
        assertEquals(mapOf(5L to ScrapeOutcome.FOUND), journal.finishedGames())
    }

    @Test fun `texts say how it went`() {
        fun over(phase: ScrapePhase, found: Int, full: Boolean = false) =
            ArtworkScrapeNotifications.resultText(ArtworkScrapeState(phase, BatchScrapeState(9, 9, found, 0, 0, storageFull = full)))
        assertEquals("Found something for 1 game.", over(ScrapePhase.DONE, 1)!!.second)
        assertEquals("Nothing new was found this time.", over(ScrapePhase.DONE, 0)!!.second)
        assertEquals("Storage full", over(ScrapePhase.DONE, 2, full = true)!!.first)
        assertNull(over(ScrapePhase.STOPPED, 2))

        assertNull(ArtworkScrapeState(ScrapePhase.DONE).toProgress())
        assertEquals("Getting artwork…", ArtworkScrapeState(ScrapePhase.RUNNING).toProgress()!!.text)
        assertEquals("Getting artwork… 3 of 9", ArtworkProgress(3, 9).text)
        assertEquals("33%", ArtworkProgress(3, 9).shortText)
        assertEquals("", ArtworkProgress(0, 0).shortText)
        assertTrue(ArtworkProgress(3, 9, offline = true).text.contains("waiting"))
    }
}
