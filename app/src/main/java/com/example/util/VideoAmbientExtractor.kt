package com.example.util

import android.graphics.Bitmap
import android.view.TextureView
import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min

data class VideoAmbientColors(
    val topLeft: Color = Color.Black,
    val topRight: Color = Color.Black,
    val bottomLeft: Color = Color.Black,
    val bottomRight: Color = Color.Black
) {
    val isDark: Boolean
        get() = topLeft == Color.Black &&
            topRight == Color.Black &&
            bottomLeft == Color.Black &&
            bottomRight == Color.Black
}

object VideoAmbientExtractor {

    const val SAMPLE_WIDTH = 32
    const val SAMPLE_HEIGHT = 18

    /**
     * Captures a tiny low-res copy of the current TextureView frame into a reusable bitmap
     * and extracts four quadrant ambient glow colors without blocking playback.
     */
    fun sampleFromTextureView(
        textureView: TextureView,
        reusableBitmap: Bitmap
    ): VideoAmbientColors? {
        if (!textureView.isAvailable || textureView.width <= 0 || textureView.height <= 0) {
            return null
        }
        val frame = runCatching { textureView.getBitmap(reusableBitmap) }.getOrNull() ?: return null
        val w = frame.width
        val h = frame.height
        if (w <= 0 || h <= 0) return null
        val pixels = IntArray(w * h)
        frame.getPixels(pixels, 0, w, 0, 0, w, h)
        return computeAmbientColorsFromPixels(pixels, w, h)
    }

    fun computeAmbientColorsFromPixels(
        pixels: IntArray,
        width: Int,
        height: Int
    ): VideoAmbientColors {
        if (width <= 0 || height <= 0 || pixels.size < width * height) {
            return VideoAmbientColors()
        }
        val midX = (width / 2).coerceAtLeast(1)
        val midY = (height / 2).coerceAtLeast(1)

        var rTL = 0L; var gTL = 0L; var bTL = 0L; var cTL = 0L
        var rTR = 0L; var gTR = 0L; var bTR = 0L; var cTR = 0L
        var rBL = 0L; var gBL = 0L; var bBL = 0L; var cBL = 0L
        var rBR = 0L; var gBR = 0L; var bBR = 0L; var cBR = 0L

        for (y in 0 until height) {
            val rowOffset = y * width
            val topHalf = y < midY
            for (x in 0 until width) {
                val px = pixels[rowOffset + x]
                val r = ((px shr 16) and 0xFF).toLong()
                val g = ((px shr 8) and 0xFF).toLong()
                val b = (px and 0xFF).toLong()
                val leftHalf = x < midX
                when {
                    topHalf && leftHalf -> {
                        rTL += r; gTL += g; bTL += b; cTL++
                    }
                    topHalf && !leftHalf -> {
                        rTR += r; gTR += g; bTR += b; cTR++
                    }
                    !topHalf && leftHalf -> {
                        rBL += r; gBL += g; bBL += b; cBL++
                    }
                    else -> {
                        rBR += r; gBR += g; bBR += b; cBR++
                    }
                }
            }
        }

        return VideoAmbientColors(
            topLeft = buildAmbientColor(rTL, gTL, bTL, cTL),
            topRight = buildAmbientColor(rTR, gTR, bTR, cTR),
            bottomLeft = buildAmbientColor(rBL, gBL, bBL, cBL),
            bottomRight = buildAmbientColor(rBR, gBR, bBR, cBR)
        )
    }

    private fun buildAmbientColor(rSum: Long, gSum: Long, bSum: Long, count: Long): Color {
        if (count <= 0L) return Color.Black
        var r = (rSum / count.toFloat()) / 255f
        var g = (gSum / count.toFloat()) / 255f
        var b = (bSum / count.toFloat()) / 255f

        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        // Gently boost chroma slightly so washed-out scenes still cast pleasant colored ambient light
        if (maxC > 0.08f && (maxC - minC) > 0.02f) {
            val avg = (r + g + b) / 3f
            val boost = 1.25f
            r = (avg + (r - avg) * boost).coerceIn(0f, 1f)
            g = (avg + (g - avg) * boost).coerceIn(0f, 1f)
            b = (avg + (b - avg) * boost).coerceIn(0f, 1f)
        }
        return Color(red = r, green = g, blue = b, alpha = 1f)
    }
}
