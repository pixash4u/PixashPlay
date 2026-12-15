package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentColorMode
import com.example.data.model.PixashAccentPresets
import com.example.data.model.PlayButtonStyle
import com.example.data.model.PlayerBackgroundStyle
import com.example.data.model.PlayerCustomizeConfig
import com.example.data.model.PlayerLayoutStyle
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSlider
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.LocalPixashColors
import kotlin.math.roundToInt

fun resolveCustomizedAccentColor(
    config: PlayerCustomizeConfig,
    albumArtAccent: Color
): Color = when (config.accentColorMode) {
    AccentColorMode.PRESET -> Color(
        PixashAccentPresets.getOrElse(config.presetIndex) { PixashAccentPresets.first() }
    )
    AccentColorMode.ALBUM_ART -> albumArtAccent
    AccentColorMode.CUSTOM -> Color(config.customAccentArgb)
}

@Composable
fun CustomizeScreen(
    config: PlayerCustomizeConfig,
    currentSongTitle: String?,
    currentSongArtist: String?,
    onUpdateConfig: (PlayerCustomizeConfig) -> Unit,
    onResetDefault: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val glass = LocalPixashColors.current
    val resolvedAccent = resolveCustomizedAccentColor(config, glass.accentGlow)
    val onAccent = if (resolvedAccent.luminance() > 0.56f) Color(0xFF111113) else Color.White

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(glass.backgroundTop)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidGlassIconButton(
                onClick = onBack,
                size = 42.dp,
                modifier = Modifier.testTag("customize_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = glass.textPrimary
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Customize",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Theme accent color, Now Playing & Mini Player",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onResetDefault,
                modifier = Modifier.testTag("customize_reset_top_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = glass.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("Reset", color = glass.textSecondary)
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 840.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Preview Card
            item(key = "live_preview", contentType = "preview_card") {
                CustomizeLivePreviewCard(
                    config = config,
                    accentColor = resolvedAccent,
                    onAccentColor = onAccent,
                    songTitle = currentSongTitle ?: "Midnight Horizon",
                    songArtist = currentSongArtist ?: "Pixash Studio"
                )
            }

            // 1. Layout Style
            item(key = "layout_style", contentType = "settings_section") {
                LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Player Layout",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlayerLayoutStyle.entries.forEach { style ->
                                val selected = config.layoutStyle == style
                                LiquidGlassPill(
                                    selected = selected,
                                    onClick = { onUpdateConfig(config.copy(layoutStyle = style)) },
                                    modifier = Modifier
                                        .height(38.dp)
                                        .testTag("customize_layout_${style.name.lowercase()}")
                                ) {
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Background Style
            item(key = "background_style", contentType = "settings_section") {
                LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Background Style",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlayerBackgroundStyle.entries.forEach { bg ->
                                val selected = config.backgroundStyle == bg
                                LiquidGlassPill(
                                    selected = selected,
                                    onClick = { onUpdateConfig(config.copy(backgroundStyle = bg)) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .testTag("customize_bg_${bg.name.lowercase()}")
                                ) {
                                    Text(
                                        text = bg.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Accent Color
            item(key = "accent_color", contentType = "settings_section") {
                LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Accent Color",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AccentColorMode.entries.forEach { mode ->
                                val selected = config.accentColorMode == mode
                                LiquidGlassPill(
                                    selected = selected,
                                    onClick = { onUpdateConfig(config.copy(accentColorMode = mode)) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .testTag("customize_accent_mode_${mode.name.lowercase()}")
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                    )
                                }
                            }
                        }

                        if (config.accentColorMode == AccentColorMode.PRESET) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PixashAccentPresets.forEachIndexed { index, argb ->
                                    val color = Color(argb)
                                    val selected = config.presetIndex == index
                                    val checkTint = if (color.luminance() > 0.56f) Color(0xFF111113) else Color.White
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) glass.selectedContainer else glass.dividerColor,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                onUpdateConfig(config.copy(presetIndex = index))
                                            }
                                            .testTag("customize_preset_color_$index"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = checkTint,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (config.accentColorMode == AccentColorMode.CUSTOM) {
                            val currentCustom = Color(config.customAccentArgb)
                            val r = (currentCustom.red * 255f).roundToInt().coerceIn(0, 255)
                            val g = (currentCustom.green * 255f).roundToInt().coerceIn(0, 255)
                            val b = (currentCustom.blue * 255f).roundToInt().coerceIn(0, 255)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(currentCustom)
                                        .border(1.dp, glass.dividerColor, CircleShape)
                                )
                                Text(
                                    text = String.format("#%02X%02X%02X", r, g, b),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.textPrimary
                                )
                            }
                            RgbColorSlider("Red", r, Color(0xFFEF4444)) { newR ->
                                val argb = (0xFFL shl 24) or (newR.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
                                onUpdateConfig(config.copy(customAccentArgb = argb))
                            }
                            RgbColorSlider("Green", g, Color(0xFF10B981)) { newG ->
                                val argb = (0xFFL shl 24) or (r.toLong() shl 16) or (newG.toLong() shl 8) or b.toLong()
                                onUpdateConfig(config.copy(customAccentArgb = argb))
                            }
                            RgbColorSlider("Blue", b, Color(0xFF2563EB)) { newB ->
                                val argb = (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or newB.toLong()
                                onUpdateConfig(config.copy(customAccentArgb = argb))
                            }
                        }
                    }
                }
            }

            // 4. Play Button Style & Corner Roundness
            item(key = "button_and_corners", contentType = "settings_section") {
                LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Play Button Style",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlayButtonStyle.entries.forEach { btn ->
                                val selected = config.playButtonStyle == btn
                                LiquidGlassPill(
                                    selected = selected,
                                    onClick = { onUpdateConfig(config.copy(playButtonStyle = btn)) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .testTag("customize_play_btn_${btn.name.lowercase()}")
                                ) {
                                    Text(
                                        text = btn.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = glass.dividerColor)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Corner roundness",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            Text(
                                text = "${config.cornerRoundnessDp} dp",
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.textSecondary
                            )
                        }
                        LiquidGlassSlider(
                            value = config.cornerRoundnessDp.toFloat(),
                            onValueChange = { value ->
                                onUpdateConfig(config.copy(cornerRoundnessDp = value.roundToInt().coerceIn(4, 32)))
                            },
                            valueRange = 4f..32f,
                            accentColor = resolvedAccent,
                            modifier = Modifier.testTag("customize_corner_slider")
                        )
                    }
                }
            }

            // 5. Controls Visibility Toggles
            item(key = "controls_visibility", contentType = "settings_section") {
                LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Player Controls",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateConfig(config.copy(showSeekBarTimeLabels = !config.showSeekBarTimeLabels))
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Show seek-bar time labels",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = "Display elapsed and remaining duration under the scrubber",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                            }
                            Switch(
                                checked = config.showSeekBarTimeLabels,
                                onCheckedChange = {
                                    onUpdateConfig(config.copy(showSeekBarTimeLabels = it))
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = resolvedAccent),
                                modifier = Modifier.testTag("customize_toggle_time_labels")
                            )
                        }

                        HorizontalDivider(color = glass.dividerColor)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateConfig(config.copy(showShuffleRepeatButtons = !config.showShuffleRepeatButtons))
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Show shuffle & repeat buttons",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = "Include shuffle and repeat controls in the main transport row",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                            }
                            Switch(
                                checked = config.showShuffleRepeatButtons,
                                onCheckedChange = {
                                    onUpdateConfig(config.copy(showShuffleRepeatButtons = it))
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = resolvedAccent),
                                modifier = Modifier.testTag("customize_toggle_shuffle_repeat")
                            )
                        }
                    }
                }
            }

            // Reset to default button
            item(key = "reset_default_footer", contentType = "footer_button") {
                LiquidGlassPill(
                    selected = false,
                    onClick = onResetDefault,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("customize_reset_default_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = glass.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Reset to default",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textPrimary
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun RgbColorSlider(
    label: String,
    value: Int,
    trackColor: Color,
    onChange: (Int) -> Unit
) {
    val glass = LocalPixashColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = glass.textSecondary,
            modifier = Modifier.width(44.dp)
        )
        LiquidGlassSlider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            accentColor = trackColor,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = glass.textPrimary,
            modifier = Modifier.width(32.dp)
        )
    }
}

