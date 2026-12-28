package com.gamelaunch.frontend

import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.domain.usecase.ScanSteamLibraryUseCase
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeast
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

class ScanSteamLibraryUseCaseTest {

    @get:Rule val folder = TemporaryFolder()

    private val games: GameRepository = mock()
    private val settings: SettingsRepository = mock()

    /** Writes [files] (name to contents), scans, and returns romPath to title. */
    private suspend fun scan(vararg files: Pair<String, String>): Map<String, String> {
        files.forEach { (name, text) -> File(folder.root, name).writeText(text) }
        whenever(settings.steamLibraryPath).thenReturn(flowOf(folder.root.absolutePath))
        whenever(games.insertGame(any())).thenReturn(1L)
        ScanSteamLibraryUseCase(games, settings)().toList()
        val added = argumentCaptor<Game>()
        verify(games, atLeast(0)).insertGame(added.capture())
        return added.allValues.associate { it.romPath to it.title }
    }

    @Test fun `reads GameNative exports`() = runTest {
        assertEquals(
            mapOf("steam:620" to "Portal 2", "steam:EPIC:42" to "Hades", "steam:CUSTOM_GAME:7" to "Mine"),
            scan("Portal 2.steam" to "620\n", "Hades.epic" to "42", "Mine.pcgame" to "7",
                "Steamworks Common Redistributables.steam" to "228980")
        )
    }

    @Test fun `reads DroidDeck exports with 64-bit ids and its extra stores`() = runTest {
        assertEquals(
            mapOf(
                "steam:18446744073709551615" to "Added Game",
                "steam:GOG:9300000000000000001" to "Witcher",
                "steam:XBOX:9300000000000000002" to "Halo",
                "steam:BATTLENET:9300000000000000003" to "Diablo",
            ),
            scan("Added Game.steam" to "18446744073709551615", "Witcher.gog" to "9300000000000000001",
                "Halo.xbox" to "9300000000000000002", "Diablo.battlenet" to "9300000000000000003",
                ".droiddeck-sync.json" to "{}")
        )
    }

    @Test fun `drops the id DroidDeck adds to tell same-named games apart`() = runTest {
        assertEquals(
            mapOf("steam:10" to "Prey", "steam:20" to "Prey", "steam:30" to "Doom (1993)"),
            scan("Prey.steam" to "10", "Prey (20).steam" to "20", "Doom (1993).steam" to "30")
        )
    }

    @Test fun `ignores files without an id`() = runTest {
        assertEquals(emptyMap<String, String>(), scan("Broken.steam" to "hello", "Empty.gog" to ""))
    }
}
