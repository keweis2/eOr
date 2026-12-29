package com.gamelaunch.frontend.ui.dualscreen

import android.os.SystemClock
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tan

/** Share of the room it has that the picture on the artwork screen fills. */
internal const val TOP_ART_SCALE = 0.85f

/** The same for a game's logo, which is wide and looks heavy at the full width. */
internal const val TOP_LOGO_SCALE = 0.65f

/** Where the floating picture is at one moment. [turn] and [nod] are degrees, [lift] is -1 to 1. */
internal data class FloatPose(val turn: Float, val nod: Float, val lift: Float) {
    operator fun times(share: Float) = FloatPose(turn * share, nod * share, lift * share)

    companion object {
        val Rest = FloatPose(0f, 0f, 0f)
    }
}

// Kept very small and slow on purpose: a wide swing made people feel seasick.
private const val MAX_TURN = 4f
private const val MAX_NOD = 1f
private const val TURN_SECONDS = 8.0
private const val NOD_SECONDS = 11.0
private const val LIFT_SECONDS = 4.6
private const val EASE_IN_SECONDS = 2.0

/** The pose [seconds] after the float began. It starts at rest and grows into the full swing. */
internal fun floatPose(seconds: Double): FloatPose {
    if (seconds <= 0.0) return FloatPose.Rest
    val x = (seconds / EASE_IN_SECONDS).coerceAtMost(1.0)
    val ease = x * x * (3 - 2 * x)
    fun wave(period: Double) = (sin(2 * PI * seconds / period) * ease).toFloat()
    return FloatPose(
        turn = wave(TURN_SECONDS) * MAX_TURN,
        nod = wave(NOD_SECONDS) * MAX_NOD,
        lift = wave(LIFT_SECONDS),
    )
}

/** Holds the current pose. Read it only inside a graphicsLayer block, so a frame redraws nothing. */
@Stable
internal class FloatMotion {
    var pose by mutableStateOf(FloatPose.Rest)
}

/**
 * How long a new picture stays still. While the player moves through a list the picture keeps
 * changing, so the float never starts and scrolling has the main thread to itself.
 */
private const val FLOAT_START_DELAY_MS = 600L

/** How long the menu must be still after a touch scroll before the picture moves again. */
private const val AFTER_SCROLL_MS = 250L
private const val PAUSE_SECONDS = 0.2
private const val RESUME_SECONDS = 0.8

/**
 * The slow bob and turn of the artwork screen's picture. Starts over at rest when [key] changes and
 * returns to rest when it stops being [enabled]. Both screens share one render thread, so the
 * picture also slows to a stop while the menu is scrolled by touch ([lastMenuScrollMs]).
 */
@Composable
internal fun rememberFloatMotion(key: Any?, enabled: Boolean, lastMenuScrollMs: () -> Long): FloatMotion {
    val motion = remember(key) { FloatMotion() }
    LaunchedEffect(motion, enabled) {
        if (!enabled) {
            val from = motion.pose
            if (from != FloatPose.Rest) animate(1f, 0f, animationSpec = tween(200)) { left, _ ->
                motion.pose = if (left == 0f) FloatPose.Rest else from * left
            }
            return@LaunchedEffect
        }
        delay(FLOAT_START_DELAY_MS)
        fun scrolling() = SystemClock.uptimeMillis() - lastMenuScrollMs() < AFTER_SCROLL_MS
        var seconds = 0.0
        var speed = 1.0
        var last = withFrameNanos { it }
        while (true) {
            if (speed == 0.0 && scrolling()) {
                while (scrolling()) delay(100)
                last = withFrameNanos { it }
            }
            withFrameNanos { now ->
                val step = ((now - last) / 1e9).coerceIn(0.0, 0.05)
                last = now
                speed = if (scrolling()) (speed - step / PAUSE_SECONDS).coerceAtLeast(0.0)
                else (speed + step / RESUME_SECONDS).coerceAtMost(1.0)
                seconds += step * speed
                motion.pose = floatPose(seconds)
            }
        }
    }
    return motion
}

/** Turns and bobs the content as one solid object, by [amount] of the full motion. */
internal fun Modifier.floating(motion: FloatMotion, amount: Float = 1f): Modifier = graphicsLayer {
    val pose = motion.pose
    rotationY = pose.turn * amount
    rotationX = pose.nod * amount
    translationY = pose.lift * amount * 3.dp.toPx()
    // Compose multiplies this by the density. The default of 8 is close enough to distort a wide logo.
    cameraDistance = 12f
}

/** Moves a layer that sits [depth] behind the picture, so a turned picture shows its edge. */
internal fun Modifier.behind(motion: FloatMotion, depth: Dp): Modifier = graphicsLayer {
    val pose = motion.pose
    translationX = -depth.toPx() * tan(Math.toRadians(pose.turn.toDouble())).toFloat()
    translationY = depth.toPx() * tan(Math.toRadians(pose.nod.toDouble())).toFloat()
    // Nothing to see when the picture faces the player.
    alpha = if (pose === FloatPose.Rest) 0f else 1f
}
