package com.gamelaunch.frontend.ui.screen.search

import com.gamelaunch.frontend.domain.model.Game

/** What the search window shows, and whether the player is typing or in the results. */
internal data class SearchUiState(
    val open: Boolean = false,
    val query: String = "",
    val results: List<Game> = emptyList(),
    /** True once [results] belong to [query], so "nothing found" never flashes while typing. */
    val settled: Boolean = false,
    val inResults: Boolean = false,
    val resultIndex: Int = 0,
) {
    fun withQuery(text: String): SearchUiState {
        val next = text.replace('\n', ' ').take(MAX_QUERY)
        return if (next == query) this else copy(query = next, settled = false, resultIndex = 0)
    }

    fun withResults(games: List<Game>): SearchUiState = copy(
        results = games,
        settled = true,
        resultIndex = resultIndex.coerceIn(0, (games.size - 1).coerceAtLeast(0)),
        // Results can empty under the player, for example when eOr locks. Go back to typing then.
        inResults = inResults && games.isNotEmpty(),
    )

    fun typing(): SearchUiState = copy(inResults = false)

    /** Moves up (-1) or down (+1). Down from the text enters the results, up from the first one leaves. */
    fun move(step: Int): SearchUiState = when {
        results.isEmpty() -> this
        !inResults -> if (step > 0) copy(inResults = true) else this
        resultIndex + step < 0 -> typing()
        else -> copy(resultIndex = (resultIndex + step).coerceAtMost(results.lastIndex))
    }

    /** Goes to one result, so that coming back from its page returns to it. */
    fun at(id: Long): SearchUiState = results.indexOfFirst { it.id == id }
        .let { if (it < 0) this else copy(inResults = true, resultIndex = it) }

    private companion object {
        const val MAX_QUERY = 40
    }
}
