package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TrackOption
import com.example.playback.VideoAudioDspConfig
import com.example.playback.VideoAudioEffectsState
import com.example.ui.theme.LocalPixashColors
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoAudioSheet(
    audioTracks: List<TrackOption>,
    audioEffects: VideoAudioEffectsState,
    onSelectAudioTrack: (TrackOption) -> Unit,
    onSetAudioDelayMs: (Long) -> Unit,
    onAdjustAudioDelayMs: (Long) -> Unit,
    onSetMonoEnabled: (Boolean) -> Unit,
    onSetEqEnabled: (Boolean) -> Unit,
    onSelectEqPreset: (Int) -> Unit,
    onSetEqBand: (Int, Int) -> Unit,
    onSetBassBoost: (Int) -> Unit,
    onSetVirtualizer: (Int) -> Unit,
    onSetLoudnessEnhancer: (Int) -> Unit,
    onResetAudioEffects: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current

    VideoPlayerOverlayPanel(
        title = stringResource(R.string.video_audio),
        headerIcon = Icons.Rounded.Audiotrack,
        headerAction = {
            TextButton(
                onClick = onResetAudioEffects,
                modifier = Modifier.testTag("video_audio_reset_button")
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = glass.secondaryAccentGlow, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset", color = glass.secondaryAccentGlow)
            }
        },
        onDismiss = onDismiss,
        testTag = "video_audio_sheet"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // 1. Multi-language Audio Track Selector
            if (audioTracks.isNotEmpty()) {
                LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(
                            text = stringResource(R.string.audio_tracks),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        audioTracks.forEach { track ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectAudioTrack(track) }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = track.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (track.isSelected) glass.accentGlow else glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (track.isSelected) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = glass.accentGlow, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }

            // 2. Audio Delay Sync (+/- ms) & Mono/Stereo Mode
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.audio_delay),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${if (audioEffects.audioDelayMs > 0) "+" else ""}${audioEffects.audioDelayMs} ms",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = glass.accentGlow
                        )
                    }

                    LiquidGlassSlider(
                        value = audioEffects.audioDelayMs.toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw / 50f).roundToInt() * 50L).coerceIn(-3000L, 3000L)
                            onSetAudioDelayMs(snapped)
                        },
                        valueRange = -3000f..3000f,
                        accentColor = glass.accentGlow,
                        modifier = Modifier.testTag("audio_delay_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("-250ms" to -250L, "-50ms" to -50L).forEach { (lbl, delta) ->
                            LiquidGlassPill(
                                onClick = { onAdjustAudioDelayMs(delta) },
                                modifier = Modifier.weight(1f).height(34.dp)
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = glass.textPrimary)
                            }
                        }
                        LiquidGlassPill(
                            selected = audioEffects.audioDelayMs == 0L,
                            onClick = { onSetAudioDelayMs(0L) },
                            modifier = Modifier.weight(0.8f).height(34.dp)
                        ) {
                            Text(
                                "0ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (audioEffects.audioDelayMs == 0L) glass.onSelectedContainer else glass.textPrimary
                            )
                        }
                        listOf("+50ms" to 50L, "+250ms" to 250L).forEach { (lbl, delta) ->
                            LiquidGlassPill(
                                onClick = { onAdjustAudioDelayMs(delta) },
                                modifier = Modifier.weight(1f).height(34.dp)
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = glass.textPrimary)
                            }
                        }
                    }

                    // Stereo / Mono Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.SpatialAudio, contentDescription = null, tint = glass.secondaryAccentGlow, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Channel Output",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassPill(
                            selected = !audioEffects.monoEnabled,
                            onClick = { onSetMonoEnabled(false) },
                            modifier = Modifier.height(36.dp).testTag("audio_stereo_pill")
                        ) {
                            Text(
                                "Stereo",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (!audioEffects.monoEnabled) glass.onSelectedContainer else glass.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                        LiquidGlassPill(
                            selected = audioEffects.monoEnabled,
                            onClick = { onSetMonoEnabled(true) },
                            modifier = Modifier.height(36.dp).testTag("audio_mono_pill")
                        ) {
                            Text(
                                "Mono",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (audioEffects.monoEnabled) glass.onSelectedContainer else glass.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }

            // 3. 10-Band Equalizer & Presets
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "10-Band Equalizer",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = audioEffects.eqEnabled,
                            onCheckedChange = onSetEqEnabled,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = glass.accentGlow.copy(alpha = 0.72f),
                                checkedThumbColor = Color.White,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier.testTag("video_eq_switch")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        audioEffects.presets.forEachIndexed { index, preset ->
                            val selected = index == audioEffects.selectedPresetIndex
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectEqPreset(index) },
                                modifier = Modifier.height(34.dp).testTag("video_eq_preset_$index")
                            ) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }

                    // 10-Band Vertical Fader Bank
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        audioEffects.bandCenterFreqHz.forEachIndexed { bandIdx, hz ->
                            val levelMb = audioEffects.bandLevelsMb.getOrElse(bandIdx) { 0 }
                            val db = levelMb / 100f
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(40.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%+.0f", db),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (audioEffects.eqEnabled && levelMb != 0) glass.accentGlow else glass.textSecondary,
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .height(128.dp)
                                        .width(34.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    LiquidGlassSlider(
                                        value = levelMb.toFloat(),
                                        onValueChange = { onSetEqBand(bandIdx, it.roundToInt()) },
                                        valueRange = -1500f..1500f,
                                        enabled = audioEffects.eqEnabled,
                                        accentColor = glass.accentGlow,
                                        modifier = Modifier
                                            .graphicsLayer {
                                                rotationZ = 270f
                                                transformOrigin = TransformOrigin(0.5f, 0.5f)
                                            }
                                            .layout { measurable, constraints ->
                                                val placeable = measurable.measure(
                                                    Constraints(
                                                        minWidth = constraints.minHeight,
                                                        maxWidth = constraints.maxHeight,
                                                        minHeight = constraints.minWidth,
                                                        maxHeight = constraints.maxWidth
                                                    )
                                                )
                                                layout(placeable.height, placeable.width) {
                                                    placeable.place(
                                                        x = -(placeable.width - placeable.height) / 2,
                                                        y = -(placeable.height - placeable.width) / 2
                                                    )
                                                }
                                            }
                                            .width(120.dp)
                                            .height(34.dp)
                                            .testTag("video_eq_band_$bandIdx")
                                    )
                                }
                                Text(
                                    text = VideoAudioDspConfig.formatFreqLabel(hz),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 4. Bass Boost, Virtualizer & Loudness Enhancer
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioEffectSliderRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = stringResource(R.string.bass_boost),
                        valueText = "${audioEffects.bassBoostStrength / 10}%",
                        value = audioEffects.bassBoostStrength.toFloat(),
                        valueRange = 0f..1000f,
                        accent = glass.secondaryAccentGlow,
                        onValueChange = { onSetBassBoost(it.roundToInt()) },
                        testTag = "video_bass_boost_slider"
                    )

                    AudioEffectSliderRow(
                        icon = Icons.Rounded.SpatialAudio,
                        title = stringResource(R.string.audio_virtualizer),
                        valueText = "${audioEffects.virtualizerStrength / 10}%",
                        value = audioEffects.virtualizerStrength.toFloat(),
                        valueRange = 0f..1000f,
                        accent = glass.accentGlow,
                        onValueChange = { onSetVirtualizer(it.roundToInt()) },
                        testTag = "video_virtualizer_slider"
                    )

                    AudioEffectSliderRow(
                        icon = Icons.Rounded.VolumeUp,
                        title = stringResource(R.string.audio_loudness_enhancer),
                        valueText = "+${String.format(Locale.US, "%.1f", audioEffects.loudnessEnhancerGainMb / 100f)} dB",
                        value = audioEffects.loudnessEnhancerGainMb.toFloat(),
                        valueRange = 0f..1500f,
                        accent = glass.secondaryAccentGlow,
                        onValueChange = { onSetLoudnessEnhancer(it.roundToInt()) },
                        testTag = "video_loudness_enhancer_slider"
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun AudioEffectSliderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    val glass = LocalPixashColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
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
