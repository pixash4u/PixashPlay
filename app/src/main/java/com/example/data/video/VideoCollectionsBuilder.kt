package com.example.data.video

import com.example.data.local.FolderPreferencesEntity
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.TmdbCacheEntity
import com.example.data.local.TrackMetadataEntity
import com.example.data.local.VideoMetadataEntity
import com.example.data.model.MediaItemModel
import com.example.data.model.SeriesCollection
import com.example.data.model.SeriesEpisodeItem
import com.example.data.model.SeriesSeasonGroup
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.model.VideoClassification
import com.example.data.model.VideoClassificationThresholds
import com.example.data.model.VideoEnrichedItem
import com.example.data.model.VideoFolderCollection
import com.example.data.model.VideoItemTitleOverride
import com.example.data.model.VideoLanguageFilter
import com.example.data.model.VideoTitleDisplayMode
import com.example.data.model.VideosCollectionsData
import com.example.data.model.VideosHomeRow
import com.example.data.model.VideosHomeRowType
import com.example.data.model.extractFileNameWithoutExtension
import com.example.data.model.formatSeasonRangeLabel
import com.example.data.model.resolveVideoQualityBadge
import java.io.File

object VideoCollectionsBuilder {

    fun build(
        videos: List<MediaItemModel>,
        trackMetaMap: Map<String, TrackMetadataEntity>,
        videoMetaMap: Map<String, VideoMetadataEntity>,
        tmdbCacheMap: Map<String, TmdbCacheEntity>,
        historyList: List<PlaybackHistoryEntity>,
        folderPrefsMap: Map<String, FolderPreferencesEntity>,
        thresholds: VideoClassificationThresholds,
        sortOption: SortOption,
        sortOrder: SortOrder,
        titleDisplayMode: VideoTitleDisplayMode = VideoTitleDisplayMode.FILE_NAME
    ): VideosCollectionsData {
        if (videos.isEmpty()) return VideosCollectionsData()

        val historyByUri = historyList.associateBy { it.mediaUri }

        val enrichedList = videos.map { item ->
            val trackMeta = trackMetaMap[item.uri]
            val vMeta = videoMetaMap[item.uri]
            val tmdb = vMeta?.tmdbCacheKey?.let { tmdbCacheMap[it] }
                ?.takeIf { !it.noMatch && it.tmdbId > 0L }

            val rawFileNameNoExt = extractFileNameWithoutExtension(item)
            val parsed = VideoFilenameClassifier.parseFilename(
                rawNameOrTitle = rawFileNameNoExt,
                fallbackYear = item.year
            )

            val manualClass = vMeta?.manualClassification?.let {
                runCatching { VideoClassification.valueOf(it) }.getOrNull()
            }
            val resolvedClass = VideoFilenameClassifier.resolveClassification(
                item = item,
                parsed = parsed,
                manualClassification = manualClass,
                tmdbMediaType = vMeta?.tmdbMediaType ?: tmdb?.mediaType,
                thresholds = thresholds
            )

            val seriesName = vMeta?.manualSeriesName?.takeIf { it.isNotBlank() }
                ?: parsed.seriesName?.takeIf { it.isNotBlank() }
                ?: tmdb?.takeIf { it.mediaType == "tv" }?.title?.takeIf { it.isNotBlank() }
                ?: if (parsed.isFallbackToRaw) rawFileNameNoExt else parsed.cleanedTitle

            val seasonNum = vMeta?.manualSeason ?: parsed.season
            val episodeNum = vMeta?.manualEpisode ?: parsed.episode

            // Custom manual thumbnail (file picker or frame picker saved in TrackMetadataEntity.customArtUri)
            val customThumb = trackMeta?.customArtUri?.takeIf { it.isNotBlank() }
            val hasManualCustomThumb = !customThumb.isNullOrBlank()

            // TMDB downloaded local files (checked only if non-blank & exists if file://)
            val posterCard = existingLocalUri(tmdb?.posterLocalPath)
            val posterLarge = existingLocalUri(tmdb?.posterLargeLocalPath) ?: posterCard
            val backdrop = existingLocalUri(tmdb?.backdropLocalPath)
            val autoThumb = existingLocalUri(vMeta?.autoThumbPath)
            val scannerThumb = item.albumArtUri?.takeIf { it.isNotBlank() }

            val useFrameOverride = vMeta?.useVideoFrameOverride == true
            val canUseTmdbPoster = !hasManualCustomThumb && !useFrameOverride && !posterCard.isNullOrBlank()

            // 16:9 card thumbnail: manual custom -> TMDB backdrop -> timeline frame -> TMDB poster (cropped 16:9) -> scanner thumb
            val landscapeThumbUri = when {
                hasManualCustomThumb -> customThumb
                !useFrameOverride && !backdrop.isNullOrBlank() -> backdrop
                !autoThumb.isNullOrBlank() -> autoThumb
                !useFrameOverride && !posterCard.isNullOrBlank() -> posterCard
                else -> scannerThumb
            }

            // 2:3 card poster: manual custom -> TMDB poster -> timeline frame -> scanner thumb
            val posterThumbUri = when {
                hasManualCustomThumb -> customThumb
                canUseTmdbPoster -> posterCard
                !autoThumb.isNullOrBlank() -> autoThumb
                else -> scannerThumb
            }

            val preferredCardArt = landscapeThumbUri

            val preferredDetailPoster = when {
                hasManualCustomThumb -> customThumb
                !useFrameOverride && !posterLarge.isNullOrBlank() -> posterLarge
                !autoThumb.isNullOrBlank() -> autoThumb
                else -> scannerThumb
            }

            val preferredBackdrop = when {
                hasManualCustomThumb -> customThumb
                !useFrameOverride && !backdrop.isNullOrBlank() -> backdrop
                !useFrameOverride && !posterLarge.isNullOrBlank() -> posterLarge
                !autoThumb.isNullOrBlank() -> autoThumb
                else -> scannerThumb
            }

            val effectiveYear = tmdb?.year?.takeIf { it > 0 }
                ?: parsed.year.takeIf { it > 0 }
                ?: item.year

            val parsedOverride = vMeta?.titleOverride?.let { raw ->
                VideoItemTitleOverride.entries.firstOrNull { it.name == raw }
            }
            val customTitle = vMeta?.customTitle?.takeIf { it.isNotBlank() }
                ?: trackMeta?.title?.takeIf { it.isNotBlank() }
                ?: ""
            val titleOverrideMode = parsedOverride ?: if (trackMeta?.title?.isNotBlank() == true) {
                VideoItemTitleOverride.CUSTOM
            } else {
                VideoItemTitleOverride.GLOBAL
            }

            val cleanedDisplayTitle = when {
                parsed.isFallbackToRaw || parsed.cleanedTitle.isBlank() -> rawFileNameNoExt
                parsed.hasEpisodePattern && seasonNum != null && episodeNum != null && !parsed.seriesName.isNullOrBlank() ->
                    "${parsed.seriesName} • S%02dE%02d".format(seasonNum, episodeNum)
                parsed.year > 0 -> "${parsed.cleanedTitle} (${parsed.year})"
                else -> parsed.cleanedTitle
            }

            val hasConfidentTmdb = tmdb != null && !tmdb.noMatch && tmdb.tmdbId > 0L && tmdb.title.isNotBlank()
            val tmdbDisplayTitle = if (hasConfidentTmdb) {
                if (resolvedClass == VideoClassification.SERIES_EPISODE && seasonNum != null && episodeNum != null) {
                    "${tmdb!!.title} • S%02dE%02d".format(seasonNum, episodeNum)
                } else {
                    tmdb!!.title
                }
            } else {
                rawFileNameNoExt
            }

            val displayTitle = when (titleOverrideMode) {
                VideoItemTitleOverride.CUSTOM -> customTitle.ifBlank { rawFileNameNoExt }
                VideoItemTitleOverride.FILE_NAME -> rawFileNameNoExt
                VideoItemTitleOverride.CLEANED_NAME -> cleanedDisplayTitle
                VideoItemTitleOverride.GLOBAL -> when (titleDisplayMode) {
                    VideoTitleDisplayMode.FILE_NAME -> rawFileNameNoExt
                    VideoTitleDisplayMode.CLEANED_NAME -> cleanedDisplayTitle
                    VideoTitleDisplayMode.TMDB_TITLE -> tmdbDisplayTitle
                }
            }

            val hist = historyByUri[item.uri]
            val audioLangs = VideoTrackScanner.parseLanguagesCsv(vMeta?.audioLanguagesCsv)
            val subLangs = VideoTrackScanner.parseLanguagesCsv(vMeta?.subtitleLanguagesCsv)
            val tracksScanned = (vMeta?.tracksScannedAt ?: 0L) > 0L
            VideoEnrichedItem(
                mediaItem = item,
                classification = resolvedClass,
                manualClassification = manualClass,
                seriesName = seriesName,
                seasonNumber = seasonNum,
                episodeNumber = episodeNum,
                rawFileNameNoExt = rawFileNameNoExt,
                cleanedTitle = parsed.cleanedTitle,
                displayTitle = displayTitle,
                titleOverrideMode = titleOverrideMode,
                customTitle = customTitle,
                effectiveYear = effectiveYear,
                overview = tmdb?.overview.orEmpty(),
                genres = tmdb?.genres.orEmpty(),
                rating = tmdb?.voteAverage ?: 0f,
                certification = tmdb?.certification.orEmpty(),
                tmdbId = tmdb?.tmdbId ?: vMeta?.tmdbId ?: 0L,
                tmdbMediaType = tmdb?.mediaType ?: vMeta?.tmdbMediaType,
                tmdbNoMatch = vMeta?.tmdbNoMatch == true,
                dontFetchTmdb = vMeta?.dontFetchTmdb == true,
                useVideoFrameOverride = useFrameOverride,
                hasManualCustomThumb = hasManualCustomThumb,
                posterCardPath = posterCard,
                posterLargePath = posterLarge,
                backdropLocalPath = backdrop,
                autoThumbPath = autoThumb,
                landscapeThumbUri = landscapeThumbUri,
                posterThumbUri = posterThumbUri,
                preferredCardArtUri = preferredCardArt,
                preferredDetailPosterUri = preferredDetailPoster,
                preferredDetailBackdropUri = preferredBackdrop,
                isShowingPoster = canUseTmdbPoster,
                lastPositionMs = hist?.lastPositionMs ?: 0L,
                lastPlayedAt = hist?.lastPlayedAt ?: 0L,
                qualityBadge = resolveVideoQualityBadge(item.width, item.height),
                audioLanguages = audioLangs,
                subtitleLanguages = subLangs,
                tracksScanned = tracksScanned
            )
        }

        val enrichedByUri = enrichedList.associateBy { it.mediaItem.uri }
        val sortedAll = sortEnrichedVideos(enrichedList, sortOption, sortOrder)

        val movies = sortedAll.filter { it.classification == VideoClassification.MOVIE }
        val unsureItems = sortedAll.filter { it.classification == VideoClassification.UNSURE }

        val continueWatching = enrichedList
            .filter { item ->
                item.lastPositionMs > 1_000L &&
                    (item.mediaItem.durationMs <= 0L || item.lastPositionMs < item.mediaItem.durationMs - 4_000L)
            }
            .sortedByDescending { it.lastPlayedAt }

        val seriesCollections = buildSeriesCollections(
            items = enrichedList.filter {
                it.classification == VideoClassification.SERIES_EPISODE ||
                    it.classification == VideoClassification.COMBINED_SERIES
            },
            sortOption = sortOption,
            sortOrder = sortOrder
        )

        val folders = buildFolderCollections(
            items = sortedAll,
            folderPrefsMap = folderPrefsMap
        )

        // Hero item: highest resume priority or most recently added movie/series with good art
        val heroItem = continueWatching.firstOrNull { !it.preferredDetailBackdropUri.isNullOrBlank() }
            ?: movies.maxByOrNull { it.mediaItem.dateAddedSec }
            ?: enrichedList.sortedByDescending { it.mediaItem.dateAddedSec }
                .firstOrNull { !it.preferredDetailBackdropUri.isNullOrBlank() }
            ?: sortedAll.firstOrNull()

        val recentlyAdded = enrichedList
            .sortedByDescending { it.mediaItem.dateAddedSec }
            .take(20)

        val recentlyPlayed = enrichedList
            .filter { it.lastPlayedAt > 0L }
            .sortedByDescending { it.lastPlayedAt }
            .take(20)

        val qualityPriority = listOf("4K", "2K", "FHD", "HD", "SD")
        val presentQualities = enrichedList
            .map { it.qualityBadge }
            .filter { it.isNotBlank() }
            .toSet()
        val availableQualities = qualityPriority.filter { it in presentQualities }

        val langCounts = linkedMapOf<String, Int>()
        enrichedList.forEach { item ->
            (item.audioLanguages + item.subtitleLanguages)
                .distinct()
                .forEach { code ->
                    langCounts[code] = (langCounts[code] ?: 0) + 1
                }
        }
        val availableLanguageFilters = langCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(8)
            .map { (code, count) ->
                VideoLanguageFilter(
                    code = code,
                    label = VideoTrackScanner.languageDisplayName(code),
                    count = count
                )
            }

        val homeRows = buildList {
            if (continueWatching.isNotEmpty()) {
                add(
                    VideosHomeRow(
                        key = "row_continue",
                        title = "Continue watching",
                        type = VideosHomeRowType.CONTINUE_WATCHING,
                        items = continueWatching.take(20)
                    )
                )
            }
            if (recentlyAdded.isNotEmpty()) {
                add(
                    VideosHomeRow(
                        key = "row_recent",
                        title = "Recently added",
                        type = VideosHomeRowType.RECENTLY_ADDED,
                        items = recentlyAdded
                    )
                )
            }
            if (movies.isNotEmpty()) {
                add(
                    VideosHomeRow(
                        key = "row_movies",
                        title = "Movies",
                        type = VideosHomeRowType.MOVIES,
                        items = movies.take(24)
                    )
                )
            }
            if (seriesCollections.isNotEmpty()) {
                add(
                    VideosHomeRow(
                        key = "row_series",
                        title = "Series",
                        type = VideosHomeRowType.SERIES,
                        seriesItems = seriesCollections.take(20)
                    )
                )
            }
            if (recentlyPlayed.isNotEmpty()) {
                add(
                    VideosHomeRow(
                        key = "row_recently_played",
                        title = "Recently played",
                        type = VideosHomeRowType.RECENTLY_PLAYED,
                        items = recentlyPlayed
                    )
                )
            }
            if (unsureItems.isNotEmpty()) {
                add(
                    VideosHomeRow(
                        key = "row_unsure",
                        title = "Unsorted",
                        type = VideosHomeRowType.UNSURE,
                        items = unsureItems.take(24)
                    )
                )
            }
            folders.take(8).forEach { folder ->
                add(
                    VideosHomeRow(
                        key = "row_folder_${folder.path}",
                        title = folder.name,
                        type = VideosHomeRowType.FOLDER,
                        folderPath = folder.path,
                        items = folder.videos.take(20)
                    )
                )
            }
        }

        return VideosCollectionsData(
            heroItem = heroItem,
            allEnriched = sortedAll,
            enrichedByUri = enrichedByUri,
            movies = movies,
            series = seriesCollections,
            folders = folders,
            continueWatching = continueWatching,
            recentlyPlayed = recentlyPlayed,
            unsureItems = unsureItems,
            homeRows = homeRows,
            availableQualities = availableQualities,
            availableLanguageFilters = availableLanguageFilters
        )
    }

