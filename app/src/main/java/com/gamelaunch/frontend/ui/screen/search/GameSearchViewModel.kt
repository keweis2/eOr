package com.gamelaunch.frontend.ui.screen.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gamelaunch.frontend.domain.lockedmode.LockedModeState
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.lockedmode.LockedModeRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Search across every visible system. Titles are only in memory while the window is open. */
@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
internal class GameSearchViewModel @Inject constructor(
    private val gameRepository: GameRepository,
    private val settingsRepository: SettingsRepository,
    private val lockedModeRepository: LockedModeRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState

    private var searchJob: Job? = null

    fun open() {
        searchJob?.cancel()
        _uiState.value = SearchUiState(open = true)
        searchJob = viewModelScope.launch {
            val entries = combine(
                lockedModeRepository.state.map { it == LockedModeState.LOCKED }.distinctUntilChanged()
                    .flatMapLatest { gameRepository.getSearchableGames(it) },
                settingsRepository.hiddenPlatforms,
            ) { games, hidden -> games.filter { it.platformId !in hidden }.map(::SearchEntry) }
            combine(entries, _uiState.map { it.query }.distinctUntilChanged()) { all, query -> all to query }
                .mapLatest { (all, query) -> query to searchGames(all, query) }
                .flowOn(Dispatchers.Default)
                .collect { (query, games) ->
                    // Skip results the player has already typed past.
                    _uiState.update { if (it.query == query) it.withResults(games) else it }
                }
        }
    }

    fun close() {
        searchJob?.cancel()
        _uiState.value = SearchUiState()
    }

    fun update(change: (SearchUiState) -> SearchUiState) = _uiState.update(change)

    fun press(key: SearchKey) = update {
        when (key) {
            is SearchKey.Letter -> it.type(key.char.lowercaseChar())
            SearchKey.Space -> it.type(' ')
            SearchKey.Delete -> it.delete()
        }
    }
}
