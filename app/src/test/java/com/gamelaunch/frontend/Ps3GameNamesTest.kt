package com.gamelaunch.frontend

import com.gamelaunch.frontend.data.catalog.CatalogParser
import com.gamelaunch.frontend.data.network.dto.GameInfoDto
import com.gamelaunch.frontend.data.network.dto.NameDto
import com.gamelaunch.frontend.data.repository.GameNotFoundException
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.ScraperConfig
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.domain.platform.Ps3GameNames
import com.gamelaunch.frontend.domain.repository.ScraperRepository
import com.gamelaunch.frontend.domain.usecase.ScrapeGameUseCase
import com.gamelaunch.frontend.domain.usecase.ScrapeResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.mock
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

    /** Scrapes with a ScreenScraper that only knows [known]; returns the names it was asked for. */
    private suspend fun askedFor(path: String, title: String, known: String? = null): Pair<List<String>, ScrapeResult> {
        val asked = mutableListOf<String>()
        // Not a mock: Mockito can't answer a suspend function with a Result.
        val screenScraper = object : ScraperRepository {
            override suspend fun scrapeGame(
                config: ScraperConfig, systemId: Int, romName: String, md5: String?, crc: String?
            ): Result<GameInfoDto> {
                assertEquals(59, systemId)
                asked += romName
                return if (romName == known) Result.success(GameInfoDto(id = "5", names = listOf(NameDto("wor", "Found"))))
                else Result.failure(GameNotFoundException(romName))
            }
            override suspend fun validateCredentials(config: ScraperConfig) = Result.success(true)
        }
        val scrape = ScrapeGameUseCase(screenScraper, mock(), mock(), mock(), mock(), mock(), mock())
        val result = scrape(
            Game(id = 1, title = title, romPath = path, romFilename = File(path).name, platformId = "ps3"),
            ScraperConfig(ssid = "me", sspassword = "pw", devid = "d", devpassword = "p")
        )
        return asked to result
    }

    @Test fun `scraping looks for the game, not for EBOOT`() = runTest {
        val (asked, result) = askedFor("/r/ps3/Skate 3 (USA)/PS3_GAME/USRDIR/EBOOT.BIN", "Skate 3", "Skate 3 (USA).BIN")
        assertEquals(listOf("Skate 3 (USA).BIN"), asked)
        assertEquals(ScrapeResult.Success(1, "Found"), result)
        assertEquals("Fight Night.BIN", askedFor("/r/ps3/BLUS30464/PS3_GAME/USRDIR/EBOOT.BIN", "Fight Night").first.first())
        assertEquals("flOw.pkg", askedFor("/r/ps3/flOw.pkg", "flOw").first.first())
    }

    @Test fun `scraping also tries the names ScreenScraper may list the game under`() = runTest {
        val (creed) = askedFor("/r/ps3/Creed 3 - Digital Version/$random", "Creed 3", "Creed 3.pkg")
        assertEquals(listOf("Creed 3 - Digital Version.pkg", "Creed 3.pkg"), creed)
        val (war) = askedFor("/r/ps3/God of War/$random", "God of War", "God of War HD.pkg")
        assertEquals(listOf("God of War.pkg", "God of War HD.pkg"), war)
    }

    @Test fun `a game nobody knows is reported by its name`() = runTest {
        val (asked, result) = askedFor("/r/ps3/Okami HD/$random", "Okami HD")
        assertEquals(listOf("Okami HD.pkg"), asked)
        assertEquals(ScrapeResult.NotFound(1, "Okami HD"), result)
    }

    @Test fun `PlayStation 3 has its own number at ScreenScraper, also in the downloaded list`() {
        assertEquals(59, PlatformDefinitions.byId.getValue("ps3").scraperSystemId)
        val catalog = File("../catalog/catalog.json").readText()
        val parsed = CatalogParser.parse(catalog, Int.MAX_VALUE) as CatalogParser.Result.Ok
        assertEquals(59, parsed.catalog.byId.getValue("ps3").scraperSystemId)
    }
}
