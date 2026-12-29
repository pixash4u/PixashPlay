package com.example.ui.viewmodel

import com.example.data.local.FolderPreferencesEntity
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.SongPlayEventEntity
import com.example.data.local.SongPlayStatsEntity
import com.example.data.model.AlbumCollection
import com.example.data.model.ArtistCollection
import com.example.data.model.AutoMixCollection
import com.example.data.model.GenreOrDecadeTile
import com.example.data.model.MediaItemModel
import com.example.data.model.SongsCollectionsData
import com.example.data.model.SongsFolderCollection
import com.example.data.model.SongsHomeCardItem
import com.example.data.model.SongsHomeRow
import com.example.data.model.SongsHomeRowType
import com.example.data.model.normalizeSongsHomeRowOrder
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

object SongCollectionsBuilder {

    const val MIN_ROW_SONGS = 3
    const val MIN_MIX_SONGS = 3
    const val THIRTY_DAYS_MS = 30L * 24L * 3600L * 1000L
    const val SIXTY_DAYS_MS = 60L * 24L * 3600L * 1000L

    private val LATE_NIGHT_HOURS = setOf(22, 23, 0, 1, 2, 3, 4)

    private val LATE_NIGHT_KEYWORDS = listOf(
        "night", "midnight", "chill", "lofi", "lo-fi", "ambient",
        "sleep", "acoustic", "ballad", "moon", "dream", "jazz", "slow", "rain"
    )

    private val WORKOUT_KEYWORDS = listOf(
        "workout", "gym", "fitness", "cardio", "run", "running", "edm",
        "electronic", "dance", "techno", "house", "hip-hop", "hip hop",
        "rap", "trap", "rock", "metal", "punk", "power", "energy",
        "pump", "remix", "phonk", "drum & bass", "dnb"
    )

