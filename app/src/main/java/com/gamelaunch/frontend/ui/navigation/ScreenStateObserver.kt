package com.gamelaunch.frontend.ui.navigation

import com.gamelaunch.frontend.ui.screen.home.HomeUiState
import com.gamelaunch.frontend.ui.screen.detail.ArtWash
import com.gamelaunch.frontend.ui.screen.detail.GameDetailUiState

interface ScreenStateObserver {
    fun onHomeState(state: HomeUiState)
    fun onDetailState(state: GameDetailUiState)
    fun onDetailWash(gameId: Long, wash: ArtWash?)
}
