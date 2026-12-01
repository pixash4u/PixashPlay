package com.example.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Immutable
data class PixashAuroraPalette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val quaternary: Color,
    val accent: Color
)

@Immutable
data class ArtworkAppearanceState(
    val key: String? = null,
    val rawBitmap: Bitmap? = null,
    val blurredFallbackBitmap: Bitmap? = null,
    val palette: PixashAuroraPalette
)

fun defaultDarkAuroraPalette(): PixashAuroraPalette = PixashAuroraPalette(
    primary = Color(0xFF8B5CF6),     // Vivid Violet
    secondary = Color(0xFF3B82F6),   // Electric Blue
    tertiary = Color(0xFFEC4899),    // Vivid Pink
    quaternary = Color(0xFF06B6D4),  // Luminous Cyan
    accent = Color(0xFF22D3EE)       // Bright Cyan Accent
)

fun defaultLightAuroraPalette(): PixashAuroraPalette = PixashAuroraPalette(
    primary = Color(0xFFC4B5FD),     // Pastel Lavender
    secondary = Color(0xFF93C5FD),   // Soft Sky Blue
    tertiary = Color(0xFFF9A8D4),    // Pastel Rose Pink
    quaternary = Color(0xFF99F6E4),  // Soft Aqua Mint
    accent = Color(0xFF7C3AED)       // Crisp Violet Accent
)

/**
 * Normalizes extracted artwork colors so dark covers never turn muddy black
 * and light-mode aurora stays airy and pastel.
 */
fun normalizeAuroraColor(color: Color, isLightTheme: Boolean): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    if (isLightTheme) {
        hsl[1] = hsl[1].coerceIn(0.45f, 0.85f)
        hsl[2] = hsl[2].coerceIn(0.68f, 0.84f)
    } else {
        hsl[1] = hsl[1].coerceIn(0.55f, 0.96f)
        hsl[2] = hsl[2].coerceIn(0.46f, 0.66f)
    }
    return Color(ColorUtils.HSLToColor(hsl))
}

fun normalizeAccentColor(color: Color, isLightTheme: Boolean): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    if (isLightTheme) {
        hsl[1] = hsl[1].coerceIn(0.62f, 0.95f)
        hsl[2] = hsl[2].coerceIn(0.40f, 0.56f)
    } else {
        hsl[1] = hsl[1].coerceIn(0.68f, 1.0f)
        hsl[2] = hsl[2].coerceIn(0.58f, 0.74f)
    }
    return Color(ColorUtils.HSLToColor(hsl))
}

fun extractPaletteFromBitmap(bitmap: Bitmap, isLightTheme: Boolean): PixashAuroraPalette {
    val palette = Palette.from(bitmap)
        .maximumColorCount(16)
        .generate()

    val fallback = if (isLightTheme) defaultLightAuroraPalette() else defaultDarkAuroraPalette()

    val candidates = listOfNotNull(
        palette.vibrantSwatch?.rgb,
        palette.lightVibrantSwatch?.rgb,
        palette.darkVibrantSwatch?.rgb,
        palette.dominantSwatch?.rgb,
        palette.mutedSwatch?.rgb,
        palette.lightMutedSwatch?.rgb
    ).distinct()

    if (candidates.isEmpty()) return fallback

    val c1 = normalizeAuroraColor(Color(candidates[0]), isLightTheme)
    val c2 = if (candidates.size > 1) {
        normalizeAuroraColor(Color(candidates[1]), isLightTheme)
    } else {
        shiftHue(c1, 48f, isLightTheme)
    }
    val c3 = if (candidates.size > 2) {
        normalizeAuroraColor(Color(candidates[2]), isLightTheme)
    } else {
        shiftHue(c1, -55f, isLightTheme)
    }
    val c4 = if (candidates.size > 3) {
        normalizeAuroraColor(Color(candidates[3]), isLightTheme)
    } else {
        shiftHue(c2, 115f, isLightTheme)
    }

    val rawAccent = palette.vibrantSwatch?.rgb
        ?: palette.lightVibrantSwatch?.rgb
        ?: palette.dominantSwatch?.rgb
        ?: candidates[0]
    val accent = normalizeAccentColor(Color(rawAccent), isLightTheme)

    return PixashAuroraPalette(
        primary = c1,
        secondary = c2,
        tertiary = c3,
        quaternary = c4,
        accent = accent
    )
}

private fun shiftHue(color: Color, degrees: Float, isLightTheme: Boolean): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    hsl[0] = ((hsl[0] + degrees) % 360f + 360f) % 360f
    return normalizeAuroraColor(Color(ColorUtils.HSLToColor(hsl)), isLightTheme)
}

