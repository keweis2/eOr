package com.gamelaunch.frontend

import androidx.compose.ui.input.key.Key
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.launcher.LaunchException
import com.gamelaunch.frontend.launcher.LaunchProblem
import com.gamelaunch.frontend.launcher.launchProblem
import com.gamelaunch.frontend.ui.component.launchProblemPopup
import com.gamelaunch.frontend.ui.input.GamepadA
import com.gamelaunch.frontend.ui.input.GamepadB
import org.junit.Assert.*
import org.junit.Test

class LaunchProblemTest {
    private val rom = Game(title = "Chrono Trigger", romPath = "/roms/snes/ct.sfc", romFilename = "ct.sfc", platformId = "snes")
    private val app = Game(title = "Alto", romPath = "package:com.example.alto", romFilename = "com.example.alto", platformId = "android")
    private val rawError = RuntimeException("Unable to find explicit activity class {org.emu/org.emu.Main} for snes")
    private val errors = listOf(
        LaunchException.NoEmulator(), LaunchException.EmulatorMissing(rawError), LaunchException.AppMissing(),
        LaunchException.NotAllowedWhileLocked(), rawError,
    )

    @Test fun `messages never show internal names`() {
        for (game in listOf(rom, app)) for (error in errors) {
            val problem = launchProblem(game, error, "Super Nintendo")
            val shown = problem.title + " " + problem.text
            for (internal in listOf("snes", "org.emu", "com.example", "package:", "activity")) {
                assertFalse("$internal in: $shown", shown.contains(internal))
            }
        }
    }

    @Test fun `emulator problems lead to choosing one for that system`() {
        for (error in listOf(LaunchException.NoEmulator(), LaunchException.EmulatorMissing(null), rawError)) {
            assertEquals("snes", launchProblem(rom, error, "Super Nintendo").platformId)
        }
        assertNull(launchProblem(app, rawError, "Android").platformId)
        assertNull(launchProblem(rom, LaunchException.NotAllowedWhileLocked(), "Super Nintendo").platformId)
    }

    @Test fun `A chooses an emulator and B leaves it for now`() {
        val problem = LaunchProblem("t", "x", "snes")
        val calls = mutableListOf<String>()
        val popup = launchProblemPopup(problem, { calls += it }, { calls += "dismiss" })
        popup.press(GamepadB, true)
        assertEquals(listOf("dismiss"), calls)
        popup.press(GamepadA, popup.press(Key.DirectionRight, false))
        assertEquals(listOf("dismiss", "dismiss", "snes"), calls)
    }

    @Test fun `a locked player only gets OK`() =
        assertNull(launchProblemPopup(LaunchProblem("t", "x", "snes"), null, {}).dismissLabel)
}
