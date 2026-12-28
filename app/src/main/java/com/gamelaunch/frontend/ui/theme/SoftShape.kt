package com.gamelaunch.frontend.ui.theme

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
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
)

/**
 * Text for any [background]: the app's usual dark or light, whichever reads better. On a mid-tone,
 * where neither is quite enough, it goes all the way to black or white.
 */
internal fun readableTextOn(background: Color): Color {
    val dark = prefersDarkText(background)
    val usual = if (dark) TileText else IceWhite
    val levels = listOf(usual.luminance(), background.luminance()).sorted()
    if ((levels[1] + 0.05f) / (levels[0] + 0.05f) >= 4.5f) return usual
    return if (background.luminance() > 0.179f) Color.Black else Color.White
}

/** Soft colours for a control lying on [background]. */
fun softColors(background: Color, fill: Color? = null): SoftColors {
    // Perceived lightness: a light page needs a strong highlight, a dark one a strong shade.
    val light = background.luminance().pow(1f / 2.2f)
    return SoftColors(
        fill = fill,
        text = readableTextOn(background),
        highlight = Color.White.copy(alpha = 0.20f + 0.75f * light * light),
        shade = lerp(Color.Black, Color(0xFF2B4272), light).copy(alpha = 0.60f - 0.32f * light),
    )
}

/**
 * Soft colours for the Home tabs, which lie near the top of an [AmbientBackground] page. Without a photo the
 * control is see-through, so it matches the page exactly. A photo is too busy for that, so there it
 * gets the photo's average colour in that area.
 */
@Composable
fun tabSoftColors(patternSubdued: Boolean): SoftColors {
    val dark = LocalDarkMode.current
    val page = if (dark) NavyBg else LightBg
    val wallpaper = LocalEorTheme.current.wallpaper
    val photo = LocalThemeWallpaper.current.takeIf { wallpaper != null }
    val config = LocalConfiguration.current
    val aspect = config.screenWidthDp / config.screenHeightDp.coerceAtLeast(1).toFloat()
    val photoColor = remember(photo, aspect) { photo?.let { averageTabColor(it, aspect) } }
    return remember(page, photoColor, wallpaper, patternSubdued, dark) {
        if (photoColor == null) softColors(page)
        else {
            val seen = page.copy(alpha = wallpaper!!.dimOver(dark, patternSubdued)).compositeOver(photoColor)
            softColors(seen, fill = seen)
        }
    }
}

/** Average colour of [image] around the Home tabs, under the header, as cropped by the page background to [aspect]. */
internal fun averageTabColor(image: ImageBitmap, aspect: Float): Color {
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
        val y = top + shownH * (0.08f + 0.2f * (row + 0.5f) / rows)
        val pixel = Color(bitmap.getPixel(x.toInt().coerceIn(0, bitmap.width - 1), y.toInt().coerceIn(0, bitmap.height - 1)))
        r += pixel.red; g += pixel.green; b += pixel.blue
    }
    val count = (rows * columns).toFloat()
    return Color(r / count, g / count, b / count)
}

/**
 * Draws a fully rounded soft shape behind the content: raised at [pressed] 0, pushed into the page
 * at 1. The shadows are drawn once into a picture, then only faded, so they cost almost nothing per
 * frame and look the same on every Android version.
 */
fun Modifier.softPill(colors: SoftColors, depth: Dp, pressed: () -> Float): Modifier = drawWithCache {
    val d = depth.toPx()
    val pad = ceil(d * 2.5f).toInt()
    val raised = softShadow(size.width, size.height, d, pad, colors, inside = false)
    val sunken = softShadow(size.width, size.height, d, pad, colors, inside = true)
    val topLeft = Offset(-pad.toFloat(), -pad.toFloat())
    onDrawBehind {
        val p = pressed().coerceIn(0f, 1f)
        colors.fill?.let { drawRoundRect(it, cornerRadius = CornerRadius(size.minDimension / 2f)) }
        if (p < 1f) drawImage(raised, topLeft, alpha = 1f - p)
        if (p > 0f) drawImage(sunken, topLeft, alpha = p)
    }
}

private fun softShadow(
    width: Float, height: Float, depth: Float, pad: Int, colors: SoftColors, inside: Boolean,
): ImageBitmap {
    val bitmap = createBitmap(
        (ceil(width).toInt() + 2 * pad).coerceAtLeast(1), (ceil(height).toInt() + 2 * pad).coerceAtLeast(1),
    )
    if (width <= 0f || height <= 0f || depth <= 0f) return bitmap.asImageBitmap()
    val canvas = android.graphics.Canvas(bitmap)
    val radius = minOf(width, height) / 2f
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
