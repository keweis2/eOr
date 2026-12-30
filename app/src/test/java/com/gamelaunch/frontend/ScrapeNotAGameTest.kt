package com.gamelaunch.frontend

import com.gamelaunch.frontend.data.network.dto.GameInfoDto
import com.gamelaunch.frontend.data.network.dto.NameDto
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.ScraperConfig
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.ScraperRepository
import com.gamelaunch.frontend.domain.usecase.ScrapeGameUseCase
import com.gamelaunch.frontend.domain.usecase.ScrapeResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ScrapeNotAGameTest {
    private val label = NameDto("wor", "ZZZ(notgame):#NONGAME")

    @Test fun `the label never counts as a name`() {
        assertEquals(null, GameInfoDto(names = listOf(label)).getBestName())
        assertEquals("Mars Check", GameInfoDto(names = listOf(label, NameDto("jp", "Mars Check"))).getBestName())
    }

    @Test fun `a file that isn't a game keeps its title`() = runTest {
        val games: GameRepository = mock()
        val screenScraper: ScraperRepository = mock()
        whenever(screenScraper.scrapeGame(any(), any(), any(), anyOrNull(), anyOrNull()))
            .thenReturn(Result.success(GameInfoDto(id = "5", names = listOf(label))))
        val scrape = ScrapeGameUseCase(screenScraper, mock(), mock(), mock(), mock(), games, mock())
        val game = Game(id = 1, title = "Mars Check", romPath = "x", romFilename = "Mars Check.nes", platformId = "nes")

        val result = scrape(game, ScraperConfig(ssid = "me", sspassword = "pw", devid = "d", devpassword = "p"))

        assertEquals(ScrapeResult.Success(1, "Mars Check"), result)
        verify(games).updateScrapedMetadata(eq(1), eq(5), eq("Mars Check"), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull())
    }
}