private data class CachedMediaAppearance(
    val rawBitmap: Bitmap,
    val blurredFallbackBitmap: Bitmap?,
    val palette: PixashAuroraPalette
)

private object ArtworkAppearanceCache {
    val cache = object : LruCache<String, CachedMediaAppearance>(24) {}
}

fun isLowEndHardware(context: Context): Boolean {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val isLowRam = am?.isLowRamDevice == true
    val cores = Runtime.getRuntime().availableProcessors()
    return isLowRam || cores <= 4
}

private object BlurredArtCache {
    val cache = object : LruCache<String, Bitmap>(6) {}
}

@Composable
fun rememberBlurredArtForUri(
    @Suppress("UNUSED_PARAMETER") artUri: String?,
    @Suppress("UNUSED_PARAMETER") mediaUri: String?,
    @Suppress("UNUSED_PARAMETER") mediaId: Long,
    @Suppress("UNUSED_PARAMETER") isVideo: Boolean,
    @Suppress("UNUSED_PARAMETER") enabled: Boolean
): Bitmap? = null

@Composable
fun rememberActiveMediaAppearance(
    @Suppress("UNUSED_PARAMETER") artUri: String?,
    @Suppress("UNUSED_PARAMETER") mediaUri: String?,
    @Suppress("UNUSED_PARAMETER") mediaId: Long,
    @Suppress("UNUSED_PARAMETER") isVideo: Boolean,
    isLightTheme: Boolean
): ArtworkAppearanceState {
    return remember(isLightTheme) {
        ArtworkAppearanceState(
            key = null,
            rawBitmap = null,
            blurredFallbackBitmap = null,
            palette = if (isLightTheme) defaultLightAuroraPalette() else defaultDarkAuroraPalette()
        )
    }
}

private fun loadCompactArtworkBitmap(
    context: Context,
    artUri: String?,
    mediaUri: String?,
    mediaId: Long,
    isVideo: Boolean
): Bitmap? {
    if (isVideo) {
        val target = mediaUri ?: artUri ?: return null
        val parsed = Uri.parse(target)
        val thumb = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(parsed, Size(192, 192), null)
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Video.Thumbnails.getThumbnail(
                    context.contentResolver,
                    mediaId,
                    MediaStore.Video.Thumbnails.MINI_KIND,
                    null
                )
            }
        }.getOrNull()
        if (thumb != null) return scaleToMax(thumb, 200)
    }

    if (!artUri.isNullOrBlank()) {
        val decoded = decodeSampledUriBitmap(context, Uri.parse(artUri), maxDim = 200)
        if (decoded != null) return decoded
    }

    if (!mediaUri.isNullOrBlank()) {
        val retriever = MediaMetadataRetriever()
        val retrieved = runCatching {
            val uri = Uri.parse(mediaUri)
            val scheme = uri.scheme?.lowercase().orEmpty()
            if (scheme == "http" || scheme == "https" || scheme == "rtsp") {
                return@runCatching null
            }
            retriever.setDataSource(context, uri)
            if (isVideo) {
                retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } else {
                retriever.embeddedPicture?.let { bytes ->
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }
        }.getOrNull()
        runCatching { retriever.release() }
        if (retrieved != null) return scaleToMax(retrieved, 200)
    }
    return null
}

private fun decodeSampledUriBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    var sample = 1
    val largest = maxOf(opts.outWidth, opts.outHeight)
    while (largest / sample > maxDim * 2) {
        sample *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
    }?.let { scaleToMax(it, maxDim) }
}.getOrNull()

private fun scaleToMax(src: Bitmap, maxDim: Int): Bitmap {
    val w = src.width.coerceAtLeast(1)
    val h = src.height.coerceAtLeast(1)
    if (w <= maxDim && h <= maxDim) {
        return if (src.config == Bitmap.Config.ARGB_8888) src
        else src.copy(Bitmap.Config.ARGB_8888, false)
    }
    val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
    val nw = (w * ratio).toInt().coerceAtLeast(1)
    val nh = (h * ratio).toInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(src, nw, nh, true)
    if (scaled !== src) src.recycle()
    return if (scaled.config == Bitmap.Config.ARGB_8888) scaled
    else scaled.copy(Bitmap.Config.ARGB_8888, false).also { if (it !== scaled) scaled.recycle() }
}

/**
 * Pure Kotlin StackBlur for Android < 12 cover artwork backdrop (equivalent to heavy 60dp blur on compact bitmaps).
 */
