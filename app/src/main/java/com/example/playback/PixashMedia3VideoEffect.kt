package com.example.playback

import android.content.Context
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.data.model.VideoEffectsConfig
import kotlin.math.PI

/**
 * Custom Media3 [GlEffect] powered by `androidx.media3:media3-effect` that applies real-time
 * GPU color grading (brightness, contrast, saturation, hue, gamma, color temperature, sepia,
 * dark-scene boost, soft glow, sharpness, and vignette) inside ExoPlayer's VideoGraph.
 *
 * Slider updates read the live [VideoEffectsConfig] from [configProvider] per frame so
 * slider drags update smoothly without tearing down or rebuilding ExoPlayer's GL pipeline.
 */
@OptIn(UnstableApi::class)
class PixashMedia3VideoEffect(
    private val configProvider: () -> VideoEffectsConfig
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return PixashVideoShaderProgram(useHdr = useHdr, configProvider = configProvider)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false

    companion object {
        fun buildEffectsList(
            config: VideoEffectsConfig,
            thermalOrBatteryDisabled: Boolean,
            effectInstance: Effect
        ): List<Effect> {
            return if (!thermalOrBatteryDisabled && config.hasColorShaderEffects) {
                listOf(effectInstance)
            } else {
                emptyList()
            }
        }
    }
}

@OptIn(UnstableApi::class)
private class PixashVideoShaderProgram(
    useHdr: Boolean,
    private val configProvider: () -> VideoEffectsConfig
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram = try {
        GlProgram(VERTEX_SHADER_GLSL, FRAGMENT_SHADER_GLSL).apply {
            setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
        }
    } catch (e: Exception) {
        throw VideoFrameProcessingException(e)
    }

    private var frameWidth: Int = 1
    private var frameHeight: Int = 1

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        frameWidth = inputWidth.coerceAtLeast(1)
        frameHeight = inputHeight.coerceAtLeast(1)
        return Size(frameWidth, frameHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val cfg = configProvider()
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatsUniform(
                "uTexelStep",
                floatArrayOf(1f / frameWidth.toFloat(), 1f / frameHeight.toFloat())
            )
            glProgram.setFloatUniform("uBrightness", cfg.brightness.coerceIn(-0.5f, 0.5f))
            glProgram.setFloatUniform("uContrast", cfg.contrast.coerceIn(0.4f, 2.2f))
            glProgram.setFloatUniform("uSaturation", cfg.saturation.coerceIn(0f, 2.5f))
            glProgram.setFloatUniform("uHueRad", (cfg.hueDegrees / 180f) * PI.toFloat())
            glProgram.setFloatUniform("uGamma", cfg.gamma.coerceIn(0.3f, 2.5f))
            glProgram.setFloatUniform("uSharpness", cfg.sharpness.coerceIn(0f, 1f))
            glProgram.setFloatUniform("uColorTemp", cfg.colorTemperature.coerceIn(-1f, 1f))
            glProgram.setFloatUniform("uVignette", cfg.vignette.coerceIn(0f, 1f))
            glProgram.setFloatUniform("uDarkBoost", if (cfg.darkSceneBoost) 1f else 0f)
            glProgram.setFloatUniform("uSoftGlow", cfg.softGlow.coerceIn(0f, 1f))
            glProgram.setFloatUniform("uSepia", cfg.sepiaAmount.coerceIn(0f, 1f))
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    private companion object {
        private const val VERTEX_SHADER_GLSL = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = aFramePosition.xy * 0.5 + 0.5;
            }
        """

        private const val FRAGMENT_SHADER_GLSL = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelStep;
            uniform float uBrightness;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uHueRad;
            uniform float uGamma;
            uniform float uSharpness;
            uniform float uColorTemp;
            uniform float uVignette;
            uniform float uDarkBoost;
            uniform float uSoftGlow;
            uniform float uSepia;
            varying vec2 vTexSamplingCoord;

            vec3 applyHueRotation(vec3 col, float angle) {
                const vec3 k = vec3(0.57735, 0.57735, 0.57735);
                float cosAngle = cos(angle);
                return col * cosAngle + cross(k, col) * sin(angle) + k * dot(k, col) * (1.0 - cosAngle);
            }

            void main() {
                vec4 center = texture2D(uTexSampler, vTexSamplingCoord);
                vec3 rgb = center.rgb;

                if (uSharpness > 0.001 || uSoftGlow > 0.001) {
                    vec2 step = uTexelStep * (1.0 + uSoftGlow * 2.2);
                    vec3 top = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(0.0, -step.y), 0.0, 1.0)).rgb;
                    vec3 bot = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(0.0, step.y), 0.0, 1.0)).rgb;
                    vec3 lft = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(-step.x, 0.0), 0.0, 1.0)).rgb;
                    vec3 rgt = texture2D(uTexSampler, clamp(vTexSamplingCoord + vec2(step.x, 0.0), 0.0, 1.0)).rgb;
                    vec3 blur = (top + bot + lft + rgt) * 0.25;
                    if (uSharpness > 0.001) {
                        rgb = clamp(rgb + (rgb - blur) * (uSharpness * 1.45), 0.0, 1.0);
                    }
                    if (uSoftGlow > 0.001) {
                        vec3 glow = max(blur - vec3(0.45), vec3(0.0));
                        rgb = clamp(mix(rgb, blur, uSoftGlow * 0.22) + glow * (uSoftGlow * 0.45), 0.0, 1.0);
                    }
                }

                if (uDarkBoost > 0.5) {
                    float lumaBoost = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                    float shadowMask = 1.0 - smoothstep(0.0, 0.52, lumaBoost);
                    rgb = clamp(rgb + shadowMask * (0.18 + rgb * 0.35), 0.0, 1.0);
                }

                float safeGamma = max(uGamma, 0.2);
                rgb = pow(max(rgb, vec3(0.0)), vec3(1.0 / safeGamma));

                rgb = (rgb - 0.5) * uContrast + 0.5 + uBrightness;

                if (abs(uColorTemp) > 0.001) {
                    rgb.r += uColorTemp * 0.14;
                    rgb.g += uColorTemp * 0.03;
                    rgb.b -= uColorTemp * 0.14;
                }

                if (uSepia > 0.001) {
                    vec3 sepiaRgb = vec3(
                        dot(rgb, vec3(0.393, 0.769, 0.189)),
                        dot(rgb, vec3(0.349, 0.686, 0.168)),
                        dot(rgb, vec3(0.272, 0.534, 0.131))
                    );
                    rgb = mix(rgb, sepiaRgb, uSepia);
                }

                float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                rgb = mix(vec3(luma), rgb, uSaturation);

                if (abs(uHueRad) > 0.001) {
                    rgb = applyHueRotation(rgb, uHueRad);
                }

                if (uVignette > 0.001) {
                    float dist = distance(vTexSamplingCoord, vec2(0.5, 0.5)) * 1.41421356;
                    float vig = 1.0 - smoothstep(0.32, 1.05, dist) * (uVignette * 0.76);
                    rgb *= vig;
                }

                gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), center.a);
            }
        """
    }
}
