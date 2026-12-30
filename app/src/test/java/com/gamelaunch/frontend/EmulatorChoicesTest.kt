package com.gamelaunch.frontend

import com.gamelaunch.frontend.domain.model.InstalledEmulator
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.domain.platform.emulatorChoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmulatorChoicesTest {

    private val catalog = PlatformDefinitions.BUILT_IN_CATALOG
    private val dolphin = "org.dolphinemu.dolphinemu"
    private val retroArch = listOf("com.retroarch.aarch64", "org.libretro.retroarch")

    private fun known(vararg installed: String) = catalog.emulators.map {
        InstalledEmulator(it.packageName, it.displayName, isInstalled = it.packageName in installed)
    }

    private fun relevant(platformId: String, current: String? = null, vararg installed: String) =
        catalog.emulatorChoices(platformId, current, known(*installed)).relevant.map { it.packageName }

    @Test fun `PC games offer PC launchers only`() {
        // Read from the catalog, so a newly added PC launcher is offered without touching the picker.
        assertEquals(catalog.emulatorPriority.getValue("steam"), relevant("steam"))
        assertTrue("app.gamenative" in relevant("steam"))
    }

    @Test fun `installed emulators come first`() {
        assertEquals("com.valvesoftware.steamlink", relevant("steam", null, "com.valvesoftware.steamlink").first())
    }

    @Test fun `a current choice that isn't listed for the system stays visible`() {
        assertTrue(dolphin in relevant("steam", current = dolphin))
        assertFalse(dolphin in relevant("steam"))
    }

    @Test fun `systems without a list of their own offer RetroArch`() {
        assertEquals(retroArch, relevant("c64"))
    }

    @Test fun `RetroArch is offered only where it has a core`() {
        assertEquals(dolphin, relevant("gc").first())
        assertTrue(relevant("gc").none { it in retroArch })
        assertTrue(relevant("ps1").containsAll(retroArch))
    }

    @Test fun `ARMSX2 is offered for PS2 and picked before RetroArch`() {
        val ps2 = catalog.emulatorPriority.getValue("ps2")
        assertTrue(ps2.indexOf("com.armsx2") in 0 until ps2.indexOf(retroArch.first()))
        assertEquals("com.armsx2", relevant("ps2", null, "com.armsx2").first())
        // Its intent filters only accept a typed intent.
        assertEquals("application/octet-stream", catalog.launchSpecs.getValue("com.armsx2").mimeType)
    }

    @Test fun `relevant and others together are the full list, without repeats`() {
        val all = known(dolphin)
        catalog.platforms.forEach { platform ->
            val choices = catalog.emulatorChoices(platform.id, dolphin, all)
            val offered = choices.relevant + choices.others
            assertEquals(platform.id, all.size, offered.size)
            assertEquals(platform.id, all.toSet(), offered.toSet())
        }
    }

    @Test fun `a system with no known emulator gets the full list`() {
        assertEquals(known(), catalog.emulatorChoices("mystery", null, known()).relevant)
    }
}
