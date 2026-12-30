package com.gamelaunch.frontend.ui.theme

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.util.LruCache
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import kotlin.math.ceil
import kotlin.math.pow

/**
 * Colours of a "soft" control: one that has the colour of the page behind it, so only a highlight
 * and a shade give it shape. [fill] is null when the page shows through unchanged.
 */
@Immutable
data class SoftColors(
    val fill: Color?,
    val text: Color,
    val highlight: Color,
    val shade: Color,
    /** Fainter text, for what is not selected. */
    val quietText: Color = text,
    /** Laid over a pushed-in control, which sets it apart where shadows hardly show, as on black. */
    val pressedTint: Color = Color.Transparent,
)

private fun contrast(a: Color, b: Color): Float {
    val levels = listOf(a.luminance(), b.luminance()).sorted()
    return (levels[1] + 0.05f) / (levels[0] + 0.05f)
}

/**
 * Text for any [background]: the app's usual dark or light, whichever reads better. On a mid-tone,
 * where neither is quite enough, it goes all the way to black or white.
 */
internal fun readableTextOn(background: Color): Color {
    val dark = prefersDarkText(background)
    val usual = if (dark) TileText else IceWhite
    if (contrast(usual, background) >= 4.5f) return usual
    return if (background.luminance() > 0.179f) Color.Black else Color.White
}

/** Soft colours for a control lying on [background]. */
fun softColors(background: Color, fill: Color? = null): SoftColors {
    // Perceived lightness: a light page needs a strong highlight, a dark one a strong shade.
    val light = background.luminance().pow(1f / 2.2f)
    val text = readableTextOn(background)
    // Both only as far as the text stays readable.
    val quiet = listOf(0.72f, 0.85f).map { text.copy(alpha = it) }
        .firstOrNull { contrast(it.compositeOver(background), background) >= 4.5f } ?: text
    val tint = listOf(0.14f, 0.08f).map { text.copy(alpha = it) }
        .firstOrNull { contrast(text, it.compositeOver(background)) >= 4.5f } ?: Color.Transparent
    return SoftColors(
        fill = fill,
        text = text,
        quietText = quiet,
        pressedTint = tint,
        highlight = Color.White.copy(alpha = 0.20f + 0.75f * light * light),
        shade = lerp(Color.Black, Color(0xFF2B4272), light).copy(alpha = 0.60f - 0.32f * light),
    )
}

/** The part of the page's height, from 0 at the top to 1, that the tabs or the system cards lie on. */
private val TabBand = 0.08f..0.28f
private val CardBand = 0.62f..0.95f

/**
 * Soft colours for the Home tabs, on an [AmbientBackground] page. Without a photo the tabs are
 * see-through, so they match the page exactly. A photo is too busy for that, so there they get the
 * photo's average colour in that area.
 */
@Composable
fun tabSoftColors(patternSubdued: Boolean): SoftColors {
    val photo = photoColour(TabBand, patternSubdued)
    val page = if (LocalDarkMode.current) NavyBg else LightBg
    return remember(photo, page) { if (photo == null) softColors(page) else softColors(photo, fill = photo) }
}

/** The same for the system cards. These are always filled, because the covers are tucked behind them. */
@Composable
fun cardSoftColors(): SoftColors {
    val photo = photoColour(CardBand, patternSubdued = false)
    val dark = LocalDarkMode.current
    val page = if (dark) NavyBg else LightBg
    val theme = LocalEorTheme.current
    return remember(photo, page, theme, dark) {
        val behind = photo ?: ambientColorAt(page, if (dark) theme.darkGlows else theme.lightGlows, dark, y = 0.8f)
        val soft = softColors(behind, fill = behind)
        // Cards are larger than tabs and lie over the covers, where the same glow and shadow look heavy.
        soft.fainter(0.6f)
    }
}

private fun SoftColors.fainter(by: Float) =
    copy(highlight = highlight.copy(alpha = highlight.alpha * by), shade = shade.copy(alpha = shade.alpha * by))

