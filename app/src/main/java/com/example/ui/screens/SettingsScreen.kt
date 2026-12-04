package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.ZoomOutMap
import com.example.BuildConfig
import com.example.util.SigningInfoHelper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FolderPreferencesEntity
import com.example.data.model.DamagedVideoAction
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.ThemeMode
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VolumeBoostOption
import com.example.data.model.formatFileSize
import com.example.ui.components.LiquidGlassDialog
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.VolumeBoostWarning
import com.example.ui.viewmodel.LibraryUiState
import com.example.util.CrashLogManager

private val AUDIO_LANGUAGE_OPTIONS = listOf(
    "auto" to "Auto",
    "en" to "English",
    "hi" to "Hindi",
    "bn" to "Bengali",
    "es" to "Spanish",
    "ja" to "Japanese",
    "ko" to "Korean",
    "fr" to "French",
    "de" to "German"
)

private val SUBTITLE_LANGUAGE_OPTIONS = listOf(
    "auto" to "Auto",
    "off" to "Off",
    "en" to "English",
    "hi" to "Hindi",
    "bn" to "Bengali",
    "es" to "Spanish",
    "ja" to "Japanese",
    "ko" to "Korean",
    "fr" to "French"
)

@Composable
fun SettingsScreen(
    uiState: LibraryUiState,
    onBack: () -> Unit,
    onOpenCustomize: () -> Unit = {},
    onSelectDecoderMode: (VideoDecoderMode) -> Unit,
    onSelectDamagedVideoAction: (DamagedVideoAction) -> Unit = {},
    onSetAutoPlayNext: (Boolean) -> Unit,
    onSelectSeekStepSeconds: (Int) -> Unit,
    onSetAutoPip: (Boolean) -> Unit,
    onSelectDefaultAudioLanguage: (String) -> Unit,
    onSelectDefaultSubtitleLanguage: (String) -> Unit,
    onSetGestureSeek: (Boolean) -> Unit,
    onSetGestureBrightness: (Boolean) -> Unit,
    onSetGestureVolume: (Boolean) -> Unit,
    onSetGestureDoubleTap: (Boolean) -> Unit,
    onSetGesturePinchZoom: (Boolean) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectSubtitleSize: (SubtitleSizeOption) -> Unit,
    onSelectVolumeBoost: (VolumeBoostOption) -> Unit = {},
    onSetFolderViewSongs: (Boolean) -> Unit = {},
    onSetFolderViewVideos: (Boolean) -> Unit = {},
    onSetRestoreLastSession: (Boolean) -> Unit = {},
    onUnhideFolder: (String) -> Unit = {},
    onDismissBatteryHint: () -> Unit = {},
    onSaveTelegramCredentials: (String, String) -> Unit = { _, _ -> },
    onClearTelegramCredentials: () -> Unit = {},
    onSelectTelegramSyncInterval: (Int) -> Unit = {},
    onSelectTelegramTempLimit: (Int) -> Unit = {},
    onClearTelegramCache: () -> Unit = {},
    onRefreshTelegramCacheUsage: () -> Unit = {},
    onSetAutoAddPlayedTelegram: (Boolean) -> Unit = {},
    onSetStreamTelegramWifiOnly: (Boolean) -> Unit = {},
    onResetTelegramMobileData: () -> Unit = {},
    onOpenTelegram: () -> Unit = {},
    onLogOutTelegram: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val glass = LocalPixashColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(glass.backgroundTop)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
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
                modifier = Modifier.testTag("settings_back_button")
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
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        SettingsContent(
            uiState = uiState,
            hiddenFolders = uiState.hiddenFolders,
            onOpenCustomize = onOpenCustomize,
            onSelectDecoderMode = onSelectDecoderMode,
            onSelectDamagedVideoAction = onSelectDamagedVideoAction,
            onSetAutoPlayNext = onSetAutoPlayNext,
            onSelectSeekStepSeconds = onSelectSeekStepSeconds,
            onSetAutoPip = onSetAutoPip,
            onSelectDefaultAudioLanguage = onSelectDefaultAudioLanguage,
            onSelectDefaultSubtitleLanguage = onSelectDefaultSubtitleLanguage,
            onSetGestureSeek = onSetGestureSeek,
            onSetGestureBrightness = onSetGestureBrightness,
            onSetGestureVolume = onSetGestureVolume,
            onSetGestureDoubleTap = onSetGestureDoubleTap,
            onSetGesturePinchZoom = onSetGesturePinchZoom,
            onSelectThemeMode = onSelectThemeMode,
            onSelectSubtitleSize = onSelectSubtitleSize,
            onSelectVolumeBoost = onSelectVolumeBoost,
            onSetFolderViewSongs = onSetFolderViewSongs,
            onSetFolderViewVideos = onSetFolderViewVideos,
            onSetRestoreLastSession = onSetRestoreLastSession,
            onUnhideFolder = onUnhideFolder,
            onDismissBatteryHint = onDismissBatteryHint,
            onSaveTelegramCredentials = onSaveTelegramCredentials,
            onClearTelegramCredentials = onClearTelegramCredentials,
            onSelectTelegramSyncInterval = onSelectTelegramSyncInterval,
            onSelectTelegramTempLimit = onSelectTelegramTempLimit,
            onClearTelegramCache = onClearTelegramCache,
            onRefreshTelegramCacheUsage = onRefreshTelegramCacheUsage,
            onSetAutoAddPlayedTelegram = onSetAutoAddPlayedTelegram,
            onSetStreamTelegramWifiOnly = onSetStreamTelegramWifiOnly,
            onResetTelegramMobileData = onResetTelegramMobileData,
            onOpenTelegram = onOpenTelegram,
            onLogOutTelegram = onLogOutTelegram,
            bottomPadding = 24.dp,
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 840.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth()
        )
    }
}

