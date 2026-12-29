package com.example.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

enum class MediaTab {
    SONGS,
    VIDEOS,
    PLAYLISTS,
    SETTINGS
}

enum class AppMode(val label: String, val pageIndex: Int) {
    AUDIO("Audio", 0),
    VIDEO("Video", 1);

    companion object {
        fun fromPageIndex(index: Int): AppMode = if (index == 1) VIDEO else AUDIO
    }
}

enum class AudioNavTab(val label: String) {
    HOME("Home"),
    SONGS("Songs"),
    LIBRARY("Library"),
    PLAYLISTS("Playlists"),
    FAVORITES("Favorites")
}

enum class AudioLibraryChip(val label: String) {
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    GENRES("Genres"),
    FOLDERS("Folders")
}

enum class VideoNavTab(val label: String) {
    HOME("Home"),
    MOVIES("Movies"),
    SERIES("Series"),
    FOLDERS("Folders"),
    MY_LIST("My List")
}

enum class MyListFilter(val label: String) {
    ALL("All"),
    WATCH_LATER("Watch Later"),
    FAVORITES("Favorites")
}

fun inferAppModeFromLegacyTab(tab: MediaTab): AppMode =
    if (tab == MediaTab.VIDEOS) AppMode.VIDEO else AppMode.AUDIO

fun isWithinHorizontalEdgeExclusion(xPx: Float, widthPx: Int, edgeWidthPx: Float): Boolean {
    if (widthPx <= 0 || edgeWidthPx <= 0f) return false
    val w = widthPx.toFloat()
    val clampedEdge = edgeWidthPx.coerceAtMost(w * 0.45f)
    return xPx < clampedEdge || xPx > (w - clampedEdge)
}

@Immutable
data class TabScrollPosition(
    val index: Int = 0,
    val offset: Int = 0
)

object ScrollTabKeys {
    const val SONGS = "songs"
    const val SONG_FOLDERS = "song_folders"
    const val AUDIO_HOME = "audio_home"
    const val AUDIO_ALBUMS = "audio_albums"
    const val AUDIO_ARTISTS = "audio_artists"
    const val AUDIO_GENRES = "audio_genres"
    const val AUDIO_FOLDERS = "audio_folders"
    const val AUDIO_FAVORITES = "audio_favorites"
    const val VIDEOS = "videos"
    const val VIDEO_FOLDERS = "video_folders"
    const val VIDEO_HOME = "video_home"
    const val VIDEO_MOVIES = "video_movies"
    const val VIDEO_SERIES = "video_series"
    const val VIDEO_CONTINUE = "video_continue"
    const val VIDEO_MY_LIST = "video_my_list"
    const val PLAYLISTS = "playlists"
    const val FAVORITES = "favorites"
}

enum class SortOption(val label: String) {
    NAME("Name"),
    DATE("Date"),
    YEAR("Year"),
    DURATION("Duration"),
    RECENTLY_PLAYED("Recent"),
    SIZE("Size")
}

enum class SortOrder {
    ASC,
    DESC
}

enum class LyricsTextSize(val label: String, val lineSp: Float, val activeSp: Float) {
    SMALL("Small", 16f, 19f),
    MEDIUM("Medium", 19f, 23f),
    LARGE("Large", 23f, 27f);

    companion object {
        fun fromStored(raw: String?): LyricsTextSize =
            raw?.let { runCatching { valueOf(it) }.getOrNull() } ?: MEDIUM
    }
}

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    STRETCH("Stretch"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    RATIO_21_9("21:9"),
    ORIGINAL("Original")
}

enum class VideoDecoderMode(val label: String, val description: String) {
    HARDWARE("Hardware", "GPU-accelerated decoding for smooth 4K & better battery"),
    SOFTWARE("Software", "CPU decoding fallback when hardware codecs glitch")
}

enum class DamagedVideoAction(val label: String, val description: String) {
    SKIP_AUTO(
        "Skip damaged part automatically",
        "Jump forward past corrupted sections and continue playing"
    ),
    ASK_ME(
        "Ask me",
        "Pause and show skip or engine choices when a video has damaged data"
    ),
    USE_COMPAT_ENGINE(
        "Use compatibility engine (VLC)",
        "Hand over directly to libVLC when corrupted video data is hit"
    )
}

