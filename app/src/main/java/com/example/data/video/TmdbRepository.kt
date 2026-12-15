package com.example.data.video

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.example.data.local.PixashDao
import com.example.data.local.TmdbCacheEntity
import com.example.data.local.VideoMetadataEntity
import com.example.data.model.MediaItemModel
import com.example.data.model.ParsedVideoFilename
import com.example.data.model.TmdbDetailsResult
import com.example.data.model.TmdbSearchResult
import com.example.data.model.VideoClassification
import com.example.playback.PlaybackContentionGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

interface TmdbHttpClient {
    suspend fun getJson(url: String, bearerToken: String?): Pair<Int, String?>
    suspend fun downloadToFile(url: String, destFile: File): Boolean
}

class DefaultTmdbHttpClient : TmdbHttpClient {
    override suspend fun getJson(url: String, bearerToken: String?): Pair<Int, String?> =
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/json")
                    if (!bearerToken.isNullOrBlank()) {
                        setRequestProperty("Authorization", "Bearer $bearerToken")
                    }
                }
                val code = conn.responseCode
                val body = if (code in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    null
                }
                code to body
            } catch (_: Throwable) {
                0 to null
            } finally {
                runCatching { conn?.disconnect() }
            }
        }

    override suspend fun downloadToFile(url: String, destFile: File): Boolean =
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                }
                if (conn.responseCode !in 200..299) return@withContext false
                val tmp = File(destFile.parentFile, "${destFile.name}.part")
                conn.inputStream.use { input ->
                    FileOutputStream(tmp).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                if (tmp.length() <= 64L) {
                    tmp.delete()
                    return@withContext false
                }
                if (destFile.exists()) destFile.delete()
                tmp.renameTo(destFile)
            } catch (_: Throwable) {
                false
            } finally {
                runCatching { conn?.disconnect() }
            }
        }
}

