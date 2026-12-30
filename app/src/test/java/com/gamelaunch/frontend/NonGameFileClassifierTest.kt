package com.gamelaunch.frontend

import com.gamelaunch.frontend.domain.usecase.NonGameFileClassifier
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile

class NonGameFileClassifierTest {

    @get:Rule val tmpFolder = TemporaryFolder()

    private val now = System.currentTimeMillis()

    private fun file(path: String, bytes: Int = 1, ageMinutes: Long = 60): File =
        File(tmpFolder.root, path).apply {
            parentFile!!.mkdirs()
            writeBytes(ByteArray(bytes))
            assertTrue(setLastModified(now - ageMinutes * 60_000))
        }

    private fun hidden(file: File, platformId: String) = NonGameFileClassifier.isNonGame(file, platformId, now)

    @Test fun `PS2 patch archives are not games`() {
        listOf("patches.zip", "Patches.ZIP", "cheats_ws.zip", "cheats_ni.zip").forEach {
            assertTrue(it, hidden(file("ps2/resources/$it"), "ps2"))
        }
    }

    @Test fun `similar names and other systems stay visible`() {
        assertFalse(hidden(file("ps2/Patches the Game (USA).zip"), "ps2"))
        assertFalse(hidden(file("ps2/Metal Gear Solid 3 - Snake Eater (USA).zip"), "ps2"))
        assertFalse(hidden(file("mame/patches.zip"), "mame"))
    }

    @Test fun `graphics driver packages are not games on any system`() {
        assertTrue(hidden(file("n3ds/turnip-a22-26.3.1.adpkg.zip"), "3ds"))
        assertTrue(hidden(file("switch/turnip.adpkg.zip"), "switch"))
    }

    @Test fun `only the program inside an unpacked PS3 game is listed`() {
        val game = "ps3/Skate 3/PS3_GAME/USRDIR"
        assertFalse(hidden(file("$game/EBOOT.BIN"), "ps3"))
        assertTrue(hidden(file("$game/data/content/world/AssetList_AdInventory.bin"), "ps3"))
        assertFalse(hidden(file("ps3/Terraria/game.pkg"), "ps3"))
    }

    @Test fun `a PS2 bin the size of a BIOS is not a game, one the size of a disc is`() {
        fun sized(path: String, megabytes: Long) =
            file(path).also { f -> RandomAccessFile(f, "rw").use { it.setLength(megabytes * 1024 * 1024) } }

        assertTrue(hidden(sized("ps2/SCPH30004R.bin", 4), "ps2"))
        assertFalse(hidden(sized("ps2/Crazy Taxi (USA).bin", 700), "ps2"))
        assertFalse(hidden(sized("genesis/Old-Towers.bin", 1), "genesis"))
    }

    @Test fun `files that stay empty are not games`() {
        assertTrue(hidden(file("n3ds/Cooking Mama 4.cci", bytes = 0), "3ds"))
        assertFalse(hidden(file("n3ds/Cooking Mama 5.3ds", bytes = 1), "3ds"))
    }

    @Test fun `a file that is only just empty stays, it may still be copying`() {
        assertFalse(hidden(file("n3ds/copying.cci", bytes = 0, ageMinutes = 1), "3ds"))
    }

    @Test fun `empty shortcuts and markers stay visible`() {
        assertFalse(hidden(file("scummvm/monkey.scummvm", bytes = 0), "scummvm"))
        assertFalse(hidden(file("steam/Portal.url", bytes = 0), "steam"))
    }
}
