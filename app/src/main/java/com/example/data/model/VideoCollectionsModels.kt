package com.example.data.model

import androidx.compose.runtime.Immutable

enum class VideosChip(val label: String) {
    HOME("Home"),
    MOVIES("Movies"),
    SERIES("Series"),
    FOLDERS("Folders"),
    ALL_VIDEOS("All videos"),
    CONTINUE_WATCHING("Continue watching")
}

enum class VideoViewMode(val label: String) {
    POSTER_GRID("Grid"),
    LIST("List"),
    LARGE_CARDS("Large cards")
}

enum class VideoCardShape(val label: String) {
    LANDSCAPE_16_9("Landscape 16:9"),
    POSTER_2_3("Poster 2:3")
}

enum class VideoTitleDisplayMode(val label: String) {
    FILE_NAME("File name"),
    CLEANED_NAME("Cleaned name"),
    TMDB_TITLE("TMDB title")
}

enum class VideoItemTitleOverride(val label: String) {
    GLOBAL("Use global setting"),
    FILE_NAME("File name"),
    CLEANED_NAME("Cleaned name"),
    CUSTOM("Custom")
}

enum class VideoClassification(val label: String, val shortBadge: String) {
    MOVIE("Movie", "Movie"),
    SERIES_EPISODE("Series episode", "Series"),
    COMBINED_SERIES("Combined series", "Combined"),
    OTHER("Other", "Other"),
    UNSURE("Unsure", "Unsure")
}

enum class VideoThumbnailPositionOption(val label: String) {
    AUTO("Auto"),
    PERCENT_10("10%"),
    PERCENT_25("25%"),
    MIN_2("2 minutes"),
    MIN_10("10 minutes"),
    MIN_25("25 minutes")
}

@Immutable
data class VideoClassificationThresholds(
    val movieMinMinutes: Int = 80,
    val movieMaxMinutes: Int = 200,
    val seriesMinMinutes: Int = 5,
    val seriesMaxMinutes: Int = 80
) {
    fun sanitized(): VideoClassificationThresholds {
        val sMin = seriesMinMinutes.coerceIn(1, 60)
        val sMax = seriesMaxMinutes.coerceIn(sMin + 5, 180)
        val mMin = movieMinMinutes.coerceIn(30, 240)
        val mMax = movieMaxMinutes.coerceIn(mMin + 10, 600)
        return VideoClassificationThresholds(
            movieMinMinutes = mMin,
            movieMaxMinutes = mMax,
            seriesMinMinutes = sMin,
            seriesMaxMinutes = sMax
        )
    }
}

fun defaultVideoViewModeForChip(chip: VideosChip): VideoViewMode = when (chip) {
    VideosChip.HOME -> VideoViewMode.POSTER_GRID
    VideosChip.MOVIES -> VideoViewMode.POSTER_GRID
    VideosChip.SERIES -> VideoViewMode.POSTER_GRID
    VideosChip.FOLDERS -> VideoViewMode.POSTER_GRID
    VideosChip.ALL_VIDEOS -> VideoViewMode.POSTER_GRID
    VideosChip.CONTINUE_WATCHING -> VideoViewMode.POSTER_GRID
}

fun defaultVideoViewModesMap(): Map<VideosChip, VideoViewMode> =
    VideosChip.entries.associateWith { defaultVideoViewModeForChip(it) }

fun decodeVideoViewModes(raw: String?): Map<VideosChip, VideoViewMode> {
    val base = defaultVideoViewModesMap().toMutableMap()
    if (raw.isNullOrBlank()) return base
    raw.split("|").forEach { entry ->
        val parts = entry.split(":")
        if (parts.size == 2) {
            val chip = runCatching { VideosChip.valueOf(parts[0].trim()) }.getOrNull()
            val mode = runCatching { VideoViewMode.valueOf(parts[1].trim()) }.getOrNull()
            if (chip != null && mode != null) {
                base[chip] = mode
            }
        }
    }
    return base
}

fun encodeVideoViewModes(map: Map<VideosChip, VideoViewMode>): String {
    return VideosChip.entries.joinToString("|") { chip ->
        val mode = map[chip] ?: defaultVideoViewModeForChip(chip)
        "${chip.name}:${mode.name}"
    }
}

fun defaultVideoCardShapesMap(): Map<VideosChip, VideoCardShape> =
    VideosChip.entries.associateWith { VideoCardShape.LANDSCAPE_16_9 }

