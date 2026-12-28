package com.gamelaunch.frontend

import com.gamelaunch.frontend.domain.lockedmode.LockedModeState
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.lockedmode.LockedModeRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.ui.screen.search.GameSearchViewModel
import com.gamelaunch.frontend.ui.screen.search.Move
import com.gamelaunch.frontend.ui.screen.search.SearchEntry
import com.gamelaunch.frontend.ui.screen.search.SearchKey
import com.gamelaunch.frontend.ui.screen.search.SearchUiState
import com.gamelaunch.frontend.ui.screen.search.letterPad
import com.gamelaunch.frontend.ui.screen.search.searchGames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@OptIn(ExperimentalCoroutinesApi::class)
class GameSearchTest {

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun game(id: Long, title: String, platform: String = "snes", allowed: Boolean = true) =
        Game(id = id, title = title, romPath = "/$id", romFilename = "$id.rom", platformId = platform, isAvailableInLockedMode = allowed)

    private fun find(query: String, vararg titles: String) =
        searchGames(titles.mapIndexed { i, t -> SearchEntry(game(i.toLong(), t)) }, query).map { it.title }

    // ── Matching ──

    @Test
    fun `titles that start with the text come first, then words, then the rest`() {
        assertEquals(
            listOf("Mario Kart", "Mario Party", "Dr. Mario", "Supermario Land"),
            find("mario", "Supermario Land", "Dr. Mario", "Mario Party", "Zelda", "Mario Kart"),
        )
    }

    @Test
    fun `spaces, accents, punctuation and case don't matter`() {
        assertEquals(listOf("Mega Man X"), find("MEGAMAN", "Mega Man X", "Metroid"))
        assertEquals(listOf("Pokémon: Édition Rubis"), find("pokemon ed", "Pokémon: Édition Rubis"))
        assertEquals(listOf("Yoshi's Island"), find("yoshis", "Yoshi's Island"))
        assertEquals(listOf("F-Zero"), find("f zero", "F-Zero"))
        assertEquals(listOf("ゼルダの伝説"), find("ゼルダ", "ゼルダの伝説", "マリオ"))
    }

    @Test
    fun `nothing typed finds nothing`() {
        assertEquals(emptyList<String>(), find("", "Mario"))
        assertEquals(emptyList<String>(), find("  ", "Mario"))
    }

    // ── Controller ──

    private val found = SearchUiState(open = true, query = "m").withResults((1L..5L).map { game(it, "M$it") })
    private fun SearchUiState.go(stacked: Boolean, vararg moves: Move) = moves.fold(this) { s, m -> s.move(m, stacked) }

    @Test
    fun `the controller is always on a key or a result`() {
        for (stacked in listOf(true, false)) for (start in listOf(found, SearchUiState(open = true))) {
            var states = setOf(start)
            repeat(14) { states = states.flatMap { s -> Move.entries.map { s.move(it, stacked) } }.toSet() + states }
            states.forEach {
                if (it.inResults) assertTrue(it.resultIndex in it.results.indices)
                else assertTrue(it.focusedKey(stacked) != null)
            }
            // Every key can be reached.
            assertEquals(letterPad(stacked).flatten().toSet(), states.mapNotNull { it.focusedKey(stacked) }.toSet())
        }
    }

    @Test
    fun `beside the letters, right enters the results and left returns to the same key`() {
        val there = found.go(false, Move.DOWN, *Array(6) { Move.RIGHT })
        assertTrue(there.inResults)
        val back = there.go(false, Move.DOWN, Move.LEFT)
        assertEquals(SearchKey.Letter('L'), back.focusedKey(false))
        assertEquals(1, back.move(Move.RIGHT, false).resultIndex)
    }

    @Test
    fun `above the letters, up enters the results and down returns`() {
        val there = found.go(true, Move.UP, Move.RIGHT)
        assertTrue(there.inResults)
        assertEquals(1, there.resultIndex)
        assertFalse(there.move(Move.DOWN, true).inResults)
    }

    @Test
    fun `results that disappear send the controller back to the letters`() {
        val gone = found.go(true, Move.UP).withResults(emptyList())
        assertFalse(gone.inResults)
        assertEquals(SearchKey.Letter('A'), gone.focusedKey(true))
    }

    // ── What may be found ──

    private fun viewModel(locked: MutableStateFlow<LockedModeState>, hidden: Set<String> = emptySet()): GameSearchViewModel {
        val games = listOf(
            game(1, "Mario Kart"), game(2, "Mario Party", "n64", allowed = false), game(3, "Mario Golf", "gba"),
        )
        return GameSearchViewModel(
            mock<GameRepository> {
                on { getSearchableGames(any()) } doAnswer { call ->
                    flowOf(games.filter { !call.getArgument<Boolean>(0) || it.isAvailableInLockedMode })
                }
            },
            mock<SettingsRepository> { on { hiddenPlatforms } doReturn flowOf(hidden) },
            mock<LockedModeRepository> { on { state } doReturn locked },
        )
    }

    private fun GameSearchViewModel.titles(expected: Int) = runBlocking {
        withTimeout(5_000) { uiState.first { it.settled && it.results.size == expected } }.results.map { it.title }
    }

    @Test
    fun `games in hidden systems are not found`() {
        val vm = viewModel(MutableStateFlow(LockedModeState.READY), hidden = setOf("gba"))
        vm.open()
        "mario".forEach { vm.press(SearchKey.Letter(it)) }
        assertEquals(listOf("Mario Kart", "Mario Party"), vm.titles(2))
    }

    @Test
    fun `Locked Mode hides games that aren't allowed, also while search is open`() {
        val state = MutableStateFlow<LockedModeState>(LockedModeState.READY)
        val vm = viewModel(state)
        vm.open()
        vm.update { it.withQuery("mario") }
        assertEquals(3, vm.titles(3).size)
        state.value = LockedModeState.LOCKED
        assertEquals(listOf("Mario Golf", "Mario Kart"), vm.titles(2))
    }
}
