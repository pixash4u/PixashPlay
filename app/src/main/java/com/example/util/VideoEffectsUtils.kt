package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.TextureView
import androidx.annotation.RequiresApi
import com.example.data.model.VideoEffectsConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

object VideoEffectsUtils {

    private const val AGSL_VIDEO_EFFECT_SHADER = """
        uniform shader content;
        uniform float brightness;
        uniform float contrast;
        uniform float saturation;
        uniform float hueRad;
        uniform float gammaVal;
        uniform float sharpness;
        uniform float colorTemp;
        uniform float darkBoost;
        uniform float sepia;

        vec3 applyHue(vec3 col, float angle) {
            const vec3 k = vec3(0.57735, 0.57735, 0.57735);
            float cosAngle = cos(angle);
            return col * cosAngle + cross(k, col) * sin(angle) + k * dot(k, col) * (1.0 - cosAngle);
        }

        half4 main(float2 coord) {
            half4 center = content.eval(coord);
            vec3 rgb = vec3(center.rgb);

            if (sharpness > 0.001) {
                vec3 top = vec3(content.eval(coord + float2(0.0, -1.0)).rgb);
                vec3 bot = vec3(content.eval(coord + float2(0.0, 1.0)).rgb);
                vec3 lft = vec3(content.eval(coord + float2(-1.0, 0.0)).rgb);
                vec3 rgt = vec3(content.eval(coord + float2(1.0, 0.0)).rgb);
                vec3 blur = (top + bot + lft + rgt) * 0.25;
                rgb = clamp(rgb + (rgb - blur) * (sharpness * 1.45), 0.0, 1.0);
            }

            if (darkBoost > 0.5) {
                float lumaB = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                float mask = 1.0 - smoothstep(0.0, 0.52, lumaB);
                rgb = clamp(rgb + mask * (0.18 + rgb * 0.35), 0.0, 1.0);
            }

            // Gamma curve
            float safeGamma = max(gammaVal, 0.2);
            rgb = pow(max(rgb, vec3(0.0)), vec3(1.0 / safeGamma));

            // Contrast & Brightness
            rgb = (rgb - 0.5) * contrast + 0.5 + brightness;

            // Color temperature
            if (abs(colorTemp) > 0.001) {
                rgb.r += colorTemp * 0.14;
                rgb.g += colorTemp * 0.03;
                rgb.b -= colorTemp * 0.14;
            }

            // Sepia
            if (sepia > 0.001) {
                vec3 sepiaRgb = vec3(
                    dot(rgb, vec3(0.393, 0.769, 0.189)),
                    dot(rgb, vec3(0.349, 0.686, 0.168)),
                    dot(rgb, vec3(0.272, 0.534, 0.131))
                );
                rgb = mix(rgb, sepiaRgb, sepia);
            }

            // Saturation
            float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
            rgb = mix(vec3(luma), rgb, saturation);

            // Hue rotation
            if (abs(hueRad) > 0.001) {
                rgb = applyHue(rgb, hueRad);
            }

            return half4(clamp(rgb, 0.0, 1.0), center.a);
        }
    """