    private fun buildSeriesCollections(
        items: List<VideoEnrichedItem>,
        sortOption: SortOption,
        sortOrder: SortOrder
    ): List<SeriesCollection> {
        if (items.isEmpty()) return emptyList()
        val grouped = items.groupBy { item ->
            if (item.tmdbId > 0L && item.tmdbMediaType == "tv") {
                "tmdb:${item.tmdbId}"
            } else {
                val baseName = item.seriesName.ifBlank { item.mediaItem.folderName }
                "name:${VideoFilenameClassifier.normalizeKey(baseName).ifBlank { item.mediaItem.uri }}"
            }
        }

        val collections = grouped.map { (key, groupItems) ->
            val firstWithMeta = groupItems.firstOrNull { !it.posterCardPath.isNullOrBlank() || it.overview.isNotBlank() }
                ?: groupItems.first()
            val title = groupItems
                .firstOrNull { !it.mediaItem.isVideo || it.seriesName.isNotBlank() }
                ?.seriesName
                ?.ifBlank { firstWithMeta.displayTitle }
                ?: firstWithMeta.displayTitle

            val seasonsMap = groupItems.groupBy { it.seasonNumber ?: 1 }
            val seasons = seasonsMap.entries
                .sortedBy { it.key }
                .map { (seasonNum, eps) ->
                    val sortedEps = eps.sortedWith(
                        compareBy<VideoEnrichedItem> { it.episodeNumber ?: Int.MAX_VALUE }
                            .thenBy { it.displayTitle.lowercase() }
                    ).map { ep ->
                        val epCode = if (ep.episodeNumber != null) {
                            "S%02dE%02d".format(seasonNum, ep.episodeNumber)
                        } else if (ep.classification == VideoClassification.COMBINED_SERIES) {
                            "Combined"
                        } else {
                            "Episode"
                        }
                        SeriesEpisodeItem(
                            item = ep,
                            seasonNumber = seasonNum,
                            episodeNumber = ep.episodeNumber,
                            episodeLabel = epCode
                        )
                    }
                    SeriesSeasonGroup(
                        seasonNumber = seasonNum,
                        label = "Season $seasonNum",
                        episodes = sortedEps
                    )
                }

            val orderedEpisodes = seasons.flatMap { s -> s.episodes.map { it.item } }
            val posterUri = groupItems.firstNotNullOfOrNull { it.posterThumbUri ?: it.preferredCardArtUri }
            val backdropUri = groupItems.firstNotNullOfOrNull { it.landscapeThumbUri ?: it.preferredDetailBackdropUri } ?: posterUri
            val allCombined = groupItems.all { it.classification == VideoClassification.COMBINED_SERIES }

            SeriesCollection(
                key = key,
                title = title,
                year = groupItems.maxOfOrNull { it.effectiveYear } ?: 0,
                overview = groupItems.firstOrNull { it.overview.isNotBlank() }?.overview.orEmpty(),
                genres = groupItems.firstOrNull { it.genres.isNotBlank() }?.genres.orEmpty(),
                rating = groupItems.maxOfOrNull { it.rating } ?: 0f,
                certification = groupItems.firstOrNull { it.certification.isNotBlank() }?.certification.orEmpty(),
                posterUri = posterUri,
                backdropUri = backdropUri,
                episodeCount = groupItems.size,
                seasonCount = seasons.size,
                seasonRangeLabel = formatSeasonRangeLabel(seasons),
                totalDurationMs = groupItems.sumOf { it.mediaItem.durationMs },
                seasons = seasons,
                allEpisodesOrdered = orderedEpisodes,
                audioLanguages = groupItems.flatMap { it.audioLanguages }.distinct(),
                isCombinedOnly = allCombined
            )
        }

        val comparator: Comparator<SeriesCollection> = when (sortOption) {
            SortOption.NAME -> compareBy { it.title.lowercase() }
            SortOption.YEAR -> compareBy { it.year }
            SortOption.DURATION -> compareBy { it.totalDurationMs }
            SortOption.RECENTLY_PLAYED -> compareBy { col -> col.allEpisodesOrdered.maxOfOrNull { it.lastPlayedAt } ?: 0L }
            SortOption.DATE, SortOption.SIZE -> compareBy { col ->
                col.allEpisodesOrdered.maxOfOrNull { it.mediaItem.dateAddedSec } ?: 0L
            }
        }
        return if (sortOrder == SortOrder.ASC) {
            collections.sortedWith(comparator)
        } else {
            collections.sortedWith(comparator.reversed())
        }
    }

