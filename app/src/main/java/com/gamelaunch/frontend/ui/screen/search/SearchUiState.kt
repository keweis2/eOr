package com.gamelaunch.frontend.ui.screen.search

import com.gamelaunch.frontend.domain.model.Game

internal sealed interface SearchKey {
    data class Letter(val char: Char) : SearchKey
    data object Space : SearchKey
    data object Delete : SearchKey
}

internal enum class Move { LEFT, RIGHT, UP, DOWN }

/**
 * The letter pad, as rows of keys. It is wide and low when the results sit above it ([stacked]), and
 * narrow and tall when they sit beside it.
 */
internal fun letterPad(stacked: Boolean): List<List<SearchKey>> =
    (('A'..'Z') + ('0'..'9')).map { SearchKey.Letter(it) }.chunked(if (stacked) 9 else 6) +
        listOf(listOf(SearchKey.Space, SearchKey.Delete))

/** Where the controller is in the search window. Every move is worked out here, not by focus search. */
internal data class SearchUiState(
    val open: Boolean = false,
    val query: String = "",
    val results: List<Game> = emptyList(),
    /** True once [results] belong to [query], so "nothing found" never flashes while typing. */
    val settled: Boolean = false,
    val row: Int = 0,
    val column: Int = 0,
    val inResults: Boolean = false,
    val resultIndex: Int = 0,
) {
    fun type(char: Char): SearchUiState =
        if (query.length >= MAX_QUERY || (char == ' ' && (query.isEmpty() || query.endsWith(' ')))) this
        else withQuery(query + char)

    fun delete(): SearchUiState = withQuery(query.dropLast(1))

    fun withQuery(text: String): SearchUiState {
        val next = text.replace('\n', ' ').take(MAX_QUERY)
        return if (next == query) this else copy(query = next, settled = false, resultIndex = 0)
    }

    fun withResults(games: List<Game>): SearchUiState = copy(
        results = games,
        settled = true,
        resultIndex = resultIndex.coerceIn(0, (games.size - 1).coerceAtLeast(0)),
        // Results can empty under the player, for example when eOr locks. Never leave them nowhere.
        inResults = inResults && games.isNotEmpty(),
    )

    fun focusedKey(stacked: Boolean): SearchKey? =
        if (inResults) null else letterPad(stacked).let { pad ->
            val keys = pad[row.coerceIn(pad.indices)]
            keys[column.coerceIn(keys.indices)]
        }

    fun move(move: Move, stacked: Boolean): SearchUiState =
        if (inResults) moveInResults(move, stacked) else moveInPad(move, stacked)

    private fun moveInResults(move: Move, stacked: Boolean): SearchUiState {
        // Stacked results are a row above the pad; otherwise they are a column to its right.
        val back = if (stacked) Move.LEFT else Move.UP
        val forward = if (stacked) Move.RIGHT else Move.DOWN
        val toPad = if (stacked) Move.DOWN else Move.LEFT
        return when (move) {
            back -> copy(resultIndex = (resultIndex - 1).coerceAtLeast(0))
            forward -> copy(resultIndex = (resultIndex + 1).coerceAtMost(results.size - 1))
            toPad -> copy(inResults = false)
            else -> this
        }
    }

    private fun moveInPad(move: Move, stacked: Boolean): SearchUiState {
        val pad = letterPad(stacked)
        val r = row.coerceIn(pad.indices)
        val c = column.coerceIn(pad[r].indices)
        val toResults = if (results.isNotEmpty()) copy(row = r, column = c, inResults = true) else this
        return when (move) {
            Move.LEFT -> copy(row = r, column = (c - 1).coerceAtLeast(0))
            Move.RIGHT ->
                if (c < pad[r].lastIndex) copy(row = r, column = c + 1) else if (stacked) this else toResults
            Move.UP -> if (r > 0) toRow(pad, r, c, r - 1) else if (stacked) toResults else this
            Move.DOWN -> if (r < pad.lastIndex) toRow(pad, r, c, r + 1) else this
        }
    }

    /** Rows differ in length, so land on the key above or below rather than the same number. */
    private fun toRow(pad: List<List<SearchKey>>, from: Int, column: Int, to: Int): SearchUiState {
        val centre = (column + 0.5f) / pad[from].size
        return copy(row = to, column = (centre * pad[to].size).toInt().coerceIn(pad[to].indices))
    }

    private companion object {
        const val MAX_QUERY = 40
    }
}