    /**
     * Builds an Android [ColorMatrix] representing Saturation, Hue, Contrast, Brightness,
     * and an approximate midtone Gamma offset for pre-API-33 devices and Bitmap export.
     */
    fun buildColorMatrix(config: VideoEffectsConfig): ColorMatrix {
        val result = ColorMatrix()

        // 1. Saturation
        val satMatrix = ColorMatrix().apply { setSaturation(config.saturation.coerceIn(0f, 3f)) }
        result.postConcat(satMatrix)

        // 2. Hue rotation around luma axis
        if (kotlin.math.abs(config.hueDegrees) > 0.5f) {
            result.postConcat(buildHueRotationMatrix(config.hueDegrees))
        }

        // 3. Color temperature (warm/cool)
        if (kotlin.math.abs(config.colorTemperature) > 0.005f) {
            val t = config.colorTemperature.coerceIn(-1f, 1f)
            val tempMatrix = ColorMatrix(
                floatArrayOf(
                    1f + t * 0.14f, 0f, 0f, 0f, t * 18f,
                    0f, 1f + t * 0.02f, 0f, 0f, t * 4f,
                    0f, 0f, 1f - t * 0.14f, 0f, -t * 18f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            result.postConcat(tempMatrix)
        }

        // 4. Sepia (Vintage)
        if (config.sepiaAmount > 0.005f) {
            val s = config.sepiaAmount.coerceIn(0f, 1f)
            val inv = 1f - s
            val sepiaMatrix = ColorMatrix(
                floatArrayOf(
                    inv + s * 0.393f, s * 0.769f, s * 0.189f, 0f, 0f,
                    s * 0.349f, inv + s * 0.686f, s * 0.168f, 0f, 0f,
                    s * 0.272f, s * 0.534f, inv + s * 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            result.postConcat(sepiaMatrix)
        }

        // 5. Contrast, Brightness, Dark Scene Boost & Gamma approximation
        val c = (config.contrast + (if (config.softGlow > 0.05f) -0.06f * config.softGlow else 0f)).coerceIn(0.2f, 2.5f)
        val gammaShift = (1f - config.gamma) * 34f
        val darkShift = if (config.darkSceneBoost) 28f else 0f
        val glowShift = config.softGlow * 14f
        val b = (config.brightness * 255f) + gammaShift + darkShift + glowShift
        val translate = (1f - c) * 128f + b
        val bcMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(bcMatrix)
        return result
    }

    fun buildComposeColorFilter(config: VideoEffectsConfig): androidx.compose.ui.graphics.ColorFilter? {
        if (!config.hasColorShaderEffects) return null
        val cm = buildColorMatrix(config)
        return androidx.compose.ui.graphics.ColorFilter.colorMatrix(
            androidx.compose.ui.graphics.ColorMatrix(cm.array)
        )
    }

    private fun buildHueRotationMatrix(degrees: Float): ColorMatrix {
        val rad = (degrees / 180f) * PI.toFloat()
        val cosVal = cos(rad)
        val sinVal = sin(rad)
        val lumR = 0.213f
        val lumG = 0.715f
        val lumB = 0.072f

        val m = floatArrayOf(
            lumR + cosVal * (1f - lumR) + sinVal * (-lumR),
            lumG + cosVal * (-lumG) + sinVal * (-lumG),
            lumB + cosVal * (-lumB) + sinVal * (1f - lumB),
            0f, 0f,

            lumR + cosVal * (-lumR) + sinVal * (0.143f),
            lumG + cosVal * (1f - lumG) + sinVal * (0.140f),
            lumB + cosVal * (-lumB) + sinVal * (-0.283f),
            0f, 0f,

            lumR + cosVal * (-lumR) + sinVal * (-(1f - lumR)),
            lumG + cosVal * (-lumG) + sinVal * (lumG),
            lumB + cosVal * (1f - lumB) + sinVal * (lumB),
            0f, 0f,

            0f, 0f, 0f, 1f, 0f
        )
        return ColorMatrix(m)
    }

    fun buildPlatformRenderEffect(config: VideoEffectsConfig): RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        if (!config.hasColorShaderEffects) return null

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            buildAgslRenderEffect(config)
        } else {
            val filter = ColorMatrixColorFilter(buildColorMatrix(config))
            RenderEffect.createColorFilterEffect(filter)
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun buildAgslRenderEffect(config: VideoEffectsConfig): RenderEffect {
        val shader = RuntimeShader(AGSL_VIDEO_EFFECT_SHADER).apply {
            setFloatUniform("brightness", config.brightness.coerceIn(-0.5f, 0.5f))
            setFloatUniform("contrast", config.contrast.coerceIn(0.4f, 2.2f))
            setFloatUniform("saturation", config.saturation.coerceIn(0f, 2.5f))
            setFloatUniform("hueRad", (config.hueDegrees / 180f) * PI.toFloat())
            setFloatUniform("gammaVal", config.gamma.coerceIn(0.3f, 2.5f))
            setFloatUniform("sharpness", config.sharpness.coerceIn(0f, 1f))
            setFloatUniform("colorTemp", config.colorTemperature.coerceIn(-1f, 1f))
            setFloatUniform("darkBoost", if (config.darkSceneBoost) 1f else 0f)
            setFloatUniform("sepia", config.sepiaAmount.coerceIn(0f, 1f))
        }
        return RenderEffect.createRuntimeShaderEffect(shader, "content")
    }

    /**
     * Captures the current frame from [TextureView], applies active ColorMatrix + Rotate + Flip,
     * and saves it as a PNG into Pictures/Pixash in the Android Gallery.
     */
    suspend fun captureAndSaveScreenshot(
        context: Context,
        textureView: TextureView,
        effects: VideoEffectsConfig,
        videoTitle: String
    ): Result<String> {
        val rawBitmap = textureView.getBitmap()
            ?: return Result.failure(IllegalStateException("Video frame is not ready yet"))

        return withContext(Dispatchers.IO) {
            runCatching {
                val processed = renderTransformedBitmap(rawBitmap, effects)
                if (processed !== rawBitmap) rawBitmap.recycle()

                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val cleanTitle = videoTitle.replace(Regex("""[^a-zA-Z0-9_-]"""), "_").take(24).ifBlank { "Pixash" }
                val fileName = "${cleanTitle}_$timestamp.png"

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Pixash")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("Unable to create gallery image entry")
                    resolver.openOutputStream(uri)?.use { out ->
                        processed.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: error("Unable to write screenshot")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        "Pixash"
                    ).apply { mkdirs() }
                    val file = File(dir, fileName)
                    FileOutputStream(file).use { out ->
                        processed.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/png"), null)
                }
                processed.recycle()
                "Pictures/Pixash/$fileName"
            }
        }
    }

    private fun renderTransformedBitmap(source: Bitmap, effects: VideoEffectsConfig): Bitmap {
        val rot = ((effects.rotationDegrees % 360) + 360) % 360
        val swapDims = rot == 90 || rot == 270
        val outW = if (swapDims) source.height else source.width
        val outH = if (swapDims) source.width else source.height

        val output = Bitmap.createBitmap(outW.coerceAtLeast(1), outH.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val matrix = Matrix().apply {
            postTranslate(-source.width / 2f, -source.height / 2f)
            postScale(
                if (effects.flipHorizontal) -1f else 1f,
                if (effects.flipVertical) -1f else 1f
            )
            if (rot != 0) postRotate(rot.toFloat())
            postTranslate(outW / 2f, outH / 2f)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (effects.hasColorShaderEffects) {
            paint.colorFilter = ColorMatrixColorFilter(buildColorMatrix(effects))
        }
        canvas.drawBitmap(source, matrix, paint)
        return output
    }

    /**
     * Computes scale compensation when rotated 90/270 inside the same aspect box so the rotated video
     * fits comfortably without awkward edge clipping.
     */
    fun computeRotationFitScale(containerW: Float, containerH: Float, rotationDegrees: Int): Float {
        val rot = ((rotationDegrees % 360) + 360) % 360
        if (rot != 90 && rot != 270) return 1f
        val safeW = containerW.coerceAtLeast(1f)
        val safeH = containerH.coerceAtLeast(1f)
        return minOf(safeW / safeH, safeH / safeW).coerceIn(0.35f, 1f)
    }
}
