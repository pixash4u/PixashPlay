package com.example.data.model

import androidx.compose.runtime.Immutable

enum class SongsChip(val label: String) {
    HOME("Home"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    GENRES("Genres"),
    FOLDERS("Folders"),
    PLAYLISTS_MIXES("Playlists / Mixes")
}

enum class SongsHomeRowType(val title: String) {
    CONTINUE_LISTENING("Continue listening"),
    TOP_TRACKS("Your top tracks"),
    HEAVY_ROTATION("Heavy rotation this month"),
    RECENTLY_PLAYED("Recently played"),
    RECENTLY_ADDED("Recently added"),
    FORGOTTEN_FAVORITES("Forgotten favorites"),
    QUICK_PICKS("Quick picks"),
    AUTO_MIXES("Your mixes")
}

enum class SongCollectionKind {
    HOME_ROW,
    ALBUM,
    ARTIST,
    GENRE,
    DECADE,
    FOLDER,
    AUTO_MIX
}

@Immutable
data class AlbumCollection(
    val key: String,
    val name: String,
    val artist: String,
    val year: Int,
    val coverArtUri: String?,
    val songs: List<MediaItemModel>,
    val totalDurationMs: Long,
    val totalPlays: Int
)

@Immutable
data class ArtistCollection(
    val key: String,
    val name: String,
    val avatarArtUri: String?,
    val songCount: Int,
    val albumCount: Int,
    val topSongs: List<MediaItemModel>,
    val albums: List<AlbumCollection>,
    val allSongs: List<MediaItemModel>,
    val totalPlays: Int
)

@Immutable
data class GenreOrDecadeTile(
    val key: String,
    val title: String,
    val subtitle: String,
    val isDecade: Boolean,
    val paletteIndex: Int,
    val coverArtUris: List<String>,
    val songs: List<MediaItemModel>
)

@Immutable
data class SongsFolderCollection(
    val path: String,
    val name: String,
    val rawFolderName: String,
    val songs: List<MediaItemModel>,
    val mosaicArtUris: List<String>,
    val totalDurationMs: Long,
    val totalSizeBytes: Long
) {
    fun toFolderGroup(): FolderGroup = FolderGroup(
        name = name,
        path = path,
        itemCount = songs.size,
        totalDurationMs = totalDurationMs,
        sampleArtUri = mosaicArtUris.firstOrNull(),
        isVideoFolder = false,
        totalSizeBytes = totalSizeBytes,
        rawFolderName = rawFolderName
    )
}

@Immutable
data class AutoMixCollection(
    val id: String,
    val title: String,
    val subtitle: String,
    val categoryLabel: String,
    val coverArtUris: List<String>,
    val songs: List<MediaItemModel>,
    val paletteIndex: Int = 0
)

@Immutable
data class SongsHomeCardItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val coverArtUris: List<String>,
    val song: MediaItemModel? = null,
    val mix: AutoMixCollection? = null,
    val playCount: Int = 0,
    val badgeText: String? = null
)

@Immutable
data class SongsHomeRow(
    val type: SongsHomeRowType,
    val title: String,
    val subtitle: String? = null,
    val cards: List<SongsHomeCardItem>,
    val allSongs: List<MediaItemModel>,
    val isMixRow: Boolean = false
)

@Immutable
data class SongsCollectionDetail(
    val id: String,
    val kind: SongCollectionKind,
    val title: String,
    val subtitle: String,
    val coverArtUris: List<String>,
    val songs: List<MediaItemModel>,
    val totalDurationMs: Long,
    val year: Int = 0,
    val artistCollection: ArtistCollection? = null
)

@Immutable
data class SongsCollectionsData(
    val homeRows: List<SongsHomeRow> = emptyList(),
    val albums: List<AlbumCollection> = emptyList(),
    val artists: List<ArtistCollection> = emptyList(),
    val genres: List<GenreOrDecadeTile> = emptyList(),
    val decades: List<GenreOrDecadeTile> = emptyList(),
    val folderCollections: List<SongsFolderCollection> = emptyList(),
    val autoMixes: List<AutoMixCollection> = emptyList(),
    val playCountMap: Map<String, Int> = emptyMap()
)

fun shouldCountSongPlay(listenedMs: Long, durationMs: Long): Boolean {
    if (listenedMs <= 0L) return false
    if (listenedMs >= 30_000L) return true
    if (durationMs > 0L) {
        val halfThreshold = (durationMs / 2L).coerceAtLeast(1_000L)
        if (listenedMs >= halfThreshold) return true
    }
    return false
}

fun encodeSongsHomeRowOrder(order: List<SongsHomeRowType>): String {
    val sanitized = normalizeSongsHomeRowOrder(order)
    return sanitized.joinToString(",") { it.name }
}

fun decodeSongsHomeRowOrder(raw: String?): List<SongsHomeRowType> {
    if (raw.isNullOrBlank()) return SongsHomeRowType.entries
    val parsed = raw.split(",")
        .mapNotNull { token -> runCatching { SongsHomeRowType.valueOf(token.trim()) }.getOrNull() }
    return normalizeSongsHomeRowOrder(parsed)
}

fun normalizeSongsHomeRowOrder(order: List<SongsHomeRowType>): List<SongsHomeRowType> {
    val seen = LinkedHashSet<SongsHomeRowType>()
    order.forEach { seen.add(it) }
    SongsHomeRowType.entries.forEach { seen.add(it) }
    return seen.toList()
}

fun encodeHiddenSongsHomeRows(hidden: Set<SongsHomeRowType>): String =
    hidden.joinToString(",") { it.name }

fun decodeHiddenSongsHomeRows(raw: String?): Set<SongsHomeRowType> {
    if (raw.isNullOrBlank()) return emptySet()
    return raw.split(",")
        .mapNotNull { token -> runCatching { SongsHomeRowType.valueOf(token.trim()) }.getOrNull() }
        .toSet()
}