    fun build(
        songs: List<MediaItemModel>,
        stats: List<SongPlayStatsEntity>,
        events: List<SongPlayEventEntity>,
        audioPlaybackHistory: List<PlaybackHistoryEntity>,
        favoriteUris: Set<String>,
        continueListeningQueue: List<MediaItemModel>,
        folderPrefs: Map<String, FolderPreferencesEntity>,
        homeRowOrder: List<SongsHomeRowType>,
        hiddenHomeRows: Set<SongsHomeRowType>,
        topTracksMinPlays: Int,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        notInterestedUris: Set<String> = emptySet()
    ): SongsCollectionsData {
        if (songs.isEmpty()) {
            return SongsCollectionsData()
        }

        val songByUri = HashMap<String, MediaItemModel>(songs.size * 2)
        songs.forEach { songByUri[it.uri] = it }

        val statsMap = HashMap<String, SongPlayStatsEntity>(stats.size * 2)
        stats.forEach { statsMap[it.mediaUri] = it }

        val playCountMap = HashMap<String, Int>(stats.size * 2)
        stats.forEach { playCountMap[it.mediaUri] = it.playCount }

        val suggestedSongs = if (notInterestedUris.isEmpty()) {
            songs
        } else {
            songs.filterNot { it.uri in notInterestedUris }
        }
        val suggestedByUri = if (notInterestedUris.isEmpty()) {
            songByUri
        } else {
            songByUri.filterKeys { it !in notInterestedUris }
        }

        val albums = buildAlbums(songs, statsMap)
        val artists = buildArtists(songs, albums, statsMap)
        val genres = buildGenres(songs)
        val decades = buildDecades(songs)
        val folderCollections = buildFolders(songs, folderPrefs)
        val mixArtists = if (notInterestedUris.isEmpty()) artists else buildArtists(suggestedSongs, buildAlbums(suggestedSongs, statsMap), statsMap)
        val mixGenres = if (notInterestedUris.isEmpty()) genres else buildGenres(suggestedSongs)
        val mixDecades = if (notInterestedUris.isEmpty()) decades else buildDecades(suggestedSongs)
        val autoMixes = buildAutoMixes(
            songs = suggestedSongs,
            artists = mixArtists,
            genres = mixGenres,
            decades = mixDecades,
            events = events,
            statsMap = statsMap,
            timeZone = timeZone
        )

        val rowsByType = HashMap<SongsHomeRowType, SongsHomeRow>()

        // 1. Continue listening (from last active / saved queue)
        val validContinueQueue = continueListeningQueue
            .mapNotNull { queued -> songByUri[queued.uri] ?: queued.takeIf { !it.isVideo } }
            .distinctBy { it.uri }
        if (validContinueQueue.isNotEmpty()) {
            val cards = validContinueQueue.take(15).mapIndexed { idx, song ->
                val plays = playCountMap[song.uri] ?: 0
                SongsHomeCardItem(
                    id = "cont_${song.uri}",
                    title = song.title,
                    subtitle = song.artist,
                    coverArtUris = listOfNotNull(song.albumArtUri),
                    song = song,
                    playCount = plays,
                    badgeText = if (idx == 0) "Resume" else null
                )
            }
            rowsByType[SongsHomeRowType.CONTINUE_LISTENING] = SongsHomeRow(
                type = SongsHomeRowType.CONTINUE_LISTENING,
                title = SongsHomeRowType.CONTINUE_LISTENING.title,
                subtitle = "${validContinueQueue.size} in queue",
                cards = cards,
                allSongs = validContinueQueue
            )
        }

        // 2. Your top tracks
        val safeMinPlays = topTracksMinPlays.coerceAtLeast(1)
        val topTracks = suggestedSongs
            .mapNotNull { song ->
                val st = statsMap[song.uri] ?: return@mapNotNull null
                if (st.playCount >= safeMinPlays) song to st else null
            }
            .sortedWith(
                compareByDescending<Pair<MediaItemModel, SongPlayStatsEntity>> { it.second.playCount }
                    .thenByDescending { it.second.totalListeningTimeMs }
                    .thenByDescending { it.second.lastPlayedAt }
            )
        if (topTracks.size >= MIN_ROW_SONGS) {
            val songList = topTracks.map { it.first }
            val cards = topTracks.take(20).map { (song, st) ->
                SongsHomeCardItem(
                    id = "top_${song.uri}",
                    title = song.title,
                    subtitle = "${st.playCount} ${if (st.playCount == 1) "play" else "plays"} • ${song.artist}",
                    coverArtUris = listOfNotNull(song.albumArtUri),
                    song = song,
                    playCount = st.playCount,
                    badgeText = "${st.playCount}x"
                )
            }
            rowsByType[SongsHomeRowType.TOP_TRACKS] = SongsHomeRow(
                type = SongsHomeRowType.TOP_TRACKS,
                title = SongsHomeRowType.TOP_TRACKS.title,
                subtitle = "$safeMinPlays+ plays",
                cards = cards,
                allSongs = songList
            )
        }

        // 3. Heavy rotation this month (last 30 days)
        val monthCutoff = nowMs - THIRTY_DAYS_MS
        val monthlyCounts = HashMap<String, Int>()
        val monthlyLastPlayed = HashMap<String, Long>()
        events.forEach { ev ->
            if (ev.playedAt >= monthCutoff && ev.mediaUri in suggestedByUri) {
                monthlyCounts[ev.mediaUri] = (monthlyCounts[ev.mediaUri] ?: 0) + 1
                val prev = monthlyLastPlayed[ev.mediaUri] ?: 0L
                if (ev.playedAt > prev) monthlyLastPlayed[ev.mediaUri] = ev.playedAt
            }
        }
        val heavyRotation = monthlyCounts.entries
            .mapNotNull { (uri, count) ->
                suggestedByUri[uri]?.let { song -> Triple(song, count, monthlyLastPlayed[uri] ?: 0L) }
            }
            .sortedWith(
                compareByDescending<Triple<MediaItemModel, Int, Long>> { it.second }
                    .thenByDescending { it.third }
            )
        if (heavyRotation.size >= MIN_ROW_SONGS) {
            val songList = heavyRotation.map { it.first }
            val cards = heavyRotation.take(20).map { (song, monthCount, _) ->
                SongsHomeCardItem(
                    id = "heavy_${song.uri}",
                    title = song.title,
                    subtitle = "$monthCount ${if (monthCount == 1) "play" else "plays"} this month",
                    coverArtUris = listOfNotNull(song.albumArtUri),
                    song = song,
                    playCount = monthCount,
                    badgeText = "${monthCount}x"
                )
            }
            rowsByType[SongsHomeRowType.HEAVY_ROTATION] = SongsHomeRow(
                type = SongsHomeRowType.HEAVY_ROTATION,
                title = SongsHomeRowType.HEAVY_ROTATION.title,
                subtitle = "Last 30 days",
                cards = cards,
                allSongs = songList
            )
        }

        // 4. Recently played
        val lastPlayedByUri = HashMap<String, Long>()
        stats.forEach { st ->
            if (st.lastPlayedAt > 0L && st.mediaUri in suggestedByUri) {
                lastPlayedByUri[st.mediaUri] = maxOf(lastPlayedByUri[st.mediaUri] ?: 0L, st.lastPlayedAt)
            }
        }
        audioPlaybackHistory.forEach { hist ->
            if (!hist.isVideo && hist.lastPlayedAt > 0L && hist.mediaUri in suggestedByUri) {
                lastPlayedByUri[hist.mediaUri] = maxOf(lastPlayedByUri[hist.mediaUri] ?: 0L, hist.lastPlayedAt)
            }
        }
        val recentlyPlayed = lastPlayedByUri.entries
            .sortedByDescending { it.value }
            .mapNotNull { suggestedByUri[it.key] }
        if (recentlyPlayed.size >= MIN_ROW_SONGS) {
            val cards = recentlyPlayed.take(20).map { song ->
                SongsHomeCardItem(
                    id = "recent_play_${song.uri}",
                    title = song.title,
                    subtitle = song.artist,
                    coverArtUris = listOfNotNull(song.albumArtUri),
                    song = song,
                    playCount = playCountMap[song.uri] ?: 0
                )
            }
            rowsByType[SongsHomeRowType.RECENTLY_PLAYED] = SongsHomeRow(
                type = SongsHomeRowType.RECENTLY_PLAYED,
                title = SongsHomeRowType.RECENTLY_PLAYED.title,
                cards = cards,
                allSongs = recentlyPlayed.take(40)
            )
        }

        // 5. Recently added
        val recentlyAdded = suggestedSongs
            .sortedWith(
                compareByDescending<MediaItemModel> {
                    val statAdded = statsMap[it.uri]?.firstAddedAt ?: 0L
                    val mediaAdded = it.dateAddedSec * 1000L
                    maxOf(mediaAdded, statAdded)
                }.thenByDescending { it.id }
            )
            .take(30)
        if (recentlyAdded.size >= MIN_ROW_SONGS) {
            val cards = recentlyAdded.take(20).map { song ->
                SongsHomeCardItem(
                    id = "recent_add_${song.uri}",
                    title = song.title,
                    subtitle = song.artist,
                    coverArtUris = listOfNotNull(song.albumArtUri),
                    song = song,
                    playCount = playCountMap[song.uri] ?: 0
                )
            }
            rowsByType[SongsHomeRowType.RECENTLY_ADDED] = SongsHomeRow(
                type = SongsHomeRowType.RECENTLY_ADDED,
                title = SongsHomeRowType.RECENTLY_ADDED.title,
                cards = cards,
                allSongs = recentlyAdded
            )
        }

        // 6. Forgotten favorites (played often long ago, not in last 60 days)
        val sixtyDaysCutoff = nowMs - SIXTY_DAYS_MS
        val forgottenMinPlays = maxOf(2, safeMinPlays)
        val forgottenFavorites = suggestedSongs
            .mapNotNull { song ->
                val st = statsMap[song.uri] ?: return@mapNotNull null
                if (st.playCount >= forgottenMinPlays && st.lastPlayedAt in 1L until sixtyDaysCutoff) {
                    song to st
                } else null
            }
            .sortedWith(
                compareByDescending<Pair<MediaItemModel, SongPlayStatsEntity>> { it.second.playCount }
                    .thenBy { it.second.lastPlayedAt }
            )
        if (forgottenFavorites.size >= MIN_ROW_SONGS) {
            val songList = forgottenFavorites.map { it.first }
            val cards = forgottenFavorites.take(20).map { (song, st) ->
                SongsHomeCardItem(
                    id = "forgotten_${song.uri}",
                    title = song.title,
                    subtitle = "${st.playCount} plays • ${song.artist}",
                    coverArtUris = listOfNotNull(song.albumArtUri),
                    song = song,
                    playCount = st.playCount,
                    badgeText = "${st.playCount}x"
                )
            }
            rowsByType[SongsHomeRowType.FORGOTTEN_FAVORITES] = SongsHomeRow(
                type = SongsHomeRowType.FORGOTTEN_FAVORITES,
                title = SongsHomeRowType.FORGOTTEN_FAVORITES.title,
                subtitle = "Not played in 60+ days",
                cards = cards,
                allSongs = songList
            )
        }

        // 7. Quick picks (mix from favorites and often played)
        val quickPicks = buildQuickPicks(suggestedSongs, statsMap, favoriteUris)
        if (quickPicks.size >= MIN_ROW_SONGS) {
            val cards = quickPicks.take(20).map { song ->
                val isFav = song.uri in favoriteUris
                val plays = playCountMap[song.uri] ?: 0
                SongsHomeCardItem(
                    id = "pick_${song.uri}",
                    title = song.title,
                    subtitle = song.artist,
                    coverArtUris = listOfNotNull(song.albumArtUri),
                    song = song,
                    playCount = plays,
                    badgeText = when {
                        isFav -> "Favorite"
                        plays >= safeMinPlays -> "${plays}x"
                        else -> null
                    }
                )
            }
            rowsByType[SongsHomeRowType.QUICK_PICKS] = SongsHomeRow(
                type = SongsHomeRowType.QUICK_PICKS,
                title = SongsHomeRowType.QUICK_PICKS.title,
                subtitle = "Favorites & often played",
                cards = cards,
                allSongs = quickPicks
            )
        }

        // 8. Automatic mixes
        if (autoMixes.isNotEmpty()) {
            val cards = autoMixes.map { mix ->
                SongsHomeCardItem(
                    id = "mix_${mix.id}",
                    title = mix.title,
                    subtitle = mix.subtitle,
                    coverArtUris = mix.coverArtUris,
                    mix = mix,
                    badgeText = mix.categoryLabel
                )
            }
            rowsByType[SongsHomeRowType.AUTO_MIXES] = SongsHomeRow(
                type = SongsHomeRowType.AUTO_MIXES,
                title = SongsHomeRowType.AUTO_MIXES.title,
                subtitle = "${autoMixes.size} automatic mixes",
                cards = cards,
                allSongs = autoMixes.flatMap { it.songs }.distinctBy { it.uri },
                isMixRow = true
            )
        }

        val orderedRows = normalizeSongsHomeRowOrder(homeRowOrder)
            .filterNot { it in hiddenHomeRows }
            .mapNotNull { rowsByType[it] }

        return SongsCollectionsData(
            homeRows = orderedRows,
            albums = albums,
            artists = artists,
            genres = genres,
            decades = decades,
            folderCollections = folderCollections,
            autoMixes = autoMixes,
            playCountMap = playCountMap
        )
    }

