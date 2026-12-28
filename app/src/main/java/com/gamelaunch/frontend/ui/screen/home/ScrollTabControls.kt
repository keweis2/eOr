package com.gamelaunch.frontend.ui.screen.home

import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/**
 * Lets Home's controller handler drive a tab that is a scrolling page rather than a grid (Friends,
 * RetroAchievements). Up/Down scroll [listState]; A runs [primaryAction], the one highlighted button.
 * Home keeps focus the whole time, because Compose's clickable ignores the gamepad A button.
 */
@Stable
class ScrollTabControls {
    val listState = LazyListState()
    var primaryAction: (() -> Unit)? = null
        private set

    /** Registers the page's highlighted button for as long as it is on screen. */
    @Composable
    fun PrimaryAction(action: () -> Unit) {
        val latest by rememberUpdatedState(action)
        DisposableEffect(this) {
            val registered: () -> Unit = { latest() }
            primaryAction = registered
            onDispose { if (primaryAction === registered) primaryAction = null }
        }
    }

    suspend fun scroll(direction: Int, stepPx: Float) {
        listState.animateScrollBy(direction * stepPx, tween(durationMillis = 70))
    }
}
