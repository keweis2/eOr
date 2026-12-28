package com.gamelaunch.frontend.ui.welcomeback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gamelaunch.frontend.data.playtime.FinishedSession
import com.gamelaunch.frontend.data.playtime.PlaySessionTracker
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.GameMedia
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.MediaRepository
import com.gamelaunch.frontend.domain.repository.PlaytimeRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** What the card says after a game. */
data class WelcomeBack(val headline: String, val total: String?, val game: Game, val media: GameMedia?)

/** Turns each finished play session into one card, unless the player switched the card off. */
@HiltViewModel
class WelcomeBackViewModel @Inject constructor(
    tracker: PlaySessionTracker,
    private val gameRepository: GameRepository,
    private val mediaRepository: MediaRepository,
    private val playtimeRepository: PlaytimeRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _card = MutableStateFlow<WelcomeBack?>(null)
    val card: StateFlow<WelcomeBack?> = _card

    init {
        viewModelScope.launch { tracker.finished.collect { runCatching { show(it) } } }
    }

    fun dismiss() { _card.value = null }

    private suspend fun show(session: FinishedSession) {
        if (session.durationMs < MIN_SESSION_MS || !settingsRepository.showWelcomeBack.first()) return
        val game = gameRepository.getGameById(session.gameId) ?: return
        _card.value = WelcomeBack(
            headline = "${playtimeWords(session.durationMs)} of ${game.title}",
            total = totalLine(session.durationMs, playtimeRepository.totalPlaytime(game.id).first()),
            game = game,
            media = mediaRepository.getMediaForGame(game.id),
        )
    }

    companion object {
        /** Quick looks at a game don't get a card. */
        val MIN_SESSION_MS = TimeUnit.MINUTES.toMillis(1)
    }
}

/** "42 minutes", "1 hour", "2 hours 5 minutes". */
internal fun playtimeWords(ms: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
    fun count(n: Long, unit: String) = if (n == 1L) "1 $unit" else "$n ${unit}s"
    return listOfNotNull(
        (minutes / 60).takeIf { it > 0 }?.let { count(it, "hour") },
        (minutes % 60).takeIf { it > 0 || minutes < 60 }?.let { count(it, "minute") },
    ).joinToString(" ")
}

/** Total play time, in whole hours once there are any; null when it would only repeat the session. */
internal fun totalLine(sessionMs: Long, totalMs: Long): String? {
    if (totalMs - sessionMs < TimeUnit.MINUTES.toMillis(1)) return null
    val hours = TimeUnit.MILLISECONDS.toHours(totalMs)
    return playtimeWords(if (hours > 0) TimeUnit.HOURS.toMillis(hours) else totalMs) + " in total"
}
