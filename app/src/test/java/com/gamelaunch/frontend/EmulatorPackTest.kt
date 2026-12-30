package com.gamelaunch.frontend

import com.gamelaunch.frontend.data.catalog.CatalogParser
import com.gamelaunch.frontend.domain.platform.BuiltInEmulators
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.launcher.ps3FolderExtra
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The emulators eOr knows have to be visible to it, reachable from the catalog, and startable. */
class EmulatorPackTest {

    private val builtIn = PlatformDefinitions.BUILT_IN_CATALOG

    @Test fun `every emulator with a launch recipe or a system is declared in the manifest`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val needed = BuiltInEmulators.LAUNCH_SPECS.keys + BuiltInEmulators.PLATFORM_EMULATOR_PRIORITY.values.flatten()
        // These two are visible through the launcher-app query instead.
        val byLauncherQuery = setOf("app.gamenative", "com.saber.gamehub", "com.valvesoftware.steamlink")
        val missing = needed.toSet() - byLauncherQuery -
            needed.filter { "\"$it\"" in manifest }.toSet()
        assertTrue("not in <queries>: $missing", missing.isEmpty())
    }

    @Test fun `every emulator listed for a system is a known one`() {
        val catalog = (CatalogParser.parse(File("../catalog/catalog.json").readText(), Int.MAX_VALUE)
            as CatalogParser.Result.Ok).catalog
        val merged = builtIn.mergedWith(catalog)
        val unknown = merged.emulatorPriority.values.flatten().toSet() - merged.emulatorPackages
        assertTrue("unknown: $unknown", unknown.isEmpty())
    }

    @Test fun `unpacked PS3 games are handed over as their folder`() {
        val eboot = "/storage/1/ROMs/ps3/My Game/PS3_GAME/USRDIR/EBOOT.BIN"
        assertEquals("game_dir" to "/storage/1/ROMs/ps3/My Game", ps3FolderExtra("aenu.aps3e", eboot))
        assertEquals("path" to "/storage/1/ROMs/ps3/My Game", ps3FolderExtra("com.armsx3", eboot))
        assertNull(ps3FolderExtra("aenu.aps3e", "/storage/1/ROMs/ps3/My Game.iso"))
        assertNull(ps3FolderExtra("com.chuckstation.chuckstation3", eboot))
    }
}
