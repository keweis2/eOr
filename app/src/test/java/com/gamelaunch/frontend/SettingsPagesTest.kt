package com.gamelaunch.frontend

import com.gamelaunch.frontend.ui.screen.settings.FocusedSetting
import com.gamelaunch.frontend.ui.screen.settings.SettingsCategory
import com.gamelaunch.frontend.ui.screen.settings.SettingsPage
import com.gamelaunch.frontend.ui.screen.settings.coverSizes
import com.gamelaunch.frontend.ui.screen.settings.settingsButtonHints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsPagesTest {
    @Test fun `every page has its own route`() {
        val routes = SettingsCategory.entries.map { it.route } + SettingsPage.entries.map { it.route }
        assertEquals(routes.size, routes.toSet().size)
    }

    @Test fun `L1 and R1 go around all categories`() {
        assertEquals(SettingsCategory.LOOK, SettingsCategory.SYSTEM.next(1))
        assertEquals(SettingsCategory.SYSTEM, SettingsCategory.LOOK.next(-1))
        assertEquals(SettingsCategory.entries.toSet(), SettingsCategory.entries.map { it.next(1) }.toSet())
    }

    @Test fun `cover sizes go from automatic through small to large`() {
        // 480 dp is the RG Cube: four covers fit in a row at the smallest size.
        assertEquals(listOf(0, 4, 3), coverSizes(480))
        assertEquals(listOf(0, 8, 7, 6, 5, 4, 3), coverSizes(889))
        assertEquals("never more than twelve", 12, coverSizes(4000)[1])
        assertTrue("always a choice", coverSizes(200).size >= 3)
    }

    @Test fun `hints say what the highlighted row does`() {
        val switch = FocusedSetting("a", "Vibration", "", "On", "Turn off")
        assertEquals(
            listOf("A" to "Turn off", "L1 R1" to "Category", "B" to "Categories"),
            settingsButtonHints(switch, hasCategories = true, backLabel = "Categories").map { it.button to it.label },
        )
        val picker = switch.copy(adjustable = true)
        assertEquals(
            listOf("◀ ▶" to "Change"),
            settingsButtonHints(picker, hasCategories = false, backLabel = null).map { it.button to it.label },
        )
    }
}