/** What the page's photo looks like on average within [band], or null on a page without one. */
@Composable
private fun photoColour(band: ClosedFloatingPointRange<Float>, patternSubdued: Boolean): Color? {
    val dark = LocalDarkMode.current
    val page = if (dark) NavyBg else LightBg
    val wallpaper = LocalEorTheme.current.wallpaper ?: return null
    val photo = LocalThemeWallpaper.current ?: return null
    val config = LocalConfiguration.current
    val aspect = config.screenWidthDp / config.screenHeightDp.coerceAtLeast(1).toFloat()
    val average = remember(photo, aspect, band) { averageColor(photo, aspect, band) }
    return page.copy(alpha = wallpaper.dimOver(dark, patternSubdued)).compositeOver(average)
}

/** Average colour of [image] in the [band] of its height, as cropped by the page background to [aspect]. */
internal fun averageColor(image: ImageBitmap, aspect: Float, band: ClosedFloatingPointRange<Float>): Color {
    val bitmap = image.asAndroidBitmap()
    val shownW = minOf(bitmap.width.toFloat(), bitmap.height * aspect)
    val shownH = minOf(bitmap.height.toFloat(), bitmap.width / aspect)
    val left = (bitmap.width - shownW) / 2f
    val top = (bitmap.height - shownH) / 2f
    var r = 0f; var g = 0f; var b = 0f
    val columns = 24
    val rows = 6
    for (row in 0 until rows) for (column in 0 until columns) {
        val x = left + shownW * (column + 0.5f) / columns
        val y = top + shownH * (band.start + (band.endInclusive - band.start) * (row + 0.5f) / rows)
        val pixel = Color(bitmap.getPixel(x.toInt().coerceIn(0, bitmap.width - 1), y.toInt().coerceIn(0, bitmap.height - 1)))
        r += pixel.red; g += pixel.green; b += pixel.blue
    }
    val count = (rows * columns).toFloat()
    return Color(r / count, g / count, b / count)
}

/**
 * Draws a raised, very rounded card behind the content, in the page's own colour. A sheen from the
 * top left and wide, blurred edges lift it off the page. The [selected] card gets a brighter edge
 * and a deeper shadow, and the others only a trace of one, so that it stands out.
 */
fun Modifier.softCard(colors: SoftColors, depth: Dp, selected: Boolean): Modifier = drawWithCache {
    val radius = size.minDimension * SoftCardCorner / 100f
    val d = depth.toPx() * if (selected) 1.5f else 1f
    val pad = ceil(d * 2.5f).toInt()
    val shadow = softShadow(size.width, size.height, radius, d, pad, if (selected) colors else colors.fainter(0.4f), inside = false)
    val edge = brighter(colors.fill ?: colors.text)
    val lit = prefersDarkText(colors.fill ?: colors.text)
    val sheen = Brush.linearGradient(
        listOf(Color.White.copy(alpha = if (lit) 0.6f else 0.07f), Color.White.copy(alpha = if (lit) 0.12f else 0f)),
        start = Offset.Zero, end = Offset(size.width, size.height),
    )
    val stroke = Stroke(3.dp.toPx())
    onDrawBehind {
        val corner = CornerRadius(radius)
        drawImage(shadow, Offset(-pad.toFloat(), -pad.toFloat()))
        colors.fill?.let { drawRoundRect(it, cornerRadius = corner) }
        drawRoundRect(sheen, cornerRadius = corner)
        if (selected) drawRoundRect(edge, cornerRadius = corner, style = stroke)
    }
}

/** [color] itself, only much lighter: a pale color becomes white. */
internal fun brighter(color: Color): Color = lerp(color, Color.White, 0.8f + 0.2f * color.luminance())

/** The soft card of a list row or panel, whose content and taps stay within its corners. */
fun Modifier.softCardSurface(colors: SoftColors, selected: Boolean = false): Modifier =
    softCard(colors, depth = 4.dp, selected = selected).clip(RoundedCornerShape(SoftCardCorner))

