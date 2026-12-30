package com.gamelaunch.frontend.ui.screen.scrape

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gamelaunch.frontend.data.scrape.ArtworkScrape
import com.gamelaunch.frontend.data.scrape.ArtworkScrapeManager
import com.gamelaunch.frontend.data.scrape.ArtworkScrapeRequest
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.ui.navigation.Screen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Shows a scrape. [ArtworkScrapeManager] runs it, so it goes on after this screen is closed. */
@HiltViewModel
class ScrapeViewModel @Inject constructor(
    private val scrapes: ArtworkScrapeManager,
    settingsRepository: SettingsRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    /** Null when the screen was opened for the running scrape and that has just finished. */
    val scrape: ArtworkScrape? =
        if (savedStateHandle[Screen.ScrapeProgress.ARG_RUNNING] ?: false) {
            scrapes.current.value
        } else {
            // A system from its Select menu ("Scrape artwork" or "Replace artwork"), or the whole
            // library from Settings › Artwork.
            scrapes.start(
                ArtworkScrapeRequest(
                    platformId = savedStateHandle[Screen.ScrapeProgress.ARG_PLATFORM_ID],
                    replace = savedStateHandle[Screen.ScrapeProgress.ARG_REPLACE] ?: false,
                )
            )
        }

    // Scraping also works without a ScreenScraper account, through libretro and LaunchBox.
    val hasSsCredentials: StateFlow<Boolean> = settingsRepository.scraperConfig
        .map { it.isConfigured }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun cancel() {
        scrape?.let(scrapes::stop)
    }

    /** Whether the user is looking at this screen, and so doesn't need a notification at the end. */
    fun setWatching(watching: Boolean) {
        if (watching) scrapes.watched = scrape
        else if (scrapes.watched === scrape) scrapes.watched = null
    }

    override fun onCleared() = setWatching(false)
}