enum class VideoRepeatMode(val label: String) {
    OFF("Repeat Off"),
    ONE("Repeat One"),
    ALL("Repeat All")
}

enum class SubtitleSizeOption(val label: String, val fontSizeSp: Float) {
    SMALL("Small", 14f),
    MEDIUM("Medium", 18f),
    LARGE("Large", 22f),
    EXTRA_LARGE("XL", 26f)
}

enum class SubtitleColorOption(val label: String, val argb: Long) {
    WHITE("White", 0xFFFFFFFF),
    YELLOW("Yellow", 0xFFFFE066),
    CYAN("Cyan", 0xFF38BDF8),
    MINT("Mint", 0xFF4ADE80),
    ORANGE("Orange", 0xFFFB923C),
    PINK("Pink", 0xFFF472B6)
}

enum class SubtitleBackgroundOption(val label: String, val alpha: Float) {
    NONE("None", 0f),
    SOFT("Soft", 0.42f),
    SCRIM("Dark", 0.72f),
    SOLID("Solid", 0.94f)
}

@Immutable
data class SubtitleStyleConfig(
    val fontSizeSp: Float = 18f,
    val textColor: SubtitleColorOption = SubtitleColorOption.WHITE,
    val background: SubtitleBackgroundOption = SubtitleBackgroundOption.SCRIM,
    val outlineEnabled: Boolean = true,
    val isBold: Boolean = false,
    val bottomMarginFraction: Float = 0.08f
)

@Serializable
enum class VideoFilterPreset(val label: String) {
    NORMAL("Original"),
    CINEMA("Cinema"),
    VIVID("Vivid"),
    WARM("Warm"),
    COOL("Cool"),
    VINTAGE("Vintage"),
    BLACK_AND_WHITE("Black & White"),
    HIGH_CONTRAST("High Contrast"),
    NIGHT_BOOST("Night Boost"),
    SOFT_GLOW("Soft Glow"),
    SHARP("Sharp"),
    CUSTOM("Custom")
}

val HOLD_TO_SPEED_STEPS: List<Float> = listOf(1.5f, 2.0f, 3.0f, 4.0f, 5.0f, 8.0f)

fun normalizeHoldSpeedStep(value: Float): Float {
    return HOLD_TO_SPEED_STEPS.minByOrNull { kotlin.math.abs(it - value) } ?: 2.0f
}

fun formatHoldSpeedLabel(speed: Float): String {
    val snapped = normalizeHoldSpeedStep(speed)
    return if (snapped % 1f == 0f) "${snapped.toInt()}x" else "${snapped}x"
}

