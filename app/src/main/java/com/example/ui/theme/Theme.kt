package com.example.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.AccentColorMode
import com.example.data.model.MediaItemModel
import com.example.data.model.PixashAccentPresets
import com.example.data.model.PlayerCustomizeConfig
import com.example.data.model.ThemeMode

@Immutable
data class PixashGlassColors(
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val cardColor: Color,
    val cardElevated: Color,
    val selectedContainer: Color,
    val onSelectedContainer: Color,
    val folderTintBg: Color,
    val folderTintIcon: Color,
    val dividerColor: Color,
    val auroraViolet: Color,
    val auroraBlue: Color,
    val auroraMagenta: Color,
    val auroraCyan: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassElevatedFill: Color,
    val glassOpaqueTop: Color,
    val glassOpaqueBottom: Color,
    val glassOpaqueBorder: Color,
    val glassBorderHighlight: Color,
    val glassBorderEdge: Color,
    val glassSpecularTop: Color,
    val glassShadow: Color,
    val accentGlow: Color,
    val secondaryAccentGlow: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val activeArtBitmap: Bitmap? = null,
    val activeArtKey: String? = null,
    val isLowEndDevice: Boolean = false
)

private fun resolveThemeAccent(
    config: PlayerCustomizeConfig,
    fallback: Color
): Color = when (config.accentColorMode) {
    AccentColorMode.PRESET -> Color(
        PixashAccentPresets.getOrElse(config.presetIndex) { PixashAccentPresets.first() }
    )
    AccentColorMode.CUSTOM -> Color(config.customAccentArgb)
    AccentColorMode.ALBUM_ART -> fallback
}

fun buildDarkFileManagerColors(
    palette: PixashAuroraPalette = defaultDarkAuroraPalette(),
    artBitmap: Bitmap? = null,
    artKey: String? = null,
    lowEnd: Boolean = false,
    accentOverride: Color = FmDarkAccent
): PixashGlassColors {
    val onAccent = if (accentOverride.luminance() > 0.56f) Color(0xFF070B14) else Color.White
    return PixashGlassColors(
        isDark = true,
        backgroundTop = FmDarkBg,
        backgroundBottom = FmDarkBg,
        cardColor = FmDarkCard,
        cardElevated = FmDarkCardElevated,
        selectedContainer = accentOverride,
        onSelectedContainer = onAccent,
        folderTintBg = accentOverride.copy(alpha = 0.16f),
        folderTintIcon = accentOverride,
        dividerColor = FmDarkDivider,
        auroraViolet = palette.primary,
        auroraBlue = palette.secondary,
        auroraMagenta = palette.tertiary,
        auroraCyan = palette.quaternary,
        glassFillTop = FmDarkCard,
        glassFillBottom = FmDarkCard,
        glassElevatedFill = FmDarkCardElevated,
        glassOpaqueTop = FmDarkCard,
        glassOpaqueBottom = FmDarkCard,
        glassOpaqueBorder = FmDarkDivider,
        glassBorderHighlight = FmDarkDivider,
        glassBorderEdge = FmDarkDivider,
        glassSpecularTop = Color.Transparent,
        glassShadow = Color.Black.copy(alpha = 0.48f),
        accentGlow = accentOverride,
        secondaryAccentGlow = palette.tertiary,
        textPrimary = FmDarkTextPrimary,
        textSecondary = FmDarkTextSecondary,
        activeArtBitmap = artBitmap,
        activeArtKey = artKey,
        isLowEndDevice = lowEnd
    )
}

fun buildLightFileManagerColors(
    palette: PixashAuroraPalette = defaultLightAuroraPalette(),
    artBitmap: Bitmap? = null,
    artKey: String? = null,
    lowEnd: Boolean = false,
    accentOverride: Color = FmLightAccent
): PixashGlassColors {
    val onAccent = if (accentOverride.luminance() > 0.56f) Color(0xFF111113) else Color.White
    return PixashGlassColors(
        isDark = false,
        backgroundTop = FmLightBg,
        backgroundBottom = FmLightBg,
        cardColor = FmLightCard,
        cardElevated = FmLightCardElevated,
        selectedContainer = accentOverride,
        onSelectedContainer = onAccent,
        folderTintBg = accentOverride.copy(alpha = 0.14f),
        folderTintIcon = accentOverride,
        dividerColor = FmLightDivider,
        auroraViolet = palette.primary,
        auroraBlue = palette.secondary,
        auroraMagenta = palette.tertiary,
        auroraCyan = palette.quaternary,
        glassFillTop = FmLightCard,
        glassFillBottom = FmLightCard,
        glassElevatedFill = FmLightCardElevated,
        glassOpaqueTop = FmLightCard,
        glassOpaqueBottom = FmLightCard,
        glassOpaqueBorder = FmLightDivider,
        glassBorderHighlight = FmLightDivider,
        glassBorderEdge = FmLightDivider,
        glassSpecularTop = Color.Transparent,
        glassShadow = Color.Black.copy(alpha = 0.08f),
        accentGlow = accentOverride,
        secondaryAccentGlow = Color(0xFF0EA5E9),
        textPrimary = FmLightTextPrimary,
        textSecondary = FmLightTextSecondary,
        activeArtBitmap = artBitmap,
        activeArtKey = artKey,
        isLowEndDevice = lowEnd
    )
}

