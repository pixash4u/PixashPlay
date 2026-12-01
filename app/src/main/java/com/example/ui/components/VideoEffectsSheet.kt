package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.VideoEffectsConfig
import com.example.data.model.VideoFilterPreset
import com.example.ui.theme.LocalPixashColors
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoEffectsSheet(
    effects: VideoEffectsConfig,
    onUpdateEffects: ((VideoEffectsConfig) -> VideoEffectsConfig) -> Unit,
    onApplyPreset: (VideoFilterPreset) -> Unit,
    onRotate90: () -> Unit,
    onToggleFlipH: () -> Unit,
    onToggleFlipV: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current

    VideoPlayerOverlayPanel(
        title = stringResource(R.string.video_effects),
        headerIcon = Icons.Rounded.AutoAwesome,
        headerAction = {
            TextButton(
                onClick = onReset,
                modifier = Modifier.testTag("video_effects_reset_button")
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = glass.secondaryAccentGlow, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset", color = glass.secondaryAccentGlow)
            }
        },
        onDismiss = onDismiss,
        testTag = "video_effects_sheet"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Presets Row (Normal / Cinema / Vivid / B&W)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoFilterPreset.entries.forEach { preset ->
                    val selected = effects.preset == preset
                    LiquidGlassPill(
                        selected = selected,
                        onClick = { onApplyPreset(preset) },
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("video_filter_${preset.name.lowercase()}")
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) glass.onSelectedContainer else glass.textPrimary
                        )
                    }
                }
            }

            // Transform (Rotate 90/180/270, Flip H/V) + Screenshot
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassPill(
                    selected = effects.rotationDegrees != 0,
                    onClick = onRotate90,
                    modifier = Modifier.weight(1f).height(42.dp).testTag("video_rotate_90_pill")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.RotateRight,
                            contentDescription = null,
                            tint = if (effects.rotationDegrees != 0) glass.onSelectedContainer else glass.accentGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${effects.rotationDegrees}°",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (effects.rotationDegrees != 0) glass.onSelectedContainer else glass.textPrimary
                        )
                    }
                }

                LiquidGlassPill(
                    selected = effects.flipHorizontal,
                    onClick = onToggleFlipH,
                    modifier = Modifier.weight(1f).height(42.dp).testTag("video_flip_h_pill")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Flip,
                            contentDescription = null,
                            tint = if (effects.flipHorizontal) glass.onSelectedContainer else glass.accentGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Flip H",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (effects.flipHorizontal) glass.onSelectedContainer else glass.textPrimary
                        )
                    }
                }

                LiquidGlassPill(
                    selected = effects.flipVertical,
                    onClick = onToggleFlipV,
                    modifier = Modifier.weight(1f).height(42.dp).testTag("video_flip_v_pill")
                ) {
                    Text(
                        text = "Flip V",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (effects.flipVertical) glass.onSelectedContainer else glass.textPrimary
                    )
                }

                LiquidGlassPill(
                    selected = true,
                    onClick = {
                        onDismiss()
                        onTakeScreenshot()
                    },
                    modifier = Modifier.weight(1.2f).height(42.dp).testTag("video_screenshot_pill")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = glass.onSelectedContainer, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Snap", style = MaterialTheme.typography.labelMedium, color = glass.onSelectedContainer)
                    }
                }
            }

            // Color & Detail Adjustment Sliders
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoEffectSlider(
                        label = "Brightness",
                        valueText = "${if (effects.brightness > 0f) "+" else ""}${(effects.brightness * 100f).roundToInt()}%",
                        value = effects.brightness,
                        valueRange = -0.5f..0.5f,
                        accent = glass.accentGlow,
                        onValueChange = { v -> onUpdateEffects { it.copy(brightness = v) } },
                        testTag = "video_effect_brightness"
                    )
                    VideoEffectSlider(
                        label = "Contrast",
                        valueText = "${(effects.contrast * 100f).roundToInt()}%",
                        value = effects.contrast,
                        valueRange = 0.5f..2.0f,
                        accent = glass.accentGlow,
                        onValueChange = { v -> onUpdateEffects { it.copy(contrast = v) } },
                        testTag = "video_effect_contrast"
                    )
                    VideoEffectSlider(
                        label = "Saturation",
                        valueText = "${(effects.saturation * 100f).roundToInt()}%",
                        value = effects.saturation,
                        valueRange = 0.0f..2.5f,
                        accent = glass.secondaryAccentGlow,
                        onValueChange = { v -> onUpdateEffects { it.copy(saturation = v) } },
                        testTag = "video_effect_saturation"
                    )
                    VideoEffectSlider(
                        label = "Hue",
                        valueText = "${effects.hueDegrees.roundToInt()}°",
                        value = effects.hueDegrees,
                        valueRange = -180f..180f,
                        accent = glass.secondaryAccentGlow,
                        onValueChange = { v -> onUpdateEffects { it.copy(hueDegrees = v) } },
                        testTag = "video_effect_hue"
                    )
                    VideoEffectSlider(
                        label = "Gamma",
                        valueText = String.format(Locale.US, "%.2f", effects.gamma),
                        value = effects.gamma,
                        valueRange = 0.4f..2.2f,
                        accent = glass.accentGlow,
                        onValueChange = { v -> onUpdateEffects { it.copy(gamma = v) } },
                        testTag = "video_effect_gamma"
                    )
                    VideoEffectSlider(
                        label = "Sharpness",
                        valueText = "${(effects.sharpness * 100f).roundToInt()}%",
                        value = effects.sharpness,
                        valueRange = 0f..1f,
                        accent = glass.secondaryAccentGlow,
                        onValueChange = { v -> onUpdateEffects { it.copy(sharpness = v) } },
                        testTag = "video_effect_sharpness"
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun VideoEffectSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    val glass = LocalPixashColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = glass.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
        LiquidGlassSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            accentColor = accent,
            modifier = Modifier.testTag(testTag)
        )
    }
}
