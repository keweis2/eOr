package com.gamelaunch.frontend.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.gamelaunch.frontend.ui.perf.LocalReduceMotion

/** Provided at the root by AppTheme; read anywhere in the tree to choose light vs. dark colours. */
val LocalDarkMode = compositionLocalOf { false }

/** The active theme's background image, decoded (and blurred) for drawing; null when it has none. */
val LocalThemeWallpaper = compositionLocalOf<ImageBitmap?> { null }

// ── Light, playful liquid-glass + 3DS palette ───────────────────────────────
val LightBg   = Color(0xFFEDEFF4)   // very light cool grey base
val TileText  = Color(0xFF20242E)   // dark slate for labels on light/pastel tiles
val TileSub   = Color(0xFF5A6173)   // muted slate for subtitles
val BrandBlue = Color(0xFF3E7BFF)   // accent for selected chips / branding

// Cheerful 3DS-ish colours, for the confetti.
val TilePalette = listOf(
    Color(0xFF4FB7F5), // sky
    Color(0xFF7C8CFF), // periwinkle
    Color(0xFFB07BFF), // lavender
    Color(0xFFFF7AA8), // rose
    Color(0xFFFF9F66), // coral
    Color(0xFFFFC04D), // amber
    Color(0xFF3FD3A6), // mint
    Color(0xFF53CFE0), // teal
)

/** The old "Card colors" choices, from before themes. Only read to pick the closest theme, see [EorThemes.forLegacyCardColors]. */
enum class CardColorScheme {
    RAINBOW, BLACK_WHITE, MONOCHROME;
    companion object {
        fun fromName(name: String?): CardColorScheme =
            entries.firstOrNull { it.name == name } ?: RAINBOW
    }
}

/** True if dark text has more contrast than light text on [background] (WCAG contrast ratio). */
fun prefersDarkText(background: Color): Boolean {
    val bg = background.luminance()
    val onLight = (IceWhite.luminance() + 0.05f) / (bg + 0.05f)
    val onDark = (bg + 0.05f) / (TileText.luminance() + 0.05f)
    return onDark > onLight
}

// "Back-ease" bezier — overshoots past the target then settles, for a natural little bounce.
val BounceEasing = CubicBezierEasing(0.34f, 1.8f, 0.45f, 1f)
const val BounceDurationMs = 420


private data class GlowSlot(val alpha: Float, val cx: Float, val cy: Float, val radius: Float)

// Positions/strengths of the background glows, unchanged from the original hand-tuned layout.
private val DarkGlowSlots = listOf(
    GlowSlot(0.18f, 0.08f, 0.02f, 0.95f),
    GlowSlot(0.15f, 0.98f, 0.08f, 1.05f),
    GlowSlot(0.10f, 0.55f, 1.05f, 1.05f)
)
private val LightGlowSlots = listOf(
    GlowSlot(0.22f, 0.08f, 0.02f, 0.95f),
    GlowSlot(0.20f, 0.98f, 0.08f, 1.05f),
    GlowSlot(0.16f, 0.55f, 1.05f, 1.05f),
    GlowSlot(0.14f, 0.18f, 0.95f, 0.75f)
)

/**
 * Ambient background — light pastels in light mode, dark navy glows in dark mode, or the theme's
 * background photo when it has one. Set [patternSubdued] on busier screens (the game grid, game
 * detail) to dim that photo further so it doesn't compete with the foreground.
 */