    private fun buildQuickPicks(
        songs: List<MediaItemModel>,
        statsMap: Map<String, SongPlayStatsEntity>,
        favoriteUris: Set<String>
    ): List<MediaItemModel> {
        val favSongs = songs.filter { it.uri in favoriteUris }
        val oftenPlayed = songs
            .filter { (statsMap[it.uri]?.playCount ?: 0) > 0 }
            .sortedByDescending { statsMap[it.uri]?.playCount ?: 0 }

        val seedArtists = (favSongs + oftenPlayed.take(10))
            .map { it.artist.trim().lowercase() }
            .filter { it.isNotBlank() && it != "unknown artist" }
            .toSet()
        val related = songs.filter {
            it.uri !in favoriteUris &&
                (statsMap[it.uri]?.playCount ?: 0) == 0 &&
                it.artist.trim().lowercase() in seedArtists
        }

        val result = ArrayList<MediaItemModel>(25)
        val seen = HashSet<String>()
        var fIdx = 0
        var pIdx = 0
        var rIdx = 0
        while (result.size < 25 && (fIdx < favSongs.size || pIdx < oftenPlayed.size || rIdx < related.size)) {
            if (fIdx < favSongs.size) {
                val s = favSongs[fIdx++]
                if (seen.add(s.uri)) result.add(s)
            }
            if (result.size < 25 && pIdx < oftenPlayed.size) {
                val s = oftenPlayed[pIdx++]
                if (seen.add(s.uri)) result.add(s)
            }
            if (result.size < 25 && rIdx < related.size) {
                val s = related[rIdx++]
                if (seen.add(s.uri)) result.add(s)
            }
        }
        return result
    }

