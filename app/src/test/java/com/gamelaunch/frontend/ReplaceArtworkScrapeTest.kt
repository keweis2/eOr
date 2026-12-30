package com.gamelaunch.frontend

import com.gamelaunch.frontend.data.network.SteamGridDbScraper
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.GameMedia
import com.gamelaunch.frontend.domain.model.ScraperConfig
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.MediaRepository
import com.gamelaunch.frontend.domain.repository.MediaUploadType
import com.gamelaunch.frontend.domain.repository.ScraperRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.domain.usecase.BatchScrapeUseCase
import com.gamelaunch.frontend.domain.usecase.ImportEsdeMediaUseCase
import com.gamelaunch.frontend.domain.usecase.LibretroThumbnailScraper
import com.gamelaunch.frontend.domain.usecase.ScrapeGameUseCase
import com.gamelaunch.frontend.domain.usecase.ScrapeLaunchBoxUseCase
import com.gamelaunch.frontend.domain.usecase.ScrapeResult
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.*
import java.nio.ByteBuffer

/** What gets looked up by a normal scrape, and by one that replaces artwork. */
class ReplaceArtworkScrapeTest {
    @get:Rule val temp = TemporaryFolder()

    private val launchBox: ScrapeLaunchBoxUseCase = mock()
    private val libretro: LibretroThumbnailScraper = mock()
    private val sgdb: SteamGridDbScraper = mock()
    private val games: GameRepository = mock()
    private val media: MediaRepository = mock()
    private val esde: ImportEsdeMediaUseCase = mock()
    private val settings: SettingsRepository = mock {
        on { mediaFolderPath } doReturn flowOf("")
        on { mediaStoragePath } doReturn flowOf("")
    }
    private val scrapeGame = ScrapeGameUseCase(mock<ScraperRepository>(), launchBox, libretro, sgdb, mock(), games, media)
    private val batch = BatchScrapeUseCase(games, scrapeGame, esde, settings, media)

    private val config = ScraperConfig(ssid = "", sspassword = "")
    private val zelda = Game(id = 1, title = "Zelda", romPath = "/r/n3ds/Zelda.3ds", romFilename = "Zelda.3ds", platformId = "3ds", description = "Text")
    private val mario = zelda.copy(id = 2, title = "Mario", romFilename = "Mario.3ds")
    private val complete = GameMedia(
        gameId = 1, boxArtLocalPath = "/own/box.jpg", screenshotRemoteUrl = "https://old/shot", wheelLogoRemoteUrl = "https://old/logo",
        videoRemoteUrl = "https://old/video", miximageRemoteUrl = "https://old/mix"
    )

    private fun icon() = temp.newFile().let { java.io.File(it.path + ".png") }.apply {
        writeBytes(ByteBuffer.allocate(24).putLong(-0x76afb1b8f2f5e5f6L).putInt(13).put("IHDR".toByteArray()).putInt(48).putInt(48).array())
    }

    private suspend fun library(vararg have: Pair<Game, GameMedia?>) {
        whenever(games.getGamesByPlatform(eq("3ds"), any())).thenReturn(flowOf(have.map { it.first }))
        whenever(games.getGamesNeedingScrape(any(), any(), any(), any(), any())).thenReturn(emptyList())
        whenever(media.observeAllMedia()).thenReturn(flowOf(have.mapNotNull { (g, m) -> m?.let { g.id to it } }.toMap()))
        have.forEach { (g, m) ->
            whenever(media.getMediaForGame(g.id)).thenReturn(m)
            whenever(games.getGameById(g.id)).thenReturn(g)
        }
        whenever(libretro.fetch(any(), any())).thenReturn(LibretroThumbnailScraper.Thumbs("https://new/box", "https://new/shot", "t"))
    }

    @Test fun `a normal scrape gets a cover for a game that only has its icon`() = runTest {
        library(zelda to complete.copy(boxArtLocalPath = icon().path), mario to complete.copy(gameId = 2))

        assertEquals(1, batch(config, "3ds").last().total)

        verify(media).downloadAndCacheBoxArt(1, "https://new/box")
        verify(media, never()).downloadAndCacheScreenshot(any(), any())
        verify(media, never()).replaceMedia(any(), any())
    }

    @Test fun `the icon is left alone when box art is turned off, or for another system`() = runTest {
        library(zelda to complete.copy(boxArtLocalPath = icon().path))
        assertEquals(0, batch(config.copy(scrapeBoxArt = false), "3ds").last().total)
        assertEquals(0, batch(config, "nes").last().total)
    }

    @Test fun `replacing looks up complete games too`() = runTest {
        library(zelda to complete, mario to complete.copy(gameId = 2))
        whenever(media.addedByHand(any())).thenReturn(emptySet())

        assertEquals(2, batch(config, "3ds", replace = true).last().total)

        val saved = argumentCaptor<GameMedia>().also { verify(media, times(2)).replaceMedia(it.capture(), any()) }.firstValue
        assertEquals("https://new/box", saved.boxArtRemoteUrl)
        assertEquals("https://new/shot", saved.screenshotRemoteUrl)
        verify(media, never()).upsertMedia(any())
        verify(games, never()).updateScrapedMetadata(any(), anyOrNull(), any(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull())
    }

    @Test fun `replacing skips what the user added by hand`() = runTest {
        library(zelda to complete)
        whenever(media.addedByHand(1)).thenReturn(setOf(MediaUploadType.BOX_ART))

        scrapeGame(zelda, config, replace = true)

        val saved = argumentCaptor<GameMedia>().also { verify(media).replaceMedia(it.capture(), any()) }.firstValue
        assertNull(saved.boxArtRemoteUrl)
        assertEquals("https://new/shot", saved.screenshotRemoteUrl)
    }

    @Test fun `a game nobody knows keeps everything`() = runTest {
        library(zelda to complete)
        whenever(media.addedByHand(1)).thenReturn(emptySet())
        whenever(libretro.fetch(any(), any())).thenReturn(null)

        assertTrue(scrapeGame(zelda, config, replace = true) is ScrapeResult.NotFound)

        verify(media, never()).replaceMedia(any(), any())
        verify(media, never()).upsertMedia(any())
    }

    @Test fun `SteamGridDB only fills in for what the other sources didn't replace`() = runTest {
        library(zelda to complete)
        whenever(media.addedByHand(1)).thenReturn(emptySet())
        whenever(media.getMediaForGame(1)).thenReturn(complete, complete.copy(boxArtLocalPath = "/own/new.jpg"))
        whenever(sgdb.findArt(any(), any(), anyOrNull(), any(), any())).thenReturn(null)

        scrapeGame(zelda, config.copy(steamGridDbKey = "k"), replace = true)

        verify(sgdb).findArt("k", "Zelda", null, wantBoxArt = false, wantLogo = true)
    }
}