@Immutable
@Serializable
data class VideoEffectsConfig(
    val brightness: Float = 0f,               // -0.5f..0.5f
    val contrast: Float = 1f,                 // 0.5f..2.0f
    val saturation: Float = 1f,               // 0.0f..2.5f
    val hueDegrees: Float = 0f,               // -180f..180f
    val gamma: Float = 1f,                    // 0.4f..2.2f
    val sharpness: Float = 0f,                // 0.0f..1.0f
    val colorTemperature: Float = 0f,         // -1.0f (Cool) .. 1.0f (Warm)
    val vignette: Float = 0f,                 // 0.0f..1.0f
    val darkSceneBoost: Boolean = false,
    val softGlow: Float = 0f,                 // 0.0f..1.0f
    val sepiaAmount: Float = 0f,              // 0.0f..1.0f
    val backgroundFillEnabled: Boolean = false,
    val rotationDegrees: Int = 0,             // 0, 90, 180, 270
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val preset: VideoFilterPreset = VideoFilterPreset.NORMAL
) {
    val hasColorShaderEffects: Boolean
        get() = brightness != 0f ||
            contrast != 1f ||
            saturation != 1f ||
            hueDegrees != 0f ||
            gamma != 1f ||
            sharpness != 0f ||
            colorTemperature != 0f ||
            vignette != 0f ||
            darkSceneBoost ||
            softGlow != 0f ||
            sepiaAmount != 0f ||
            (preset != VideoFilterPreset.NORMAL && preset != VideoFilterPreset.CUSTOM)

    val isActive: Boolean
        get() = hasColorShaderEffects ||
            backgroundFillEnabled ||
            rotationDegrees != 0 ||
            flipHorizontal ||
            flipVertical

    companion object {
        private val effectsJson = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun encodeToJson(config: VideoEffectsConfig): String =
            runCatching { effectsJson.encodeToString(serializer(), config) }.getOrDefault("")

        fun decodeFromJson(raw: String?): VideoEffectsConfig? {
            if (raw.isNullOrBlank()) return null
            return runCatching { effectsJson.decodeFromString(serializer(), raw) }.getOrNull()
        }

        fun fromPreset(preset: VideoFilterPreset, current: VideoEffectsConfig = VideoEffectsConfig()): VideoEffectsConfig {
            val base = when (preset) {
                VideoFilterPreset.NORMAL -> VideoEffectsConfig(preset = VideoFilterPreset.NORMAL)
                VideoFilterPreset.CINEMA -> VideoEffectsConfig(
                    brightness = -0.04f,
                    contrast = 1.18f,
                    saturation = 0.88f,
                    hueDegrees = -4f,
                    gamma = 1.12f,
                    sharpness = 0.15f,
                    colorTemperature = 0.16f,
                    vignette = 0.28f,
                    preset = VideoFilterPreset.CINEMA
                )
                VideoFilterPreset.VIVID -> VideoEffectsConfig(
                    brightness = 0.04f,
                    contrast = 1.24f,
                    saturation = 1.52f,
                    hueDegrees = 0f,
                    gamma = 0.94f,
                    sharpness = 0.35f,
                    preset = VideoFilterPreset.VIVID
                )
                VideoFilterPreset.WARM -> VideoEffectsConfig(
                    brightness = 0.02f,
                    contrast = 1.06f,
                    saturation = 1.14f,
                    colorTemperature = 0.62f,
                    preset = VideoFilterPreset.WARM
                )
                VideoFilterPreset.COOL -> VideoEffectsConfig(
                    brightness = 0.0f,
                    contrast = 1.08f,
                    saturation = 1.04f,
                    colorTemperature = -0.62f,
                    preset = VideoFilterPreset.COOL
                )
                VideoFilterPreset.VINTAGE -> VideoEffectsConfig(
                    brightness = 0.02f,
                    contrast = 1.10f,
                    saturation = 0.58f,
                    gamma = 1.08f,
                    colorTemperature = 0.34f,
                    vignette = 0.34f,
                    sepiaAmount = 0.72f,
                    preset = VideoFilterPreset.VINTAGE
                )
                VideoFilterPreset.BLACK_AND_WHITE -> VideoEffectsConfig(
                    brightness = 0.02f,
                    contrast = 1.28f,
                    saturation = 0f,
                    hueDegrees = 0f,
                    gamma = 1.05f,
                    sharpness = 0.25f,
                    preset = VideoFilterPreset.BLACK_AND_WHITE
                )
                VideoFilterPreset.HIGH_CONTRAST -> VideoEffectsConfig(
                    brightness = -0.02f,
                    contrast = 1.52f,
                    saturation = 1.18f,
                    gamma = 1.12f,
                    sharpness = 0.20f,
                    preset = VideoFilterPreset.HIGH_CONTRAST
                )
                VideoFilterPreset.NIGHT_BOOST -> VideoEffectsConfig(
                    brightness = 0.14f,
                    contrast = 1.10f,
                    saturation = 1.08f,
                    gamma = 0.74f,
                    darkSceneBoost = true,
                    preset = VideoFilterPreset.NIGHT_BOOST
                )
                VideoFilterPreset.SOFT_GLOW -> VideoEffectsConfig(
                    brightness = 0.06f,
                    contrast = 0.94f,
                    saturation = 1.12f,
                    gamma = 0.95f,
                    softGlow = 0.58f,
                    preset = VideoFilterPreset.SOFT_GLOW
                )
                VideoFilterPreset.SHARP -> VideoEffectsConfig(
                    brightness = 0f,
                    contrast = 1.12f,
                    saturation = 1.06f,
                    sharpness = 0.72f,
                    preset = VideoFilterPreset.SHARP
                )
                VideoFilterPreset.CUSTOM -> current.copy(preset = VideoFilterPreset.CUSTOM)
            }
            return base.copy(
                rotationDegrees = current.rotationDegrees,
                flipHorizontal = current.flipHorizontal,
                flipVertical = current.flipVertical,
                backgroundFillEnabled = current.backgroundFillEnabled
            )
        }
    }
}

