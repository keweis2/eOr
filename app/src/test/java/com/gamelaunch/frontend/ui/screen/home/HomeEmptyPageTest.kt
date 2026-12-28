package com.gamelaunch.frontend.ui.screen.home

import com.gamelaunch.frontend.domain.model.Game
import org.junit.Assert.*
import org.junit.Test

class HomeEmptyPageTest {
    private val game = Game(id = 1, title = "Tetris", romPath = "/roms/tetris.gb", romFilename = "tetris.gb", platformId = "gb")
    private val noGames = HomeUiState(isLoading = false)
    private val library = noGames.copy(platforms = listOf("gb"), platformCounts = mapOf("gb" to 1), selectedPlatform = "gb")

    private fun page(state: HomeUiState, isLocked: Boolean = false, controller: Boolean = true) =
        homeEmptyPage(state, isLocked, controller)

    @Test fun `every empty page leads somewhere`() {
        for (tab in listOf(TopTab.GAMES, TopTab.RECENTLY_PLAYED, TopTab.FAVORITES)) for (locked in listOf(true, false)) {
            val page = page(noGames.copy(topTab = tab), locked)!!
            assertNotNull(page.action)
            assertNotNull(page.buttonLabel)
        }
    }

    @Test fun `nothing is called empty while loading or when there are games`() {
        assertNull(page(HomeUiState()))
        assertNull(page(library))
        assertNull(page(library.copy(gameViewActive = true, games = listOf(game))))
        assertNull(page(library.copy(gameViewActive = true)))
        assertNull(page(library.copy(topTab = TopTab.RECENTLY_PLAYED, recentlyPlayed = listOf(game))))
        assertNull(page(library.copy(topTab = TopTab.FRIENDS)))
    }

    @Test fun `a scan is not an empty library`() {
        val page = page(noGames.copy(isScanningLibrary = true))!!
        assertEquals("Looking for your games…", page.message)
        assertNull(page.buttonLabel)
    }

    @Test fun `the first step depends on the folder, hidden systems and the lock`() {
        assertEquals(EmptyPageAction.ADD_FROM_COMPUTER, page(noGames)!!.action)
        assertEquals(EmptyPageAction.CHOOSE_FOLDER, page(noGames.copy(hasGamesFolder = false))!!.action)
        assertEquals(EmptyPageAction.SHOW_SYSTEMS, page(noGames.copy(platformCounts = mapOf("gb" to 3)))!!.action)
        assertEquals(EmptyPageAction.UNLOCK, page(noGames, isLocked = true)!!.action)
    }

    @Test fun `favorites names the button or the heart`() {
        val favorites = library.copy(topTab = TopTab.FAVORITES)
        assertTrue("Press Y" in page(favorites)!!.message)
        assertTrue("Tap the heart" in page(favorites, controller = false)!!.message)
    }

    @Test fun `an emptied system leads back`() =
        assertEquals(EmptyPageAction.BACK_TO_SYSTEMS, page(library.copy(gameViewActive = true, platformCounts = emptyMap()))!!.action)
}
