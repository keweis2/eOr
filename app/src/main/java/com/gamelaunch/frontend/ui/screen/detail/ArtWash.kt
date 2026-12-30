package com.gamelaunch.frontend.ui.screen.detail

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.launch

/**
 * With two screens, how long a game's colors take to fade in and out. The game's page and the artwork
 * screen both use it, so they stay in step.
 */
internal const val ART_WASH_FADE_MS = 200

/** The colors a game's page is washed in: a base with a glow in two opposite corners. */
data class ArtWash(val background: Color, val glowTop: Color, val glowBottom: Color)

internal val BoxArtColors.wash get() = ArtWash(background, glowTop, glowBottom)

internal fun DrawScope.drawArtWash(wash: ArtWash) {
    drawRect(wash.background)
    fun glow(color: Color, x: Float, y: Float) = drawRect(
        Brush.radialGradient(
            listOf(color, color.copy(alpha = 0f)),
            center = Offset(size.width * x, size.height * y),
            radius = size.maxDimension * 0.6f,
        )
    )
    glow(wash.glowBottom, 0.95f, 0.95f)
    glow(wash.glowTop, 0.08f, 0.10f)
}

private fun mix(from: ArtWash, to: ArtWash, share: Float) = ArtWash(
    background = lerp(from.background, to.background, share),
    glowTop = lerp(from.glowTop, to.glowTop, share),
    glowBottom = lerp(from.glowBottom, to.glowBottom, share),
)

/**
 * [wash] over whatever is beneath, fading in when it appears and out when it becomes null. A change of
 * direction continues from where the fade is, and one game's colors blend straight into the next one's.
 */
@Composable
internal fun FadingArtWash(wash: ArtWash?, modifier: Modifier = Modifier) {
    // Already there on the first frame when coming back from a running game.
    val strength = remember { Animatable(if (wash != null) 1f else 0f) }
    val blend = remember { Animatable(1f) }
    var from by remember { mutableStateOf(wash) }
    var to by remember { mutableStateOf(wash) }
    LaunchedEffect(wash) {
        val old = from?.let { a -> to?.let { b -> mix(a, b, blend.value) } }
        if (wash != null && wash != to) {
            from = if (old == null || strength.value == 0f) wash else old
            to = wash
            blend.snapTo(if (from == wash) 1f else 0f)
        }
        launch { strength.animateTo(if (wash != null) 1f else 0f, tween(ART_WASH_FADE_MS)) }
        blend.animateTo(1f, tween(ART_WASH_FADE_MS))
    }
    Box(
        modifier
            .fillMaxSize()
            // Kept as one finished picture: a frame of the fade, or of the picture floating above,
            // doesn't paint the gradients again.
            .graphicsLayer {
                alpha = strength.value
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawBehind {
                val a = from ?: return@drawBehind
                val b = to ?: return@drawBehind
                drawArtWash(mix(a, b, blend.value))
            }
    )
}
