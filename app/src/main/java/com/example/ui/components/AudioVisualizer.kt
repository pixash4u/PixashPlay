package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.playback.VisualizerMode
import com.example.playback.VisualizerUiState
import com.example.ui.theme.LocalPixashColors

@Composable
fun AudioVisualizerCard(
    state: VisualizerUiState,
    isPlaying: Boolean,
    hasRecordPermission: Boolean,
    onRequestPermission: () -> Unit,
    onToggleMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val active = hasRecordPermission && state.isSupported && state.isCapturing && isPlaying
    val indicatorColor by animateColorAsState(
        targetValue = if (active) glass.accentGlow else glass.textSecondary.copy(alpha = 0.5f),
        label = "visualizer_dot"
    )

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .testTag("audio_visualizer_card"),
        shape = RoundedCornerShape(22.dp),
        glowAccent = active
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(indicatorColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = if (active) glass.accentGlow else glass.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.visualizer_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.textPrimary,
                    modifier = Modifier.weight(1f)
                )

                // Segmented Bars / Wave mode switcher
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(glass.glassFillBottom.copy(alpha = 0.65f))
                        .border(1.dp, glass.glassBorderEdge, RoundedCornerShape(50))
                        .padding(3.dp)
                        .testTag("visualizer_mode_toggle"),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VisualizerModeChip(
                        label = stringResource(R.string.visualizer_bars),
                        selected = state.mode == VisualizerMode.BARS,
                        onClick = {
                            if (state.mode != VisualizerMode.BARS) onToggleMode()
                        },
                        modifier = Modifier.testTag("visualizer_mode_bars")
                    )
                    VisualizerModeChip(
                        label = stringResource(R.string.visualizer_wave),
                        selected = state.mode == VisualizerMode.WAVE,
                        onClick = {
                            if (state.mode != VisualizerMode.WAVE) onToggleMode()
                        },
                        modifier = Modifier.testTag("visualizer_mode_wave")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when {
                !hasRecordPermission -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.visualizer_enable_prompt),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassPill(
                            selected = true,
                            onClick = onRequestPermission,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .testTag("enable_visualizer_button")
                        ) {
                            Text(
                                text = stringResource(R.string.visualizer_enable_button),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }

                !state.isSupported -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.visualizer_unsupported),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> {
                    VisualizerCanvas(
                        state = state,
                        isPlaying = isPlaying,
                        baselineColor = glass.glassBorderEdge.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .testTag("visualizer_canvas")
                    )
                }
            }
        }
    }
}

@Composable
private fun VisualizerModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val shape = RoundedCornerShape(50)
    val bgBrush = if (selected) {
        Brush.horizontalGradient(
            listOf(
                glass.accentGlow.copy(alpha = if (glass.isDark) 0.42f else 0.72f),
                glass.secondaryAccentGlow.copy(alpha = if (glass.isDark) 0.30f else 0.54f)
            )
        )
    } else {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    val borderMod = if (selected) {
        Modifier.border(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.78f), glass.accentGlow.copy(alpha = 0.45f))
            ),
            shape = shape
        )
    } else Modifier

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(bgBrush)
            .then(borderMod)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else glass.textSecondary
        )
    }
}

@Composable
private fun VisualizerCanvas(
    state: VisualizerUiState,
    isPlaying: Boolean,
    baselineColor: Color,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        when (state.mode) {
            VisualizerMode.BARS -> {
                val bars = state.bars
                val count = bars.size.coerceAtLeast(1)
                val slotWidth = width / count
                val barWidth = (slotWidth * 0.62f).coerceAtLeast(2.dp.toPx())
                val gap = (slotWidth - barWidth) / 2f
                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

                val barBrush = Brush.verticalGradient(
                    colors = listOf(
                        glass.secondaryAccentGlow,
                        glass.accentGlow,
                        glass.auroraBlue,
                        glass.auroraViolet
                    ),
                    startY = 0f,
                    endY = height
                )

                // Subtle bottom baseline
                drawLine(
                    color = baselineColor,
                    start = Offset(0f, height - 1.dp.toPx()),
                    end = Offset(width, height - 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )

                for (i in 0 until count) {
                    val amplitude = if (isPlaying) {
                        bars[i].coerceIn(0.06f, 1f)
                    } else {
                        0.08f
                    }
                    val barHeight = (height - 4.dp.toPx()) * amplitude
                    val left = i * slotWidth + gap
                    val top = height - barHeight

                    drawRoundRect(
                        brush = barBrush,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner
                    )

                    if (isPlaying && amplitude > 0.14f) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.72f),
                            topLeft = Offset(left, top),
                            size = Size(barWidth, 2.5.dp.toPx().coerceAtMost(barHeight)),
                            cornerRadius = corner
                        )
                    }
                }
            }

            VisualizerMode.WAVE -> {
                val samples = state.waveform
                val count = samples.size
                val centerY = height / 2f
                val maxAmp = (height * 0.44f)

                // Center reference baseline
                drawLine(
                    color = baselineColor,
                    start = Offset(0f, centerY),
                    end = Offset(width, centerY),
                    strokeWidth = 1.dp.toPx()
                )

                if (count < 2) return@Canvas

                val stepX = width / (count - 1).toFloat()
                val strokePath = Path()
                val fillPath = Path()

                fun sampleY(index: Int): Float {
                    val amp = if (isPlaying) samples[index].coerceIn(-1f, 1f) else 0f
                    return centerY - amp * maxAmp
                }

                val firstY = sampleY(0)
                strokePath.moveTo(0f, firstY)
                fillPath.moveTo(0f, centerY)
                fillPath.lineTo(0f, firstY)

                for (i in 0 until count - 1) {
                    val x0 = i * stepX
                    val y0 = sampleY(i)
                    val x1 = (i + 1) * stepX
                    val y1 = sampleY(i + 1)
                    val midX = (x0 + x1) / 2f
                    val midY = (y0 + y1) / 2f
                    strokePath.quadraticTo(x0, y0, midX, midY)
                    fillPath.quadraticTo(x0, y0, midX, midY)
                }

                val lastX = (count - 1) * stepX
                val lastY = sampleY(count - 1)
                strokePath.lineTo(lastX, lastY)
                fillPath.lineTo(lastX, lastY)
                fillPath.lineTo(lastX, centerY)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            glass.accentGlow.copy(alpha = 0.30f),
                            glass.secondaryAccentGlow.copy(alpha = 0.16f),
                            glass.auroraViolet.copy(alpha = 0.25f)
                        ),
                        startY = 0f,
                        endY = height
                    )
                )

                val waveBrush = Brush.horizontalGradient(
                    colors = listOf(
                        glass.auroraViolet,
                        glass.accentGlow,
                        glass.secondaryAccentGlow,
                        glass.auroraBlue
                    )
                )

                // Soft outer glow stroke
                drawPath(
                    path = strokePath,
                    brush = waveBrush,
                    style = Stroke(
                        width = 5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    ),
                    alpha = 0.26f
                )

                // Crisp waveform stroke
                drawPath(
                    path = strokePath,
                    brush = waveBrush,
                    style = Stroke(
                        width = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}
