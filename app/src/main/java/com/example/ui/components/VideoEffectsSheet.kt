package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AspectRatioMode
import com.example.data.model.VideoEffectsConfig
import com.example.data.model.VideoFilterPreset
import com.example.ui.theme.LocalPixashColors
import com.example.util.VideoEffectsUtils
import com.example.util.VideoFramePreviewExtractor
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoEffectsSheet(
    effects: VideoEffectsConfig,
    aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    mediaUri: String? = null,
    positionMs: Long = 0L,
    applyGlobally: Boolean = false,
    thermalEffectsDisabled: Boolean = false,
    thermalDisableReason: String? = null,
    onUpdateEffects: ((VideoEffectsConfig) -> VideoEffectsConfig) -> Unit,
    onApplyPreset: (VideoFilterPreset) -> Unit,
    onRotate90: () -> Unit,
    onSetRotation: (Int) -> Unit = {},
    onToggleFlipH: () -> Unit,
    onToggleFlipV: () -> Unit,
    onToggleZoomToFill: () -> Unit = {},
    onSetBackgroundFill: (Boolean) -> Unit = {},
    onSetApplyGlobally: (Boolean) -> Unit = {},
    onTakeScreenshot: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val glass = LocalPixashColors.current
    var previewFrame by remember(mediaUri) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(mediaUri) {
        if (mediaUri.isNullOrBlank()) {
            previewFrame = null
            return@LaunchedEffect
        }
        previewFrame = VideoFramePreviewExtractor.extractThumbnail(
            context = context,
            mediaUri = mediaUri,
            positionMs = positionMs.coerceAtLeast(1_500L)
        )
    }

    VideoPlayerOverlayPanel(
        title = stringResource(R.string.video_effects),
        headerIcon = Icons.Rounded.AutoAwesome,
        scrimAlpha = 0f,
        headerAction = {
            TextButton(
                onClick = onReset,
                modifier = Modifier.testTag("video_effects_reset_button")
            ) {
                Icon(
                    Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = glass.secondaryAccentGlow,
                    modifier = Modifier.size(18.dp)
                )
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live-preview 12 Presets Strip
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_effects_presets_row")
            ) {
                items(VideoFilterPreset.entries, key = { it.name }) { preset ->
                    val selected = effects.preset == preset
                    val presetConfig = remember(preset, effects) {
                        if (preset == VideoFilterPreset.CUSTOM) effects else VideoEffectsConfig.fromPreset(preset)
                    }
                    val colorFilter = remember(presetConfig) {
                        VideoEffectsUtils.buildComposeColorFilter(presetConfig)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .width(82.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) glass.accentGlow.copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.06f)
                            )
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) glass.accentGlow else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onApplyPreset(preset) }
                            .padding(5.dp)
                            .testTag("video_filter_${preset.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF1F2B44),
                                            Color(0xFF5D3D6B),
                                            Color(0xFFC26D3A)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = previewFrame
                            if (bmp != null && !bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = preset.label,
                                    contentScale = ContentScale.Crop,
                                    colorFilter = colorFilter,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFF284664), Color(0xFFD98448))
                                            )
                                        )
                                )
                            }
                            if (presetConfig.vignette > 0.1f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.radialGradient(
                                                listOf(
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = (presetConfig.vignette * 0.7f).coerceIn(0f, 0.7f))
                                                )
                                            )
                                        )
                                )
                            }
                        }
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) glass.accentGlow else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Thermal / Battery Saver pause warning OR battery info note
            if (thermalEffectsDisabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x33FF9800))
                        .border(1.dp, Color(0x99FF9800), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("video_effects_thermal_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = Color(0xFFFFB74D),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = thermalDisableReason ?: "Effects paused due to thermal or Battery Saver limit",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.BatteryAlert,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.62f),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Effects use more battery and auto-pause if the device warms up.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }

            // Quick toggles: Apply to all videos, Dark scene boost, Background fill
            LiquidGlassSurface(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    EffectToggleRow(
                        icon = Icons.Rounded.NightsStay,
                        label = "Dark scene boost",
                        subtitle = "Lifts shadows in dark scenes",
                        checked = effects.darkSceneBoost,
                        onCheckedChange = { enabled ->
                            onUpdateEffects {
                                it.copy(darkSceneBoost = enabled, preset = VideoFilterPreset.CUSTOM)
                            }
                        },
                        testTag = "video_effects_dark_boost_switch"
                    )
                    EffectToggleRow(
                        icon = Icons.Rounded.AspectRatio,
                        label = "Background fill",
                        subtitle = "Blurred video behind letterbox bars",
                        checked = effects.backgroundFillEnabled,
                        onCheckedChange = onSetBackgroundFill,
                        testTag = "video_effects_bg_fill_switch"
                    )
                    EffectToggleRow(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "Apply to all videos",
                        subtitle = if (applyGlobally) "Shared across library" else "Saved per video",
                        checked = applyGlobally,
                        onCheckedChange = onSetApplyGlobally,
                        testTag = "video_effects_apply_all_switch"
                    )
                }
            }

            // Transform & Geometry: Rotate 90/180/270, Flip H/V, Zoom to fill, Snap
            LiquidGlassSurface(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 90, 180, 270).forEach { deg ->
                            val selected = effects.rotationDegrees == deg
                            LiquidGlassPill(
                                selected = selected,
                                onClick = {
                                    if (deg == 90 && effects.rotationDegrees != 90) {
                                        onSetRotation(90)
                                    } else {
                                        onSetRotation(deg)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .testTag("video_rotate_${deg}_pill")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (deg == 90) {
                                        Icon(
                                            Icons.Rounded.RotateRight,
                                            contentDescription = null,
                                            tint = if (selected) glass.onSelectedContainer else glass.accentGlow,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(3.dp))
                                    }
                                    Text(
                                        text = "${deg}°",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) glass.onSelectedContainer else Color.White
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LiquidGlassPill(
                            selected = effects.flipHorizontal,
                            onClick = onToggleFlipH,
                            modifier = Modifier.weight(1f).height(38.dp).testTag("video_flip_h_pill")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Flip,
                                    contentDescription = null,
                                    tint = if (effects.flipHorizontal) glass.onSelectedContainer else glass.accentGlow,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Flip H",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (effects.flipHorizontal) glass.onSelectedContainer else Color.White
                                )
                            }
                        }

                        LiquidGlassPill(
                            selected = effects.flipVertical,
                            onClick = onToggleFlipV,
                            modifier = Modifier.weight(1f).height(38.dp).testTag("video_flip_v_pill")
                        ) {
                            Text(
                                text = "Flip V",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (effects.flipVertical) glass.onSelectedContainer else Color.White
                            )
                        }

                        val zoomFillActive = aspectRatioMode == AspectRatioMode.FILL
                        LiquidGlassPill(
                            selected = zoomFillActive,
                            onClick = onToggleZoomToFill,
                            modifier = Modifier.weight(1.1f).height(38.dp).testTag("video_zoom_fill_pill")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Fullscreen,
                                    contentDescription = null,
                                    tint = if (zoomFillActive) glass.onSelectedContainer else glass.accentGlow,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "Zoom fill",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (zoomFillActive) glass.onSelectedContainer else Color.White,
                                    maxLines = 1
                                )
                            }
                        }

                        LiquidGlassPill(
                            selected = true,
                            onClick = {
                                onDismiss()
                                onTakeScreenshot()
                            },
                            modifier = Modifier.weight(0.95f).height(38.dp).testTag("video_screenshot_pill")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    tint = glass.onSelectedContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text("Snap", style = MaterialTheme.typography.labelSmall, color = glass.onSelectedContainer)
                            }
                        }
                    }
                }
            }

            // Color & Detail Sliders
            LiquidGlassSurface(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoEffectSlider(
                        label = "Brightness",
                        valueText = "${if (effects.brightness > 0f) "+" else ""}${(effects.brightness * 100f).roundToInt()}%",
                        value = effects.brightness,
                        valueRange = -0.5f..0.5f,
                        accent = glass.accentGlow,
                        onValueChange = { v ->
                            onUpdateEffects { it.copy(brightness = v, preset = VideoFilterPreset.CUSTOM) }
                        },
                        testTag = "video_effect_brightness"
                    )
                    VideoEffectSlider(
                        label = "Contrast",
                        valueText = "${(effects.contrast * 100f).roundToInt()}%",
                        value = effects.contrast,
                        valueRange = 0.5f..2.0f,
                        accent = glass.accentGlow,
                        onValueChange = { v ->
                            onUpdateEffects { it.copy(contrast = v, preset = VideoFilterPreset.CUSTOM) }
                        },
                        testTag = "video_effect_contrast"
                    )
                    VideoEffectSlider(
                        label = "Saturation",
                        valueText = "${(effects.saturation * 100f).roundToInt()}%",
                        value = effects.saturation,
                        valueRange = 0.0f..2.5f,
                        accent = glass.secondaryAccentGlow,
                        onValueChange = { v ->
                            onUpdateEffects { it.copy(saturation = v, preset = VideoFilterPreset.CUSTOM) }
                        },
                        testTag = "video_effect_saturation"
                    )
                    VideoEffectSlider(
                        label = "Hue",
                        valueText = "${effects.hueDegrees.roundToInt()}°",
                        value = effects.hueDegrees,
                        valueRange = -180f..180f,
                        accent = glass.secondaryAccentGlow,
                        onValueChange = { v ->
                            onUpdateEffects { it.copy(hueDegrees = v, preset = VideoFilterPreset.CUSTOM) }
                        },
                        testTag = "video_effect_hue"
                    )
                    VideoEffectSlider(
                        label = "Gamma",
                        valueText = String.format(Locale.US, "%.2f", effects.gamma),
                        value = effects.gamma,
                        valueRange = 0.4f..2.2f,
                        accent = glass.accentGlow,
                        onValueChange = { v ->
                            onUpdateEffects { it.copy(gamma = v, preset = VideoFilterPreset.CUSTOM) }
                        },
                        testTag = "video_effect_gamma"
                    )
                    VideoEffectSlider(
                        label = "Sharpness",
                        valueText = "${(effects.sharpness * 100f).roundToInt()}%",
                        value = effects.sharpness,
                        valueRange = 0f..1f,
                        accent = glass.secondaryAccentGlow,
                        onValueChange = { v ->
                            onUpdateEffects { it.copy(sharpness = v, preset = VideoFilterPreset.CUSTOM) }
                        },
                        testTag = "video_effect_sharpness"
                    )
                    val tempPct = (effects.colorTemperature * 100f).roundToInt()
                    val tempLabel = when {
                        tempPct > 2 -> "Warm +$tempPct%"
                        tempPct < -2 -> "Cool $tempPct%"
                        else -> "Neutral"
                    }
                    VideoEffectSlider(
                        label = "Color temperature",
                        valueText = tempLabel,
                        value = effects.colorTemperature,
                        valueRange = -1f..1f,
                        accent = if (effects.colorTemperature >= 0f) Color(0xFFFFB74D) else Color(0xFF64B5F6),
                        onValueChange = { v ->
                            onUpdateEffects {
                                val snapped = if (abs(v) < 0.04f) 0f else v
                                it.copy(colorTemperature = snapped, preset = VideoFilterPreset.CUSTOM)
                            }
                        },
                        testTag = "video_effect_color_temp"
                    )
                    VideoEffectSlider(
                        label = "Vignette",
                        valueText = "${(effects.vignette * 100f).roundToInt()}%",
                        value = effects.vignette,
                        valueRange = 0f..1f,
                        accent = glass.accentGlow,
                        onValueChange = { v ->
                            onUpdateEffects { it.copy(vignette = v, preset = VideoFilterPreset.CUSTOM) }
                        },
                        testTag = "video_effect_vignette"
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun EffectToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val glass = LocalPixashColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) glass.accentGlow else Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = glass.onSelectedContainer,
                checkedTrackColor = glass.accentGlow
            )
        )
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
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = glass.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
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
