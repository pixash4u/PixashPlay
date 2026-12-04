package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentColorMode
import com.example.data.model.DamagedVideoAction
import com.example.data.model.MediaTab
import com.example.data.model.PixashAccentPresets
import com.example.data.model.PlayButtonStyle
import com.example.data.model.PlayerBackgroundStyle
import com.example.data.model.PlayerCustomizeConfig
import com.example.data.model.PlayerLayoutStyle
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.model.SubtitleBackgroundOption
import com.example.data.model.SubtitleColorOption
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.TabScrollPosition
import com.example.data.model.ThemeMode
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VolumeBoostOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pixashDataStore: DataStore<Preferences> by preferencesDataStore(name = "pixash_prefs")

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val sortOption: SortOption = SortOption.DATE,
    val sortOrder: SortOrder = SortOrder.DESC,
    val equalizerEnabled: Boolean = false,
    val equalizerPresetIndex: Int = 0,
    val bassBoostStrength: Int = 0,
    val subtitleSize: SubtitleSizeOption = SubtitleSizeOption.MEDIUM,
    val subtitleStyle: SubtitleStyleConfig = SubtitleStyleConfig(),
    val defaultPlaybackSpeed: Float = 1.0f,
    val linkedLyricTreeUris: Set<String> = emptySet(),
    val videoDecoderMode: VideoDecoderMode = VideoDecoderMode.HARDWARE,
    val autoPipEnabled: Boolean = true,
    val defaultAudioLanguage: String = "auto",
    val defaultSubtitleLanguage: String = "auto",
    val seekStepSeconds: Int = 10,
    val gestureSeekEnabled: Boolean = true,
    val gestureBrightnessEnabled: Boolean = true,
    val gestureVolumeEnabled: Boolean = true,
    val gestureDoubleTapEnabled: Boolean = true,
    val gesturePinchZoomEnabled: Boolean = true,
    val autoPlayNextEnabled: Boolean = true,
    val videoGridViewEnabled: Boolean = true,
    val folderViewSongs: Boolean = false,
    val folderViewVideos: Boolean = true,
    val volumeBoostOption: VolumeBoostOption = VolumeBoostOption.OFF,
    val playerCustomize: PlayerCustomizeConfig = PlayerCustomizeConfig(),
    val batteryHintDismissed: Boolean = false,
    val restoreLastSessionOnLaunch: Boolean = true,
    val damagedVideoAction: DamagedVideoAction = DamagedVideoAction.SKIP_AUTO,
    val recentNetworkStreams: List<String> = emptyList(),
    val telegramSyncIntervalMinutes: Int = 0,
    val telegramTempStorageLimitMb: Int = 300,
    val autoAddPlayedTelegramToList: Boolean = true,
    val streamTelegramWifiOnly: Boolean = false,
    val telegramMobileDataBytes: Long = 0L,
    val lastSelectedTab: MediaTab = MediaTab.SONGS,
    val scrollPositions: Map<String, TabScrollPosition> = emptyMap()
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = intPreferencesKey("eq_preset")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val SUBTITLE_SIZE = stringPreferencesKey("subtitle_size")
        val SUB_FONT_SP = floatPreferencesKey("sub_font_sp")
        val SUB_TEXT_COLOR = stringPreferencesKey("sub_text_color")
        val SUB_BG = stringPreferencesKey("sub_bg")
        val SUB_OUTLINE = booleanPreferencesKey("sub_outline")
        val SUB_BOLD = booleanPreferencesKey("sub_bold")
        val SUB_BOTTOM_FRAC = floatPreferencesKey("sub_bottom_frac")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val LINKED_LYRIC_TREES = stringSetPreferencesKey("linked_lyric_trees")
        val VIDEO_DECODER_MODE = stringPreferencesKey("video_decoder_mode")
        val AUTO_PIP_ENABLED = booleanPreferencesKey("auto_pip_enabled")
        val DEFAULT_AUDIO_LANG = stringPreferencesKey("default_audio_lang")
        val DEFAULT_SUB_LANG = stringPreferencesKey("default_sub_lang")
        val SEEK_STEP_SECONDS = intPreferencesKey("seek_step_seconds")
        val GESTURE_SEEK = booleanPreferencesKey("gesture_seek")
        val GESTURE_BRIGHTNESS = booleanPreferencesKey("gesture_brightness")
        val GESTURE_VOLUME = booleanPreferencesKey("gesture_volume")
        val GESTURE_DOUBLE_TAP = booleanPreferencesKey("gesture_double_tap")
        val GESTURE_PINCH_ZOOM = booleanPreferencesKey("gesture_pinch_zoom")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val VIDEO_GRID_VIEW = booleanPreferencesKey("video_grid_view")
        val FOLDER_VIEW_SONGS = booleanPreferencesKey("folder_view_songs")
        val FOLDER_VIEW_VIDEOS = booleanPreferencesKey("folder_view_videos")
        val VOLUME_BOOST_OPTION = stringPreferencesKey("volume_boost_option")
        val VOLUME_BOOST_MIGRATED_V1 = booleanPreferencesKey("volume_boost_migrated_v1")
        val PLAYER_LAYOUT_STYLE = stringPreferencesKey("player_layout_style")
        val PLAYER_BG_STYLE = stringPreferencesKey("player_bg_style")
        val PLAYER_ACCENT_MODE = stringPreferencesKey("player_accent_mode")
        val PLAYER_ACCENT_PRESET = intPreferencesKey("player_accent_preset")
        val PLAYER_CUSTOM_ACCENT = stringPreferencesKey("player_custom_accent")
        val PLAYER_PLAY_BTN_STYLE = stringPreferencesKey("player_play_btn_style")
        val PLAYER_CORNER_RADIUS_DP = intPreferencesKey("player_corner_radius_dp")
        val PLAYER_SHOW_TIME_LABELS = booleanPreferencesKey("player_show_time_labels")
        val PLAYER_SHOW_SHUFFLE_REPEAT = booleanPreferencesKey("player_show_shuffle_repeat")
        val BATTERY_HINT_DISMISSED = booleanPreferencesKey("battery_hint_dismissed")
        val RESTORE_LAST_SESSION = booleanPreferencesKey("restore_last_session_on_launch")
        val DAMAGED_VIDEO_ACTION = stringPreferencesKey("damaged_video_action")
        val RECENT_NETWORK_STREAMS = stringPreferencesKey("recent_network_streams")
        val TELEGRAM_SYNC_INTERVAL_MINUTES = intPreferencesKey("telegram_sync_interval_minutes")
        val TELEGRAM_TEMP_STORAGE_LIMIT_MB = intPreferencesKey("telegram_temp_storage_limit_mb")
        val TELEGRAM_AUTO_ADD_PLAYED_LIST = booleanPreferencesKey("telegram_auto_add_played_list")
        val TELEGRAM_STREAM_WIFI_ONLY = booleanPreferencesKey("telegram_stream_wifi_only")
        val TELEGRAM_MOBILE_DATA_BYTES = longPreferencesKey("telegram_mobile_data_bytes")
        val LAST_SELECTED_TAB = stringPreferencesKey("last_selected_tab")
        val TAB_SCROLL_POSITIONS = stringPreferencesKey("tab_scroll_positions")
    }

    val preferencesFlow: Flow<UserPreferences> = context.pixashDataStore.data.map { prefs ->
        val sizeOpt = prefs[Keys.SUBTITLE_SIZE]?.let { runCatching { SubtitleSizeOption.valueOf(it) }.getOrNull() }
            ?: SubtitleSizeOption.MEDIUM
        val style = SubtitleStyleConfig(
            fontSizeSp = (prefs[Keys.SUB_FONT_SP] ?: sizeOpt.fontSizeSp).coerceIn(12f, 34f),
            textColor = prefs[Keys.SUB_TEXT_COLOR]?.let { runCatching { SubtitleColorOption.valueOf(it) }.getOrNull() }
                ?: SubtitleColorOption.WHITE,
            background = prefs[Keys.SUB_BG]?.let { runCatching { SubtitleBackgroundOption.valueOf(it) }.getOrNull() }
                ?: SubtitleBackgroundOption.SCRIM,
            outlineEnabled = prefs[Keys.SUB_OUTLINE] ?: true,
            isBold = prefs[Keys.SUB_BOLD] ?: false,
            bottomMarginFraction = (prefs[Keys.SUB_BOTTOM_FRAC] ?: 0.08f).coerceIn(0.04f, 0.82f)
        )
        val rawStreams = prefs[Keys.RECENT_NETWORK_STREAMS].orEmpty()
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val volumeBoostMigrated = prefs[Keys.VOLUME_BOOST_MIGRATED_V1] == true
        val volumeBoostOpt = if (volumeBoostMigrated) {
            prefs[Keys.VOLUME_BOOST_OPTION]?.let { runCatching { VolumeBoostOption.valueOf(it) }.getOrNull() }
                ?: VolumeBoostOption.OFF
        } else {
            VolumeBoostOption.OFF
        }

        val customize = PlayerCustomizeConfig(
            layoutStyle = prefs[Keys.PLAYER_LAYOUT_STYLE]?.let {
                runCatching { PlayerLayoutStyle.valueOf(it) }.getOrNull()
            } ?: PlayerLayoutStyle.CLASSIC,
            backgroundStyle = prefs[Keys.PLAYER_BG_STYLE]?.let {
                runCatching { PlayerBackgroundStyle.valueOf(it) }.getOrNull()
            } ?: PlayerBackgroundStyle.SOFT_GRADIENT,
            accentColorMode = prefs[Keys.PLAYER_ACCENT_MODE]?.let {
                runCatching { AccentColorMode.valueOf(it) }.getOrNull()
            } ?: AccentColorMode.PRESET,
            presetIndex = (prefs[Keys.PLAYER_ACCENT_PRESET] ?: 0).coerceIn(0, PixashAccentPresets.lastIndex),
            customAccentArgb = prefs[Keys.PLAYER_CUSTOM_ACCENT]?.toLongOrNull() ?: 0xFF2563EB,
            playButtonStyle = prefs[Keys.PLAYER_PLAY_BTN_STYLE]?.let {
                runCatching { PlayButtonStyle.valueOf(it) }.getOrNull()
            } ?: PlayButtonStyle.CIRCLE,
            cornerRoundnessDp = (prefs[Keys.PLAYER_CORNER_RADIUS_DP] ?: 20).coerceIn(4, 32),
            showSeekBarTimeLabels = prefs[Keys.PLAYER_SHOW_TIME_LABELS] ?: true,
            showShuffleRepeatButtons = prefs[Keys.PLAYER_SHOW_SHUFFLE_REPEAT] ?: true
        )

        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            sortOption = prefs[Keys.SORT_OPTION]?.let { runCatching { SortOption.valueOf(it) }.getOrNull() }
                ?: SortOption.DATE,
            sortOrder = prefs[Keys.SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() }
                ?: SortOrder.DESC,
            equalizerEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            equalizerPresetIndex = prefs[Keys.EQ_PRESET] ?: 0,
            bassBoostStrength = prefs[Keys.BASS_BOOST] ?: 0,
            subtitleSize = sizeOpt,
            subtitleStyle = style,
            defaultPlaybackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            linkedLyricTreeUris = prefs[Keys.LINKED_LYRIC_TREES] ?: emptySet(),
            videoDecoderMode = prefs[Keys.VIDEO_DECODER_MODE]?.let {
                runCatching { VideoDecoderMode.valueOf(it) }.getOrNull()
            } ?: VideoDecoderMode.HARDWARE,
            autoPipEnabled = prefs[Keys.AUTO_PIP_ENABLED] ?: true,
            defaultAudioLanguage = prefs[Keys.DEFAULT_AUDIO_LANG] ?: "auto",
            defaultSubtitleLanguage = prefs[Keys.DEFAULT_SUB_LANG] ?: "auto",
            seekStepSeconds = (prefs[Keys.SEEK_STEP_SECONDS] ?: 10).let { if (it in setOf(5, 10, 30)) it else 10 },
            gestureSeekEnabled = prefs[Keys.GESTURE_SEEK] ?: true,
            gestureBrightnessEnabled = prefs[Keys.GESTURE_BRIGHTNESS] ?: true,
            gestureVolumeEnabled = prefs[Keys.GESTURE_VOLUME] ?: true,
            gestureDoubleTapEnabled = prefs[Keys.GESTURE_DOUBLE_TAP] ?: true,
            gesturePinchZoomEnabled = prefs[Keys.GESTURE_PINCH_ZOOM] ?: true,
            autoPlayNextEnabled = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            videoGridViewEnabled = prefs[Keys.VIDEO_GRID_VIEW] ?: true,
            folderViewSongs = prefs[Keys.FOLDER_VIEW_SONGS] ?: false,
            folderViewVideos = prefs[Keys.FOLDER_VIEW_VIDEOS] ?: true,
            volumeBoostOption = volumeBoostOpt,
            playerCustomize = customize,
            batteryHintDismissed = prefs[Keys.BATTERY_HINT_DISMISSED] ?: false,
            restoreLastSessionOnLaunch = prefs[Keys.RESTORE_LAST_SESSION] ?: true,
            damagedVideoAction = prefs[Keys.DAMAGED_VIDEO_ACTION]?.let {
                runCatching { DamagedVideoAction.valueOf(it) }.getOrNull()
            } ?: DamagedVideoAction.SKIP_AUTO,
            recentNetworkStreams = rawStreams,
            telegramSyncIntervalMinutes = (prefs[Keys.TELEGRAM_SYNC_INTERVAL_MINUTES] ?: 0).let {
                if (it in setOf(0, 15, 30, 60)) it else 0
            },
            telegramTempStorageLimitMb = (prefs[Keys.TELEGRAM_TEMP_STORAGE_LIMIT_MB] ?: 300).let {
                if (it in setOf(100, 300, 500, 1024)) it else 300
            },
            autoAddPlayedTelegramToList = prefs[Keys.TELEGRAM_AUTO_ADD_PLAYED_LIST] ?: true,
            streamTelegramWifiOnly = prefs[Keys.TELEGRAM_STREAM_WIFI_ONLY] ?: false,
            telegramMobileDataBytes = (prefs[Keys.TELEGRAM_MOBILE_DATA_BYTES] ?: 0L).coerceAtLeast(0L),
            lastSelectedTab = parseMediaTab(prefs[Keys.LAST_SELECTED_TAB]),
            scrollPositions = decodeScrollPositions(prefs[Keys.TAB_SCROLL_POSITIONS])
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.pixashDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSort(option: SortOption, order: SortOrder) {
        context.pixashDataStore.edit {
            it[Keys.SORT_OPTION] = option.name
            it[Keys.SORT_ORDER] = order.name
        }
    }

    suspend fun setEqualizer(enabled: Boolean, presetIndex: Int, bassStrength: Int) {
        context.pixashDataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_PRESET] = presetIndex
            it[Keys.BASS_BOOST] = bassStrength
        }
    }

    suspend fun setSubtitleSize(size: SubtitleSizeOption) {
        context.pixashDataStore.edit {
            it[Keys.SUBTITLE_SIZE] = size.name
            it[Keys.SUB_FONT_SP] = size.fontSizeSp
        }
    }

    suspend fun setSubtitleStyle(style: SubtitleStyleConfig) {
        context.pixashDataStore.edit {
            it[Keys.SUB_FONT_SP] = style.fontSizeSp.coerceIn(12f, 34f)
            it[Keys.SUB_TEXT_COLOR] = style.textColor.name
            it[Keys.SUB_BG] = style.background.name
            it[Keys.SUB_OUTLINE] = style.outlineEnabled
            it[Keys.SUB_BOLD] = style.isBold
            it[Keys.SUB_BOTTOM_FRAC] = style.bottomMarginFraction.coerceIn(0.04f, 0.82f)
        }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.pixashDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }

    suspend fun addLinkedLyricTreeUri(uriString: String) {
        context.pixashDataStore.edit { prefs ->
            val current = prefs[Keys.LINKED_LYRIC_TREES] ?: emptySet()
            prefs[Keys.LINKED_LYRIC_TREES] = current + uriString
        }
    }

    suspend fun setVideoDecoderMode(mode: VideoDecoderMode) {
        context.pixashDataStore.edit { it[Keys.VIDEO_DECODER_MODE] = mode.name }
    }

    suspend fun setAutoPipEnabled(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.AUTO_PIP_ENABLED] = enabled }
    }

    suspend fun setDefaultAudioLanguage(langCode: String) {
        context.pixashDataStore.edit { it[Keys.DEFAULT_AUDIO_LANG] = langCode }
    }

    suspend fun setDefaultSubtitleLanguage(langCode: String) {
        context.pixashDataStore.edit { it[Keys.DEFAULT_SUB_LANG] = langCode }
    }

    suspend fun setSeekStepSeconds(seconds: Int) {
        val valid = if (seconds in setOf(5, 10, 30)) seconds else 10
        context.pixashDataStore.edit { it[Keys.SEEK_STEP_SECONDS] = valid }
    }

    suspend fun setGestureSeekEnabled(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.GESTURE_SEEK] = enabled }
    }

    suspend fun setGestureBrightnessEnabled(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.GESTURE_BRIGHTNESS] = enabled }
    }

    suspend fun setGestureVolumeEnabled(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.GESTURE_VOLUME] = enabled }
    }

    suspend fun setGestureDoubleTapEnabled(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.GESTURE_DOUBLE_TAP] = enabled }
    }

    suspend fun setGesturePinchZoomEnabled(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.GESTURE_PINCH_ZOOM] = enabled }
    }

    suspend fun setAutoPlayNextEnabled(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setVideoGridViewEnabled(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.VIDEO_GRID_VIEW] = enabled }
    }

    suspend fun setFolderViewSongs(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.FOLDER_VIEW_SONGS] = enabled }
    }

    suspend fun setFolderViewVideos(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.FOLDER_VIEW_VIDEOS] = enabled }
    }

    suspend fun ensureVolumeBoostMigrated() {
        context.pixashDataStore.edit { prefs ->
            if (prefs[Keys.VOLUME_BOOST_MIGRATED_V1] != true) {
                prefs[Keys.VOLUME_BOOST_OPTION] = VolumeBoostOption.OFF.name
                prefs[Keys.VOLUME_BOOST_MIGRATED_V1] = true
            }
        }
    }

    suspend fun setVolumeBoostOption(option: VolumeBoostOption) {
        context.pixashDataStore.edit {
            it[Keys.VOLUME_BOOST_OPTION] = option.name
            it[Keys.VOLUME_BOOST_MIGRATED_V1] = true
        }
    }

    suspend fun setPlayerCustomize(config: PlayerCustomizeConfig) {
        context.pixashDataStore.edit {
            it[Keys.PLAYER_LAYOUT_STYLE] = config.layoutStyle.name
            it[Keys.PLAYER_BG_STYLE] = config.backgroundStyle.name
            it[Keys.PLAYER_ACCENT_MODE] = config.accentColorMode.name
            it[Keys.PLAYER_ACCENT_PRESET] = config.presetIndex.coerceIn(0, PixashAccentPresets.lastIndex)
            it[Keys.PLAYER_CUSTOM_ACCENT] = config.customAccentArgb.toString()
            it[Keys.PLAYER_PLAY_BTN_STYLE] = config.playButtonStyle.name
            it[Keys.PLAYER_CORNER_RADIUS_DP] = config.cornerRoundnessDp.coerceIn(4, 32)
            it[Keys.PLAYER_SHOW_TIME_LABELS] = config.showSeekBarTimeLabels
            it[Keys.PLAYER_SHOW_SHUFFLE_REPEAT] = config.showShuffleRepeatButtons
        }
    }

    suspend fun resetPlayerCustomize() {
        setPlayerCustomize(PlayerCustomizeConfig())
    }

    suspend fun setBatteryHintDismissed(dismissed: Boolean) {
        context.pixashDataStore.edit { it[Keys.BATTERY_HINT_DISMISSED] = dismissed }
    }

    suspend fun setRestoreLastSessionOnLaunch(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.RESTORE_LAST_SESSION] = enabled }
    }

    suspend fun setDamagedVideoAction(action: DamagedVideoAction) {
        context.pixashDataStore.edit { it[Keys.DAMAGED_VIDEO_ACTION] = action.name }
    }

    suspend fun addRecentNetworkStream(url: String) {
        val clean = url.trim()
        if (clean.isBlank()) return
        context.pixashDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_NETWORK_STREAMS].orEmpty()
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(clean, ignoreCase = true) }
            val updated = (listOf(clean) + current).take(10)
            prefs[Keys.RECENT_NETWORK_STREAMS] = updated.joinToString("\n")
        }
    }

    suspend fun removeRecentNetworkStream(url: String) {
        context.pixashDataStore.edit { prefs ->
            val updated = prefs[Keys.RECENT_NETWORK_STREAMS].orEmpty()
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(url.trim(), ignoreCase = true) }
            prefs[Keys.RECENT_NETWORK_STREAMS] = updated.joinToString("\n")
        }
    }

    suspend fun setTelegramSyncIntervalMinutes(minutes: Int) {
        val valid = if (minutes in setOf(0, 15, 30, 60)) minutes else 0
        context.pixashDataStore.edit { it[Keys.TELEGRAM_SYNC_INTERVAL_MINUTES] = valid }
    }

    suspend fun setTelegramTempStorageLimitMb(limitMb: Int) {
        val valid = if (limitMb in setOf(100, 300, 500, 1024)) limitMb else 300
        context.pixashDataStore.edit { it[Keys.TELEGRAM_TEMP_STORAGE_LIMIT_MB] = valid }
    }

    suspend fun setAutoAddPlayedTelegramToList(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.TELEGRAM_AUTO_ADD_PLAYED_LIST] = enabled }
    }

    suspend fun setStreamTelegramWifiOnly(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.TELEGRAM_STREAM_WIFI_ONLY] = enabled }
    }

    suspend fun addTelegramMobileDataBytes(deltaBytes: Long) {
        if (deltaBytes <= 0L) return
        context.pixashDataStore.edit { prefs ->
            val current = (prefs[Keys.TELEGRAM_MOBILE_DATA_BYTES] ?: 0L).coerceAtLeast(0L)
            prefs[Keys.TELEGRAM_MOBILE_DATA_BYTES] = current + deltaBytes
        }
    }

    suspend fun resetTelegramMobileDataBytes() {
        context.pixashDataStore.edit { it[Keys.TELEGRAM_MOBILE_DATA_BYTES] = 0L }
    }

    suspend fun setLastSelectedTab(tab: MediaTab) {
        context.pixashDataStore.edit { it[Keys.LAST_SELECTED_TAB] = tab.name }
    }

    suspend fun setTabScrollPosition(tabKey: String, index: Int, offset: Int) {
        val cleanKey = tabKey.trim()
        if (cleanKey.isBlank()) return
        context.pixashDataStore.edit { prefs ->
            val current = decodeScrollPositions(prefs[Keys.TAB_SCROLL_POSITIONS]).toMutableMap()
            current[cleanKey] = TabScrollPosition(index.coerceAtLeast(0), offset.coerceAtLeast(0))
            prefs[Keys.TAB_SCROLL_POSITIONS] = encodeScrollPositions(current)
        }
    }
}

fun parseMediaTab(raw: String?): MediaTab {
    if (raw.isNullOrBlank()) return MediaTab.SONGS
    if (raw == "SEARCH") return MediaTab.SONGS
    return runCatching { MediaTab.valueOf(raw) }.getOrDefault(MediaTab.SONGS)
}

fun decodeScrollPositions(raw: String?): Map<String, TabScrollPosition> {
    if (raw.isNullOrBlank()) return emptyMap()
    val result = linkedMapOf<String, TabScrollPosition>()
    raw.split("|").forEach { entry ->
        val parts = entry.split(":")
        if (parts.size == 3 && parts[0].isNotBlank()) {
            val idx = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0
            val off = parts[2].toIntOrNull()?.coerceAtLeast(0) ?: 0
            result[parts[0]] = TabScrollPosition(idx, off)
        }
    }
    return result
}

fun encodeScrollPositions(map: Map<String, TabScrollPosition>): String {
    if (map.isEmpty()) return ""
    return map.entries.joinToString("|") { (key, pos) ->
        "${key.replace(":", "").replace("|", "")}:${pos.index.coerceAtLeast(0)}:${pos.offset.coerceAtLeast(0)}"
    }
}