    fun buildAlbums(
        songs: List<MediaItemModel>,
        statsMap: Map<String, SongPlayStatsEntity>
    ): List<AlbumCollection> {
        val grouped = songs.groupBy { song ->
            val cleanAlbum = song.album.trim().ifBlank { "Single" }
            if (cleanAlbum.equals("Single", ignoreCase = true) ||
                cleanAlbum.equals("Unknown Album", ignoreCase = true)
            ) {
                "single|${cleanAlbum.lowercase()}|${song.artist.trim().lowercase()}"
            } else {
                "album|${cleanAlbum.lowercase()}"
            }
        }
        return grouped.map { (key, items) ->
            val sortedSongs = sortAlbumTracks(items)
            val first = sortedSongs.first()
            val albumName = first.album.trim().ifBlank { "Single" }
            val distinctArtists = sortedSongs.map { it.artist.trim() }.filter { it.isNotBlank() }.distinct()
            val albumArtist = when {
                distinctArtists.isEmpty() -> "Unknown Artist"
                distinctArtists.size == 1 -> distinctArtists.first()
                distinctArtists.size >= 3 -> "Various Artists"
                else -> distinctArtists.first()
            }
            val year = sortedSongs.map { it.year }.filter { it in 1900..2099 }
                .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 0
            val coverArtUri = sortedSongs.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri
            val totalPlays = sortedSongs.sumOf { statsMap[it.uri]?.playCount ?: 0 }
            AlbumCollection(
                key = key,
                name = albumName,
                artist = albumArtist,
                year = year,
                coverArtUri = coverArtUri,
                songs = sortedSongs,
                totalDurationMs = sortedSongs.sumOf { it.durationMs.coerceAtLeast(0L) },
                totalPlays = totalPlays
            )
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    fun sortAlbumTracks(tracks: List<MediaItemModel>): List<MediaItemModel> {
        return tracks.sortedWith(
            compareBy<MediaItemModel> { resolveTrackSortKey(it) }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        )
    }

    private fun resolveTrackSortKey(song: MediaItemModel): Int {
        if (song.trackNumber > 0) {
            return song.trackNumber
        }
        val namePrefix = Regex("""^(\d{1,3})[\s.\-_]+""").find(song.displayName.ifBlank { song.title })
        val parsed = namePrefix?.groupValues?.getOrNull(1)?.toIntOrNull()
        return parsed ?: Int.MAX_VALUE
    }

    private fun buildArtists(
        songs: List<MediaItemModel>,
        albums: List<AlbumCollection>,
        statsMap: Map<String, SongPlayStatsEntity>
    ): List<ArtistCollection> {
        val groupedSongs = songs.groupBy { it.artist.trim().ifBlank { "Unknown Artist" }.lowercase() }
        return groupedSongs.map { (key, artistSongs) ->
            val displayArtist = artistSongs
                .groupingBy { it.artist.trim().ifBlank { "Unknown Artist" } }
                .eachCount()
                .maxByOrNull { it.value }?.key ?: "Unknown Artist"

            val songUriSet = artistSongs.mapTo(HashSet()) { it.uri }
            val artistAlbums = albums
                .filter { alb -> alb.songs.any { it.uri in songUriSet } }
                .sortedWith(compareByDescending<AlbumCollection> { it.totalPlays }.thenByDescending { it.year }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })

            // Artist avatar = artwork of their most played album (fallback to any album cover or song cover)
            val avatarUri = artistAlbums
                .firstOrNull { !it.coverArtUri.isNullOrBlank() }?.coverArtUri
                ?: artistSongs.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri

            val topSongs = artistSongs
                .sortedWith(
                    compareByDescending<MediaItemModel> { statsMap[it.uri]?.playCount ?: 0 }
                        .thenByDescending { statsMap[it.uri]?.lastPlayedAt ?: 0L }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                )
                .take(5)

            val totalPlays = artistSongs.sumOf { statsMap[it.uri]?.playCount ?: 0 }
            ArtistCollection(
                key = key,
                name = displayArtist,
                avatarArtUri = avatarUri,
                songCount = artistSongs.size,
                albumCount = artistAlbums.size,
                topSongs = topSongs,
                albums = artistAlbums,
                allSongs = sortAlbumTracks(artistSongs),
                totalPlays = totalPlays
            )
        }.sortedWith(
            compareByDescending<ArtistCollection> { it.name != "Unknown Artist" }
                .thenByDescending { it.totalPlays }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        )
    }

    private fun buildGenres(songs: List<MediaItemModel>): List<GenreOrDecadeTile> {
        return songs
            .filter { it.genre.isNotBlank() && !it.genre.equals("<unknown>", ignoreCase = true) }
            .groupBy { it.genre.trim().lowercase() }
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, List<MediaItemModel>>> { it.value.size }.thenBy { it.key })
            .mapIndexed { idx, (key, items) ->
                val title = items.first().genre.trim()
                val covers = items.mapNotNull { it.albumArtUri }.distinct().take(4)
                GenreOrDecadeTile(
                    key = "genre_$key",
                    title = title,
                    subtitle = "${items.size} ${if (items.size == 1) "song" else "songs"}",
                    isDecade = false,
                    paletteIndex = abs(key.hashCode() + idx),
                    coverArtUris = covers,
                    songs = items
                )
            }
    }