/** Corner of a soft card, in percent of its shorter side. */
internal const val SoftCardCorner = 22

/**
 * Draws a fully rounded soft shape behind the content: raised at [pressed] 0, pushed into the page
 * at 1. The shadows are drawn once into a picture, then only faded, so they cost almost nothing per
 * frame and look the same on every Android version.
 */
fun Modifier.softPill(colors: SoftColors, depth: Dp, pressed: () -> Float): Modifier = drawWithCache {
    val d = depth.toPx()
    val pad = ceil(d * 2.5f).toInt()
    val raised = softShadow(size.width, size.height, size.minDimension / 2f, d, pad, colors, inside = false)
    val sunken = softShadow(size.width, size.height, size.minDimension / 2f, d, pad, colors, inside = true)
    val topLeft = Offset(-pad.toFloat(), -pad.toFloat())
    onDrawBehind {
        val p = pressed().coerceIn(0f, 1f)
        colors.fill?.let { drawRoundRect(it, cornerRadius = CornerRadius(size.minDimension / 2f)) }
        if (p < 1f) drawImage(raised, topLeft, alpha = 1f - p)
        if (p > 0f) {
            drawRoundRect(colors.pressedTint, cornerRadius = CornerRadius(size.minDimension / 2f), alpha = p)
            drawImage(sunken, topLeft, alpha = p)
        }
    }
}

private data class ShadowKey(
    val width: Float, val height: Float, val radius: Float, val depth: Float, val pad: Int,
    val highlight: Color, val shade: Color, val inside: Boolean,
)

/** The latest shadows. Cards of one size share theirs, so a card scrolling in has nothing to blur. */
private val shadows = LruCache<ShadowKey, ImageBitmap>(16)

private fun softShadow(
    width: Float, height: Float, radius: Float, depth: Float, pad: Int, colors: SoftColors, inside: Boolean,
): ImageBitmap {
    val key = ShadowKey(width, height, radius, depth, pad, colors.highlight, colors.shade, inside)
    return shadows[key] ?: drawSoftShadow(width, height, radius, depth, pad, colors, inside).also { shadows.put(key, it) }
}

private fun drawSoftShadow(
    width: Float, height: Float, radius: Float, depth: Float, pad: Int, colors: SoftColors, inside: Boolean,
): ImageBitmap {
    val bitmap = createBitmap(
        (ceil(width).toInt() + 2 * pad).coerceAtLeast(1), (ceil(height).toInt() + 2 * pad).coerceAtLeast(1),
    )
    if (width <= 0f || height <= 0f || depth <= 0f) return bitmap.asImageBitmap()
    val canvas = android.graphics.Canvas(bitmap)
    val shape = Path().apply {
        addRoundRect(RectF(pad.toFloat(), pad.toFloat(), pad + width, pad + height), radius, radius, Path.Direction.CW)
    }
    val around = Path(shape).apply {
        fillType = Path.FillType.EVEN_ODD
        addRect(RectF(-pad * 2f, -pad * 2f, bitmap.width + pad * 2f, bitmap.height + pad * 2f), Path.Direction.CW)
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { maskFilter = BlurMaskFilter(depth, BlurMaskFilter.Blur.NORMAL) }
    fun cast(path: Path, color: Color, offset: Float) {
        paint.color = color.toArgb()
        canvas.save()
        canvas.translate(offset, offset)
        canvas.drawPath(path, paint)
        canvas.restore()
    }
    // Light comes from the top left. A raised shape casts its shadow outwards; a sunken one is
    // shaded by its own rim, so its surroundings cast inwards.
    val caster = if (inside) around else shape
    val offset = depth * 0.7f
    cast(caster, colors.highlight, -offset)
    cast(caster, colors.shade, offset)
    canvas.drawPath(if (inside) around else shape, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    })
    return bitmap.asImageBitmap()
}