fun fastStackBlur(sentBitmap: Bitmap, radius: Int): Bitmap {
    val bitmap = sentBitmap.copy(Bitmap.Config.ARGB_8888, true)
    if (radius < 1) return bitmap

    val w = bitmap.width
    val h = bitmap.height
    val pix = IntArray(w * h)
    bitmap.getPixels(pix, 0, w, 0, 0, w, h)

    val wm = w - 1
    val hm = h - 1
    val wh = w * h
    val div = radius + radius + 1

    val r = IntArray(wh)
    val g = IntArray(wh)
    val b = IntArray(wh)
    var rsum: Int
    var gsum: Int
    var bsum: Int
    var x: Int
    var y: Int
    var i: Int
    var p: Int
    var yp: Int
    var yi: Int
    var yw: Int
    val vmin = IntArray(maxOf(w, h))

    var divsum = (div + 1) shr 1
    divsum *= divsum
    val dv = IntArray(256 * divsum)
    i = 0
    while (i < 256 * divsum) {
        dv[i] = i / divsum
        i++
    }

    yw = 0
    yi = 0

    val stack = Array(div) { IntArray(3) }
    var stackpointer: Int
    var stackstart: Int
    var sir: IntArray
    var rbs: Int
    val r1 = radius + 1
    var routsum: Int
    var goutsum: Int
    var boutsum: Int
    var rinsum: Int
    var ginsum: Int
    var binsum: Int

    y = 0
    while (y < h) {
        bsum = 0
        gsum = 0
        rsum = 0
        boutsum = 0
        goutsum = 0
        routsum = 0
        binsum = 0
        ginsum = 0
        rinsum = 0
        i = -radius
        while (i <= radius) {
            p = pix[yi + minOf(wm, maxOf(i, 0))]
            sir = stack[i + radius]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff
            rbs = r1 - abs(i)
            rsum += sir[0] * rbs
            gsum += sir[1] * rbs
            bsum += sir[2] * rbs
            if (i > 0) {
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
            } else {
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]
            }
            i++
        }
        stackpointer = radius
        x = 0
        while (x < w) {
            r[yi] = dv[rsum]
            g[yi] = dv[gsum]
            b[yi] = dv[bsum]
            rsum -= routsum
            gsum -= goutsum
            bsum -= boutsum
            stackstart = stackpointer - radius + div
            sir = stack[stackstart % div]
            routsum -= sir[0]
            goutsum -= sir[1]
            boutsum -= sir[2]
            if (y == 0) vmin[x] = minOf(x + radius + 1, wm)
            p = pix[yw + vmin[x]]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff
            rinsum += sir[0]
            ginsum += sir[1]
            binsum += sir[2]
            rsum += rinsum
            gsum += ginsum
            bsum += binsum
            stackpointer = (stackpointer + 1) % div
            sir = stack[stackpointer % div]
            routsum += sir[0]
            goutsum += sir[1]
            boutsum += sir[2]
            rinsum -= sir[0]
            ginsum -= sir[1]
            binsum -= sir[2]
            yi++
            x++
        }
        yw += w
        y++
    }

    x = 0
    while (x < w) {
        bsum = 0
        gsum = 0
        rsum = 0
        boutsum = 0
        goutsum = 0
        routsum = 0
        binsum = 0
        ginsum = 0
        rinsum = 0
        yp = -radius * w
        i = -radius
        while (i <= radius) {
            yi = maxOf(0, yp) + x
            sir = stack[i + radius]
            sir[0] = r[yi]
            sir[1] = g[yi]
            sir[2] = b[yi]
            rbs = r1 - abs(i)
            rsum += r[yi] * rbs
            gsum += g[yi] * rbs
            bsum += b[yi] * rbs
            if (i > 0) {
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
            } else {
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]
            }
            if (i < hm) yp += w
            i++
        }
        yi = x
        stackpointer = radius
        y = 0
        while (y < h) {
            pix[yi] = (0xff shl 24) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
            rsum -= routsum
            gsum -= goutsum
            bsum -= boutsum
            stackstart = stackpointer - radius + div
            sir = stack[stackstart % div]
            routsum -= sir[0]
            goutsum -= sir[1]
            boutsum -= sir[2]
            if (x == 0) vmin[y] = minOf(y + r1, hm) * w
            p = x + vmin[y]
            sir[0] = r[p]
            sir[1] = g[p]
            sir[2] = b[p]
            rinsum += sir[0]
            ginsum += sir[1]
            binsum += sir[2]
            rsum += rinsum
            gsum += ginsum
            bsum += binsum
            stackpointer = (stackpointer + 1) % div
            sir = stack[stackpointer]
            routsum += sir[0]
            goutsum += sir[1]
            boutsum += sir[2]
            rinsum -= sir[0]
            ginsum -= sir[1]
            binsum -= sir[2]
            yi += w
            y++
        }
        x++
    }
    bitmap.setPixels(pix, 0, w, 0, 0, w, h)
    return bitmap
}
