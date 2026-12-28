package com.gamelaunch.frontend.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.gamelaunch.frontend.R
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion
import kotlinx.coroutines.delay

private val OTTO_SIZE = 60.dp
/** How far he comes up: enough to show his smile, with his chin still behind the edge. */
private val OTTO_RISE = 54.dp

/**
 * Otto peeks up from behind whatever sits under this box, wiggles and ducks away. Runs each time
 * [cheers] goes up; he ducks early if the favorite is taken back. Decoration only: no focus, no touch.
 */
@Composable
fun BoxScope.OttoPeek(cheers: Int, isFavorite: Boolean) {
    // A count left from before this page was drawn (a rotation, say) is not a new cheer.
    val initial = remember { cheers }
    val isNew = cheers != initial
    val reduceMotion = LocalReduceMotion.current
    val rise = remember { Animatable(0f) }
    val tilt = remember { Animatable(0f) }
    LaunchedEffect(cheers, isFavorite) {
        if (isNew && isFavorite) {
            if (reduceMotion) {
                rise.snapTo(1f)
                delay(1_200)
            } else {
                rise.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                for (angle in listOf(-9f, 9f, -9f, 0f)) tilt.animateTo(angle, tween(170))
                delay(200)
            }
        }
        if (reduceMotion) rise.snapTo(0f) else rise.animateTo(0f, tween(220))
        tilt.snapTo(0f)
    }
    if (rise.value == 0f && !rise.isRunning) return
    Box(
        Modifier
            .matchParentSize()
            // Cut off only at the bottom, so his ears can reach above the row.
            .drawWithContent { clipRect(top = -size.height, bottom = size.height) { this@drawWithContent.drawContent() } },
        contentAlignment = BiasAlignment(-0.45f, 1f),
    ) {
        Image(
            painterResource(R.drawable.ic_otto_happy),
            contentDescription = null,
            modifier = Modifier
                .size(OTTO_SIZE)
                .graphicsLayer {
                    translationY = OTTO_SIZE.toPx() - OTTO_RISE.toPx() * rise.value
                    rotationZ = tilt.value
                },
        )
    }
}

private val HEART_PATHS = listOf(-48f to -20f, -32f to 26f, 38f to -30f, 48f to 20f, 0f to 46f)

/** Little hearts that fly out from the favorite button behind it. */
@Composable
fun BoxScope.HeartBurst(cheers: Int, color: Color) {
    // A count left from before this page was drawn (a rotation, say) is not a new cheer.
    val initial = remember { cheers }
    val isNew = cheers != initial
    val reduceMotion = LocalReduceMotion.current
    val fly = remember { Animatable(1f) }
    LaunchedEffect(cheers) {
        if (isNew && !reduceMotion) {
            fly.snapTo(0f)
            fly.animateTo(1f, tween(900))
        }
    }
    if (fly.value == 1f) return
    HEART_PATHS.forEach { (x, y) ->
        Icon(
            Icons.Default.Favorite,
            contentDescription = null,
            tint = color,
            modifier = Modifier
                .align(Alignment.Center)
                .size(16.dp)
                .graphicsLayer {
                    translationX = x.dp.toPx() * fly.value
                    translationY = y.dp.toPx() * fly.value
                    alpha = 1f - fly.value
                },
        )
    }
}