fun decodeVideoCardShapes(raw: String?): Map<VideosChip, VideoCardShape> {
    val base = defaultVideoCardShapesMap().toMutableMap()
    if (raw.isNullOrBlank()) return base
    raw.split("|").forEach { entry ->
        val parts = entry.split(":")
        if (parts.size == 2) {
            val chip = runCatching { VideosChip.valueOf(parts[0].trim()) }.getOrNull()
            val shape = runCatching { VideoCardShape.valueOf(parts[1].trim()) }.getOrNull()
            if (chip != null && shape != null) {
                base[chip] = shape
            }
        }
    }
    return base
}

fun encodeVideoCardShapes(map: Map<VideosChip, VideoCardShape>): String {
    return VideosChip.entries.joinToString("|") { chip ->
        val shape = map[chip] ?: VideoCardShape.LANDSCAPE_16_9
        "${chip.name}:${shape.name}"
    }
}

/**
 * Value `0` means Auto (3 columns in portrait container, 4 columns in landscape container).
 * Explicit values `2..5` pin that column count regardless of orientation.
 */
fun defaultVideoCardsPerRowMap(): Map<VideosChip, Int> =
    VideosChip.entries.associateWith { 0 }

fun sanitizeVideoCardsPerRow(count: Int): Int =
    if (count in 2..5) count else 0

fun resolveEffectiveVideoColumns(configuredCount: Int, isLandscapeContainer: Boolean): Int {
    return if (configuredCount in 2..5) {
        configuredCount
    } else if (isLandscapeContainer) {
        4
    } else {
        3
    }
}

fun decodeVideoCardsPerRow(raw: String?): Map<VideosChip, Int> {
    val base = defaultVideoCardsPerRowMap().toMutableMap()
    if (raw.isNullOrBlank()) return base
    raw.split("|").forEach { entry ->
        val parts = entry.split(":")
        if (parts.size == 2) {
            val chip = runCatching { VideosChip.valueOf(parts[0].trim()) }.getOrNull()
            val count = parts[1].trim().toIntOrNull()
            if (chip != null && count != null) {
                base[chip] = sanitizeVideoCardsPerRow(count)
            }
        }
    }
    return base
}

fun encodeVideoCardsPerRow(map: Map<VideosChip, Int>): String {
    return VideosChip.entries.joinToString("|") { chip ->
        val count = sanitizeVideoCardsPerRow(map[chip] ?: 0)
        "${chip.name}:$count"
    }
}

fun extractFileNameWithoutExtension(item: MediaItemModel): String {
    val raw = item.displayName.takeIf { it.isNotBlank() }
        ?: item.filePath.substringAfterLast('/').takeIf { it.isNotBlank() }
        ?: item.title
    val trimmed = raw.trim()
    val dotIdx = trimmed.lastIndexOf('.')
    val stripped = if (dotIdx > 0 && trimmed.length - dotIdx <= 7) {
        trimmed.substring(0, dotIdx)
    } else {
        trimmed
    }
    return stripped.ifBlank { item.title.ifBlank { "Video" } }
}

@Immutable
data class ParsedVideoFilename(
    val cleanedTitle: String,
    val year: Int = 0,
    val seriesName: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val hasEpisodePattern: Boolean = false,
    val isFallbackToRaw: Boolean = false
)

@Immutable
data class TmdbSearchResult(
    val tmdbId: Long,
    val mediaType: String, // "movie" or "tv"
    val title: String,
    val originalTitle: String = "",
    val year: Int = 0,
    val overview: String = "",
    val posterRemotePath: String? = null,
    val backdropRemotePath: String? = null,
    val voteAverage: Float = 0f,
    val popularity: Float = 0f
)

@Immutable
data class TmdbDetailsResult(
    val tmdbId: Long,
    val mediaType: String,
    val title: String,
    val year: Int = 0,
    val overview: String = "",
    val genres: String = "",
    val voteAverage: Float = 0f,
    val runtimeMinutes: Int = 0,
    val posterRemotePath: String? = null,
    val backdropRemotePath: String? = null
)

