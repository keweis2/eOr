package com.gamelaunch.frontend.ui.launch

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.min

/** If no game has covered eOr by now, the cover goes away by itself. */
private const val GIVE_UP_MS = 4_000L

/** Draws [animation] over the whole page, and takes the cover away when eOr is left or returned to. */
@Composable
internal fun LaunchAnimationOverlay(animation: LaunchAnimation, allowed: Boolean) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, allowed) {
        animation.enabled = allowed
        // Stopped: the game is on top. Resumed: it closed again before it ever covered eOr.
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_RESUME) animation.clear()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            animation.enabled = false
            animation.clear()
        }
    }

    val cover = animation.cover ?: return
    val progress = remember(cover) { Animatable(0f) }
    LaunchedEffect(cover) {
        progress.animateTo(1f, tween(COVER_GROW_MS, easing = LinearEasing))
        delay(GIVE_UP_MS)
        animation.clear()
    }
    val color = cover.color ?: MaterialTheme.colorScheme.primary
    Canvas(
        Modifier
            .fillMaxSize()
            // Nothing behind the cover should react to a touch.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }
    ) {
        // Read while drawing: the page may be redrawn after the cover is gone, before it recomposes.
        if (animation.cover !== cover) return@Canvas
        val p = progress.value
        drawCircle(color, radius = hypot(size.width, size.height) / 2 * easeOut(p))

        val image = cover.image ?: return@Canvas
        val room = Size(size.width * 0.8f, size.height * 0.72f)
        val scale = min(room.width / image.width, room.height / image.height) * growth(p)
        val drawn = Size(image.width * scale, image.height * scale)
        val corner = Offset(center.x - drawn.width / 2, center.y - drawn.height / 2)
        val shape = Path().apply { addRoundRect(RoundRect(Rect(corner, drawn), CornerRadius(20.dp.toPx() * growth(p)))) }
        clipPath(shape) {
            drawImage(
                image,
                dstOffset = IntOffset(corner.x.toInt(), corner.y.toInt()),
                dstSize = IntSize(drawn.width.toInt() + 1, drawn.height.toInt() + 1),
                filterQuality = FilterQuality.Medium,
            )
        }
    }
}

private fun easeOut(p: Float) = 1f - (1f - p) * (1f - p)

/** The cover's size over time: from a third, a touch past full size, and back to it for a soft pop. */
internal fun growth(p: Float): Float {
    val t = p - 1f
    return 0.35f + 0.65f * (1f + 2.4f * t * t * t + 1.4f * t * t)
}
