package com.gamelaunch.frontend.ui.screen.search

import com.gamelaunch.frontend.domain.model.Game
import java.text.Normalizer

/** A game with its title prepared for matching, so typing a letter only compares text. */
internal class SearchEntry(val game: Game) {
    val words = searchable(game.title)
    val joined = words.replace(" ", "")
}

/** Lower case, without accents or punctuation: "Pokémon: Émeraude" becomes "pokemon emeraude". */
internal fun searchable(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() && it != '\'' && it != '’' }
        .map { if (it.isLetterOrDigit()) it.lowercaseChar() else ' ' }
        .joinToString("")
        .split(' ').filter { it.isNotEmpty() }.joinToString(" ")

internal const val MAX_SEARCH_RESULTS = 60

/**
 * Games whose title contains [query]: first titles that start with it, then titles with a word that
 * does, then the rest, each in title order. Spaces don't matter, so "megaman" finds "Mega Man".
 */
internal fun searchGames(entries: List<SearchEntry>, query: String): List<Game> {
    val words = searchable(query)
    if (words.isEmpty()) return emptyList()
    val joined = words.replace(" ", "")
    fun rank(entry: SearchEntry): Int = when {
        entry.words.startsWith(words) || entry.joined.startsWith(joined) -> 0
        " $words" in entry.words -> 1
        words in entry.words || joined in entry.joined -> 2
        else -> -1
    }
    return entries.mapNotNull { entry -> rank(entry).takeIf { it >= 0 }?.let { it to entry } }
        .sortedWith(compareBy({ it.first }, { it.second.words }, { it.second.game.platformId }))
        .take(MAX_SEARCH_RESULTS)
        .map { it.second.game }
}
