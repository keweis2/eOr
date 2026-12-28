package com.gamelaunch.frontend.ui.screen.home

import android.view.KeyEvent
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.ui.input.isControllerKey
import org.junit.Assert.*
import org.junit.Test

class ButtonHintsTest {
    private val game = Game(id = 1, title = "Tetris", romPath = "/roms/tetris.gb", romFilename = "tetris.gb", platformId = "gb")

    private fun hints(
        state: HomeUiState,
        dualScreen: Boolean = false,
        isLocked: Boolean = false,
        hasApps: Boolean = true,
        pageAction: String? = null,
    ) = homeButtonHints(state, dualScreen, isLocked, hasApps, pageAction).map { "${it.button} ${it.label}" }

    @Test fun `home shows open, tabs and settings`() =
        assertEquals(listOf("A Open", "L1 R1 Tabs", "X Search", "Start Settings"), hints(HomeUiState(platforms = listOf("gb"))))

    @Test fun `locked mode offers unlock instead of settings`() =
        assertTrue("Start Unlock" in hints(HomeUiState(platforms = listOf("gb")), isLocked = true))

    @Test fun `inside a system every working button is named`() = assertEquals(
        listOf("A Details", "B Back", "Select Options", "L1 R1 Page", "L2 R2 System", "X Search", "Start Settings"),
        hints(HomeUiState(gameViewActive = true, platforms = listOf("gb", "nes"), games = listOf(game))),
    )

    @Test fun `buttons that would do nothing are left out`() = assertEquals(
        listOf("B Back", "Select Options", "X Search", "Start Settings"),
        hints(HomeUiState(gameViewActive = true, platforms = listOf("gb"))),
    )

    @Test fun `the fan plays with A only on two screens`() {
        val state = HomeUiState(platforms = listOf("gb"), fanActive = true, fanGames = listOf(game))
        assertEquals(listOf("A Play", "B Back", "L1 R1 Tabs", "X Search", "Start Settings"), hints(state, dualScreen = true))
        assertEquals("A Open", hints(state).first())
    }

    @Test fun `empty tabs do not promise A`() {
        for (tab in listOf(TopTab.RECENTLY_PLAYED, TopTab.FAVORITES, TopTab.APPS, TopTab.FRIENDS)) {
            assertEquals(listOf("L1 R1 Tabs", "X Search", "Start Settings"), hints(HomeUiState(topTab = tab), hasApps = false))
        }
        assertEquals("A Refresh", hints(HomeUiState(topTab = TopTab.RETROACHIEVEMENTS), pageAction = "Refresh").first())
    }

    @Test fun `the options menu names left and right only on the size row`() {
        assertEquals("◀ ▶", viewOptionsButtonHints(0).first().button)
        assertEquals("A", viewOptionsButtonHints(2).first().button)
    }

    @Test fun `only controller keys turn the hints on`() {
        assertTrue(isControllerKey(KeyEvent.KEYCODE_DPAD_LEFT))
        assertFalse(isControllerKey(KeyEvent.KEYCODE_VOLUME_UP))
        assertFalse(isControllerKey(KeyEvent.KEYCODE_HOME))
    }

    @Test fun `an empty page's button is what A does`() = assertEquals(
        "A Find a game", hints(HomeUiState(topTab = TopTab.FAVORITES), pageAction = "Find a game").first(),
    )
}
