package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentColorMode
import com.example.data.model.AppMode
import com.example.data.model.AudioLibraryChip
import com.example.data.model.AudioNavTab
import com.example.data.model.DamagedVideoAction
import com.example.data.model.LyricsTextSize
import com.example.data.model.MediaTab
import com.example.data.model.PixashAccentPresets
import com.example.data.model.PlayButtonStyle
import com.example.data.model.PlayerBackgroundStyle
import com.example.data.model.PlayerCustomizeConfig
import com.example.data.model.PlayerLayoutStyle
import com.example.data.model.SongsChip
import com.example.data.model.SongsHomeRowType
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.model.SubtitleBackgroundOption
import com.example.data.model.SubtitleColorOption
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.TabScrollPosition
import com.example.data.model.ThemeMode
import com.example.data.model.VideoCardShape
import com.example.data.model.VideoClassificationThresholds
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VideoEffectsConfig
import com.example.data.model.VideoFilterPreset
import com.example.data.model.VideoMiniPlayerStyle
import com.example.data.model.VideoNavTab
import com.example.data.model.VideoPlayerControlsMode
import com.example.data.model.VideoStartMode
import com.example.data.model.VideoThumbnailPositionOption
import com.example.data.model.VideoTitleDisplayMode
import com.example.data.model.VideoViewMode
import com.example.data.model.VideosChip
import com.example.data.model.VolumeBoostOption
import com.example.data.model.decodeHiddenSongsHomeRows
import com.example.data.model.decodeSongsHomeRowOrder
import com.example.data.model.decodeVideoCardShapes
import com.example.data.model.decodeVideoCardsPerRow
import com.example.data.model.decodeVideoViewModes
import com.example.data.model.defaultVideoCardShapesMap
import com.example.data.model.defaultVideoCardsPerRowMap
import com.example.data.model.defaultVideoViewModesMap
import com.example.data.model.encodeHiddenSongsHomeRows
import com.example.data.model.encodeSongsHomeRowOrder
import com.example.data.model.encodeVideoCardShapes
import com.example.data.model.encodeVideoCardsPerRow
import com.example.data.model.encodeVideoViewModes
import com.example.data.model.inferAppModeFromLegacyTab
import com.example.data.model.normalizeHoldSpeedStep
import com.example.data.model.normalizeSongsHomeRowOrder
import com.example.data.model.sanitizeVideoCardsPerRow
import com.example.util.SecretKeyId
import com.example.util.SecureApiKeyStore
import com.example.vault.VaultAutoLockOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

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
    val lastSelectedTab: MediaTab = MediaTab.SONGS,
    val scrollPositions: Map<String, TabScrollPosition> = emptyMap(),
    val listeningHistoryEnabled: Boolean = true,
    val lastSongsChip: SongsChip = SongsChip.HOME,
    val songsHomeRowOrder: List<SongsHomeRowType> = SongsHomeRowType.entries,
    val hiddenSongsHomeRows: Set<SongsHomeRowType> = emptySet(),
    val topTracksMinPlays: Int = 2,
    val lastVideosChip: VideosChip = VideosChip.HOME,
    val videoViewModes: Map<VideosChip, VideoViewMode> = defaultVideoViewModesMap(),
    val videoCardShapes: Map<VideosChip, VideoCardShape> = defaultVideoCardShapesMap(),
    val videoCardsPerRow: Map<VideosChip, Int> = defaultVideoCardsPerRowMap(),
    val videoTitleDisplayMode: VideoTitleDisplayMode = VideoTitleDisplayMode.FILE_NAME,
    val videoThumbnailPosition: VideoThumbnailPositionOption = VideoThumbnailPositionOption.AUTO,
    val videoClassificationThresholds: VideoClassificationThresholds = VideoClassificationThresholds(),
    val fetchTmdbPosters: Boolean = true,
    val tmdbWifiOnly: Boolean = true,
    val hasTmdbApiKey: Boolean = false,
    val lastAppMode: AppMode = AppMode.AUDIO,
    val lastAudioNavTab: AudioNavTab = AudioNavTab.HOME,
    val lastAudioLibraryChip: AudioLibraryChip = AudioLibraryChip.ALBUMS,
    val lastVideoNavTab: VideoNavTab = VideoNavTab.HOME,
    val audioSearchHistory: List<String> = emptyList(),
    val videoSearchHistory: List<String> = emptyList(),
    val videoWatchLaterUris: Set<String> = emptySet(),
    val videoPlayerControlsMode: VideoPlayerControlsMode = VideoPlayerControlsMode.MINIMAL,
    val videoEffectsApplyGlobally: Boolean = false,
    val globalVideoEffectsJson: String = "",
    val defaultVideoEffectsPreset: VideoFilterPreset = VideoFilterPreset.NORMAL,
    val gestureHoldSpeedEnabled: Boolean = true,
    val holdToSpeedValue: Float = 2.0f,
    val gestureHoldSlideSpeedEnabled: Boolean = true,
    val holdMuteAbove4x: Boolean = true,
    val videoStartMode: VideoStartMode = VideoStartMode.PORTRAIT,
    val backMinimizesVideoToMiniPlayer: Boolean = true,
    val videoMiniPlayerStyle: VideoMiniPlayerStyle = VideoMiniPlayerStyle.FLOATING,
    val playVideoAudioInBackground: Boolean = false,
    val floatingMiniAlignEnd: Boolean = true,
    val floatingMiniAlignBottom: Boolean = true,
    val floatingMiniWidthFraction: Float = 0.45f,
    val hidePrivateFolder: Boolean = false,
    val allowScreenshotsInPrivate: Boolean = false,
    val vaultAutoLock: VaultAutoLockOption = VaultAutoLockOption.IMMEDIATELY,
    val fetchLyricsOnline: Boolean = false,
    val lyricsTextSize: LyricsTextSize = LyricsTextSize.MEDIUM,
    val notInterestedUris: Set<String> = emptySet()
)

