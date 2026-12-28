package com.gamelaunch.frontend.ui.theme.grid

import android.os.SystemClock
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.gamelaunch.frontend.ui.screen.home.HOLD_REPEAT_MS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.sign

/** Rows passing closer together than this, with a direction held, count as one continuous scroll. */
private const val HOLD_STEP_MAX_MS = 250f
/** Each held step is aimed to take a little longer than the gap between steps, so it never runs dry. */
private const val HOLD_STRETCH = 1.5f
/** How quickly the speed follows a correction. Hides the uneven timing of single steps. */
private const val SPEED_EASE_MS = 60f
/** How long a single press takes to settle. */
private const val SETTLE_MS = 220f
/** Beyond this many screens, jump close first instead of flying past everything in between. */
private const val MAX_GLIDE_SCREENS = 3

/**
 * The motion of one glide: how far to move each frame. A new aim always starts at the current speed,
 * so changing the target mid-scroll never stops and restarts the movement.
 */
internal class GlideMotion {
    /** Pixels per millisecond. */
    var velocity = 0f
        private set
    private var remaining = 0f
    private var cruising = false

    // Holding: the speed to ease towards, from the average gap between the steps of this hold.
    private var cruiseVelocity = 0f
    private var averageStepMs = 0f

    // Settling: a curve from the starting speed to rest.
    private var distance = 0f
    private var startVelocity = 0f
    private var duration = 0f
    private var elapsed = 0f

    val done: Boolean get() = remaining == 0f

    /** Keep one steady speed: the next held step will arrive before this one runs out. */
    fun cruise(distance: Float, stepMs: Float) {
        // A step can only look shorter than the repeat because of when its frame was drawn.
        val step = maxOf(stepMs, HOLD_REPEAT_MS.toFloat())
        averageStepMs = if (averageStepMs > 0f) averageStepMs + (step - averageStepMs) * 0.25f else step
        cruising = true
        remaining = distance
        cruiseVelocity = distance / (averageStepMs * HOLD_STRETCH).coerceAtLeast(1f)
        if (velocity * distance < 0f) velocity = 0f
    }

    /** Ease from the current speed to a stop exactly [distance] away, without overshooting. */
    fun settle(distance: Float) {
        // At 3 * distance / velocity the curve is as long as it can be without passing the target.
        val towards = velocity * distance > 0f
        cruising = false
        averageStepMs = 0f
        remaining = distance
        this.distance = distance
        startVelocity = if (towards) velocity else 0f
        duration = (if (towards) minOf(SETTLE_MS, 3f * distance / velocity) else SETTLE_MS).coerceAtLeast(1f)
        elapsed = 0f
    }

    /** Stand still. A hold keeps its pace, in case its next step is only late. */
    fun stop() {
        remaining = 0f
        velocity = 0f
    }

    /** Advance by [ms] and return the pixels to scroll. */
    fun advance(ms: Float): Float {
        if (done || ms <= 0f) return 0f
        val move: Float
        if (cruising) {
            velocity += (cruiseVelocity - velocity) * (ms / SPEED_EASE_MS).coerceAtMost(1f)
            move = velocity * ms
        } else {
            elapsed += ms
            if (elapsed >= duration) return remaining.also { stop() }
            val s = elapsed / duration
            velocity = startVelocity * (1f + s * (3f * s - 4f)) + distance / duration * 6f * s * (1f - s)
            val position = startVelocity * duration * s * (1f - s) * (1f - s) + distance * s * s * (3f - 2f * s)
            move = position - (distance - remaining)
        }
        // The next step is late: wait on the row rather than run past the selection.
        if (abs(move) >= abs(remaining)) return remaining.also { stop() }
        remaining -= move
        return move
    }
}

/**
 * Keeps the selected cover on screen with one continuous scroll. Unlike animateScrollToItem, which
 * starts again from standstill for every row, holding a direction moves at a steady speed.
 *
 * When two whole rows fit, the selected row sits second, with one row of context above it. A shorter
 * screen pins it to the top, because there it would otherwise fall off the bottom edge.
 *
 * A steady scroll always runs a little behind the selection, so while held it aims half a row further
 * and the selected cover stays in view.
 */
@Composable
internal fun GlideToFocusedRow(
    gridState: LazyGridState,
    focusedIndex: Int,
    columns: Int,
    spacingPx: Int,
    isHeld: () -> Boolean,
) {
    val focus by rememberUpdatedState(focusedIndex)
    val held by rememberUpdatedState(isHeld)

    LaunchedEffect(gridState, columns, spacingPx) {
        fun rowPitch() = (gridState.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.height ?: 0) + spacingPx
        fun contentHeight() = gridState.layoutInfo.run { viewportSize.height - beforeContentPadding - afterContentPadding }
        fun targetRow(): Int {
            val row = focus / columns
            return if ((contentHeight() + spacingPx) / rowPitch() >= 2) (row - 1).coerceAtLeast(0) else row
        }
        fun distance(): Float {
            val pitch = rowPitch()
            val now = gridState.firstVisibleItemIndex / columns * pitch + gridState.firstVisibleItemScrollOffset
            return (targetRow() * pitch - now).toFloat()
        }
        fun isFar() = abs(distance()) > contentHeight() * MAX_GLIDE_SCREENS

        // Opening the grid, or changing its size: simply be there.
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.isNotEmpty() && focus >= 0 }.first { it }
        gridState.scrollToItem(targetRow() * columns)

        val motion = GlideMotion()
        var aimed = focus
        var aimedRow = targetRow()
        var lastRowMs = 0L
        while (true) {
            snapshotFlow { focus }.first { it != aimed && it >= 0 }
            if (isFar()) {
                val screenRows = (contentHeight() / rowPitch()).coerceAtLeast(1)
                val near = if (distance() > 0) targetRow() - screenRows else targetRow() + screenRows
                gridState.scrollToItem(near.coerceAtLeast(0) * columns)
            }
            try {
                gridState.scroll {
                    var frame = withFrameNanos { it }
                    var cruising = false
                    while (true) {
                        if (focus != aimed && focus >= 0) {
                            if (isFar()) break
                            aimed = focus
                            // Moving sideways within a row doesn't scroll.
                            if (targetRow() != aimedRow) {
                                aimedRow = targetRow()
                                val now = SystemClock.uptimeMillis()
                                val step = (now - lastRowMs).toFloat()
                                lastRowMs = now
                                cruising = held() && step < HOLD_STEP_MAX_MS
                                if (cruising) {
                                    motion.cruise(distance().let { it + it.sign * rowPitch() / 2 }, step)
                                } else {
                                    motion.settle(distance())
                                }
                            } else if (motion.done) {
                                // The grid was moved by hand: come back to the selection.
                                motion.settle(distance())
                            }
                        } else if (cruising && !held()) {
                            // Let go: ease out from the speed we're at.
                            cruising = false
                            motion.settle(distance())
                        }
                        // While held, wait here for a late step or for the release.
                        if (motion.done && !cruising) break
                        val next = withFrameNanos { it }
                        val delta = motion.advance((next - frame) / 1_000_000f)
                        frame = next
                        val moved = scrollBy(delta)
                        if (abs(delta) >= 1f && moved == 0f) motion.stop() // the end of the list
                    }
                }
            } catch (e: CancellationException) {
                // A finger on the grid takes over. Leave it there until the selection moves again.
                currentCoroutineContext().ensureActive()
                motion.stop()
                aimed = focus
                aimedRow = targetRow()
            }
        }
    }
}