class TmdbRepository(
    private val context: Context,
    private val dao: PixashDao,
    private val httpClient: TmdbHttpClient = DefaultTmdbHttpClient()
) {
    private val imageDir: File by lazy {
        File(context.cacheDir, "tmdb_images").apply { if (!exists()) mkdirs() }
    }

    private val rateMutex = Mutex()
    private val syncMutex = Mutex()
    private var lastRequestAtMs = 0L

    fun isNetworkAllowed(wifiOnly: Boolean): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        return if (wifiOnly) {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } else {
            true
        }
    }

    suspend fun syncMissingPostersAndMetadata(
        videos: List<MediaItemModel>,
        apiKey: String,
        fetchEnabled: Boolean,
        wifiOnly: Boolean
    ) {
        val cleanKey = apiKey.trim()
        if (!fetchEnabled || cleanKey.isBlank() || videos.isEmpty()) return
        if (!isNetworkAllowed(wifiOnly)) return
        if (PlaybackContentionGuard.isVideoPlaybackActive) return

        syncMutex.withLock {
            val existingMetaMap = withContext(Dispatchers.IO) {
                dao.getAllVideoMetadataSnapshot().associateBy { it.mediaUri }
            }
            val now = System.currentTimeMillis()
            val retryIntervalMs = 7L * 24L * 3600L * 1000L

            // Group so multiple episodes of one series share a single TMDB lookup
            data class SyncCandidate(
                val item: MediaItemModel,
                val parsed: ParsedVideoFilename,
                val existing: VideoMetadataEntity?,
                val cacheKey: String,
                val preferredType: String
            )

            val groupedByCacheKey = linkedMapOf<String, MutableList<SyncCandidate>>()
            for (item in videos) {
                val existing = existingMetaMap[item.uri]
                if (existing?.dontFetchTmdb == true) continue
                if (existing != null && existing.tmdbId > 0L && !existing.tmdbCacheKey.isNullOrBlank()) {
                    // Already matched; only check if cached images missing on disk
                    val cached = withContext(Dispatchers.IO) { dao.getTmdbCache(existing.tmdbCacheKey) }
                    if (cached != null && !cached.noMatch) {
                        val posterMissing = !cached.posterRemotePath.isNullOrBlank() &&
                            (cached.posterLocalPath.isNullOrBlank() || !File(cached.posterLocalPath.removePrefix("file://")).exists())
                        if (!posterMissing) continue
                    }
                }
                if (existing?.tmdbNoMatch == true && (now - existing.tmdbLastAttemptAt) < retryIntervalMs) {
                    continue
                }

                val parsed = VideoFilenameClassifier.parseFilename(item.displayName.ifBlank { item.title }, item.year)
                val queryTitle = (existing?.manualSeriesName?.takeIf { it.isNotBlank() } ?: parsed.seriesName ?: parsed.cleanedTitle)
                if (queryTitle.length < 2) continue

                val manualClass = existing?.manualClassification?.let { runCatching { VideoClassification.valueOf(it) }.getOrNull() }
                if (manualClass == VideoClassification.OTHER) continue

                val preferTv = manualClass == VideoClassification.SERIES_EPISODE ||
                    manualClass == VideoClassification.COMBINED_SERIES ||
                    parsed.hasEpisodePattern ||
                    !existing?.manualSeriesName.isNullOrBlank()
                val preferredType = if (preferTv) "tv" else "movie"
                val cacheKey = buildCacheKey(preferredType, queryTitle, parsed.year)

                groupedByCacheKey.getOrPut(cacheKey) { mutableListOf() }.add(
                    SyncCandidate(
                        item = item,
                        parsed = parsed,
                        existing = existing,
                        cacheKey = cacheKey,
                        preferredType = preferredType
                    )
                )
            }

            for ((cacheKey, group) in groupedByCacheKey) {
                if (PlaybackContentionGuard.isVideoPlaybackActive) return
                if (!isNetworkAllowed(wifiOnly)) return

                val representative = group.first()
                var cached = withContext(Dispatchers.IO) { dao.getTmdbCache(cacheKey) }
                if (cached == null) {
                    val queryTitle = representative.existing?.manualSeriesName?.takeIf { it.isNotBlank() }
                        ?: representative.parsed.seriesName
                        ?: representative.parsed.cleanedTitle
                    val year = representative.parsed.year

                    val searchResults = searchTmdb(
                        query = queryTitle,
                        year = year,
                        preferredType = representative.preferredType,
                        apiKey = cleanKey
                    )
                    val best = pickBestMatch(queryTitle, year, searchResults)
                    if (best == null) {
                        // Also try opposite type if not forced by episode pattern
                        val altType = if (representative.preferredType == "movie") "tv" else "movie"
                        val altResults = if (!representative.parsed.hasEpisodePattern && representative.existing?.manualClassification == null) {
                            searchTmdb(query = queryTitle, year = year, preferredType = altType, apiKey = cleanKey)
                        } else emptyList()
                        val altBest = pickBestMatch(queryTitle, year, altResults)
                        cached = if (altBest != null) {
                            fetchAndCacheDetails(cacheKey, altBest, cleanKey)
                        } else {
                            TmdbCacheEntity(
                                cacheKey = cacheKey,
                                mediaType = representative.preferredType,
                                title = queryTitle,
                                year = year,
                                noMatch = true,
                                fetchedAt = now
                            ).also { withContext(Dispatchers.IO) { dao.upsertTmdbCache(it) } }
                        }
                    } else {
                        cached = fetchAndCacheDetails(cacheKey, best, cleanKey)
                    }
                } else if (!cached.noMatch) {
                    cached = ensureCachedImagesDownloaded(cached)
                }

                // Apply result to all items sharing this cache key (all episodes of same show!)
                val updates = group.map { candidate ->
                    val base = candidate.existing ?: VideoMetadataEntity(
                        mediaUri = candidate.item.uri,
                        cleanedTitle = candidate.parsed.cleanedTitle,
                        extractedYear = candidate.parsed.year,
                        parsedSeriesName = candidate.parsed.seriesName,
                        parsedSeason = candidate.parsed.season,
                        parsedEpisode = candidate.parsed.episode
                    )
                    if (cached.noMatch) {
                        base.copy(
                            tmdbCacheKey = cacheKey,
                            tmdbNoMatch = true,
                            tmdbLastAttemptAt = now,
                            updatedAt = now
                        )
                    } else {
                        base.copy(
                            tmdbCacheKey = cacheKey,
                            tmdbId = cached.tmdbId,
                            tmdbMediaType = cached.mediaType,
                            tmdbNoMatch = false,
                            tmdbLastAttemptAt = now,
                            updatedAt = now
                        )
                    }
                }
                withContext(Dispatchers.IO) {
                    dao.upsertVideoMetadataList(updates)
                }
            }
        }
    }

    suspend fun searchInteractive(
        query: String,
        mediaType: String,
        apiKey: String
    ): List<TmdbSearchResult> {
        val cleanKey = apiKey.trim()
        val cleanQuery = query.trim()
        if (cleanKey.isBlank() || cleanQuery.isBlank()) return emptyList()
        return searchTmdb(cleanQuery, year = 0, preferredType = mediaType, apiKey = cleanKey)
    }

    suspend fun applyManualMatch(
        targetItems: List<MediaItemModel>,
        chosen: TmdbSearchResult,
        apiKey: String
    ): TmdbCacheEntity? {
        val cleanKey = apiKey.trim()
        val cacheKey = "${chosen.mediaType}|id|${chosen.tmdbId}"
        val details = if (cleanKey.isNotBlank()) {
            fetchAndCacheDetails(cacheKey, chosen, cleanKey)
        } else {
            TmdbCacheEntity(
                cacheKey = cacheKey,
                tmdbId = chosen.tmdbId,
                mediaType = chosen.mediaType,
                title = chosen.title,
                year = chosen.year,
                overview = chosen.overview,
                voteAverage = chosen.voteAverage,
                posterRemotePath = chosen.posterRemotePath,
                backdropRemotePath = chosen.backdropRemotePath,
                noMatch = false,
                fetchedAt = System.currentTimeMillis()
            ).also { withContext(Dispatchers.IO) { dao.upsertTmdbCache(it) } }
        }
        val now = System.currentTimeMillis()
        val updates = targetItems.map { item ->
            val existing = withContext(Dispatchers.IO) { dao.getVideoMetadata(item.uri) }
            val parsed = VideoFilenameClassifier.parseFilename(item.displayName.ifBlank { item.title }, item.year)
            (existing ?: VideoMetadataEntity(
                mediaUri = item.uri,
                cleanedTitle = parsed.cleanedTitle,
                extractedYear = parsed.year,
                parsedSeriesName = parsed.seriesName,
                parsedSeason = parsed.season,
                parsedEpisode = parsed.episode
            )).copy(
                tmdbCacheKey = cacheKey,
                tmdbId = details.tmdbId,
                tmdbMediaType = details.mediaType,
                tmdbNoMatch = false,
                dontFetchTmdb = false,
                tmdbLastAttemptAt = now,
                updatedAt = now
            )
        }
        withContext(Dispatchers.IO) {
            dao.upsertVideoMetadataList(updates)
        }
        return details
    }

    private suspend fun fetchAndCacheDetails(
        cacheKey: String,
        result: TmdbSearchResult,
        apiKey: String
    ): TmdbCacheEntity {
        val details = fetchDetails(result.tmdbId, result.mediaType, apiKey)
        val title = details?.title?.ifBlank { result.title } ?: result.title
        val year = details?.year?.takeIf { it > 0 } ?: result.year
        val overview = details?.overview?.ifBlank { result.overview } ?: result.overview
        val genres = details?.genres.orEmpty()
        val vote = details?.voteAverage?.takeIf { it > 0f } ?: result.voteAverage
        val runtime = details?.runtimeMinutes ?: 0
        val posterRemote = details?.posterRemotePath ?: result.posterRemotePath
        val backdropRemote = details?.backdropRemotePath ?: result.backdropRemotePath
        val certification = details?.certification.orEmpty()

        val entity = ensureCachedImagesDownloaded(
            TmdbCacheEntity(
                cacheKey = cacheKey,
                tmdbId = result.tmdbId,
                mediaType = result.mediaType,
                title = title,
                year = year,
                overview = overview,
                genres = genres,
                voteAverage = vote,
                runtimeMinutes = runtime,
                posterRemotePath = posterRemote,
                backdropRemotePath = backdropRemote,
                noMatch = false,
                certification = certification,
                fetchedAt = System.currentTimeMillis()
            )
        )
        withContext(Dispatchers.IO) {
            dao.upsertTmdbCache(entity)
        }
        return entity
    }

    private suspend fun ensureCachedImagesDownloaded(entity: TmdbCacheEntity): TmdbCacheEntity {
        var posterCardPath = entity.posterLocalPath
        var posterLargePath = entity.posterLargeLocalPath
        var backdropPath = entity.backdropLocalPath

        if (!entity.posterRemotePath.isNullOrBlank()) {
            val cardFile = File(imageDir, "poster_w342_${entity.mediaType}_${entity.tmdbId}.jpg")
            if (!cardFile.exists() || cardFile.length() <= 64L) {
                val ok = httpClient.downloadToFile("https://image.tmdb.org/t/p/w342${entity.posterRemotePath}", cardFile)
                if (ok) posterCardPath = Uri.fromFile(cardFile).toString()
            } else {
                posterCardPath = Uri.fromFile(cardFile).toString()
            }

            val largeFile = File(imageDir, "poster_w780_${entity.mediaType}_${entity.tmdbId}.jpg")
            if (!largeFile.exists() || largeFile.length() <= 64L) {
                val ok = httpClient.downloadToFile("https://image.tmdb.org/t/p/w780${entity.posterRemotePath}", largeFile)
                if (ok) posterLargePath = Uri.fromFile(largeFile).toString()
            } else {
                posterLargePath = Uri.fromFile(largeFile).toString()
            }
        }

        if (!entity.backdropRemotePath.isNullOrBlank()) {
            val bgFile = File(imageDir, "backdrop_w780_${entity.mediaType}_${entity.tmdbId}.jpg")
            if (!bgFile.exists() || bgFile.length() <= 64L) {
                val ok = httpClient.downloadToFile("https://image.tmdb.org/t/p/w780${entity.backdropRemotePath}", bgFile)
                if (ok) backdropPath = Uri.fromFile(bgFile).toString()
            } else {
                backdropPath = Uri.fromFile(bgFile).toString()
            }
        }

        enforceImageCacheBudget(maxBytes = 96L * 1024L * 1024L)
        return entity.copy(
            posterLocalPath = posterCardPath,
            posterLargeLocalPath = posterLargePath,
            backdropLocalPath = backdropPath
        )
    }

    private suspend fun searchTmdb(
        query: String,
        year: Int,
        preferredType: String,
        apiKey: String
    ): List<TmdbSearchResult> {
        val type = if (preferredType == "tv") "tv" else "movie"
        val encoded = URLEncoder.encode(query, "UTF-8")
        val yearParam = when {
            year <= 0 -> ""
            type == "movie" -> "&year=$year"
            else -> "&first_air_date_year=$year"
        }
        val useBearer = isBearerToken(apiKey)
        val authQuery = if (useBearer) "" else "&api_key=${URLEncoder.encode(apiKey, "UTF-8")}"
        val url = "https://api.themoviedb.org/3/search/$type?query=$encoded&include_adult=false$yearParam$authQuery"
        val body = performRateLimitedGet(url, if (useBearer) apiKey else null) ?: return emptyList()
        return parseSearchResults(body, type)
    }

    private suspend fun fetchDetails(
        tmdbId: Long,
        mediaType: String,
        apiKey: String
    ): TmdbDetailsResult? {
        val type = if (mediaType == "tv") "tv" else "movie"
        val useBearer = isBearerToken(apiKey)
        val append = if (type == "tv") "content_ratings" else "release_dates"
        val authQuery = if (useBearer) "" else "&api_key=${URLEncoder.encode(apiKey, "UTF-8")}"
        val url = "https://api.themoviedb.org/3/$type/$tmdbId?append_to_response=$append$authQuery"
        val body = performRateLimitedGet(url, if (useBearer) apiKey else null) ?: return null
        return parseDetailsResult(body, type)
    }

    private suspend fun performRateLimitedGet(url: String, bearerToken: String?): String? {
        var attempt = 0
        while (attempt < 3) {
            rateMutex.withLock {
                val now = System.currentTimeMillis()
                val wait = 320L - (now - lastRequestAtMs)
                if (wait > 0L) delay(wait)
                lastRequestAtMs = System.currentTimeMillis()
            }
            val (code, body) = httpClient.getJson(url, bearerToken)
            if (code in 200..299 && !body.isNullOrBlank()) return body
            if (code == 429 || code >= 500) {
                attempt++
                delay(600L * attempt)
            } else {
                return null
            }
        }
        return null
    }

    private fun enforceImageCacheBudget(maxBytes: Long) {
        val files = imageDir.listFiles()?.filter { it.isFile && it.name.endsWith(".jpg") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= maxBytes) break
            val len = f.length()
            if (f.delete()) total -= len
        }
    }

    companion object {
        fun buildCacheKey(mediaType: String, title: String, year: Int): String {
            val norm = VideoFilenameClassifier.normalizeKey(title)
            return "$mediaType|$norm|$year"
        }

        fun isBearerToken(key: String): Boolean {
            val trimmed = key.trim()
            return trimmed.startsWith("eyJ") && trimmed.count { it == '.' } >= 2
        }

        fun parseSearchResults(jsonBody: String, defaultType: String): List<TmdbSearchResult> {
            return runCatching {
                val root = JSONObject(jsonBody)
                val arr = root.optJSONArray("results") ?: return emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optLong("id", 0L)
                        if (id <= 0L) continue
                        val type = obj.optString("media_type").ifBlank { defaultType }
                        val title = obj.optString("title").ifBlank { obj.optString("name") }.trim()
                        if (title.isBlank()) continue
                        val originalTitle = obj.optString("original_title").ifBlank { obj.optString("original_name") }.trim()
                        val dateStr = obj.optString("release_date").ifBlank { obj.optString("first_air_date") }
                        val year = dateStr.take(4).toIntOrNull() ?: 0
                        val poster = obj.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
                        val backdrop = obj.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }
                        add(
                            TmdbSearchResult(
                                tmdbId = id,
                                mediaType = type,
                                title = title,
                                originalTitle = originalTitle,
                                year = year,
                                overview = obj.optString("overview").trim(),
                                posterRemotePath = poster,
                                backdropRemotePath = backdrop,
                                voteAverage = obj.optDouble("vote_average", 0.0).toFloat(),
                                popularity = obj.optDouble("popularity", 0.0).toFloat()
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun parseDetailsResult(jsonBody: String, mediaType: String): TmdbDetailsResult? {
            return runCatching {
                val obj = JSONObject(jsonBody)
                val id = obj.optLong("id", 0L)
                if (id <= 0L) return null
                val title = obj.optString("title").ifBlank { obj.optString("name") }.trim()
                val dateStr = obj.optString("release_date").ifBlank { obj.optString("first_air_date") }
                val year = dateStr.take(4).toIntOrNull() ?: 0
                val genresArr = obj.optJSONArray("genres")
                val genres = buildList {
                    if (genresArr != null) {
                        for (i in 0 until genresArr.length()) {
                            val name = genresArr.optJSONObject(i)?.optString("name")?.trim().orEmpty()
                            if (name.isNotBlank()) add(name)
                        }
                    }
                }.joinToString(" • ")
                val runtime = obj.optInt("runtime", 0).takeIf { it > 0 }
                    ?: obj.optJSONArray("episode_run_time")?.optInt(0, 0)?.takeIf { it > 0 }
                    ?: 0
                val poster = obj.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
                val backdrop = obj.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }
                val certification = if (mediaType == "tv") {
                    extractTvCertification(obj)
                } else {
                    extractMovieCertification(obj)
                }
                TmdbDetailsResult(
                    tmdbId = id,
                    mediaType = mediaType,
                    title = title,
                    year = year,
                    overview = obj.optString("overview").trim(),
                    genres = genres,
                    voteAverage = obj.optDouble("vote_average", 0.0).toFloat(),
                    runtimeMinutes = runtime,
                    posterRemotePath = poster,
                    backdropRemotePath = backdrop,
                    certification = certification
                )
            }.getOrNull()
        }

        fun extractMovieCertification(obj: JSONObject): String {
            val results = obj.optJSONObject("release_dates")?.optJSONArray("results") ?: return ""
            val preferredRegions = listOf("US", "IN", "GB")
            var fallback = ""
            val byRegion = mutableMapOf<String, String>()
            for (i in 0 until results.length()) {
                val entry = results.optJSONObject(i) ?: continue
                val region = entry.optString("iso_3166_1").uppercase()
                val dates = entry.optJSONArray("release_dates") ?: continue
                var found = ""
                for (j in 0 until dates.length()) {
                    val cert = dates.optJSONObject(j)?.optString("certification")?.trim().orEmpty()
                    if (cert.isNotBlank()) {
                        found = cert
                        break
                    }
                }
                if (found.isNotBlank()) {
                    if (region !in byRegion) byRegion[region] = found
                    if (fallback.isBlank()) fallback = found
                }
            }
            for (region in preferredRegions) {
                val match = byRegion[region]
                if (!match.isNullOrBlank()) return match
            }
            return fallback
        }

        fun extractTvCertification(obj: JSONObject): String {
            val results = obj.optJSONObject("content_ratings")?.optJSONArray("results") ?: return ""
            val preferredRegions = listOf("US", "IN", "GB")
            var fallback = ""
            val byRegion = mutableMapOf<String, String>()
            for (i in 0 until results.length()) {
                val entry = results.optJSONObject(i) ?: continue
                val region = entry.optString("iso_3166_1").uppercase()
                val rating = entry.optString("rating").trim()
                if (rating.isNotBlank()) {
                    if (region !in byRegion) byRegion[region] = rating
                    if (fallback.isBlank()) fallback = rating
                }
            }
            for (region in preferredRegions) {
                val match = byRegion[region]
                if (!match.isNullOrBlank()) return match
            }
            return fallback
        }

        fun scoreTmdbMatch(
            queryTitle: String,
            queryYear: Int,
            candidate: TmdbSearchResult
        ): Float {
            val normQ = VideoFilenameClassifier.normalizeKey(queryTitle)
            if (normQ.isBlank()) return 0f
            val simMain = stringSimilarity(normQ, VideoFilenameClassifier.normalizeKey(candidate.title))
            val simOrig = if (candidate.originalTitle.isNotBlank()) {
                stringSimilarity(normQ, VideoFilenameClassifier.normalizeKey(candidate.originalTitle))
            } else 0f
            val titleScore = max(simMain, simOrig)

            val yearAdj = when {
                queryYear <= 0 || candidate.year <= 0 -> 0f
                queryYear == candidate.year -> 0.16f
                abs(queryYear - candidate.year) == 1 -> 0.08f
                abs(queryYear - candidate.year) <= 3 -> -0.05f
                else -> -0.24f
            }
            val posterBonus = if (!candidate.posterRemotePath.isNullOrBlank()) 0.03f else 0f
            return (titleScore + yearAdj + posterBonus).coerceIn(0f, 1.2f)
        }

        fun pickBestMatch(
            queryTitle: String,
            queryYear: Int,
            candidates: List<TmdbSearchResult>,
            minConfidence: Float = 0.58f
        ): TmdbSearchResult? {
            if (candidates.isEmpty()) return null
            val scored = candidates
                .map { it to scoreTmdbMatch(queryTitle, queryYear, it) }
                .sortedByDescending { it.second }
            val top = scored.firstOrNull() ?: return null
            return if (top.second >= minConfidence) top.first else null
        }

        private fun stringSimilarity(a: String, b: String): Float {
            if (a.isBlank() || b.isBlank()) return 0f
            if (a == b) return 1.0f
            val tokensA = a.split(' ').filter { it.isNotBlank() }.toSet()
            val tokensB = b.split(' ').filter { it.isNotBlank() }.toSet()
            val inter = tokensA.intersect(tokensB).size
            val union = tokensA.union(tokensB).size.coerceAtLeast(1)
            val jaccard = inter.toFloat() / union.toFloat()

            val dist = levenshtein(a, b)
            val maxLen = max(a.length, b.length).coerceAtLeast(1)
            val editSim = 1f - (dist.toFloat() / maxLen.toFloat())

            return max(jaccard, editSim * 0.7f + jaccard * 0.3f)
        }

        private fun levenshtein(s: String, t: String): Int {
            val n = s.length
            val m = t.length
            if (n == 0) return m
            if (m == 0) return n
            var prev = IntArray(m + 1) { it }
            var curr = IntArray(m + 1)
            for (i in 1..n) {
                curr[0] = i
                for (j in 1..m) {
                    val cost = if (s[i - 1] == t[j - 1]) 0 else 1
                    curr[j] = minOf(
                        curr[j - 1] + 1,
                        prev[j] + 1,
                        prev[j - 1] + cost
                    )
                }
                val tmp = prev
                prev = curr
                curr = tmp
            }
            return prev[m]
        }
    }
}