fun videoDarkGlassColors(accentOverride: Color = FmDarkAccent): PixashGlassColors {
    val onAccent = if (accentOverride.luminance() > 0.56f) Color(0xFF070B14) else Color.White
    return PixashGlassColors(
        isDark = true,
        backgroundTop = VideoSurfaceBg,
        backgroundBottom = VideoSurfaceBg,
        cardColor = VideoSurfaceBg,
        cardElevated = VideoSurfaceElevated,
        selectedContainer = accentOverride,
        onSelectedContainer = onAccent,
        folderTintBg = accentOverride.copy(alpha = 0.16f),
        folderTintIcon = accentOverride,
        dividerColor = VideoDivider,
        auroraViolet = PixashViolet,
        auroraBlue = PixashElectricBlue,
        auroraMagenta = PixashMagenta,
        auroraCyan = PixashCyan,
        glassFillTop = VideoSurfaceBg,
        glassFillBottom = VideoSurfaceBg,
        glassElevatedFill = VideoSurfaceElevated,
        glassOpaqueTop = VideoSurfaceBg,
        glassOpaqueBottom = VideoSurfaceBg,
        glassOpaqueBorder = VideoDivider,
        glassBorderHighlight = Color.White.copy(alpha = 0.22f),
        glassBorderEdge = VideoDivider,
        glassSpecularTop = Color.Transparent,
        glassShadow = Color.Black.copy(alpha = 0.50f),
        accentGlow = accentOverride,
        secondaryAccentGlow = VolumeBoostWarning,
        textPrimary = Color.White,
        textSecondary = FmDarkTextSecondary,
        activeArtBitmap = null,
        activeArtKey = null,
        isLowEndDevice = false
    )
}

private val FallbackDarkColors = buildDarkFileManagerColors()

val LocalPixashColors = staticCompositionLocalOf { FallbackDarkColors }

@Composable
fun PixashTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    @Suppress("UNUSED_PARAMETER") activeMedia: MediaItemModel? = null,
    customizeConfig: PlayerCustomizeConfig = PlayerCustomizeConfig(),
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val context = LocalContext.current
    val lowEnd = remember(context) { isLowEndHardware(context) }
    val defaultPreset = Color(PixashAccentPresets.first())
    val resolvedAccent = resolveThemeAccent(customizeConfig, defaultPreset)
    val onResolvedAccent = if (resolvedAccent.luminance() > 0.56f) Color(0xFF070B14) else Color.White

    val colors = remember(isDark, lowEnd, resolvedAccent) {
        if (isDark) {
            buildDarkFileManagerColors(
                palette = defaultDarkAuroraPalette(),
                artBitmap = null,
                artKey = null,
                lowEnd = lowEnd,
                accentOverride = resolvedAccent
            )
        } else {
            buildLightFileManagerColors(
                palette = defaultLightAuroraPalette(),
                artBitmap = null,
                artKey = null,
                lowEnd = lowEnd,
                accentOverride = resolvedAccent
            )
        }
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = resolvedAccent,
            onPrimary = onResolvedAccent,
            primaryContainer = FmDarkCardElevated,
            onPrimaryContainer = FmDarkTextPrimary,
            secondary = resolvedAccent,
            onSecondary = onResolvedAccent,
            tertiary = PixashCyan,
            onTertiary = Color(0xFF070B14),
            background = FmDarkBg,
            onBackground = FmDarkTextPrimary,
            surface = FmDarkCard,
            onSurface = FmDarkTextPrimary,
            surfaceVariant = FmDarkCardElevated,
            onSurfaceVariant = FmDarkTextSecondary,
            error = ErrorRose,
            outline = FmDarkDivider
        )
    } else {
        lightColorScheme(
            primary = resolvedAccent,
            onPrimary = onResolvedAccent,
            primaryContainer = FmLightCardElevated,
            onPrimaryContainer = FmLightTextPrimary,
            secondary = resolvedAccent,
            onSecondary = onResolvedAccent,
            tertiary = PixashCyan,
            onTertiary = Color.White,
            background = FmLightBg,
            onBackground = FmLightTextPrimary,
            surface = FmLightCard,
            onSurface = FmLightTextPrimary,
            surfaceVariant = FmLightCardElevated,
            onSurfaceVariant = FmLightTextSecondary,
            error = Color(0xFFE11D48),
            outline = FmLightDivider
        )
    }

    CompositionLocalProvider(LocalPixashColors provides colors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