@Composable
private fun CustomizeLivePreviewCard(
    config: PlayerCustomizeConfig,
    accentColor: Color,
    onAccentColor: Color,
    songTitle: String,
    songArtist: String
) {
    val glass = LocalPixashColors.current
    val cornerDp = config.cornerRoundnessDp.dp
    val playBtnShape = when (config.playButtonStyle) {
        PlayButtonStyle.CIRCLE -> CircleShape
        PlayButtonStyle.ROUNDED_SQUARE -> RoundedCornerShape(14.dp)
        PlayButtonStyle.PILL -> RoundedCornerShape(50)
    }

    val stageBrush = when (config.backgroundStyle) {
        PlayerBackgroundStyle.SOLID -> Brush.verticalGradient(
            listOf(glass.backgroundTop, glass.backgroundTop)
        )
        PlayerBackgroundStyle.SOFT_GRADIENT -> Brush.verticalGradient(
            listOf(accentColor.copy(alpha = if (glass.isDark) 0.28f else 0.16f), glass.cardColor)
        )
        PlayerBackgroundStyle.BLURRED_ALBUM_ART -> Brush.linearGradient(
            listOf(
                accentColor.copy(alpha = if (glass.isDark) 0.36f else 0.22f),
                glass.folderTintIcon.copy(alpha = 0.20f),
                glass.cardColor
            )
        )
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(26.dp),
        elevated = true,
        modifier = Modifier.testTag("customize_live_preview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(stageBrush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE PREVIEW • ${config.layoutStyle.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = glass.textSecondary
                )
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }

            // Preview stage reflecting Layout Style
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (config.layoutStyle == PlayerLayoutStyle.CARD || config.layoutStyle == PlayerLayoutStyle.FULL_SCREEN_ART) {
                            Modifier
                                .clip(RoundedCornerShape(cornerDp))
                                .background(glass.cardColor.copy(alpha = if (config.layoutStyle == PlayerLayoutStyle.FULL_SCREEN_ART) 0.92f else 1f))
                                .border(1.dp, glass.dividerColor, RoundedCornerShape(cornerDp))
                                .padding(12.dp)
                        } else {
                            Modifier
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(if (config.layoutStyle == PlayerLayoutStyle.FULL_SCREEN_ART) 68.dp else 56.dp)
                        .clip(RoundedCornerShape(cornerDp.coerceAtMost(24.dp)))
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = songTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = songArtist,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(glass.dividerColor)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(accentColor)
                        )
                    }
                    if (config.showSeekBarTimeLabels) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("1:42", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                            Text("3:18", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                        }
                    }
                }
            }

            // Preview Transport Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (config.showShuffleRepeatButtons) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = null,
                    tint = glass.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Box(
                    modifier = Modifier
                        .width(if (config.playButtonStyle == PlayButtonStyle.PILL) 64.dp else 44.dp)
                        .height(if (config.playButtonStyle == PlayButtonStyle.PILL) 38.dp else 44.dp)
                        .clip(playBtnShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = onAccentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = glass.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
                if (config.showShuffleRepeatButtons) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = null,
                        tint = glass.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // MiniPlayer Bar Preview
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(cornerDp.coerceIn(12.dp, 24.dp)))
                    .background(glass.cardColor)
                    .border(1.dp, glass.dividerColor, RoundedCornerShape(cornerDp.coerceIn(12.dp, 24.dp)))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(cornerDp.coerceAtMost(12.dp)))
                        .background(accentColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Mini Player • $songTitle",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(if (config.playButtonStyle == PlayButtonStyle.PILL) 40.dp else 28.dp)
                        .height(28.dp)
                        .clip(playBtnShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = onAccentColor, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