@Immutable
@Serializable
data class MediaItemModel(
    val id: Long,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtUri: String?,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val folderName: String,
    val folderPath: String,
    val mimeType: String,
    val width: Int = 0,
    val height: Int = 0,
    val isVideo: Boolean,
    val formatLabel: String,
    val filePath: String = "",
    val displayName: String = "",
    val genre: String = "",
    val year: Int = 0,
    val bitrateKbps: Int = 0,
    val trackNumber: Int = 0
) {
    @Transient
    val formattedDuration: String = formatDuration(durationMs)

    @Transient
    val formattedSize: String = formatFileSize(sizeBytes)

    @Transient
    val audioRowSubtitle: String = "$artist • $formattedDuration"

    @Transient
    val videoGridSubtitle: String = "$folderName • $formattedSize"

    @Transient
    val videoListSubtitle: String = buildString {
        if (formatLabel.isNotBlank()) append(formatLabel)
        if (folderName.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(folderName)
        }
        if (sizeBytes > 0L) {
            if (isNotEmpty()) append(" • ")
            append(formattedSize)
        }
    }
}

@Immutable
data class FolderGroup(
    val name: String,
    val path: String,
    val itemCount: Int,
    val totalDurationMs: Long,
    val sampleArtUri: String?,
    val isVideoFolder: Boolean,
    val totalSizeBytes: Long = 0L,
    val rawFolderName: String = name
)

@Immutable
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

@Immutable
data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String?,
    val isSelected: Boolean
)

enum class VideoFilterOption(val label: String) {
    ALL("All"),
    NEW("New"),
    UNWATCHED("Unwatched"),
    IN_PROGRESS("In Progress"),
    HD_PLUS("HD / 4K")
}

@Immutable
data class VideoChapter(
    val title: String,
    val startMs: Long,
    val endMs: Long = 0L
)

@Immutable
data class VideoBookmark(
    val id: Long = 0L,
    val mediaUri: String,
    val label: String,
    val positionMs: Long,
    val createdAt: Long = System.currentTimeMillis()
)

enum class NetworkProtocol(val label: String, val defaultPort: Int) {
    WEBDAV("WebDAV", 8080),
    FTP("FTP", 21),
    SMB("SMB", 445)
}

@Immutable
data class NetworkEntry(
    val name: String,
    val path: String,
    val uri: String,
    val isDirectory: Boolean,
    val sizeBytes: Long = 0L,
    val isVideo: Boolean = true,
    val mimeType: String = "video/*"
)

enum class CastDeviceKind(val label: String) {
    DLNA_UPNP("DLNA / Smart TV"),
    SYSTEM_ROUTER("Cast Audio/Video"),
    WIRELESS_DISPLAY("Cast Screen / Miracast")
}

@Immutable
data class CastDeviceInfo(
    val id: String,
    val name: String,
    val subtitle: String,
    val kind: CastDeviceKind,
    val controlUrl: String? = null
)