    private fun buildFolderCollections(
        items: List<VideoEnrichedItem>,
        folderPrefsMap: Map<String, FolderPreferencesEntity>
    ): List<VideoFolderCollection> {
        return items
            .groupBy { it.mediaItem.folderPath }
            .mapNotNull { (path, group) ->
                val pref = folderPrefsMap[path]
                if (pref?.isHidden == true) return@mapNotNull null
                val defaultName = group.firstOrNull()?.mediaItem?.folderName ?: "Videos"
                val displayName = pref?.customDisplayName?.takeIf { it.isNotBlank() } ?: defaultName
                val collage = group.mapNotNull { it.preferredCardArtUri }.distinct().take(4)
                VideoFolderCollection(
                    name = displayName,
                    path = path,
                    itemCount = group.size,
                    totalDurationMs = group.sumOf { it.mediaItem.durationMs },
                    totalSizeBytes = group.sumOf { it.mediaItem.sizeBytes },
                    collageArtUris = collage,
                    videos = group
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun sortEnrichedVideos(
        items: List<VideoEnrichedItem>,
        option: SortOption,
        order: SortOrder
    ): List<VideoEnrichedItem> {
        val comparator: Comparator<VideoEnrichedItem> = when (option) {
            SortOption.NAME -> compareBy<VideoEnrichedItem> { it.displayTitle.lowercase() }
                .thenBy { it.mediaItem.id }
            SortOption.DATE -> compareBy<VideoEnrichedItem> { it.mediaItem.dateAddedSec }
                .thenBy { it.mediaItem.id }
            SortOption.YEAR -> compareBy<VideoEnrichedItem> { it.effectiveYear }
                .thenBy { it.displayTitle.lowercase() }
            SortOption.DURATION -> compareBy<VideoEnrichedItem> { it.mediaItem.durationMs }
                .thenBy { it.displayTitle.lowercase() }
            SortOption.RECENTLY_PLAYED -> compareBy<VideoEnrichedItem> { it.lastPlayedAt }
                .thenBy { it.mediaItem.dateAddedSec }
            SortOption.SIZE -> compareBy<VideoEnrichedItem> { it.mediaItem.sizeBytes }
                .thenBy { it.displayTitle.lowercase() }
        }
        return if (order == SortOrder.ASC) {
            items.sortedWith(comparator)
        } else {
            items.sortedWith(comparator.reversed())
        }
    }

    private fun existingLocalUri(uri: String?): String? {
        if (uri.isNullOrBlank()) return null
        if (uri.startsWith("file://")) {
            val f = File(uri.removePrefix("file://"))
            return if (f.exists() && f.length() > 64L) uri else null
        }
        return uri
    }

    fun matchesVideoSearchQuery(item: VideoEnrichedItem, rawQuery: String): Boolean {
        val q = rawQuery.trim()
        if (q.isBlank()) return true
        val terms = q.split(' ').filter { it.isNotBlank() }
        if (terms.isEmpty()) return true
        val yearStr = if (item.effectiveYear > 0) item.effectiveYear.toString() else ""
        val audioKeywords = item.audioLanguages.flatMap { code ->
            listOf(code, VideoTrackScanner.languageDisplayName(code))
        }
        val subKeywords = item.subtitleLanguages.flatMap { code ->
            listOf(code, VideoTrackScanner.languageDisplayName(code))
        }
        return terms.all { term ->
            item.displayTitle.contains(term, ignoreCase = true) ||
                item.rawFileNameNoExt.contains(term, ignoreCase = true) ||
                item.cleanedTitle.contains(term, ignoreCase = true) ||
                item.seriesName.contains(term, ignoreCase = true) ||
                item.mediaItem.title.contains(term, ignoreCase = true) ||
                item.mediaItem.folderName.contains(term, ignoreCase = true) ||
                item.genres.contains(term, ignoreCase = true) ||
                item.certification.contains(term, ignoreCase = true) ||
                item.qualityBadge.equals(term, ignoreCase = true) ||
                (yearStr.isNotEmpty() && yearStr.contains(term)) ||
                audioKeywords.any { it.contains(term, ignoreCase = true) } ||
                subKeywords.any { it.contains(term, ignoreCase = true) }
        }
    }
}
