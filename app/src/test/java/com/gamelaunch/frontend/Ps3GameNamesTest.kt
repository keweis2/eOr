package com.gamelaunch.frontend

import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.ScraperConfig
import com.gamelaunch.frontend.domain.platform.Ps3GameNames
import com.gamelaunch.frontend.domain.repository.ScraperRepository
import com.gamelaunch.frontend.domain.usecase.ScrapeGameUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Ps3GameNamesTest {
    @get:Rule val tmp = TemporaryFolder()

    private val random = "FZwhpELbvlMBaduHuIXcFkONManyoRAiYhlbDjYkVMZCyTgwCIMEJmGHNtjmxjIB.pkg"

    private fun file(path: String) = File(tmp.root, path).also { it.parentFile!!.mkdirs(); it.writeText("x") }

    /** A PARAM.SFO laid out like the ones on a disc: padded values, TITLE between other keys. */
    private fun sfo(title: String): ByteArray {
        val entries = listOf("CATEGORY" to "DG", "TITLE" to title, "TITLE_ID" to "BLUS30464")
        val keys = entries.joinToString("") { it.first + "\u0000" }.toByteArray()
        val keysAt = 20 + entries.size * 16
        val out = ByteBuffer.allocate(keysAt + keys.size + entries.size * 128).order(ByteOrder.LITTLE_ENDIAN)
        out.put(byteArrayOf(0, 0x50, 0x53, 0x46)).putInt(0x101).putInt(keysAt).putInt(keysAt + keys.size).putInt(entries.size)
        var keyAt = 0
        entries.forEachIndexed { index, (key, value) ->
            out.putShort(keyAt.toShort()).putShort(0x204).putInt(value.toByteArray().size + 1).putInt(128).putInt(index * 128)
            keyAt += key.length + 1
        }
        out.put(keys)
        entries.forEachIndexed { index, (_, value) ->
            out.position(keysAt + keys.size + index * 128)
            out.put(value.toByteArray())
        }
        return out.array()
    }

    @Test fun `an unpacked game has the name stored in it`() {
        val eboot = file("ps3/Some folder/PS3_GAME/USRDIR/EBOOT.BIN")
        File(tmp.root, "ps3/Some folder/PS3_GAME/PARAM.SFO").writeBytes(sfo("Assassin's Creed® III\nDeluxe™"))
        assertEquals("Assassin's Creed III Deluxe", Ps3GameNames.resolve("ps3", eboot))
    }

    @Test fun `an installed game without a PS3_GAME folder works too`() {
        val eboot = file("ps3/NPUB30943/USRDIR/EBOOT.BIN")
        assertNull(Ps3GameNames.resolve("ps3", eboot))
        File(tmp.root, "ps3/NPUB30943/PARAM.SFO").writeBytes(sfo("Terraria"))
        assertEquals("Terraria", Ps3GameNames.resolve("ps3", eboot))
    }

    @Test fun `without a readable name the folder names the game`() {
        val eboot = file("ps3/Skate 3 (USA, Asia) (En,Fr,Es)/PS3_GAME/USRDIR/EBOOT.BIN")
        assertEquals("Skate 3", Ps3GameNames.resolve("ps3", eboot))
        val damaged = File(tmp.root, "ps3/Skate 3 (USA, Asia) (En,Fr,Es)/PS3_GAME/PARAM.SFO")
        damaged.writeBytes(sfo("Skate 3").copyOf(90))
        assertEquals("Skate 3", Ps3GameNames.resolve("ps3", eboot))
    }

    @Test fun `a package with a random name or a store id is named after its folder`() {
        assertEquals("Terraria", Ps3GameNames.resolve("ps3", file("ps3/Terraria/$random")))
        assertEquals("Terraria", Ps3GameNames.resolve("ps3", file("ps3/Terraria/UP4040-NPUB30943_00-TERRARIA00000001.pkg")))
    }

    @Test fun `other files keep their own name`() {
        assertNull(Ps3GameNames.resolve("ps3", file("ps3/My games/flOw.pkg")))
        assertNull(Ps3GameNames.resolve("ps3", file("ps3/My games/Skate 3 (USA).iso")))
        // The system's own folder never names a game.
        assertNull(Ps3GameNames.resolve("ps3", file("ps3/$random")))
        assertNull(Ps3GameNames.resolve("ps3", file("PS3/PS3_GAME/USRDIR/EBOOT.BIN")))
        assertNull(Ps3GameNames.resolve("vita", file("vita/Terraria/$random")))
    }

    @Test fun `scraping looks for the game, not for EBOOT`() = runTest {
        val screenScraper: ScraperRepository = mock()
        whenever(screenScraper.scrapeGame(any(), any(), any(), anyOrNull(), anyOrNull()))
            .thenReturn(Result.failure(Exception("not found")))
        val scrape = ScrapeGameUseCase(screenScraper, mock(), mock(), mock(), mock(), mock(), mock())
        suspend fun scraped(path: String, title: String) = scrape(
            Game(id = 1, title = title, romPath = path, romFilename = File(path).name, platformId = "ps3"),
            ScraperConfig(ssid = "me", sspassword = "pw", devid = "d", devpassword = "p")
        )

        scraped("/r/ps3/Skate 3 (USA)/PS3_GAME/USRDIR/EBOOT.BIN", "Skate 3")
        scraped("/r/ps3/BLUS30464/PS3_GAME/USRDIR/EBOOT.BIN", "Fight Night")
        scraped("/r/ps3/flOw.pkg", "flOw")

        for (name in listOf("Skate 3 (USA).BIN", "Fight Night.BIN", "flOw.pkg")) {
            verify(screenScraper).scrapeGame(any(), any(), eq(name), anyOrNull(), anyOrNull())
        }
    }
}