@Immutable
data class VideoEnrichedItem(
    val mediaItem: MediaItemModel,
    val classification: VideoClassification,
    val manualClassification: VideoClassification? = null,
    val seriesName: String = "",
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val rawFileNameNoExt: String = extractFileNameWithoutExtension(mediaItem),
    val cleanedTitle: String = mediaItem.title,
    val displayTitle: String = rawFileNameNoExt,
    val titleOverrideMode: VideoItemTitleOverride = VideoItemTitleOverride.GLOBAL,
    val customTitle: String = "",
    val effectiveYear: Int = mediaItem.year,
    val overview: String = "",
    val genres: String = "",
    val rating: Float = 0f,
    val tmdbId: Long = 0L,
    val tmdbMediaType: String? = null,
    val tmdbNoMatch: Boolean = false,
    val dontFetchTmdb: Boolean = false,
    val useVideoFrameOverride: Boolean = false,
    val hasManualCustomThumb: Boolean = false,
    val posterCardPath: String? = null,
    val posterLargePath: String? = null,
    val backdropLocalPath: String? = null,
    val autoThumbPath: String? = null,
    val landscapeThumbUri: String? = null,
    val posterThumbUri: String? = null,
    val preferredCardArtUri: String? = null,
    val preferredDetailPosterUri: String? = null,
    val preferredDetailBackdropUri: String? = null,
    val isShowingPoster: Boolean = false,
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L
) {
    val watchedFraction: Float
        get() = computeWatchedFraction(lastPositionMs, mediaItem.durationMs)

    fun cardArtForShape(shape: VideoCardShape): String? = when (shape) {
        VideoCardShape.LANDSCAPE_16_9 -> landscapeThumbUri ?: preferredCardArtUri
        VideoCardShape.POSTER_2_3 -> posterThumbUri ?: preferredCardArtUri
    }
}

@Immutable
data class SeriesEpisodeItem(
    val item: VideoEnrichedItem,
    val seasonNumber: Int,
    val episodeNumber: Int?,
    val episodeLabel: String
)

@Immutable
data class SeriesSeasonGroup(
    val seasonNumber: Int,
    val label: String,
    val episodes: List<SeriesEpisodeItem>
)

@Immutable
data class SeriesCollection(
    val key: String,
    val title: String,
    val year: Int = 0,
    val overview: String = "",
    val genres: String = "",
    val rating: Float = 0f,
    val posterUri: String? = null,
    val backdropUri: String? = null,
    val episodeCount: Int = 0,
    val seasonCount: Int = 0,
    val totalDurationMs: Long = 0L,
    val seasons: List<SeriesSeasonGroup> = emptyList(),
    val allEpisodesOrdered: List<VideoEnrichedItem> = emptyList(),
    val isCombinedOnly: Boolean = false
)

@Immutable
data class VideoFolderCollection(
    val name: String,
    val path: String,
    val itemCount: Int,
    val totalDurationMs: Long,
    val totalSizeBytes: Long,
    val collageArtUris: List<String>,
    val videos: List<VideoEnrichedItem>
)

enum class VideosHomeRowType {
    CONTINUE_WATCHING,
    RECENTLY_ADDED,
    MOVIES,
    SERIES,
    UNSURE,
    FOLDER
}

@Immutable
data class VideosHomeRow(
    val key: String,
    val title: String,
    val type: VideosHomeRowType,
    val folderPath: String? = null,
    val items: List<VideoEnrichedItem> = emptyList(),
    val seriesItems: List<SeriesCollection> = emptyList()
)

sealed class VideoCollectionDetail {
    data class Series(val seriesKey: String) : VideoCollectionDetail()
    data class Movie(val mediaUri: String) : VideoCollectionDetail()
    data class Folder(val folderPath: String) : VideoCollectionDetail()
    data class AllVideos(val title: String = "All videos", val onlyUnsure: Boolean = false) : VideoCollectionDetail()
    data object ContinueWatching : VideoCollectionDetail()
}

fun videosChipForNavTab(tab: VideoNavTab): VideosChip = when (tab) {
    VideoNavTab.HOME -> VideosChip.HOME
    VideoNavTab.MOVIES -> VideosChip.MOVIES
    VideoNavTab.SERIES -> VideosChip.SERIES
    VideoNavTab.FOLDERS -> VideosChip.FOLDERS
    VideoNavTab.MY_LIST -> VideosChip.ALL_VIDEOS
}

fun videoNavTabForChip(chip: VideosChip): VideoNavTab = when (chip) {
    VideosChip.HOME -> VideoNavTab.HOME
    VideosChip.MOVIES -> VideoNavTab.MOVIES
    VideosChip.SERIES -> VideoNavTab.SERIES
    VideosChip.FOLDERS -> VideoNavTab.FOLDERS
    VideosChip.ALL_VIDEOS, VideosChip.CONTINUE_WATCHING -> VideoNavTab.HOME
}

@Immutable
data class VideosCollectionsData(
    val heroItem: VideoEnrichedItem? = null,
    val allEnriched: List<VideoEnrichedItem> = emptyList(),
    val enrichedByUri: Map<String, VideoEnrichedItem> = emptyMap(),
    val movies: List<VideoEnrichedItem> = emptyList(),
    val series: List<SeriesCollection> = emptyList(),
    val folders: List<VideoFolderCollection> = emptyList(),
    val continueWatching: List<VideoEnrichedItem> = emptyList(),
    val unsureItems: List<VideoEnrichedItem> = emptyList(),
    val homeRows: List<VideosHomeRow> = emptyList()
)
