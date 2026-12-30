package com.gamelaunch.frontend

import com.gamelaunch.frontend.domain.usecase.ArcadeBiosClassifier
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class ArcadeBiosClassifierTest {

    private fun isBios(name: String, platform: String?) = ArcadeBiosClassifier.isBios(File(name), platform)

    @Test fun `recognises BIOS sets in arcade folders`() {
        assertTrue(isBios("neogeo.zip", "neogeo"))
        assertTrue(isBios("NeoGeo.7z", "fbneo"))
        assertTrue(isBios("pgm.zip", "mame"))
        assertTrue(isBios("naomi.zip", "naomi"))
        assertTrue(isBios("awbios.zip", "atomiswave"))
    }

    @Test fun `keeps games with similar names`() {
        listOf("bioship.zip", "neobombe.zip", "neogeo2.zip", "pgoal.zip", "ptblank2.zip", "mslug.zip", "neogeo.chd")
            .forEach { assertFalse(it, isBios(it, "mame")) }
    }

    @Test fun `ignores the same names outside arcade folders`() {
        assertFalse(isBios("pgm.zip", "snes"))
        assertFalse(isBios("neogeo.zip", null))
    }

    /** Checks every hidden name against the ~18k real titles eOr ships. */
    @Test fun `hides nothing that the name table knows as a game`() {
        val table = File("src/main/assets/arcade_names.tsv.gz")
        val hidden = GZIPInputStream(table.inputStream()).bufferedReader().readLines()
            .map { it.substringBefore('\t') to it.substringAfter('\t') }
            .filter { (set, _) -> isBios("$set.zip", "mame") }
        assertTrue(hidden.isNotEmpty())
        val notBios = hidden.filterNot { (_, title) ->
            title == "Neo Geo" || title.startsWith("Namco C") ||
                Regex("bios|internal p?rom", RegexOption.IGNORE_CASE).containsMatchIn(title)
        }
        assertTrue("Real titles would be hidden: $notBios", notBios.isEmpty())
    }
}