@Composable
fun AmbientBackground(
    modifier: Modifier = Modifier,
    patternSubdued: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = LocalDarkMode.current
    val bg = if (dark) NavyBg else LightBg
    val theme = LocalEorTheme.current
    val wallpaper = theme.wallpaper
    val photo = LocalThemeWallpaper.current.takeIf { wallpaper != null }
    val glows = when {
        photo != null && !wallpaper!!.glows -> emptyList()
        dark -> theme.darkGlows
        else -> theme.lightGlows
    }
    val dim = if (photo == null) 0f else wallpaper!!.dimOver(dark, patternSubdued)
    Box(
        modifier
            .fillMaxSize()
            .background(bg)
            .drawBehind {
                if (photo != null) {
                    drawWallpaper(photo)
                    if (dim > 0f) drawRect(bg.copy(alpha = dim))
                }
                fun glow(color: Color, cx: Float, cy: Float, r: Float) = drawRect(
                    Brush.radialGradient(
                        colors = listOf(color, Color.Transparent),
                        center = Offset(size.width * cx, size.height * cy),
                        radius = size.minDimension * r
                    )
                )
                // Fixed slots (alpha, centre x/y, radius); colours come from the accent theme.
                val slots = if (dark) DarkGlowSlots else LightGlowSlots
                glows.take(slots.size).forEachIndexed { i, color ->
                    val (alpha, cx, cy, r) = slots[i]
                    glow(color.copy(alpha = alpha), cx, cy, r)
                }
            }
    ) {
        content()
    }
}

/** Colour of a page without a photo at mid-width and height [y] (0 to 1), as [AmbientBackground] draws it. */
internal fun ambientColorAt(page: Color, glows: List<Color>, dark: Boolean, y: Float): Color {
    val slots = if (dark) DarkGlowSlots else LightGlowSlots
    // Measured on a square: on other shapes the glows reach a little less far.
    return glows.take(slots.size).foldIndexed(page) { i, under, color ->
        val (alpha, cx, cy, r) = slots[i]
        val strength = (1f - kotlin.math.hypot(cx - 0.5f, cy - y) / r).coerceIn(0f, 1f)
        color.copy(alpha = alpha * strength).compositeOver(under)
    }
}

/** How much plain background is laid over the photo; busier screens ([subdued]) get a bit more. */
internal fun EorTheme.Wallpaper.dimOver(dark: Boolean, subdued: Boolean): Float {
    val base = if (dark) dimDark else dimLight
    return if (subdued) base + (1f - base) * 0.4f else base
}

/** Draws [image] centre-cropped to fill the whole area (like ContentScale.Crop). */
private fun DrawScope.drawWallpaper(image: ImageBitmap) {
    val scale = maxOf(size.width / image.width, size.height / image.height)
    val srcW = (size.width / scale).toInt().coerceIn(1, image.width)
    val srcH = (size.height / scale).toInt().coerceIn(1, image.height)
    drawImage(
        image = image,
        srcOffset = IntOffset((image.width - srcW) / 2, (image.height - srcH) / 2),
        srcSize = IntSize(srcW, srcH),
        dstSize = IntSize(size.width.toInt(), size.height.toInt()),
        filterQuality = FilterQuality.Low
    )
}

/**
 * Material 3 chip styling modifier for top tab bars, icon buttons, and category chips.
 * Uses Material 3 primary tint when selected, and surface container tones when unselected.
 */
@Composable
fun Modifier.glassChip(
    shape: Shape,
    selected: Boolean = false,
    accent: Color = BrandBlue
): Modifier {
    val dark = LocalDarkMode.current
    val containerColor = if (selected) {
        accent
    } else {
        if (dark) LocalEorTheme.current.darkSurfaces.chip else Color(0xFFE8ECF5)
    }
    val borderColor = if (selected) accent else if (dark) LocalEorTheme.current.darkSurfaces.chipBorder else Color(0xFFC8D2E6)
    val reduce = LocalReduceMotion.current
    val elevation = if (selected) (if (reduce) 4.dp else 8.dp) else (if (reduce) 1.dp else 2.dp)

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = if (selected) accent else Color.Black.copy(alpha = 0.2f),
            spotColor = if (selected) accent else Color.Black.copy(alpha = 0.2f),
            clip = false
        )
        .clip(shape)
        .background(containerColor)
        .border(
            width = if (selected) 1.5.dp else 1.dp,
            color = borderColor,
            shape = shape
        )
}