class PreferencesRepository(
    private val context: Context,
    val secureApiKeyStore: SecureApiKeyStore = SecureApiKeyStore(context)
) {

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
        val LAST_SELECTED_TAB = stringPreferencesKey("last_selected_tab")
        val TAB_SCROLL_POSITIONS = stringPreferencesKey("tab_scroll_positions")
        val LISTENING_HISTORY_ENABLED = booleanPreferencesKey("listening_history_enabled")
        val LAST_SONGS_CHIP = stringPreferencesKey("last_songs_chip")
        val SONGS_HOME_ROW_ORDER = stringPreferencesKey("songs_home_row_order")
        val SONGS_HIDDEN_HOME_ROWS = stringPreferencesKey("songs_hidden_home_rows")
        val TOP_TRACKS_MIN_PLAYS = intPreferencesKey("top_tracks_min_plays")
        val LAST_VIDEOS_CHIP = stringPreferencesKey("last_videos_chip")
        val VIDEO_VIEW_MODES = stringPreferencesKey("video_view_modes")
        val VIDEO_CARD_SHAPES = stringPreferencesKey("video_card_shapes")
        val VIDEO_CARDS_PER_ROW = stringPreferencesKey("video_cards_per_row")
        val VIDEO_TITLE_DISPLAY_MODE = stringPreferencesKey("video_title_display_mode")
        val VIDEO_THUMB_POSITION = stringPreferencesKey("video_thumb_position")
        val VIDEO_MOVIE_MIN_MIN = intPreferencesKey("video_movie_min_min")
        val VIDEO_MOVIE_MAX_MIN = intPreferencesKey("video_movie_max_min")
        val VIDEO_SERIES_MIN_MIN = intPreferencesKey("video_series_min_min")
        val VIDEO_SERIES_MAX_MIN = intPreferencesKey("video_series_max_min")
        val FETCH_TMDB_POSTERS = booleanPreferencesKey("fetch_tmdb_posters")
        val TMDB_WIFI_ONLY = booleanPreferencesKey("tmdb_wifi_only")
        val TMDB_API_KEY = stringPreferencesKey("tmdb_api_key")
        val LAST_APP_MODE = stringPreferencesKey("last_app_mode")
        val LAST_AUDIO_NAV_TAB = stringPreferencesKey("last_audio_nav_tab")
        val LAST_AUDIO_LIBRARY_CHIP = stringPreferencesKey("last_audio_library_chip")
        val LAST_VIDEO_NAV_TAB = stringPreferencesKey("last_video_nav_tab")
        val AUDIO_SEARCH_HISTORY = stringPreferencesKey("audio_search_history")
        val VIDEO_SEARCH_HISTORY = stringPreferencesKey("video_search_history")
        val VIDEO_WATCH_LATER_URIS = stringSetPreferencesKey("video_watch_later_uris")
        val VIDEO_PLAYER_CONTROLS_MODE = stringPreferencesKey("video_player_controls_mode")
        val VIDEO_EFFECTS_APPLY_GLOBALLY = booleanPreferencesKey("video_effects_apply_globally")
        val GLOBAL_VIDEO_EFFECTS_JSON = stringPreferencesKey("global_video_effects_json")
        val DEFAULT_VIDEO_EFFECTS_PRESET = stringPreferencesKey("default_video_effects_preset")
        val GESTURE_HOLD_SPEED_ENABLED = booleanPreferencesKey("gesture_hold_speed_enabled")
        val HOLD_TO_SPEED_VALUE = floatPreferencesKey("hold_to_speed_value")
        val GESTURE_HOLD_SLIDE_SPEED_ENABLED = booleanPreferencesKey("gesture_hold_slide_speed_enabled")
        val HOLD_MUTE_ABOVE_4X = booleanPreferencesKey("hold_mute_above_4x")
        val VIDEO_START_MODE = stringPreferencesKey("video_start_mode")
        val BACK_MINIMIZES_VIDEO_MINI = booleanPreferencesKey("back_minimizes_video_mini")
        val VIDEO_MINI_PLAYER_STYLE = stringPreferencesKey("video_mini_player_style")
        val PLAY_VIDEO_AUDIO_BG = booleanPreferencesKey("play_video_audio_in_background")
        val FLOATING_MINI_ALIGN_END = booleanPreferencesKey("floating_mini_align_end")
        val FLOATING_MINI_ALIGN_BOTTOM = booleanPreferencesKey("floating_mini_align_bottom")
        val FLOATING_MINI_WIDTH_FRAC = floatPreferencesKey("floating_mini_width_fraction")
        val HIDE_PRIVATE_FOLDER = booleanPreferencesKey("hide_private_folder")
        val ALLOW_SCREENSHOTS_IN_PRIVATE = booleanPreferencesKey("allow_screenshots_in_private")
        val VAULT_AUTO_LOCK = stringPreferencesKey("vault_auto_lock")
        val FETCH_LYRICS_ONLINE = booleanPreferencesKey("fetch_lyrics_online")
        val LYRICS_TEXT_SIZE = stringPreferencesKey("lyrics_text_size")
        val NOT_INTERESTED_URIS = stringSetPreferencesKey("not_interested_uris")
    }

    val preferencesFlow: Flow<UserPreferences> = combine(
        context.pixashDataStore.data,
        secureApiKeyStore.hasKeyFlow(SecretKeyId.TMDB_API_KEY)
    ) { prefs, hasSecureTmdbKey ->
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
            seekStepSeconds = (prefs[Keys.SEEK_STEP_SECONDS] ?: 10).let { if (it in setOf(5, 10, 15, 30)) it else 10 },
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
            lastSelectedTab = parseMediaTab(prefs[Keys.LAST_SELECTED_TAB]),
            scrollPositions = decodeScrollPositions(prefs[Keys.TAB_SCROLL_POSITIONS]),
            listeningHistoryEnabled = prefs[Keys.LISTENING_HISTORY_ENABLED] ?: true,
            lastSongsChip = prefs[Keys.LAST_SONGS_CHIP]?.let {
                runCatching { SongsChip.valueOf(it) }.getOrNull()
            } ?: SongsChip.HOME,
            songsHomeRowOrder = decodeSongsHomeRowOrder(prefs[Keys.SONGS_HOME_ROW_ORDER]),
            hiddenSongsHomeRows = decodeHiddenSongsHomeRows(prefs[Keys.SONGS_HIDDEN_HOME_ROWS]),
            topTracksMinPlays = (prefs[Keys.TOP_TRACKS_MIN_PLAYS] ?: 2).coerceIn(1, 20),
            lastVideosChip = prefs[Keys.LAST_VIDEOS_CHIP]?.let {
                runCatching { VideosChip.valueOf(it) }.getOrNull()
            } ?: VideosChip.HOME,
            videoViewModes = decodeVideoViewModes(prefs[Keys.VIDEO_VIEW_MODES]),
            videoCardShapes = decodeVideoCardShapes(prefs[Keys.VIDEO_CARD_SHAPES]),
            videoCardsPerRow = decodeVideoCardsPerRow(prefs[Keys.VIDEO_CARDS_PER_ROW]),
            videoTitleDisplayMode = prefs[Keys.VIDEO_TITLE_DISPLAY_MODE]?.let {
                runCatching { VideoTitleDisplayMode.valueOf(it) }.getOrNull()
            } ?: VideoTitleDisplayMode.FILE_NAME,
            videoThumbnailPosition = prefs[Keys.VIDEO_THUMB_POSITION]?.let {
                runCatching { VideoThumbnailPositionOption.valueOf(it) }.getOrNull()
            } ?: VideoThumbnailPositionOption.AUTO,
            videoClassificationThresholds = VideoClassificationThresholds(
                movieMinMinutes = prefs[Keys.VIDEO_MOVIE_MIN_MIN] ?: 80,
                movieMaxMinutes = prefs[Keys.VIDEO_MOVIE_MAX_MIN] ?: 200,
                seriesMinMinutes = prefs[Keys.VIDEO_SERIES_MIN_MIN] ?: 5,
                seriesMaxMinutes = prefs[Keys.VIDEO_SERIES_MAX_MIN] ?: 80
            ).sanitized(),
            fetchTmdbPosters = prefs[Keys.FETCH_TMDB_POSTERS] ?: true,
            tmdbWifiOnly = prefs[Keys.TMDB_WIFI_ONLY] ?: true,
            hasTmdbApiKey = hasSecureTmdbKey || !prefs[Keys.TMDB_API_KEY].isNullOrBlank(),
            lastAppMode = parseAppMode(prefs[Keys.LAST_APP_MODE], prefs[Keys.LAST_SELECTED_TAB]),
            lastAudioNavTab = prefs[Keys.LAST_AUDIO_NAV_TAB]?.let {
                runCatching { AudioNavTab.valueOf(it) }.getOrNull()
            } ?: AudioNavTab.HOME,
            lastAudioLibraryChip = prefs[Keys.LAST_AUDIO_LIBRARY_CHIP]?.let {
                runCatching { AudioLibraryChip.valueOf(it) }.getOrNull()
            } ?: AudioLibraryChip.ALBUMS,
            lastVideoNavTab = prefs[Keys.LAST_VIDEO_NAV_TAB]?.let {
                runCatching { VideoNavTab.valueOf(it) }.getOrNull()
            } ?: VideoNavTab.HOME,
            audioSearchHistory = decodeSearchHistory(prefs[Keys.AUDIO_SEARCH_HISTORY]),
            videoSearchHistory = decodeSearchHistory(prefs[Keys.VIDEO_SEARCH_HISTORY]),
            videoWatchLaterUris = prefs[Keys.VIDEO_WATCH_LATER_URIS] ?: emptySet(),
            videoPlayerControlsMode = prefs[Keys.VIDEO_PLAYER_CONTROLS_MODE]?.let {
                runCatching { VideoPlayerControlsMode.valueOf(it) }.getOrNull()
            } ?: VideoPlayerControlsMode.MINIMAL,
            videoEffectsApplyGlobally = prefs[Keys.VIDEO_EFFECTS_APPLY_GLOBALLY] ?: false,
            globalVideoEffectsJson = prefs[Keys.GLOBAL_VIDEO_EFFECTS_JSON].orEmpty(),
            defaultVideoEffectsPreset = prefs[Keys.DEFAULT_VIDEO_EFFECTS_PRESET]?.let {
                runCatching { VideoFilterPreset.valueOf(it) }.getOrNull()
            } ?: VideoFilterPreset.NORMAL,
            gestureHoldSpeedEnabled = prefs[Keys.GESTURE_HOLD_SPEED_ENABLED] ?: true,
            holdToSpeedValue = normalizeHoldSpeedStep(prefs[Keys.HOLD_TO_SPEED_VALUE] ?: 2.0f),
            gestureHoldSlideSpeedEnabled = prefs[Keys.GESTURE_HOLD_SLIDE_SPEED_ENABLED] ?: true,
            holdMuteAbove4x = prefs[Keys.HOLD_MUTE_ABOVE_4X] ?: true,
            videoStartMode = prefs[Keys.VIDEO_START_MODE]?.let {
                runCatching { VideoStartMode.valueOf(it) }.getOrNull()
            } ?: VideoStartMode.PORTRAIT,
            backMinimizesVideoToMiniPlayer = prefs[Keys.BACK_MINIMIZES_VIDEO_MINI] ?: true,
            videoMiniPlayerStyle = prefs[Keys.VIDEO_MINI_PLAYER_STYLE]?.let {
                runCatching { VideoMiniPlayerStyle.valueOf(it) }.getOrNull()
            } ?: VideoMiniPlayerStyle.FLOATING,
            playVideoAudioInBackground = prefs[Keys.PLAY_VIDEO_AUDIO_BG] ?: false,
            floatingMiniAlignEnd = prefs[Keys.FLOATING_MINI_ALIGN_END] ?: true,
            floatingMiniAlignBottom = prefs[Keys.FLOATING_MINI_ALIGN_BOTTOM] ?: true,
            floatingMiniWidthFraction = (prefs[Keys.FLOATING_MINI_WIDTH_FRAC] ?: 0.45f).coerceIn(0.35f, 0.65f),
            hidePrivateFolder = prefs[Keys.HIDE_PRIVATE_FOLDER] ?: false,
            allowScreenshotsInPrivate = prefs[Keys.ALLOW_SCREENSHOTS_IN_PRIVATE] ?: false,
            vaultAutoLock = VaultAutoLockOption.fromStored(prefs[Keys.VAULT_AUTO_LOCK]),
            fetchLyricsOnline = prefs[Keys.FETCH_LYRICS_ONLINE] ?: false,
            lyricsTextSize = LyricsTextSize.fromStored(prefs[Keys.LYRICS_TEXT_SIZE]),
            notInterestedUris = prefs[Keys.NOT_INTERESTED_URIS] ?: emptySet()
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
        val valid = if (seconds in setOf(5, 10, 15, 30)) seconds else 10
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

    suspend fun setListeningHistoryEnabled(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.LISTENING_HISTORY_ENABLED] = enabled }
    }

    suspend fun setLastSongsChip(chip: SongsChip) {
        context.pixashDataStore.edit { it[Keys.LAST_SONGS_CHIP] = chip.name }
    }

    suspend fun setSongsHomeRowOrder(order: List<SongsHomeRowType>) {
        context.pixashDataStore.edit {
            it[Keys.SONGS_HOME_ROW_ORDER] = encodeSongsHomeRowOrder(normalizeSongsHomeRowOrder(order))
        }
    }

    suspend fun setHiddenSongsHomeRows(hidden: Set<SongsHomeRowType>) {
        context.pixashDataStore.edit {
            it[Keys.SONGS_HIDDEN_HOME_ROWS] = encodeHiddenSongsHomeRows(hidden)
        }
    }

    suspend fun setTopTracksMinPlays(minPlays: Int) {
        context.pixashDataStore.edit {
            it[Keys.TOP_TRACKS_MIN_PLAYS] = minPlays.coerceIn(1, 20)
        }
    }

    suspend fun setLastVideosChip(chip: VideosChip) {
        context.pixashDataStore.edit {
            it[Keys.LAST_VIDEOS_CHIP] = chip.name
        }
    }

    suspend fun setVideoViewMode(chip: VideosChip, mode: VideoViewMode) {
        context.pixashDataStore.edit { prefs ->
            val current = decodeVideoViewModes(prefs[Keys.VIDEO_VIEW_MODES]).toMutableMap()
            current[chip] = mode
            prefs[Keys.VIDEO_VIEW_MODES] = encodeVideoViewModes(current)
        }
    }

    suspend fun setVideoCardShape(chip: VideosChip, shape: VideoCardShape) {
        context.pixashDataStore.edit { prefs ->
            val current = decodeVideoCardShapes(prefs[Keys.VIDEO_CARD_SHAPES]).toMutableMap()
            current[chip] = shape
            prefs[Keys.VIDEO_CARD_SHAPES] = encodeVideoCardShapes(current)
        }
    }

    suspend fun setVideoCardShapeForAllChips(shape: VideoCardShape) {
        context.pixashDataStore.edit { prefs ->
            val updated = VideosChip.entries.associateWith { shape }
            prefs[Keys.VIDEO_CARD_SHAPES] = encodeVideoCardShapes(updated)
        }
    }

    suspend fun setVideoCardsPerRow(chip: VideosChip, count: Int) {
        val clean = sanitizeVideoCardsPerRow(count)
        context.pixashDataStore.edit { prefs ->
            val current = decodeVideoCardsPerRow(prefs[Keys.VIDEO_CARDS_PER_ROW]).toMutableMap()
            current[chip] = clean
            prefs[Keys.VIDEO_CARDS_PER_ROW] = encodeVideoCardsPerRow(current)
        }
    }

    suspend fun setVideoCardsPerRowForAllChips(count: Int) {
        val clean = sanitizeVideoCardsPerRow(count)
        context.pixashDataStore.edit { prefs ->
            val updated = VideosChip.entries.associateWith { clean }
            prefs[Keys.VIDEO_CARDS_PER_ROW] = encodeVideoCardsPerRow(updated)
        }
    }

    suspend fun setVideoTitleDisplayMode(mode: VideoTitleDisplayMode) {
        context.pixashDataStore.edit {
            it[Keys.VIDEO_TITLE_DISPLAY_MODE] = mode.name
        }
    }

    suspend fun setVideoThumbnailPosition(option: VideoThumbnailPositionOption) {
        context.pixashDataStore.edit {
            it[Keys.VIDEO_THUMB_POSITION] = option.name
        }
    }

    suspend fun setVideoClassificationThresholds(thresholds: VideoClassificationThresholds) {
        val clean = thresholds.sanitized()
        context.pixashDataStore.edit {
            it[Keys.VIDEO_MOVIE_MIN_MIN] = clean.movieMinMinutes
            it[Keys.VIDEO_MOVIE_MAX_MIN] = clean.movieMaxMinutes
            it[Keys.VIDEO_SERIES_MIN_MIN] = clean.seriesMinMinutes
            it[Keys.VIDEO_SERIES_MAX_MIN] = clean.seriesMaxMinutes
        }
    }

    suspend fun setFetchTmdbPosters(enabled: Boolean) {
        context.pixashDataStore.edit {
            it[Keys.FETCH_TMDB_POSTERS] = enabled
        }
    }

    suspend fun setTmdbWifiOnly(wifiOnly: Boolean) {
        context.pixashDataStore.edit {
            it[Keys.TMDB_WIFI_ONLY] = wifiOnly
        }
    }

    suspend fun migrateLegacyApiKeysIfNeeded() {
        val currentPrefs = context.pixashDataStore.data.first()
        if (!currentPrefs.contains(Keys.TMDB_API_KEY)) return
        val clean = currentPrefs[Keys.TMDB_API_KEY]?.trim().orEmpty()
        val canRemoveLegacy = if (clean.isEmpty() || secureApiKeyStore.hasKey(SecretKeyId.TMDB_API_KEY)) {
            true
        } else {
            secureApiKeyStore.saveKey(SecretKeyId.TMDB_API_KEY, clean)
        }
        if (canRemoveLegacy) {
            context.pixashDataStore.edit { it.remove(Keys.TMDB_API_KEY) }
        }
    }

    suspend fun getTmdbApiKey(): String {
        migrateLegacyApiKeysIfNeeded()
        return secureApiKeyStore.getKey(SecretKeyId.TMDB_API_KEY)
    }

    suspend fun setTmdbApiKey(apiKey: String): Boolean {
        val clean = apiKey.trim()
        val ok = if (clean.isEmpty()) {
            secureApiKeyStore.removeKey(SecretKeyId.TMDB_API_KEY)
            true
        } else {
            secureApiKeyStore.saveKey(SecretKeyId.TMDB_API_KEY, clean)
        }
        if (ok) {
            context.pixashDataStore.edit { it.remove(Keys.TMDB_API_KEY) }
        }
        return ok
    }

    suspend fun setLastAppMode(mode: AppMode) {
        context.pixashDataStore.edit {
            it[Keys.LAST_APP_MODE] = mode.name
        }
    }

    suspend fun setLastAudioNavTab(tab: AudioNavTab) {
        context.pixashDataStore.edit {
            it[Keys.LAST_AUDIO_NAV_TAB] = tab.name
        }
    }

    suspend fun setLastAudioLibraryChip(chip: AudioLibraryChip) {
        context.pixashDataStore.edit {
            it[Keys.LAST_AUDIO_LIBRARY_CHIP] = chip.name
        }
    }

    suspend fun setLastVideoNavTab(tab: VideoNavTab) {
        context.pixashDataStore.edit {
            it[Keys.LAST_VIDEO_NAV_TAB] = tab.name
        }
    }

    suspend fun addSearchHistory(mode: AppMode, query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        val key = if (mode == AppMode.AUDIO) Keys.AUDIO_SEARCH_HISTORY else Keys.VIDEO_SEARCH_HISTORY
        context.pixashDataStore.edit { prefs ->
            val current = decodeSearchHistory(prefs[key])
            val updated = updateSearchHistoryList(current, clean)
            prefs[key] = encodeSearchHistory(updated)
        }
    }

    suspend fun removeSearchHistory(mode: AppMode, query: String) {
        val clean = query.trim()
        val key = if (mode == AppMode.AUDIO) Keys.AUDIO_SEARCH_HISTORY else Keys.VIDEO_SEARCH_HISTORY
        context.pixashDataStore.edit { prefs ->
            val updated = decodeSearchHistory(prefs[key]).filterNot { it.equals(clean, ignoreCase = true) }
            prefs[key] = encodeSearchHistory(updated)
        }
    }

    suspend fun clearSearchHistory(mode: AppMode) {
        val key = if (mode == AppMode.AUDIO) Keys.AUDIO_SEARCH_HISTORY else Keys.VIDEO_SEARCH_HISTORY
        context.pixashDataStore.edit { prefs ->
            prefs.remove(key)
        }
    }

    suspend fun toggleVideoWatchLater(uri: String): Boolean {
        var added = false
        context.pixashDataStore.edit { prefs ->
            val current = prefs[Keys.VIDEO_WATCH_LATER_URIS] ?: emptySet()
            if (uri in current) {
                prefs[Keys.VIDEO_WATCH_LATER_URIS] = current - uri
                added = false
            } else {
                prefs[Keys.VIDEO_WATCH_LATER_URIS] = current + uri
                added = true
            }
        }
        return added
    }

    suspend fun setVideoPlayerControlsMode(mode: VideoPlayerControlsMode) {
        context.pixashDataStore.edit {
            it[Keys.VIDEO_PLAYER_CONTROLS_MODE] = mode.name
        }
    }

    suspend fun setVideoEffectsApplyGlobally(applyGlobally: Boolean) {
        context.pixashDataStore.edit {
            it[Keys.VIDEO_EFFECTS_APPLY_GLOBALLY] = applyGlobally
        }
    }

    suspend fun setGlobalVideoEffectsJson(json: String) {
        context.pixashDataStore.edit {
            it[Keys.GLOBAL_VIDEO_EFFECTS_JSON] = json
        }
    }

    suspend fun setDefaultVideoEffectsPreset(preset: VideoFilterPreset) {
        context.pixashDataStore.edit {
            it[Keys.DEFAULT_VIDEO_EFFECTS_PRESET] = preset.name
            if (it[Keys.GLOBAL_VIDEO_EFFECTS_JSON].isNullOrBlank()) {
                it[Keys.GLOBAL_VIDEO_EFFECTS_JSON] = VideoEffectsConfig.encodeToJson(
                    VideoEffectsConfig.fromPreset(preset)
                )
            }
        }
    }

    suspend fun setGestureHoldSpeedEnabled(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.GESTURE_HOLD_SPEED_ENABLED] = enabled }
    }

    suspend fun setHoldToSpeedValue(speed: Float) {
        val snapped = normalizeHoldSpeedStep(speed)
        context.pixashDataStore.edit { it[Keys.HOLD_TO_SPEED_VALUE] = snapped }
    }

    suspend fun setGestureHoldSlideSpeedEnabled(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.GESTURE_HOLD_SLIDE_SPEED_ENABLED] = enabled }
    }

    suspend fun setHoldMuteAbove4x(mute: Boolean) {
        context.pixashDataStore.edit { it[Keys.HOLD_MUTE_ABOVE_4X] = mute }
    }

    suspend fun setVideoStartMode(mode: VideoStartMode) {
        context.pixashDataStore.edit { it[Keys.VIDEO_START_MODE] = mode.name }
    }

    suspend fun setBackMinimizesVideoToMiniPlayer(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.BACK_MINIMIZES_VIDEO_MINI] = enabled }
    }

    suspend fun setVideoMiniPlayerStyle(style: VideoMiniPlayerStyle) {
        context.pixashDataStore.edit { it[Keys.VIDEO_MINI_PLAYER_STYLE] = style.name }
    }

    suspend fun setPlayVideoAudioInBackground(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.PLAY_VIDEO_AUDIO_BG] = enabled }
    }

    suspend fun saveFloatingMiniGeometry(
        alignEnd: Boolean,
        alignBottom: Boolean,
        widthFraction: Float
    ) {
        context.pixashDataStore.edit {
            it[Keys.FLOATING_MINI_ALIGN_END] = alignEnd
            it[Keys.FLOATING_MINI_ALIGN_BOTTOM] = alignBottom
            it[Keys.FLOATING_MINI_WIDTH_FRAC] = widthFraction.coerceIn(0.35f, 0.65f)
        }
    }

    suspend fun setHidePrivateFolder(hide: Boolean) {
        context.pixashDataStore.edit { it[Keys.HIDE_PRIVATE_FOLDER] = hide }
    }

    suspend fun setAllowScreenshotsInPrivate(allow: Boolean) {
        context.pixashDataStore.edit { it[Keys.ALLOW_SCREENSHOTS_IN_PRIVATE] = allow }
    }

    suspend fun setVaultAutoLock(option: VaultAutoLockOption) {
        context.pixashDataStore.edit { it[Keys.VAULT_AUTO_LOCK] = option.name }
    }

    suspend fun setFetchLyricsOnline(enabled: Boolean) {
        context.pixashDataStore.edit { it[Keys.FETCH_LYRICS_ONLINE] = enabled }
    }

    suspend fun setLyricsTextSize(size: LyricsTextSize) {
        context.pixashDataStore.edit { it[Keys.LYRICS_TEXT_SIZE] = size.name }
    }

    suspend fun addNotInterestedUri(uri: String) {
        if (uri.isBlank()) return
        context.pixashDataStore.edit { prefs ->
            val current = prefs[Keys.NOT_INTERESTED_URIS] ?: emptySet()
            prefs[Keys.NOT_INTERESTED_URIS] = current + uri
        }
    }

    suspend fun removeNotInterestedUri(uri: String) {
        if (uri.isBlank()) return
        context.pixashDataStore.edit { prefs ->
            val current = prefs[Keys.NOT_INTERESTED_URIS] ?: emptySet()
            prefs[Keys.NOT_INTERESTED_URIS] = current - uri
        }
    }
}

fun parseMediaTab(raw: String?): MediaTab {
    if (raw.isNullOrBlank()) return MediaTab.SONGS
    if (raw == "SEARCH") return MediaTab.SONGS
    return runCatching { MediaTab.valueOf(raw) }.getOrDefault(MediaTab.SONGS)
}

fun parseAppMode(rawAppMode: String?, rawLegacyTab: String?): AppMode {
    if (!rawAppMode.isNullOrBlank()) {
        runCatching { AppMode.valueOf(rawAppMode) }.getOrNull()?.let { return it }
    }
    return inferAppModeFromLegacyTab(parseMediaTab(rawLegacyTab))
}

fun updateSearchHistoryList(existing: List<String>, newQuery: String, maxItems: Int = 10): List<String> {
    val clean = newQuery.trim().replace("\n", " ")
    if (clean.isBlank()) return existing
    val filtered = existing.filterNot { it.equals(clean, ignoreCase = true) }
    return (listOf(clean) + filtered).take(maxItems.coerceAtLeast(1))
}

fun decodeSearchHistory(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split("\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(10)
}

fun encodeSearchHistory(list: List<String>): String =
    list.map { it.trim().replace("\n", " ") }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(10)
        .joinToString("\n")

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
