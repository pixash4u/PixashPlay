package com.example.data.video

import com.example.data.model.MediaItemModel
import com.example.data.model.ParsedVideoFilename
import com.example.data.model.VideoClassification
import com.example.data.model.VideoClassificationThresholds
import java.util.Locale

object VideoFilenameClassifier {

    private val EXTENSION_REGEX = Regex("""\.[a-zA-Z0-9]{2,5}$""")
    private val DOMAIN_PREFIX_REGEX = Regex(
        """^(?:(?:www\.|@)[a-z0-9\-]+(?:\.[a-z0-9\-]+){0,2}|[a-z0-9][a-z0-9\-]{1,30})\.(?:com|tv|org|net|in|co|cc|io|me|xyz|club|to|pro|live|info|biz|vip|site|online|fun|mov|icu|lat|uk|us|de|ru|bd)\s*(?:[-_.:|\s]+|$)""",
        RegexOption.IGNORE_CASE
    )
    private val KNOWN_GROUP_PREFIX_REGEX = Regex(
        """^(?:hdhub4u|movienestbd|tamilmv|tamilrockers|filmy4wap|filmyzilla|vegamovies|moviesmod|katmoviehd|bolly4u|9xmovies|worldfree4u|mkvcinemas|skymovieshd|khatrimaza|cineb|subsplease|erai-raws|yify|yts|rarbg|pahe|psa)(?:\.[a-z0-9]+)?\s*[-_.:|\s]+""",
        RegexOption.IGNORE_CASE
    )
    private val LEADING_SITE_BRACKET_REGEX = Regex(
        """^(?:\[[^\]]{1,45}\]|\([^\)]{1,45}\))\s*[-_.:|]*\s*"""
    )
    private val SXXEXX_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[(])s(\d{1,2})\s*[.\-_x]?\s*e(\d{1,3})(?:[\s.\-_]?e\d{1,3})?(?=$|[\s._\-\])])"""
    )
    private val X_EPISODE_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[(])(\d{1,2})x(\d{2,3})(?=$|[\s._\-\])])"""
    )
    private val SEASON_EPISODE_WORDS_REGEX = Regex(
        """(?i)(?:^|[\s._\-])season\s*[-_.]?\s*(\d{1,2})\s*[-_.,\s]*ep(?:isode)?\s*[-_.]?\s*(\d{1,3})(?=$|[\s._\-])"""
    )
    private val EPISODE_WORD_REGEX = Regex(
        """(?i)(?:^|[\s._\-])(?:episode|ep)\s*[-_.]?\s*(\d{1,3})(?=$|[\s._\-])"""
    )
    private val TRAILING_EXX_REGEX = Regex(
        """(?i)(?:^|[\s._\-])e(\d{2,3})(?=$|[\s._\-\[(])"""
    )
    private val SEASON_ONLY_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[(])(?:season|s)\s*(\d{1,2})(?=$|[\s._\-\])])"""
    )
    private val YEAR_REGEX = Regex("""(?:^|[\s._\-(\[])((?:19[2-9]\d)|(?:20[0-3]\d))(?=$|[\s._\-)\]])""")

    private val STOP_TAG_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[(])(?:2160p|1080p|720p|576p|480p|360p|4k|8k|uhd|fhd|hd|sd|hdr10\+?|hdr|dv|dovi|dolby[\s._-]*vision|atmos|bluray|blu[\s.\-]?ray|bdrip|brrip|web[\s.\-]?dl|webdl|web[\s.\-]?rip|webrip|hdrip|dvdrip|dvdscr|camrip|hdcam|hc[\s.\-]?hdtc|hdtc|hdts|telesync|hdtv|pdtv|x264|x265|h\.?264|h\.?265|hevc|avc|av1|vp9|xvid|divx|10[\s.\-]?bit|8[\s.\-]?bit|aac\d*(?:\.\d)?|ac3|e-?ac3|ddp?\d(?:\.\d)?|dd5\.1|dts(?:-hd)?|truehd|flac|mp3|amzn|netflix|nf|dsnp|hmax|atvp|hulu|pcok|dual[\s.\-]?audio|multi[\s.\-]?audio|esubs?|msubs?|subbed|dubbed|repack|proper|extended|unrated|theatrical|remastered|remux|internal|yify|yts|rarbg|sparks|etrg|mkvcage|psa|ganool|moviesmod|vegamovies|filmyzilla|filmy4wap|katmoviehd|bolly4u|cineb|hdhub4u|movienestbd|tamilmv|hin|hindi|eng|english|tam|tamil|tel|telugu|mal|malayalam|kan|kannada|ben|bengali|kor|korean|jpn|japanese|spa|spanish|fre|french)(?=$|[\s._\-\])])"""
    )

    private val NOISE_TOKEN_REGEX = STOP_TAG_REGEX
    private val BRACKET_CONTENT_REGEX = Regex("""\[[^\]]*]""")
    private val DASH_TAIL_GROUP_REGEX = Regex("""\s+-[a-zA-Z0-9]{2,12}$""")
    private val DOMAIN_LIKE_REGEX = Regex(
        """(?i).*\.(?:com|tv|org|net|in|co|cc|io|me|xyz|club|to|pro|live|info|biz|vip|site|online|fun|mov|icu|lat)(?:\b|$)"""
    )
    private val KNOWN_JUNK_WORDS = setOf(
        "hdhub4u", "movienestbd", "tamilmv", "tamilrockers", "filmy4wap", "filmyzilla",
        "vegamovies", "moviesmod", "katmoviehd", "bolly4u", "9xmovies", "worldfree4u",
        "mkvcinemas", "skymovieshd", "khatrimaza", "cineb", "yify", "yts", "rarbg",
        "subsplease", "pahe", "psa", "webdl", "webrip", "bluray", "hdrip", "hdtc",
        "esub", "esubs", "msub", "msubs", "x264", "x265", "hevc", "hindi", "english",
        "www", "http", "https", "sample", "video", "movie", "movies"
    )

    fun parseFilename(rawNameOrTitle: String, fallbackYear: Int = 0): ParsedVideoFilename {
        val rawNoExt = rawNameOrTitle.trim()
            .replace(EXTENSION_REGEX, "")
            .trim()
        if (rawNoExt.isBlank()) {
            return ParsedVideoFilename(
                cleanedTitle = rawNameOrTitle.trim(),
                year = if (fallbackYear in 1920..2035) fallbackYear else 0,
                isFallbackToRaw = true
            )
        }

        var text = rawNoExt
        var prev: String
        do {
            prev = text
            text = text.replace(LEADING_SITE_BRACKET_REGEX, "").trim()
            text = text.replace(DOMAIN_PREFIX_REGEX, "").trim()
            text = text.replace(KNOWN_GROUP_PREFIX_REGEX, "").trim()
            text = text.trimStart('-', '_', '.', ':', '|', ' ')
        } while (text != prev && text.isNotEmpty())

        // Detect series / episode markers before cutting
        var seriesName: String? = null
        var season: Int? = null
        var episode: Int? = null
        var hasEpisodePattern = false
        var episodeCutIndex = -1

        SXXEXX_REGEX.find(text)?.let { match ->
            season = match.groupValues[1].toIntOrNull()
            episode = match.groupValues[2].toIntOrNull()
            hasEpisodePattern = true
            episodeCutIndex = match.range.first
        }
        if (!hasEpisodePattern) {
            X_EPISODE_REGEX.find(text)?.let { match ->
                season = match.groupValues[1].toIntOrNull()
                episode = match.groupValues[2].toIntOrNull()
                hasEpisodePattern = true
                episodeCutIndex = match.range.first
            }
        }
        if (!hasEpisodePattern) {
            SEASON_EPISODE_WORDS_REGEX.find(text)?.let { match ->
                season = match.groupValues[1].toIntOrNull()
                episode = match.groupValues[2].toIntOrNull()
                hasEpisodePattern = true
                episodeCutIndex = match.range.first
            }
        }
        if (!hasEpisodePattern) {
            EPISODE_WORD_REGEX.find(text)?.let { match ->
                season = 1
                episode = match.groupValues[1].toIntOrNull()
                hasEpisodePattern = true
                episodeCutIndex = match.range.first
            }
        }
        if (!hasEpisodePattern) {
            TRAILING_EXX_REGEX.find(text)?.let { match ->
                season = 1
                episode = match.groupValues[1].toIntOrNull()
                hasEpisodePattern = true
                episodeCutIndex = match.range.first
            }
        }
        if (!hasEpisodePattern) {
            SEASON_ONLY_REGEX.find(text)?.let { match ->
                val s = match.groupValues[1].toIntOrNull()
                if (s != null && s in 1..40) {
                    season = s
                    episodeCutIndex = match.range.first
                }
            }
        }

        // Release year detection: ignore a year sitting right at index 0 (titles like "1917 (2019)" or "2012.2009")
        val yearMatches = YEAR_REGEX.findAll(text).toList()
        val releaseYearMatch = yearMatches.firstOrNull { match ->
            val digitsRange = match.groups[1]?.range ?: match.range
            val beforeDigits = text.substring(0, digitsRange.first)
            beforeDigits.any { it.isLetterOrDigit() }
        }
        var extractedYear = releaseYearMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        if (extractedYear == 0 && fallbackYear in 1920..2035) {
            extractedYear = fallbackYear
        }

        fun findFirstStopIndex(segment: String): Int {
            var cut = segment.length
            val segYear = YEAR_REGEX.findAll(segment).firstOrNull { match ->
                val digitsRange = match.groups[1]?.range ?: match.range
                segment.substring(0, digitsRange.first).any { it.isLetterOrDigit() }
            }
            if (segYear != null && segYear.range.first < cut) {
                cut = segYear.range.first
            }
            val stopTag = STOP_TAG_REGEX.find(segment)
            if (stopTag != null && stopTag.range.first < cut) {
                cut = stopTag.range.first
            }
            return cut
        }

        fun cleanSegment(input: String): String {
            val stopCut = findFirstStopIndex(input)
            var working = if (stopCut in 1 until input.length) {
                input.substring(0, stopCut)
            } else if (stopCut == 0) {
                ""
            } else {
                input
            }
            working = working.replace(BRACKET_CONTENT_REGEX, " ")
            working = working.replace(NOISE_TOKEN_REGEX, " ")
            val preSpaceDot = working.trim(' ', '-', '_', '.', ':', '|', '(', '[', ']', ')')
            if (DOMAIN_LIKE_REGEX.matches(preSpaceDot)) return ""
            working = working.replace(Regex("""\(\s*[-_.\s]*\)"""), " ")
            working = cleanBasicSpaces(working)
            working = working.replace(DASH_TAIL_GROUP_REGEX, "")
            return working.trim(' ', '-', '_', '.', ':', '|', '(', '[', ']', ')')
        }

        val rawSeriesCandidate = if (episodeCutIndex > 0) {
            text.substring(0, episodeCutIndex)
        } else if (hasEpisodePattern) {
            ""
        } else {
            null
        }

        if (rawSeriesCandidate != null) {
            val cleanedSeries = cleanSegment(rawSeriesCandidate)
            if (isValidCleanedTitle(cleanedSeries)) {
                seriesName = cleanedSeries
            }
        }

        val cleanedCandidate = if (hasEpisodePattern && !seriesName.isNullOrBlank()) {
            seriesName!!
        } else {
            cleanSegment(text)
        }

        val valid = isValidCleanedTitle(cleanedCandidate)
        val finalCleanedTitle = if (valid) cleanedCandidate else rawNoExt

        return ParsedVideoFilename(
            cleanedTitle = finalCleanedTitle,
            year = extractedYear,
            seriesName = seriesName,
            season = season,
            episode = episode,
            hasEpisodePattern = hasEpisodePattern,
            isFallbackToRaw = !valid
        )
    }

    private fun isValidCleanedTitle(candidate: String): Boolean {
        val trimmed = candidate.trim()
        if (trimmed.isBlank()) return false
        if (DOMAIN_LIKE_REGEX.matches(trimmed)) return false
        val normalizedWords = trimmed.lowercase(Locale.ROOT)
            .split(Regex("""[\s._\-]+"""))
            .filter { it.isNotBlank() }
        if (normalizedWords.isEmpty()) return false
        if (normalizedWords.size == 1 && normalizedWords.first() in KNOWN_JUNK_WORDS) return false
        if (normalizedWords.all { it in KNOWN_JUNK_WORDS }) return false

        val letterCount = trimmed.count { it.isLetter() }
        val digitCount = trimmed.count { it.isDigit() }
        if (letterCount + digitCount < 3) return false
        // Never allow short letter fragments such as "Ag", "Ms", "Tv"
        if (letterCount in 1..2) return false
        return true
    }

    fun resolveClassification(
        item: MediaItemModel,
        parsed: ParsedVideoFilename,
        manualClassification: VideoClassification?,
        tmdbMediaType: String?,
        thresholds: VideoClassificationThresholds
    ): VideoClassification {
        if (manualClassification != null) return manualClassification
        if (parsed.hasEpisodePattern) return VideoClassification.SERIES_EPISODE

        val safeThresholds = thresholds.sanitized()
        val durationMin = item.durationMs / 60_000.0

        if (!tmdbMediaType.isNullOrBlank()) {
            return when (tmdbMediaType.lowercase(Locale.ROOT)) {
                "tv" -> if (durationMin > safeThresholds.movieMaxMinutes && parsed.episode == null) {
                    VideoClassification.COMBINED_SERIES
                } else {
                    VideoClassification.SERIES_EPISODE
                }
                "movie" -> VideoClassification.MOVIE
                else -> classifyByDuration(durationMin, parsed, safeThresholds)
            }
        }

        return classifyByDuration(durationMin, parsed, safeThresholds)
    }

    fun classifyByDuration(
        durationMinutes: Double,
        parsed: ParsedVideoFilename,
        thresholds: VideoClassificationThresholds
    ): VideoClassification {
        val t = thresholds.sanitized()
        if (durationMinutes <= 0.0) return VideoClassification.OTHER
        if (durationMinutes > t.movieMaxMinutes) return VideoClassification.COMBINED_SERIES
        if (durationMinutes < t.seriesMinMinutes) return VideoClassification.OTHER

        val overlapLow = minOf(t.movieMinMinutes, t.seriesMaxMinutes).toDouble()
        val overlapHigh = maxOf(t.movieMinMinutes + 10, t.seriesMaxMinutes).toDouble()

        return when {
            durationMinutes in overlapLow..overlapHigh -> {
                if (parsed.year > 0 && !parsed.hasEpisodePattern) {
                    VideoClassification.MOVIE
                } else {
                    VideoClassification.UNSURE
                }
            }
            durationMinutes < overlapLow -> VideoClassification.SERIES_EPISODE
            else -> VideoClassification.MOVIE
        }
    }

    fun normalizeKey(raw: String): String {
        return raw.lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
            .trim()
    }

    private fun cleanBasicSpaces(raw: String): String {
        return raw
            .replace('.', ' ')
            .replace('_', ' ')
            .replace(Regex("""\s*\(\s*\)\s*"""), " ")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }
}
