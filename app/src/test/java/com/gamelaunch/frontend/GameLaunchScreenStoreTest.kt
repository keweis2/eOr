package com.gamelaunch.frontend

import com.gamelaunch.frontend.data.preferences.GameLaunchScreenStore
import com.gamelaunch.frontend.launcher.LaunchScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GameLaunchScreenStoreTest {
    @Test fun `a game without an override follows the global setting`() {
        assertNull(GameLaunchScreenStore.screenFor(null, null, 5))
        assertNull(GameLaunchScreenStore.screenFor(setOf("6"), setOf("7"), 5))
    }

    @Test fun `overrides are read per game`() {
        assertEquals(LaunchScreen.TOP, GameLaunchScreenStore.screenFor(setOf("5"), emptySet(), 5))
        assertEquals(LaunchScreen.BOTTOM, GameLaunchScreenStore.screenFor(emptySet(), setOf("5"), 5))
    }

    @Test fun `setting an override moves the game between sets and can clear it`() {
        var (top, bottom) = GameLaunchScreenStore.withOverride(setOf("1"), setOf("2"), 5, LaunchScreen.TOP)
        assertEquals(setOf("1", "5"), top)
        assertEquals(setOf("2"), bottom)

        GameLaunchScreenStore.withOverride(top, bottom, 5, LaunchScreen.BOTTOM).let { (t, b) -> top = t; bottom = b }
        assertEquals(setOf("1"), top)
        assertEquals(setOf("2", "5"), bottom)

        GameLaunchScreenStore.withOverride(top, bottom, 5, null).let { (t, b) -> top = t; bottom = b }
        assertEquals(setOf("1"), top)
        assertEquals(setOf("2"), bottom)
    }
}