    private fun buildDecades(songs: List<MediaItemModel>): List<GenreOrDecadeTile> {
        return songs
            .filter { it.year in 1900..2099 }
            .groupBy { (it.year / 10) * 10 }
            .entries
            .sortedByDescending { it.key }
            .map { (decade, items) ->
                val title = "${decade}s"
                val covers = items.mapNotNull { it.albumArtUri }.distinct().take(4)
                GenreOrDecadeTile(
                    key = "decade_$decade",
                    title = title,
                    subtitle = "${items.size} ${if (items.size == 1) "song" else "songs"}",
                    isDecade = true,
                    paletteIndex = abs(decade),
                    coverArtUris = covers,
                    songs = items.sortedByDescending { it.year }
                )
            }
    }

    private fun buildFolders(
        songs: List<MediaItemModel>,
        folderPrefs: Map<String, FolderPreferencesEntity>
    ): List<SongsFolderCollection> {
        return songs.groupBy { it.folderPath }
            .map { (path, groupItems) ->
                val first = groupItems.first()
                val customName = folderPrefs[path]?.customDisplayName?.takeIf { it.isNotBlank() }
                val mosaicUris = groupItems.mapNotNull { it.albumArtUri }.distinct().take(4)
                SongsFolderCollection(
                    path = path,
                    name = customName ?: first.folderName,
                    rawFolderName = first.folderName,
                    songs = groupItems,
                    mosaicArtUris = mosaicUris,
                    totalDurationMs = groupItems.sumOf { it.durationMs.coerceAtLeast(0L) },
                    totalSizeBytes = groupItems.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    private fun buildAutoMixes(
        songs: List<MediaItemModel>,
        artists: List<ArtistCollection>,
        genres: List<GenreOrDecadeTile>,
        decades: List<GenreOrDecadeTile>,
        events: List<SongPlayEventEntity>,
        statsMap: Map<String, SongPlayStatsEntity>,
        timeZone: TimeZone
    ): List<AutoMixCollection> {
        val mixes = ArrayList<AutoMixCollection>()
        val songByUri = songs.associateBy { it.uri }

        // Artist mixes (one per top artist with >= MIN_MIX_SONGS)
        artists
            .filter { it.name != "Unknown Artist" && it.allSongs.size >= MIN_MIX_SONGS }
            .take(5)
            .forEachIndexed { idx, artist ->
                val ranked = artist.allSongs.sortedByDescending { statsMap[it.uri]?.playCount ?: 0 }
                val covers = ranked.mapNotNull { it.albumArtUri }.distinct().take(4)
                mixes.add(
                    AutoMixCollection(
                        id = "mix_artist_${artist.key}",
                        title = "${artist.name} Mix",
                        subtitle = "${ranked.size} songs • Top artist",
                        categoryLabel = "Artist Mix",
                        coverArtUris = covers,
                        songs = ranked,
                        paletteIndex = idx
                    )
                )
            }

        // Genre mixes (per genre with >= MIN_MIX_SONGS)
        genres
            .filter { it.songs.size >= MIN_MIX_SONGS }
            .take(5)
            .forEach { genreTile ->
                val ranked = genreTile.songs.sortedByDescending { statsMap[it.uri]?.playCount ?: 0 }
                mixes.add(
                    AutoMixCollection(
                        id = "mix_${genreTile.key}",
                        title = "${genreTile.title} Mix",
                        subtitle = "${ranked.size} songs • Genre",
                        categoryLabel = "Genre Mix",
                        coverArtUris = genreTile.coverArtUris,
                        songs = ranked,
                        paletteIndex = genreTile.paletteIndex
                    )
                )
            }

        // Decade mixes (per decade with >= MIN_MIX_SONGS)
        decades
            .filter { it.songs.size >= MIN_MIX_SONGS }
            .take(4)
            .forEach { decadeTile ->
                val ranked = decadeTile.songs.sortedByDescending { statsMap[it.uri]?.playCount ?: 0 }
                mixes.add(
                    AutoMixCollection(
                        id = "mix_${decadeTile.key}",
                        title = "${decadeTile.title} Mix",
                        subtitle = "${ranked.size} songs • Decade",
                        categoryLabel = "Decade Mix",
                        coverArtUris = decadeTile.coverArtUris,
                        songs = ranked,
                        paletteIndex = decadeTile.paletteIndex
                    )
                )
            }

        // Late night mix (only if night play events or late-night metadata match)
        val nightPlayCounts = HashMap<String, Int>()
        val cal = Calendar.getInstance(timeZone)
        events.forEach { ev ->
            cal.timeInMillis = ev.playedAt
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            if (hour in LATE_NIGHT_HOURS && ev.mediaUri in songByUri) {
                nightPlayCounts[ev.mediaUri] = (nightPlayCounts[ev.mediaUri] ?: 0) + 1
            }
        }
        val lateNightSongs = songs.filter { song ->
            (nightPlayCounts[song.uri] ?: 0) > 0 || matchesAnyKeyword(song, LATE_NIGHT_KEYWORDS)
        }.sortedWith(
            compareByDescending<MediaItemModel> { nightPlayCounts[it.uri] ?: 0 }
                .thenByDescending { statsMap[it.uri]?.playCount ?: 0 }
        )
        if (lateNightSongs.size >= MIN_MIX_SONGS) {
            val covers = lateNightSongs.mapNotNull { it.albumArtUri }.distinct().take(4)
            mixes.add(
                AutoMixCollection(
                    id = "mix_late_night",
                    title = "Late night mix",
                    subtitle = "${lateNightSongs.size} songs • Night vibes",
                    categoryLabel = "Mood Mix",
                    coverArtUris = covers,
                    songs = lateNightSongs,
                    paletteIndex = 2
                )
            )
        }

        // Workout mix (only if metadata supports it)
        val workoutSongs = songs.filter { song ->
            matchesAnyKeyword(song, WORKOUT_KEYWORDS)
        }.sortedByDescending { statsMap[it.uri]?.playCount ?: 0 }
        if (workoutSongs.size >= MIN_MIX_SONGS) {
            val covers = workoutSongs.mapNotNull { it.albumArtUri }.distinct().take(4)
            mixes.add(
                AutoMixCollection(
                    id = "mix_workout",
                    title = "Workout mix",
                    subtitle = "${workoutSongs.size} songs • High energy",
                    categoryLabel = "Activity Mix",
                    coverArtUris = covers,
                    songs = workoutSongs,
                    paletteIndex = 4
                )
            )
        }

        return mixes
    }

    private fun matchesAnyKeyword(song: MediaItemModel, keywords: List<String>): Boolean {
        val haystack = "${song.genre} ${song.title} ${song.album}".lowercase()
        return keywords.any { kw -> haystack.contains(kw) }
    }
}
