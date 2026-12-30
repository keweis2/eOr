package com.gamelaunch.frontend.ui.screen.detail

import android.graphics.drawable.BitmapDrawable
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The two hues (0-360) that stand out most on a cover. */
internal data class BoxArtHues(val main: Float, val second: Float)

/** Game page colors made from a cover: a soft wash for the page and a bright Play button. */
internal data class BoxArtColors(
    val background: Color,
    val glowTop: Color,
    val glowBottom: Color,
    val play: Color,
    val onPlay: Color,
    val card: Color,
    val text: Color,
    val textSecondary: Color,
    val label: Color,
) {
    /** The app's scheme with this page's text and cards tinted to match. */
    fun applyTo(scheme: ColorScheme) = scheme.copy(
        primary = label,
        onPrimary = if (contrast(label, Color.White) >= MIN_CONTRAST) Color.White else Color.Black,
        onSurface = text,
        onSurfaceVariant = textSecondary,
        surfaceVariant = card,
        surfaceContainerHigh = card,
    )
}

/** Contrast that stays readable at any text size (WCAG AA). */
internal const val MIN_CONTRAST = 4.5f

internal fun contrast(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (max(x, y) + 0.05f) / (min(x, y) + 0.05f)
}

private const val BINS = 24

/**
 * Finds the main hues in [pixels] (ARGB), weighting vivid pixels most so a mostly black cover still
 * gets its accent. Returns null for a cover with no real color, which keeps the app's own theme.
 */
internal fun boxArtHues(pixels: IntArray): BoxArtHues? {
    val weight = FloatArray(BINS)
    val hueSum = FloatArray(BINS)
    var opaque = 0
    for (p in pixels) {
        if ((p ushr 24) < 128) continue // 3D boxes have see-through edges.
        opaque++
        val r = ((p shr 16) and 0xFF) / 255f
        val g = ((p shr 8) and 0xFF) / 255f
        val b = (p and 0xFF) / 255f
        val hi = max(r, max(g, b))
        val chroma = hi - min(r, min(g, b))
        if (chroma < 0.18f) continue
        val sector = when (hi) {
            r -> ((g - b) / chroma + 6f) % 6f
            g -> (b - r) / chroma + 2f
            else -> (r - g) / chroma + 4f
        }
        val hue = sector * 60f
        val bin = (hue / 360f * BINS).toInt().coerceIn(0, BINS - 1)
        weight[bin] += chroma
        hueSum[bin] += chroma * hue
    }
    if (opaque == 0 || weight.sum() / opaque < 0.01f) return null

    // Count neighbors too, so one color split across two bins isn't beaten by a smaller one.
    fun score(i: Int) = weight[i] + (weight[(i + 1) % BINS] + weight[(i + BINS - 1) % BINS]) / 2
    fun hue(i: Int) = if (weight[i] > 0f) hueSum[i] / weight[i] else (i + 0.5f) * 360f / BINS
    fun distance(a: Int, b: Int) = abs(a - b).let { min(it, BINS - it) }

    val first = (0 until BINS).maxByOrNull { score(it) } ?: return null
    val second = (0 until BINS).filter { distance(it, first) >= 3 }.maxByOrNull { score(it) }
    val main = hue(first)
    return BoxArtHues(
        main = main,
        second = if (second != null && score(second) > score(first) * 0.15f) hue(second) else (main + 30f) % 360f,
    )
}

internal fun boxArtColors(hues: BoxArtHues, dark: Boolean): BoxArtColors {
    fun main(s: Float, l: Float) = Color.hsl(hues.main, s, l)
    val glowTop = if (dark) main(0.55f, 0.24f) else main(0.75f, 0.84f)
    val glowBottom = Color.hsl(hues.second, if (dark) 0.5f else 0.7f, if (dark) 0.20f else 0.86f)

    // White lettering where the color can carry it; bright colors (orange, green) get dark lettering.
    val playSaturation = if (hues.main in 72f..162f) 0.6f else 0.85f // Pure green turns neon.
    var play = main(playSaturation, 0.55f)
    val onPlay: Color
    if (contrast(play, Color.White) >= 3.5f) {
        play = readable(0.55f, -0.005f, Color.White) { main(playSaturation, it) }
        onPlay = Color.White
    } else {
        onPlay = main(0.6f, 0.08f)
        play = readable(0.55f, 0.005f, onPlay) { main(playSaturation, it) }
    }
    // Labels sit on the page, so check them against the glow closest to them in brightness.
    val against = listOf(glowTop, glowBottom).let { if (dark) it.maxBy { c -> c.luminance() } else it.minBy { c -> c.luminance() } }
    return BoxArtColors(
        background = if (dark) main(0.35f, 0.10f) else main(0.6f, 0.93f),
        glowTop = glowTop,
        glowBottom = glowBottom,
        play = play,
        onPlay = onPlay,
        card = if (dark) main(0.3f, 0.15f) else main(0.6f, 0.975f),
        text = if (dark) Color.White else main(0.35f, 0.13f),
        textSecondary = if (dark) main(0.6f, 0.93f) else main(0.25f, 0.24f),
        label = readable(if (dark) 0.65f else 0.42f, if (dark) 0.005f else -0.005f, against) { main(0.7f, it) },
    )
}

/** Moves lightness from [start] by [step] until the color is readable against [other]. */
private inline fun readable(start: Float, step: Float, other: Color, color: (Float) -> Color): Color {
    var l = start
    while (contrast(color(l), other) < MIN_CONTRAST && l + step in 0f..1f) l += step
    return color(l)
}

/** What the cover at [art] gave: [hues] is null if it has no real color or didn't load. */
private data class ReadCover(val art: String, val hues: BoxArtHues?)

/** [colors] is null until the cover loads and if it has none; [ready] tells the two apart. */
internal data class CoverColors(val colors: BoxArtColors?, val ready: Boolean)

/** Colors from the cover at [art] (a file path or URL). */
@Composable
internal fun rememberBoxArtColors(art: String?, dark: Boolean): CoverColors {
    val context = LocalContext.current
    val cover by produceState<ReadCover?>(null, art) {
        value = null
        if (art == null) return@produceState
        val request = ImageRequest.Builder(context)
            .data(art)
            .size(64)
            .allowHardware(false) // Pixels of a hardware bitmap can't be read.
            .memoryCacheKey("$art#colors")
            .build()
        val bitmap = ((context.imageLoader.execute(request) as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
        value = ReadCover(art, if (bitmap == null) null else withContext(Dispatchers.Default) {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            boxArtHues(pixels)
        })
    }
    val hues = cover?.hues
    val colors = remember(hues, dark) { hues?.let { boxArtColors(it, dark) } }
    return CoverColors(colors, ready = art == null || cover?.art == art)
}
