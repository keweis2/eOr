package com.gamelaunch.frontend.ui.dualscreen

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import coil.size.Size
import coil.transform.Transformation
import kotlin.math.roundToInt

/**
 * Turns a logo into its own soft shadow or glow: a small blurred silhouette covering the logo's
 * [boxWidth] x [boxHeight] area plus [margin] on every side (all in pixels). Made once per logo, so
 * a floating logo doesn't have to be blurred again for every frame.
 */
internal class LogoShadow(
    private val boxWidth: Int,
    private val boxHeight: Int,
    private val margin: Int,
    private val blur: Float,
    private val color: Int,
    private val opacity: Float,
) : Transformation {
    override val cacheKey = "logoShadow-$boxWidth-$boxHeight-$margin-$blur-$color-$opacity"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val width = ((boxWidth + 2 * margin) / SHRINK).coerceAtLeast(1)
        val height = ((boxHeight + 2 * margin) / SHRINK).coerceAtLeast(1)
        val fit = minOf(boxWidth.toFloat() / input.width, boxHeight.toFloat() / input.height) / SHRINK
        val halfWidth = input.width * fit / 2
        val halfHeight = input.height * fit / 2
        val out = createBitmap(width, height)
        Canvas(out).drawBitmap(
            input, null,
            RectF(width / 2f - halfWidth, height / 2f - halfHeight, width / 2f + halfWidth, height / 2f + halfHeight),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
        val pixels = IntArray(width * height)
        out.getPixels(pixels, 0, width, 0, 0, width, height)
        var alpha = FloatArray(pixels.size) { (pixels[it] ushr 24).toFloat() }
        // Three box blurs look the same as a Gaussian one.
        val radius = (blur / SHRINK / 2).roundToInt().coerceAtLeast(1)
        repeat(3) { alpha = blurRows(blurRows(alpha, width, height, radius), height, width, radius) }
        for (i in pixels.indices) {
            pixels[i] = ((alpha[i] * opacity).roundToInt().coerceIn(0, 255) shl 24) or (color and 0xFFFFFF)
        }
        out.setPixels(pixels, 0, width, 0, 0, width, height)
        return out
    }

    companion object {
        private const val SHRINK = 4

        /** Averages each value with its [radius] neighbors along the row. The result is turned on its side. */
        internal fun blurRows(src: FloatArray, width: Int, height: Int, radius: Int): FloatArray {
            val out = FloatArray(src.size)
            val span = 2 * radius + 1
            for (y in 0 until height) {
                val row = y * width
                var sum = 0f
                for (x in 0..minOf(radius, width - 1)) sum += src[row + x]
                for (x in 0 until width) {
                    out[x * height + y] = sum / span
                    if (x + radius + 1 < width) sum += src[row + x + radius + 1]
                    if (x - radius >= 0) sum -= src[row + x - radius]
                }
            }
            return out
        }
    }
}