@Composable
fun SettingsContent(
    uiState: LibraryUiState,
    hiddenFolders: List<FolderPreferencesEntity> = uiState.hiddenFolders,
    onOpenCustomize: () -> Unit = {},
    onSelectDecoderMode: (VideoDecoderMode) -> Unit,
    onSelectDamagedVideoAction: (DamagedVideoAction) -> Unit = {},
    onSetAutoPlayNext: (Boolean) -> Unit,
    onSelectSeekStepSeconds: (Int) -> Unit,
    onSetAutoPip: (Boolean) -> Unit,
    onSelectDefaultAudioLanguage: (String) -> Unit,
    onSelectDefaultSubtitleLanguage: (String) -> Unit,
    onSetGestureSeek: (Boolean) -> Unit,
    onSetGestureBrightness: (Boolean) -> Unit,
    onSetGestureVolume: (Boolean) -> Unit,
    onSetGestureDoubleTap: (Boolean) -> Unit,
    onSetGesturePinchZoom: (Boolean) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectSubtitleSize: (SubtitleSizeOption) -> Unit,
    onSelectVolumeBoost: (VolumeBoostOption) -> Unit = {},
    onSetFolderViewSongs: (Boolean) -> Unit = {},
    onSetFolderViewVideos: (Boolean) -> Unit = {},
    onSetRestoreLastSession: (Boolean) -> Unit = {},
    onUnhideFolder: (String) -> Unit = {},
    onDismissBatteryHint: () -> Unit = {},
    onSaveTelegramCredentials: (String, String) -> Unit = { _, _ -> },
    onClearTelegramCredentials: () -> Unit = {},
    onSelectTelegramSyncInterval: (Int) -> Unit = {},
    onSelectTelegramTempLimit: (Int) -> Unit = {},
    onClearTelegramCache: () -> Unit = {},
    onRefreshTelegramCacheUsage: () -> Unit = {},
    onSetAutoAddPlayedTelegram: (Boolean) -> Unit = {},
    onSetStreamTelegramWifiOnly: (Boolean) -> Unit = {},
    onResetTelegramMobileData: () -> Unit = {},
    onOpenTelegram: () -> Unit = {},
    onLogOutTelegram: () -> Unit = {},
    bottomPadding: Dp = 24.dp,
    headerContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val context = LocalContext.current
    val lastCrashReport = remember(context) { CrashLogManager.getLastCrashReport(context) }
    var showLastCrashDialog by remember { mutableStateOf(false) }
    val isIgnoringBatteryOptimizations = remember(context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (headerContent != null) {
            item(key = "settings_embedded_header", contentType = "settings_header") {
                headerContent()
            }
        }

        if (!uiState.batteryHintDismissed && !isIgnoringBatteryOptimizations) {
            item(key = "battery_optimization_hint", contentType = "settings_card") {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    elevated = true,
                    modifier = Modifier.testTag("settings_battery_hint_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SettingsSectionTitle(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "Unrestricted Playback Battery",
                            tint = glass.folderTintIcon
                        )
                        Text(
                            text = "Some devices restrict storage access after 5–10 minutes of playback. Set Pixash Play to Unrestricted in Battery settings for uninterrupted long videos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassPill(
                                selected = true,
                                onClick = {
                                    val optIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    val appIntent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    )
                                    runCatching { context.startActivity(optIntent) }
                                        .onFailure { runCatching { context.startActivity(appIntent) } }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("settings_battery_open_button")
                            ) {
                                Text(
                                    text = "Battery Settings",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.onSelectedContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = onDismissBatteryHint,
                                modifier = Modifier.testTag("settings_battery_dismiss_button")
                            ) {
                                Text("Dismiss", color = glass.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Appearance > Customize & Theme
        item(key = "appearance_customize_section", contentType = "settings_card") {
            LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsSectionTitle(
                        icon = Icons.Rounded.Palette,
                        title = "Appearance",
                        tint = glass.folderTintIcon
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glass.cardElevated)
                            .border(1.dp, glass.dividerColor, RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenCustomize)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("settings_customize_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(glass.folderTintBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = glass.folderTintIcon,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Customize",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.textPrimary
                            )
                            Text(
                                text = "Now Playing layout, accent colors & buttons",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = glass.textSecondary
                        )
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "App Theme",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = mode == uiState.themeMode
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectThemeMode(mode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("settings_theme_${mode.name.lowercase()}")
                            ) {
                                Text(
                                    text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = glass.folderTintIcon, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.subtitle_size),
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textSecondary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SubtitleSizeOption.entries.forEach { size ->
                            val selected = size == uiState.subtitleSize
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectSubtitleSize(size) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("settings_sub_size_${size.name.lowercase()}")
                            ) {
                                Text(
                                    text = size.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Video: Volume Boost & Playback / Seek
        item(key = "playback_section", contentType = "settings_card") {
            LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsSectionTitle(
                        icon = Icons.Rounded.FastForward,
                        title = "Video Playback & Seeking",
                        tint = glass.folderTintIcon
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = if (uiState.volumeBoostOption.maxPercent > 100) VolumeBoostWarning else glass.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Volume boost",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textSecondary
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VolumeBoostOption.entries.forEach { option ->
                            val selected = uiState.volumeBoostOption == option
                            val pillLabel = when (option) {
                                VolumeBoostOption.OFF -> "Off"
                                VolumeBoostOption.BOOST_150 -> "150%"
                                VolumeBoostOption.BOOST_200 -> "200%"
                                VolumeBoostOption.BOOST_300 -> "300%"
                            }
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectVolumeBoost(option) },
                                modifier = Modifier
                                    .height(38.dp)
                                    .testTag("settings_volume_boost_${option.name.lowercase()}")
                            ) {
                                Text(
                                    text = pillLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (uiState.volumeBoostOption.maxPercent > 100) {
                            "Default is 100%. Boosted volume (up to ${uiState.volumeBoostOption.maxPercent}%) may distort or stress device speakers."
                        } else {
                            "Off by default — playback uses standard 100% device volume without LoudnessEnhancer."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.volumeBoostOption.maxPercent > 100) VolumeBoostWarning else glass.textSecondary
                    )

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "Double-tap & keyboard seek step",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5, 10, 30).forEach { secs ->
                            val selected = uiState.seekStepSeconds == secs
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectSeekStepSeconds(secs) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("settings_seek_step_$secs")
                            ) {
                                Text(
                                    text = "${secs}s",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.PlayCircleOutline,
                        title = "Auto-play next video",
                        subtitle = "Automatically start the next video in queue when finished",
                        checked = uiState.autoPlayNextEnabled,
                        onCheckedChange = onSetAutoPlayNext,
                        testTag = "settings_auto_play_next_switch"
                    )

                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.PictureInPictureAlt,
                        title = stringResource(R.string.auto_pip),
                        subtitle = "Enter Picture-in-Picture automatically when leaving active video",
                        checked = uiState.autoPipEnabled,
                        onCheckedChange = onSetAutoPip,
                        testTag = "settings_auto_pip_switch"
                    )

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "When a video is damaged",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DamagedVideoAction.entries.forEach { action ->
                            val selected = uiState.damagedVideoAction == action
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) glass.selectedContainer else glass.cardElevated)
                                    .border(
                                        1.dp,
                                        if (selected) glass.selectedContainer else glass.dividerColor,
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clickable { onSelectDamagedVideoAction(action) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("settings_damaged_video_${action.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = action.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                    )
                                    Text(
                                        text = action.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) {
                                            glass.onSelectedContainer.copy(alpha = 0.8f)
                                        } else {
                                            glass.textSecondary
                                        }
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = glass.onSelectedContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Default Video Decoder
        item(key = "decoder_section", contentType = "settings_card") {
            LiquidGlassSurface(shape = RoundedCornerShape(24.dp), elevated = true) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsSectionTitle(
                        icon = Icons.Rounded.Memory,
                        title = "Default Video Decoder",
                        tint = glass.folderTintIcon
                    )
                    VideoDecoderMode.entries.forEach { mode ->
                        val selected = uiState.videoDecoderMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) glass.selectedContainer else glass.cardElevated)
                                .border(
                                    1.dp,
                                    if (selected) glass.selectedContainer else glass.dividerColor,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { onSelectDecoderMode(mode) }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("settings_decoder_${mode.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                )
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) {
                                        glass.onSelectedContainer.copy(alpha = 0.8f)
                                    } else {
                                        glass.textSecondary
                                    }
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = glass.onSelectedContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Default Audio & Subtitle Languages
        item(key = "languages_section", contentType = "settings_card") {
            LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsSectionTitle(
                        icon = Icons.Rounded.Language,
                        title = "Default Track Languages",
                        tint = glass.folderTintIcon
                    )

                    Text(
                        text = "Default audio language",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AUDIO_LANGUAGE_OPTIONS.forEach { (code, label) ->
                            val selected = uiState.defaultAudioLanguage.equals(code, ignoreCase = true)
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectDefaultAudioLanguage(code) },
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("settings_audio_lang_$code")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "Default subtitle language",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SUBTITLE_LANGUAGE_OPTIONS.forEach { (code, label) ->
                            val selected = uiState.defaultSubtitleLanguage.equals(code, ignoreCase = true)
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectDefaultSubtitleLanguage(code) },
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("settings_sub_lang_$code")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Player Gestures
        item(key = "gestures_section", contentType = "settings_card") {
            LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsSectionTitle(
                        icon = Icons.Rounded.Gesture,
                        title = "Video Player Gestures",
                        tint = glass.folderTintIcon
                    )

                    SettingsSwitchRow(
                        icon = Icons.Rounded.Swipe,
                        title = "Horizontal swipe seek",
                        subtitle = "Drag left or right anywhere on video to scrub playback",
                        checked = uiState.gestureSeekEnabled,
                        onCheckedChange = onSetGestureSeek,
                        testTag = "settings_gesture_seek"
                    )
                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.BrightnessMedium,
                        title = "Left vertical swipe brightness",
                        subtitle = "Adjust screen brightness on left half",
                        checked = uiState.gestureBrightnessEnabled,
                        onCheckedChange = onSetGestureBrightness,
                        testTag = "settings_gesture_brightness"
                    )
                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.VolumeUp,
                        title = "Right vertical swipe volume",
                        subtitle = "Adjust volume on right half (100% default, boost optional)",
                        checked = uiState.gestureVolumeEnabled,
                        onCheckedChange = onSetGestureVolume,
                        testTag = "settings_gesture_volume"
                    )
                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.TouchApp,
                        title = "Double-tap skip / play-pause",
                        subtitle = "Double-tap sides to seek by ${uiState.seekStepSeconds}s, center to pause",
                        checked = uiState.gestureDoubleTapEnabled,
                        onCheckedChange = onSetGestureDoubleTap,
                        testTag = "settings_gesture_double_tap"
                    )
                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.ZoomOutMap,
                        title = "Pinch to zoom & pan",
                        subtitle = "Use two fingers to zoom up to 4x during playback",
                        checked = uiState.gesturePinchZoomEnabled,
                        onCheckedChange = onSetGesturePinchZoom,
                        testTag = "settings_gesture_pinch_zoom"
                    )
                }
            }
        }

        // Library View & Session
        item(key = "library_folders_section", contentType = "settings_card") {
            LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsSectionTitle(
                        icon = Icons.Rounded.Folder,
                        title = "Library View",
                        tint = glass.folderTintIcon
                    )

                    SettingsSwitchRow(
                        icon = Icons.Rounded.MusicNote,
                        title = "Show songs in folders",
                        subtitle = "Group Songs tab by folder instead of a flat song list",
                        checked = uiState.folderViewSongs,
                        onCheckedChange = onSetFolderViewSongs,
                        testTag = "settings_folder_view_songs"
                    )

                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.Folder,
                        title = "Show videos in folders",
                        subtitle = "Group Videos tab by folder on open (default on)",
                        checked = uiState.folderViewVideos,
                        onCheckedChange = onSetFolderViewVideos,
                        testTag = "settings_folder_view_videos"
                    )

                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.History,
                        title = stringResource(R.string.restore_last_session),
                        subtitle = "Restore last played song, queue, and position ready to play on launch",
                        checked = uiState.restoreLastSessionOnLaunch,
                        onCheckedChange = onSetRestoreLastSession,
                        testTag = "settings_restore_session_switch"
                    )
                }
            }
        }

        // Hidden Folders Manager
        item(key = "hidden_folders_section", contentType = "settings_card") {
            LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsSectionTitle(
                        icon = Icons.Rounded.FolderOff,
                        title = "Hidden folders",
                        tint = glass.folderTintIcon
                    )
                    if (hiddenFolders.isEmpty()) {
                        Text(
                            text = "No hidden folders",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            modifier = Modifier.testTag("settings_no_hidden_folders")
                        )
                    } else {
                        hiddenFolders.forEachIndexed { idx, folder ->
                            if (idx > 0) {
                                HorizontalDivider(color = glass.dividerColor)
                            }
                            val displayTitle = folder.customDisplayName?.takeIf { it.isNotBlank() }
                                ?: folder.folderPath.trimEnd('/').substringAfterLast('/').ifBlank { folder.folderPath }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(glass.folderTintBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = glass.folderTintIcon,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = glass.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = folder.folderPath,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                LiquidGlassPill(
                                    selected = true,
                                    onClick = { onUnhideFolder(folder.folderPath) },
                                    modifier = Modifier
                                        .height(36.dp)
                                        .testTag("settings_restore_folder_$idx")
                                ) {
                                    Text(
                                        text = "Restore",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = glass.onSelectedContainer,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Telegram Integration
        item(key = "telegram_section", contentType = "settings_card") {
            TelegramSettingsCard(
                hasCredentials = uiState.telegramHasCredentials,
                maskedApiId = uiState.telegramMaskedApiId,
                syncIntervalMinutes = uiState.telegramSyncIntervalMinutes,
                hasSession = uiState.telegramHasSession,
                tempLimitMb = uiState.telegramTempStorageLimitMb,
                tempUsedBytes = uiState.telegramTempStorageUsedBytes,
                deviceFreeBytes = uiState.telegramDeviceFreeBytes,
                isLowStorage = uiState.telegramIsLowStorage,
                autoAddPlayedToList = uiState.autoAddPlayedTelegramToList,
                streamWifiOnly = uiState.streamTelegramWifiOnly,
                mobileDataBytes = uiState.telegramMobileDataBytes,
                onSaveCredentials = onSaveTelegramCredentials,
                onClearCredentials = onClearTelegramCredentials,
                onSelectSyncInterval = onSelectTelegramSyncInterval,
                onSelectTempLimit = onSelectTelegramTempLimit,
                onClearCache = onClearTelegramCache,
                onRefreshCacheUsage = onRefreshTelegramCacheUsage,
                onSetAutoAddPlayed = onSetAutoAddPlayedTelegram,
                onSetStreamWifiOnly = onSetStreamTelegramWifiOnly,
                onResetMobileData = onResetTelegramMobileData,
                onOpenTelegram = onOpenTelegram,
                onLogOutTelegram = onLogOutTelegram
            )
        }

        // About & Diagnostics
        item(key = "about_section", contentType = "settings_card") {
            val signingSha256Prefix16 = remember(context) {
                SigningInfoHelper.getSigningSha256Prefix16(context)
            }
            LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsSectionTitle(
                        icon = Icons.Rounded.Info,
                        title = "About",
                        tint = glass.folderTintIcon
                    )
                    SettingsMetricRow(
                        label = "Version",
                        value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                    )
                    HorizontalDivider(color = glass.dividerColor)
                    SettingsMetricRow(
                        label = "Build date",
                        value = BuildConfig.BUILD_DATE_TIME
                    )
                    HorizontalDivider(color = glass.dividerColor)
                    SettingsMetricRow(
                        label = "Build type",
                        value = BuildConfig.BUILD_TYPE.replaceFirstChar { it.uppercase() }
                    )
                    HorizontalDivider(color = glass.dividerColor)
                    SettingsMetricRow(
                        label = "Application ID",
                        value = BuildConfig.APPLICATION_ID
                    )
                    HorizontalDivider(color = glass.dividerColor)
                    SettingsMetricRow(
                        label = "Signing key (SHA-256)",
                        value = signingSha256Prefix16
                    )

                    HorizontalDivider(color = glass.dividerColor)
                    Spacer(Modifier.height(2.dp))
                    SettingsSectionTitle(
                        icon = Icons.Rounded.BugReport,
                        title = "Diagnostics",
                        tint = glass.folderTintIcon
                    )
                    Text(
                        text = if (lastCrashReport != null) {
                            "A previous crash report is saved on device. Share the diagnostic log for troubleshooting."
                        } else {
                            "No crashes recorded. Export diagnostic events anytime to investigate playback, notification, or startup performance."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.cardElevated)
                            .border(0.75.dp, glass.dividerColor, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SettingsMetricRow(
                            "Startup time",
                            if (uiState.startupTimeMs > 0L) "${uiState.startupTimeMs} ms" else "Measuring..."
                        )
                        SettingsMetricRow(
                            "Last library load",
                            if (uiState.lastLibraryLoadMs > 0L) "${uiState.lastLibraryLoadMs} ms" else "Cached"
                        )
                        SettingsMetricRow("Library refreshes", "${uiState.libraryRefreshCount}")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassPill(
                            selected = true,
                            onClick = {
                                CrashLogManager.createShareDiagnosticLogIntent(context)?.let { intent ->
                                    context.startActivity(intent)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("settings_share_diagnostic_log")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Share,
                                    contentDescription = null,
                                    tint = glass.onSelectedContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Share Log",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.onSelectedContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (lastCrashReport != null) {
                            LiquidGlassPill(
                                selected = false,
                                onClick = { showLastCrashDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("settings_view_last_crash")
                            ) {
                                Text(
                                    text = "View Crash",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLastCrashDialog && lastCrashReport != null) {
        CrashReportDialog(
            title = "Last Crash Log",
            subtitle = "Saved locally on device from the most recent unexpected shutdown.",
            reportText = lastCrashReport,
            onShare = {
                CrashLogManager.createShareDiagnosticLogIntent(context)?.let { intent ->
                    context.startActivity(intent)
                }
            },
            onDismiss = { showLastCrashDialog = false },
            dismissLabel = "Close"
        )
    }
}

@Composable
fun CrashReportDialog(
    title: String,
    subtitle: String,
    reportText: String,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Dismiss"
) {
    val glass = LocalPixashColors.current
    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.BugReport,
                    contentDescription = null,
                    tint = glass.folderTintIcon,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 260.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.cardElevated)
                    .border(1.dp, glass.dividerColor, RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = reportText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = glass.textPrimary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("crash_dialog_dismiss_button")
                ) {
                    Text(dismissLabel, color = glass.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                LiquidGlassPill(
                    selected = true,
                    onClick = onShare,
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("crash_dialog_share_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = null,
                            tint = glass.onSelectedContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Share Log", color = glass.onSelectedContainer, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(
    icon: ImageVector,
    title: String,
    tint: Color
) {
    val glass = LocalPixashColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val glass = LocalPixashColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = glass.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = glass.selectedContainer,
                checkedThumbColor = glass.onSelectedContainer
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SettingsMetricRow(
    label: String,
    value: String
) {
    val glass = LocalPixashColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TelegramSettingsCard(
    hasCredentials: Boolean,
    maskedApiId: String,
    syncIntervalMinutes: Int,
    hasSession: Boolean,
    tempLimitMb: Int,
    tempUsedBytes: Long,
    deviceFreeBytes: Long,
    isLowStorage: Boolean,
    autoAddPlayedToList: Boolean,
    streamWifiOnly: Boolean,
    mobileDataBytes: Long,
    onSaveCredentials: (String, String) -> Unit,
    onClearCredentials: () -> Unit,
    onSelectSyncInterval: (Int) -> Unit,
    onSelectTempLimit: (Int) -> Unit,
    onClearCache: () -> Unit,
    onRefreshCacheUsage: () -> Unit,
    onSetAutoAddPlayed: (Boolean) -> Unit,
    onSetStreamWifiOnly: (Boolean) -> Unit,
    onResetMobileData: () -> Unit,
    onOpenTelegram: () -> Unit,
    onLogOutTelegram: () -> Unit
) {
    val glass = LocalPixashColors.current
    var apiIdInput by remember { mutableStateOf("") }
    var apiHashInput by remember { mutableStateOf("") }
    var showHash by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshCacheUsage()
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.testTag("settings_telegram_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SettingsSectionTitle(
                    icon = Icons.Rounded.Send,
                    title = stringResource(R.string.telegram_title),
                    tint = glass.folderTintIcon
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (hasCredentials) glass.selectedContainer else glass.cardElevated)
                        .border(0.75.dp, glass.dividerColor, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (hasCredentials) {
                            "Saved ($maskedApiId)"
                        } else {
                            "Not configured"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (hasCredentials) glass.onSelectedContainer else glass.textSecondary
                    )
                }
            }

            Text(
                text = stringResource(R.string.telegram_api_help),
                style = MaterialTheme.typography.bodySmall,
                color = glass.folderTintIcon
            )

            OutlinedTextField(
                value = apiIdInput,
                onValueChange = { value -> apiIdInput = value.filter { it.isDigit() } },
                label = { Text("api_id") },
                placeholder = { Text(if (hasCredentials) maskedApiId else "12345678") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.folderTintIcon,
                    unfocusedBorderColor = glass.dividerColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_telegram_api_id")
            )

            OutlinedTextField(
                value = apiHashInput,
                onValueChange = { apiHashInput = it },
                label = { Text("api_hash") },
                placeholder = { Text(if (hasCredentials) "Encrypted with Keystore" else "32-char hex string") },
                singleLine = true,
                visualTransformation = if (showHash) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(
                        onClick = { showHash = !showHash },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (showHash) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showHash) "Hide api_hash" else "Show api_hash"
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.folderTintIcon,
                    unfocusedBorderColor = glass.dividerColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_telegram_api_hash")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassPill(
                    selected = true,
                    onClick = {
                        onSaveCredentials(apiIdInput, apiHashInput)
                        if (apiIdInput.isNotBlank() && apiHashInput.isNotBlank()) {
                            apiIdInput = ""
                            apiHashInput = ""
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("settings_telegram_save_button")
                ) {
                    Text(
                        text = if (hasCredentials) "Update Keys" else "Save Keys",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.onSelectedContainer
                    )
                }

                if (hasCredentials) {
                    LiquidGlassPill(
                        selected = false,
                        onClick = {
                            apiIdInput = ""
                            apiHashInput = ""
                            onClearCredentials()
                        },
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("settings_telegram_clear_button")
                    ) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = glass.dividerColor)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = null,
                    tint = glass.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Background channel sync",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.textSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to stringResource(R.string.telegram_sync_off),
                    15 to "15m",
                    30 to "30m",
                    60 to "60m"
                ).forEach { (minutes, label) ->
                    val selected = syncIntervalMinutes == minutes
                    LiquidGlassPill(
                        selected = selected,
                        onClick = { onSelectSyncInterval(minutes) },
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("settings_telegram_sync_$minutes")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) glass.onSelectedContainer else glass.textPrimary
                        )
                    }
                }
            }

            HorizontalDivider(color = glass.dividerColor)

            if (isLowStorage) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VolumeBoostWarning.copy(alpha = 0.16f))
                        .border(0.75.dp, VolumeBoostWarning.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("settings_telegram_low_storage_warning"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = VolumeBoostWarning,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Low phone storage (${formatFileSize(deviceFreeBytes)} free). Temporary buffer capped at 100 MB automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textPrimary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = glass.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Temporary storage limit",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                }
                Text(
                    text = "Used: ${formatFileSize(tempUsedBytes)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.folderTintIcon,
                    modifier = Modifier.testTag("settings_telegram_cache_usage")
                )
            }

            Text(
                text = "Temporary storage used right now: ${formatFileSize(tempUsedBytes)}. Streamed parts auto-delete when playback stops or exceeds the limit.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    100 to "100 MB",
                    300 to "300 MB",
                    500 to "500 MB",
                    1024 to "1 GB"
                ).forEach { (limitMb, label) ->
                    val selected = tempLimitMb == limitMb
                    LiquidGlassPill(
                        selected = selected,
                        onClick = { onSelectTempLimit(limitMb) },
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("settings_telegram_temp_limit_$limitMb")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            LiquidGlassPill(
                selected = false,
                onClick = onClearCache,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .testTag("settings_telegram_clear_cache_button")
            ) {
                Text(
                    text = "Clear temporary files now",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.textPrimary
                )
            }

            HorizontalDivider(color = glass.dividerColor)

            SettingsSwitchRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Auto add played Telegram items to my lists",
                subtitle = "Keep lightweight Telegram Songs and Telegram Videos lists without saving media bytes",
                checked = autoAddPlayedToList,
                onCheckedChange = onSetAutoAddPlayed,
                testTag = "settings_telegram_auto_add_played"
            )

            HorizontalDivider(color = glass.dividerColor)

            SettingsSwitchRow(
                icon = Icons.Rounded.Wifi,
                title = "Stream only on Wi-Fi",
                subtitle = "Prevent Telegram streaming when on mobile or metered connections",
                checked = streamWifiOnly,
                onCheckedChange = onSetStreamWifiOnly,
                testTag = "settings_telegram_wifi_only"
            )

            HorizontalDivider(color = glass.dividerColor)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DataUsage,
                        contentDescription = null,
                        tint = glass.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Mobile data used (streaming)",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textPrimary
                        )
                        Text(
                            text = formatFileSize(mobileDataBytes),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.folderTintIcon,
                            modifier = Modifier.testTag("settings_telegram_mobile_data_value")
                        )
                    }
                }
                LiquidGlassPill(
                    selected = false,
                    onClick = onResetMobileData,
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("settings_telegram_reset_mobile_data")
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }
            }

            HorizontalDivider(color = glass.dividerColor)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassPill(
                    selected = false,
                    onClick = onOpenTelegram,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("settings_open_telegram_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Send,
                            contentDescription = null,
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Open Telegram",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textPrimary
                        )
                    }
                }

                if (hasSession) {
                    LiquidGlassPill(
                        selected = false,
                        onClick = onLogOutTelegram,
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("settings_telegram_logout_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.telegram_logout),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
