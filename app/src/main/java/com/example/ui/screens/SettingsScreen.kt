package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.view.WindowManager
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.ZoomOutMap
import com.example.BuildConfig
import com.example.util.SigningInfoHelper
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FolderPreferencesEntity
import androidx.compose.material.icons.rounded.Lyrics
import com.example.data.model.DamagedVideoAction
import com.example.data.model.HOLD_TO_SPEED_STEPS
import com.example.data.model.LyricsTextSize
import com.example.data.model.SongsHomeRowType
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.ThemeMode
import com.example.data.model.VideoCardShape
import com.example.data.model.VideoClassificationThresholds
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VideoFilterPreset
import com.example.data.model.VideoMiniPlayerStyle
import com.example.data.model.VideoPlayerControlsMode
import com.example.data.model.VideoStartMode
import com.example.data.model.VideoThumbnailPositionOption
import com.example.data.model.VideoTitleDisplayMode
import com.example.data.model.VideosChip
import com.example.data.model.VolumeBoostOption
import com.example.data.model.formatHoldSpeedLabel
import com.example.data.model.normalizeSongsHomeRowOrder
import com.example.ui.components.LiquidGlassDialog
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.VolumeBoostWarning
import com.example.ui.viewmodel.LibraryUiState
import com.example.util.CrashLogManager
import com.example.util.SecureApiKeyStore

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
    onSetListeningHistoryEnabled: (Boolean) -> Unit = {},
    onClearListeningHistory: () -> Unit = {},
    onSelectTopTracksMinPlays: (Int) -> Unit = {},
    onToggleSongsHomeRowVisibility: (SongsHomeRowType) -> Unit = {},
    onMoveSongsHomeRow: (SongsHomeRowType, Int) -> Unit = { _, _ -> },
    onRebuildCollections: () -> Unit = {},
    onSelectVideoThumbnailPosition: (VideoThumbnailPositionOption) -> Unit = {},
    onRegenerateVideoThumbnails: () -> Unit = {},
    onSelectVideoTitleDisplayMode: (VideoTitleDisplayMode) -> Unit = {},
    onSelectVideoCardShapeAll: (VideoCardShape) -> Unit = {},
    onSelectVideoCardsPerRowAll: (Int) -> Unit = {},
    onUpdateVideoClassificationThresholds: (VideoClassificationThresholds) -> Unit = {},
    onSetFetchTmdbPosters: (Boolean) -> Unit = {},
    onSetTmdbWifiOnly: (Boolean) -> Unit = {},
    onSaveTmdbApiKey: (String) -> Unit = {},
    onSelectVideoPlayerControlsMode: (VideoPlayerControlsMode) -> Unit = {},
    onSelectDefaultVideoEffectsPreset: (VideoFilterPreset) -> Unit = {},
    onSetVideoEffectsApplyGlobally: (Boolean) -> Unit = {},
    onResetGlobalVideoEffects: () -> Unit = {},
    onSetGestureHoldSpeedEnabled: (Boolean) -> Unit = {},
    privateSectionContent: (@Composable () -> Unit)? = null,
    onOpenOnline: () -> Unit = {},
    onSelectHoldToSpeedValue: (Float) -> Unit = {},
    onSetGestureHoldSlideSpeedEnabled: (Boolean) -> Unit = {},
    onSetHoldMuteAbove4x: (Boolean) -> Unit = {},
    onSelectVideoStartMode: (VideoStartMode) -> Unit = {},
    onSetBackMinimizesVideo: (Boolean) -> Unit = {},
    onSelectVideoMiniPlayerStyle: (VideoMiniPlayerStyle) -> Unit = {},
    onSetPlayVideoAudioInBackground: (Boolean) -> Unit = {},
    onSetFetchLyricsOnline: (Boolean) -> Unit = {},
    onSetLyricsTextSize: (LyricsTextSize) -> Unit = {},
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
            privateSectionContent = privateSectionContent,
            onOpenOnline = onOpenOnline,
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
            onSetListeningHistoryEnabled = onSetListeningHistoryEnabled,
            onClearListeningHistory = onClearListeningHistory,
            onSelectTopTracksMinPlays = onSelectTopTracksMinPlays,
            onToggleSongsHomeRowVisibility = onToggleSongsHomeRowVisibility,
            onMoveSongsHomeRow = onMoveSongsHomeRow,
            onRebuildCollections = onRebuildCollections,
            onSelectVideoThumbnailPosition = onSelectVideoThumbnailPosition,
            onRegenerateVideoThumbnails = onRegenerateVideoThumbnails,
            onSelectVideoTitleDisplayMode = onSelectVideoTitleDisplayMode,
            onSelectVideoCardShapeAll = onSelectVideoCardShapeAll,
            onSelectVideoCardsPerRowAll = onSelectVideoCardsPerRowAll,
            onUpdateVideoClassificationThresholds = onUpdateVideoClassificationThresholds,
            onSetFetchTmdbPosters = onSetFetchTmdbPosters,
            onSetTmdbWifiOnly = onSetTmdbWifiOnly,
            onSaveTmdbApiKey = onSaveTmdbApiKey,
            onSelectVideoPlayerControlsMode = onSelectVideoPlayerControlsMode,
            onSelectDefaultVideoEffectsPreset = onSelectDefaultVideoEffectsPreset,
            onSetVideoEffectsApplyGlobally = onSetVideoEffectsApplyGlobally,
            onResetGlobalVideoEffects = onResetGlobalVideoEffects,
            onSetGestureHoldSpeedEnabled = onSetGestureHoldSpeedEnabled,
            onSelectHoldToSpeedValue = onSelectHoldToSpeedValue,
            onSetGestureHoldSlideSpeedEnabled = onSetGestureHoldSlideSpeedEnabled,
            onSetHoldMuteAbove4x = onSetHoldMuteAbove4x,
            onSelectVideoStartMode = onSelectVideoStartMode,
            onSetBackMinimizesVideo = onSetBackMinimizesVideo,
            onSelectVideoMiniPlayerStyle = onSelectVideoMiniPlayerStyle,
            onSetPlayVideoAudioInBackground = onSetPlayVideoAudioInBackground,
            onSetFetchLyricsOnline = onSetFetchLyricsOnline,
            onSetLyricsTextSize = onSetLyricsTextSize,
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
    onSetListeningHistoryEnabled: (Boolean) -> Unit = {},
    onClearListeningHistory: () -> Unit = {},
    onSelectTopTracksMinPlays: (Int) -> Unit = {},
    onToggleSongsHomeRowVisibility: (SongsHomeRowType) -> Unit = {},
    onMoveSongsHomeRow: (SongsHomeRowType, Int) -> Unit = { _, _ -> },
    onRebuildCollections: () -> Unit = {},
    onSelectVideoThumbnailPosition: (VideoThumbnailPositionOption) -> Unit = {},
    onRegenerateVideoThumbnails: () -> Unit = {},
    onSelectVideoTitleDisplayMode: (VideoTitleDisplayMode) -> Unit = {},
    onSelectVideoCardShapeAll: (VideoCardShape) -> Unit = {},
    onSelectVideoCardsPerRowAll: (Int) -> Unit = {},
    onUpdateVideoClassificationThresholds: (VideoClassificationThresholds) -> Unit = {},
    onSetFetchTmdbPosters: (Boolean) -> Unit = {},
    onSetTmdbWifiOnly: (Boolean) -> Unit = {},
    onSaveTmdbApiKey: (String) -> Unit = {},
    onSelectVideoPlayerControlsMode: (VideoPlayerControlsMode) -> Unit = {},
    onSelectDefaultVideoEffectsPreset: (VideoFilterPreset) -> Unit = {},
    onSetVideoEffectsApplyGlobally: (Boolean) -> Unit = {},
    onResetGlobalVideoEffects: () -> Unit = {},
    onSetGestureHoldSpeedEnabled: (Boolean) -> Unit = {},
    onSelectHoldToSpeedValue: (Float) -> Unit = {},
    onSetGestureHoldSlideSpeedEnabled: (Boolean) -> Unit = {},
    onSetHoldMuteAbove4x: (Boolean) -> Unit = {},
    onSelectVideoStartMode: (VideoStartMode) -> Unit = {},
    onSetBackMinimizesVideo: (Boolean) -> Unit = {},
    onSelectVideoMiniPlayerStyle: (VideoMiniPlayerStyle) -> Unit = {},
    onSetPlayVideoAudioInBackground: (Boolean) -> Unit = {},
    onSetFetchLyricsOnline: (Boolean) -> Unit = {},
    onSetLyricsTextSize: (LyricsTextSize) -> Unit = {},
    bottomPadding: Dp = 24.dp,
    headerContent: (@Composable () -> Unit)? = null,
    privateSectionContent: (@Composable () -> Unit)? = null,
    onOpenOnline: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val context = LocalContext.current
    val lastCrashReport = remember(context) { CrashLogManager.getLastCrashReport(context) }
    var showLastCrashDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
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

        if (privateSectionContent != null) {
            item(key = "settings_private_vault_section", contentType = "settings_card") {
                privateSectionContent()
            }
        }

        item(key = "settings_online_community_section", contentType = "settings_card") {
            LiquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenOnline)
                    .testTag("settings_online_community_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = glass.accentGlow,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Online community",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = "Browse and share cloud-hosted video and audio links",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = glass.textSecondary
                    )
                }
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
                                text = "Theme accent colors, Now Playing & Mini Player",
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

        // Songs: Home Rows, Order, Min Plays, Listening History, Rebuild
        item(key = "songs_settings_section", contentType = "settings_card") {
            val orderedRows = remember(uiState.songsHomeRowOrder) {
                normalizeSongsHomeRowOrder(uiState.songsHomeRowOrder)
            }
            LiquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.testTag("settings_songs_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsSectionTitle(
                        icon = Icons.Rounded.MusicNote,
                        title = "Songs & Home Feed",
                        tint = glass.folderTintIcon
                    )

                    SettingsSwitchRow(
                        icon = Icons.Rounded.History,
                        title = "Listening history",
                        subtitle = "Track play counts (30s or 50% played) and listening stats",
                        checked = uiState.listeningHistoryEnabled,
                        onCheckedChange = onSetListeningHistoryEnabled,
                        testTag = "settings_listening_history_switch"
                    )

                    SettingsSwitchRow(
                        icon = Icons.Rounded.Lyrics,
                        title = "Fetch lyrics online",
                        subtitle = "Look up synced or plain lyrics via LRCLIB (lrclib.net). Sends the song title and artist.",
                        checked = uiState.fetchLyricsOnline,
                        onCheckedChange = onSetFetchLyricsOnline,
                        testTag = "settings_fetch_lyrics_online_switch"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Lyrics text size",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LyricsTextSize.entries.forEach { sizeOption ->
                                val selected = uiState.lyricsTextSize == sizeOption
                                LiquidGlassPill(
                                    selected = selected,
                                    onClick = { onSetLyricsTextSize(sizeOption) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_lyrics_size_${sizeOption.name.lowercase()}")
                                ) {
                                    Text(
                                        text = sizeOption.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassPill(
                            selected = false,
                            onClick = { showClearHistoryDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("settings_clear_listening_history")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Clear listening history",
                                    tint = glass.textPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Clear history",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        LiquidGlassPill(
                            selected = true,
                            onClick = onRebuildCollections,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("settings_rebuild_collections")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Rebuild collections",
                                    tint = glass.onSelectedContainer,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Rebuild collections",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.onSelectedContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "Minimum play count for \"Your top tracks\"",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 2, 3, 5, 10).forEach { count ->
                            val selected = uiState.topTracksMinPlays == count
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectTopTracksMinPlays(count) },
                                modifier = Modifier
                                    .height(38.dp)
                                    .testTag("settings_min_plays_$count")
                            ) {
                                Text(
                                    text = "${count}+",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "Home sections & order",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        orderedRows.forEachIndexed { idx, rowType ->
                            val isVisible = rowType !in uiState.hiddenSongsHomeRows
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(glass.cardElevated)
                                    .border(0.75.dp, glass.dividerColor, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Switch(
                                    checked = isVisible,
                                    onCheckedChange = { onToggleSongsHomeRowVisibility(rowType) },
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = glass.selectedContainer,
                                        checkedThumbColor = glass.onSelectedContainer
                                    ),
                                    modifier = Modifier.testTag("settings_home_row_toggle_${rowType.name.lowercase()}")
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = rowType.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = if (isVisible) glass.textPrimary else glass.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onMoveSongsHomeRow(rowType, -1) },
                                    enabled = idx > 0,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("settings_home_row_up_${rowType.name.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Move ${rowType.title} up",
                                        tint = if (idx > 0) glass.textPrimary else glass.textSecondary.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveSongsHomeRow(rowType, 1) },
                                    enabled = idx < orderedRows.lastIndex,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("settings_home_row_down_${rowType.name.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = "Move ${rowType.title} down",
                                        tint = if (idx < orderedRows.lastIndex) glass.textPrimary else glass.textSecondary.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Videos: Auto Thumbnails, Classification & TMDB Posters
        item(key = "videos_ott_settings_section", contentType = "settings_card") {
            val currentThresholds = uiState.videoClassificationThresholds
            var movieMinText by remember(currentThresholds.movieMinMinutes) {
                mutableStateOf(currentThresholds.movieMinMinutes.toString())
            }
            var movieMaxText by remember(currentThresholds.movieMaxMinutes) {
                mutableStateOf(currentThresholds.movieMaxMinutes.toString())
            }
            var seriesMinText by remember(currentThresholds.seriesMinMinutes) {
                mutableStateOf(currentThresholds.seriesMinMinutes.toString())
            }
            var seriesMaxText by remember(currentThresholds.seriesMaxMinutes) {
                mutableStateOf(currentThresholds.seriesMaxMinutes.toString())
            }
            var isReplacingTmdbKey by remember(uiState.hasTmdbApiKey) {
                mutableStateOf(false)
            }
            var tmdbKeyDraft by remember(uiState.hasTmdbApiKey, isReplacingTmdbKey) {
                mutableStateOf("")
            }
            var showTmdbApiKey by remember(uiState.hasTmdbApiKey, isReplacingTmdbKey) {
                mutableStateOf(false)
            }
            val isTmdbKeyInputActive = !uiState.hasTmdbApiKey || isReplacingTmdbKey
            val hostView = LocalView.current

            DisposableEffect(isTmdbKeyInputActive, context, hostView) {
                val window = context.findHostActivity()?.window
                val hadFlagSecure = window != null &&
                    (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
                val rootView = hostView.rootView
                val previousAutofill = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    rootView.importantForAutofill
                } else {
                    0
                }
                if (isTmdbKeyInputActive) {
                    window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        rootView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
                    }
                }
                onDispose {
                    if (isTmdbKeyInputActive) {
                        if (!hadFlagSecure) {
                            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            rootView.importantForAutofill = previousAutofill
                        }
                    }
                }
            }

            LiquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.testTag("settings_videos_ott_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsSectionTitle(
                        icon = Icons.Rounded.Movie,
                        title = "Videos & Posters",
                        tint = glass.folderTintIcon
                    )

                    Text(
                        text = "Video titles",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoTitleDisplayMode.entries.forEach { mode ->
                            val selected = uiState.videoTitleDisplayMode == mode
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectVideoTitleDisplayMode(mode) },
                                modifier = Modifier
                                    .height(38.dp)
                                    .testTag("settings_video_title_${mode.name.lowercase()}")
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Default shows the original file name without renaming storage files. TMDB title falls back to file name if no confident match exists.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )

                    HorizontalDivider(color = glass.dividerColor)

                    val activeAllShape = uiState.videoCardShapes[VideosChip.ALL_VIDEOS] ?: VideoCardShape.POSTER_2_3
                    Text(
                        text = "Card shape",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoCardShape.entries.forEach { shape ->
                            val selected = activeAllShape == shape
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectVideoCardShapeAll(shape) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .testTag("settings_video_card_shape_${shape.name.lowercase()}")
                            ) {
                                Text(
                                    text = shape.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                )
                            }
                        }
                    }

                    val activeAllCols = uiState.videoCardsPerRow[VideosChip.ALL_VIDEOS] ?: 0
                    Text(
                        text = "Cards per row",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0 to "Auto (3 / 4)",
                            2 to "2",
                            3 to "3",
                            4 to "4",
                            5 to "5"
                        ).forEach { (cols, label) ->
                            val selected = activeAllCols == cols
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectVideoCardsPerRowAll(cols) },
                                modifier = Modifier
                                    .height(38.dp)
                                    .testTag("settings_video_cols_$cols")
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
                    Text(
                        text = "Poster 2:3 is default for Home, Movies, and Series; Landscape 16:9 uses timeline frames. Auto shows 3 per row in portrait and 4 in landscape.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "Auto thumbnail position",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoThumbnailPositionOption.entries.forEach { option ->
                            val selected = uiState.videoThumbnailPosition == option
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectVideoThumbnailPosition(option) },
                                modifier = Modifier
                                    .height(38.dp)
                                    .testTag("settings_video_thumb_${option.name.lowercase()}")
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }

                    LiquidGlassPill(
                        selected = true,
                        onClick = onRegenerateVideoThumbnails,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .testTag("settings_regenerate_video_thumbs")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Regenerate thumbnails",
                                tint = glass.onSelectedContainer,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Regenerate thumbnails",
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.onSelectedContainer
                            )
                        }
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "Movie & Series duration rules (minutes)",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = movieMinText,
                            onValueChange = { movieMinText = it.filter(Char::isDigit).take(3) },
                            singleLine = true,
                            label = { Text("Movie min") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_movie_min_input")
                        )
                        OutlinedTextField(
                            value = movieMaxText,
                            onValueChange = { movieMaxText = it.filter(Char::isDigit).take(3) },
                            singleLine = true,
                            label = { Text("Movie max") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_movie_max_input")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = seriesMinText,
                            onValueChange = { seriesMinText = it.filter(Char::isDigit).take(3) },
                            singleLine = true,
                            label = { Text("Series min") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_series_min_input")
                        )
                        OutlinedTextField(
                            value = seriesMaxText,
                            onValueChange = { seriesMaxText = it.filter(Char::isDigit).take(3) },
                            singleLine = true,
                            label = { Text("Series max") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_series_max_input")
                        )
                    }
                    Text(
                        text = "Combined series: longer than Movie max. Other: shorter than Series min. 80–90m without episode tag checks filename year.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassPill(
                            selected = false,
                            onClick = {
                                val defaults = VideoClassificationThresholds()
                                onUpdateVideoClassificationThresholds(defaults)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        ) {
                            Text(
                                text = "Reset rules",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textPrimary
                            )
                        }
                        LiquidGlassPill(
                            selected = true,
                            onClick = {
                                val next = VideoClassificationThresholds(
                                    movieMinMinutes = movieMinText.toIntOrNull() ?: currentThresholds.movieMinMinutes,
                                    movieMaxMinutes = movieMaxText.toIntOrNull() ?: currentThresholds.movieMaxMinutes,
                                    seriesMinMinutes = seriesMinText.toIntOrNull() ?: currentThresholds.seriesMinMinutes,
                                    seriesMaxMinutes = seriesMaxText.toIntOrNull() ?: currentThresholds.seriesMaxMinutes
                                ).sanitized()
                                onUpdateVideoClassificationThresholds(next)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("settings_apply_thresholds_button")
                        ) {
                            Text(
                                text = "Apply rules",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.onSelectedContainer
                            )
                        }
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.Public,
                        title = "Fetch posters online",
                        subtitle = "Fetch movie & TV posters, overview, genres, and ratings via TMDB",
                        checked = uiState.fetchTmdbPosters,
                        onCheckedChange = onSetFetchTmdbPosters,
                        testTag = "settings_fetch_tmdb_switch"
                    )
                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.Wifi,
                        title = "Wi-Fi only",
                        subtitle = "Only download posters & metadata when connected over Wi-Fi",
                        checked = uiState.tmdbWifiOnly,
                        onCheckedChange = onSetTmdbWifiOnly,
                        testTag = "settings_tmdb_wifi_switch"
                    )

                    if (uiState.hasTmdbApiKey && !isReplacingTmdbKey) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, glass.dividerColor, RoundedCornerShape(14.dp))
                                .background(glass.cardElevated)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Key saved",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = glass.textPrimary,
                                    modifier = Modifier.testTag("settings_tmdb_key_saved_label")
                                )
                                Text(
                                    text = SecureApiKeyStore.MASKED_DISPLAY_VALUE,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                    color = glass.textSecondary,
                                    modifier = Modifier.testTag("settings_tmdb_key_masked_value")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LiquidGlassPill(
                                    selected = false,
                                    onClick = {
                                        showTmdbApiKey = false
                                        tmdbKeyDraft = ""
                                        isReplacingTmdbKey = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_tmdb_key_replace")
                                ) {
                                    Text(
                                        text = "Replace",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = glass.textPrimary
                                    )
                                }
                                LiquidGlassPill(
                                    selected = false,
                                    onClick = {
                                        showTmdbApiKey = false
                                        tmdbKeyDraft = ""
                                        isReplacingTmdbKey = false
                                        onSaveTmdbApiKey("")
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_tmdb_key_remove")
                                ) {
                                    Text(
                                        text = "Remove",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = glass.textPrimary
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = tmdbKeyDraft,
                            onValueChange = { next ->
                                val insertedCount = next.length - tmdbKeyDraft.length
                                val looksLikePaste = insertedCount > 1 && (
                                    insertedCount >= 8 || clipboardMatchesText(context, next)
                                )
                                tmdbKeyDraft = next
                                if (looksLikePaste) {
                                    clearSensitiveClipboard(context)
                                }
                            },
                            singleLine = true,
                            label = { Text(if (isReplacingTmdbKey) "New TMDB API key" else "TMDB API key") },
                            placeholder = { Text("Paste TMDB v3 key or v4 read token") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false
                            ),
                            visualTransformation = if (showTmdbApiKey) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showTmdbApiKey = !showTmdbApiKey },
                                    modifier = Modifier.testTag("settings_tmdb_key_visibility_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (showTmdbApiKey) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (showTmdbApiKey) "Hide API key" else "Show API key",
                                        tint = glass.textSecondary
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_tmdb_api_key_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isReplacingTmdbKey) {
                                LiquidGlassPill(
                                    selected = false,
                                    onClick = {
                                        showTmdbApiKey = false
                                        tmdbKeyDraft = ""
                                        isReplacingTmdbKey = false
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_tmdb_key_cancel")
                                ) {
                                    Text(
                                        text = "Cancel",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.textPrimary
                                    )
                                }
                            }
                            LiquidGlassPill(
                                selected = true,
                                onClick = {
                                    val valueToSave = tmdbKeyDraft.trim()
                                    if (valueToSave.isNotEmpty()) {
                                        showTmdbApiKey = false
                                        tmdbKeyDraft = ""
                                        isReplacingTmdbKey = false
                                        clearSensitiveClipboard(context)
                                        onSaveTmdbApiKey(valueToSave)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_tmdb_key_save")
                            ) {
                                Text(
                                    text = "Save API key",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = glass.onSelectedContainer
                                )
                            }
                        }
                    }
                    Text(
                        text = "Get a free personal API key at themoviedb.org (Settings → API). Encrypted locally with Android Keystore and never shown again or included in backups or logs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "Default video effect preset",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoFilterPreset.entries.filter { it != VideoFilterPreset.CUSTOM }.forEach { preset ->
                            val selected = uiState.defaultVideoEffectsPreset == preset
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectDefaultVideoEffectsPreset(preset) },
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("settings_default_video_effect_${preset.name.lowercase()}")
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }

                    SettingsSwitchRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Apply video effects to all videos",
                        subtitle = "Save and reuse one shared effects & transform profile across videos",
                        checked = uiState.videoEffectsApplyGlobally,
                        onCheckedChange = onSetVideoEffectsApplyGlobally,
                        testTag = "settings_video_effects_apply_all"
                    )

                    LiquidGlassPill(
                        selected = false,
                        onClick = onResetGlobalVideoEffects,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .testTag("settings_reset_global_video_effects")
                    ) {
                        Text(
                            text = "Reset saved global video effects",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary
                        )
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
                        listOf(5, 10, 15, 30).forEach { secs ->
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

                    Text(
                        text = "Player controls",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoPlayerControlsMode.entries.forEach { mode ->
                            val selected = uiState.videoPlayerControlsMode == mode
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectVideoPlayerControlsMode(mode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("settings_player_controls_${mode.name.lowercase()}")
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }
                    }
                    Text(
                        text = uiState.videoPlayerControlsMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )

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
                        text = "Start videos in",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoStartMode.entries.forEach { mode ->
                            val selected = uiState.videoStartMode == mode
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectVideoStartMode(mode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("settings_video_start_mode_${mode.name.lowercase()}")
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "In-app mini player",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoMiniPlayerStyle.entries.forEach { style ->
                            val selected = uiState.videoMiniPlayerStyle == style
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectVideoMiniPlayerStyle(style) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("settings_video_mini_player_${style.name.lowercase()}")
                            ) {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.PictureInPictureAlt,
                        title = "Back button minimizes to mini player",
                        subtitle = "Pressing Back while playing a video keeps it playing in the mini player",
                        checked = uiState.backMinimizesVideoToMiniPlayer,
                        onCheckedChange = onSetBackMinimizesVideo,
                        testTag = "settings_back_minimizes_video_switch"
                    )

                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.MusicNote,
                        title = stringResource(R.string.play_video_audio_background),
                        subtitle = stringResource(R.string.play_video_audio_background_desc),
                        checked = uiState.playVideoAudioInBackground,
                        onCheckedChange = onSetPlayVideoAudioInBackground,
                        testTag = "settings_play_video_audio_bg_switch"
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
                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.FastForward,
                        title = "Press and hold to speed up",
                        subtitle = "Hold anywhere on playing video to speed up until you release",
                        checked = uiState.gestureHoldSpeedEnabled,
                        onCheckedChange = onSetGestureHoldSpeedEnabled,
                        testTag = "settings_gesture_hold_speed"
                    )

                    Text(
                        text = "Press and hold speed",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HOLD_TO_SPEED_STEPS.forEach { step ->
                            val selected = kotlin.math.abs(uiState.holdToSpeedValue - step) < 0.05f
                            val label = formatHoldSpeedLabel(step)
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectHoldToSpeedValue(step) },
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("settings_hold_speed_$label")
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

                    SettingsSwitchRow(
                        icon = Icons.Rounded.Speed,
                        title = "Slide up/down while holding to change speed",
                        subtitle = "Drag vertically during press-and-hold to cycle 1.5x to 8x",
                        checked = uiState.gestureHoldSlideSpeedEnabled,
                        onCheckedChange = onSetGestureHoldSlideSpeedEnabled,
                        testTag = "settings_gesture_hold_slide_speed"
                    )
                    HorizontalDivider(color = glass.dividerColor)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.VolumeOff,
                        title = "Mute audio above 4x",
                        subtitle = "Automatically silence high-speed pitch distortion at 5x and 8x",
                        checked = uiState.holdMuteAbove4x,
                        onCheckedChange = onSetHoldMuteAbove4x,
                        testTag = "settings_hold_mute_above_4x"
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
                    Text(
                        text = stringResource(R.string.tmdb_attribution),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        modifier = Modifier.testTag("settings_tmdb_attribution")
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

    if (showClearHistoryDialog) {
        LiquidGlassDialog(onDismissRequest = { showClearHistoryDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Clear listening history?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
                Text(
                    text = "This resets play counts, listening time, and song play history used for Top Tracks and Heavy Rotation. Your audio files and playlists stay untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { showClearHistoryDialog = false },
                        modifier = Modifier.testTag("clear_history_cancel")
                    ) {
                        Text(stringResource(R.string.cancel), color = glass.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    LiquidGlassPill(
                        selected = true,
                        onClick = {
                            showClearHistoryDialog = false
                            onClearListeningHistory()
                        },
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("clear_history_confirm")
                    ) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.onSelectedContainer,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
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

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext?.findHostActivity()
    else -> null
}

private fun clipboardMatchesText(context: Context, candidate: String): Boolean {
    if (candidate.isEmpty()) return false
    return runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return@runCatching false
        val clip = cm.primaryClip ?: return@runCatching false
        if (clip.itemCount == 0) return@runCatching false
        val clipText = clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        clipText.isNotEmpty() && candidate.contains(clipText)
    }.getOrDefault(false)
}

private fun clearSensitiveClipboard(context: Context) {
    runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return@runCatching
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            cm.clearPrimaryClip()
        } else {
            cm.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }
}