fun computeWatchedFraction(lastPositionMs: Long, durationMs: Long): Float {
    if (durationMs <= 0L || lastPositionMs <= 0L) return 0f
    return (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

fun isMediaNewBadge(
    dateAddedSec: Long,
    lastPositionMs: Long,
    nowSec: Long = System.currentTimeMillis() / 1000L
): Boolean {
    if (lastPositionMs > 2000L) return false
    if (dateAddedSec <= 0L) return false
    val sevenDaysSec = 7L * 24L * 3600L
    return (nowSec - dateAddedSec) in 0L..sevenDaysSec
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format("%.2f GB", gb)
        mb >= 1.0 -> String.format("%.1f MB", mb)
        kb >= 1.0 -> String.format("%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun resolveResolutionBadge(width: Int, height: Int, mimeOrExt: String): String {
    val maxDim = maxOf(width, height)
    val res = when {
        maxDim >= 3840 -> "4K"
        maxDim >= 2560 -> "2K"
        maxDim >= 1920 -> "1080p"
        maxDim >= 1280 -> "720p"
        maxDim > 0 -> "${minOf(width, height)}p"
        else -> ""
    }
    val ext = mimeOrExt.substringAfterLast('/').substringAfterLast('.').uppercase()
        .replace("X-MATROSKA", "MKV")
        .replace("QUICKTIME", "MOV")
        .replace("X-MSVIDEO", "AVI")
        .replace("3GPP", "3GP")
        .replace("MPEG", "MP3")
        .replace("MP4A-LATM", "M4A")
        .take(5)
    return listOf(res, ext).filter { it.isNotBlank() }.joinToString(" • ")
}

enum class VolumeBoostOption(val label: String, val maxPercent: Int) {
    OFF("Off (100% max)", 100),
    BOOST_150("Up to 150%", 150),
    BOOST_200("Up to 200%", 200),
    BOOST_300("Up to 300%", 300);

    fun clampVolumePercent(percent: Int): Int = percent.coerceIn(0, maxPercent)
}

enum class PlayerLayoutStyle(val label: String) {
    CLASSIC("Classic"),
    CARD("Card"),
    MINIMAL("Minimal"),
    FULL_SCREEN_ART("Full-screen Art")
}

enum class PlayerBackgroundStyle(val label: String) {
    SOLID("Solid"),
    SOFT_GRADIENT("Soft Gradient"),
    BLURRED_ALBUM_ART("Blurred Art")
}

enum class PlayButtonStyle(val label: String) {
    CIRCLE("Circle"),
    ROUNDED_SQUARE("Rounded Square"),
    PILL("Pill")
}

enum class AccentColorMode(val label: String) {
    PRESET("Preset"),
    ALBUM_ART("Album Art"),
    CUSTOM("Custom")
}

val PixashAccentPresets: List<Long> = listOf(
    0xFFF97316, // Warm Orange (Default)
    0xFF2563EB, // Cobalt Blue
    0xFF7C3AED, // Royal Violet
    0xFFEC4899, // Rose Pink
    0xFF10B981, // Emerald Green
    0xFF06B6D4, // Crisp Cyan
    0xFFEF4444, // Crimson Red
    0xFF3B82F6  // Electric Sky
)

@Immutable
data class PlayerCustomizeConfig(
    val layoutStyle: PlayerLayoutStyle = PlayerLayoutStyle.CLASSIC,
    val backgroundStyle: PlayerBackgroundStyle = PlayerBackgroundStyle.SOFT_GRADIENT,
    val accentColorMode: AccentColorMode = AccentColorMode.PRESET,
    val presetIndex: Int = 0,
    val customAccentArgb: Long = 0xFFF97316,
    val playButtonStyle: PlayButtonStyle = PlayButtonStyle.CIRCLE,
    val cornerRoundnessDp: Int = 20,
    val showSeekBarTimeLabels: Boolean = true,
    val showShuffleRepeatButtons: Boolean = true
)

enum class VideoPlayerControlsMode(val label: String, val description: String) {
    MINIMAL("Minimal", "Essential icons on top and bottom bars for a clean picture"),
    STANDARD("Standard", "Adds Tracks and Sleep timer shortcuts to the bottom bar"),
    FULL("Full", "Shows Audio, Subtitles, Video Effects, and Sleep shortcuts on the bar")
}

enum class VideoStartMode(val label: String) {
    PORTRAIT("Portrait layout"),
    FULLSCREEN_LANDSCAPE("Fullscreen landscape")
}

enum class VideoMiniPlayerStyle(val label: String) {
    FLOATING("Floating"),
    DOCKED("Docked")
}



