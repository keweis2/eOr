package com.gamelaunch.frontend.ui.dualscreen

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

/** Where the floating picture is at one moment. [turn] and [nod] are degrees, [lift] is -1 to 1. */
internal data class FloatPose(val turn: Float, val nod: Float, val lift: Float) {
    companion object {
        val Rest = FloatPose(0f, 0f, 0f)
    }
}

private const val MAX_TURN = 20f
private const val MAX_NOD = 5f
private const val TURN_SECONDS = 5.6
private const val NOD_SECONDS = 7.4
private const val LIFT_SECONDS = 2.8
private const val EASE_IN_SECONDS = 1.4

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
internal class FloatMotion(val enabled: Boolean) {
    var pose by mutableStateOf(FloatPose.Rest)
}

/**
 * How long a new picture stays still. While the player moves through a list the picture keeps
 * changing, so the float never starts and scrolling has the main thread to itself.
 */
private const val FLOAT_START_DELAY_MS = 600L

/** The slow bob and turn of the artwork screen's picture. Starts over at rest when [key] changes. */
@Composable
internal fun rememberFloatMotion(key: Any?, enabled: Boolean): FloatMotion {
    val motion = remember(key, enabled) { FloatMotion(enabled) }
    if (enabled) {
        LaunchedEffect(motion) {
            delay(FLOAT_START_DELAY_MS)
            val start = withFrameNanos { it }
            while (true) withFrameNanos { now -> motion.pose = floatPose((now - start) / 1e9) }
        }
    }
    return motion
}

/** Turns and bobs the content as one solid object, by [amount] of the full motion. */
internal fun Modifier.floating(motion: FloatMotion, amount: Float = 1f): Modifier = graphicsLayer {
    val pose = motion.pose
    rotationY = pose.turn * amount
    rotationX = pose.nod * amount
    translationY = pose.lift * amount * 9.dp.toPx()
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
