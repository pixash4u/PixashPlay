package com.example.data.video

import com.example.data.model.MediaItemModel
import com.example.data.model.ParsedVideoFilename
import com.example.data.model.VideoClassification
import com.example.data.model.VideoClassificationThresholds
import java.util.Locale

object VideoFilenameClassifier {

    private val EXTENSION_REGEX = Regex("""\.[a-zA-Z0-9]{2,5}$""")
    private val DOMAIN_PREFIX_REGEX = Regex(
        """^(?:www\.|@)?[a-z0-9\-]+(?:\.[a-z0-9\-]+)+\s*[-_:|]\s*""",
        RegexOption.IGNORE_CASE
    )
    private val LEADING_SITE_BRACKET_REGEX = Regex(
        """^(?:\[[^\]]{2,40}\]|\([^\)]{2,40}\))\s*[-_:.]?\s*"""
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

    private val NOISE_TOKEN_REGEX = Regex(
        """(?i)\b(?:2160p|1080p|720p|576p|480p|360p|4k|8k|uhd|fhd|hd|sd|hdr10\+? |hdr10|hdr|dv|dovi|dolby\s*vision|atmos|bluray|blu[\s.\-]?ray|bdrip|brrip|web[\s.\-]?dl|webdl|web[\s.\-]?rip|webrip|hdrip|dvdrip|dvdscr|camrip|hdcam|hdts|telesync|hdtv|pdtv|x264|x265|h\.?264|h\.?265|hevc|avc|av1|vp9|xvid|divx|10bit|8bit|10[\s.\-]?bit|aac\d*(?:\.\d)?|ac3|eac3|ddp?\d(?:\.\d)?|dd5\.1|dts(?:-hd)?|truehd|flac|mp3|amzn|netflix|nf|dsnp|hmax|atvp|hulu|pcok|dual[\s.\-]?audio|multi[\s.\-]?audio|esubs?|msubs?|subbed|dubbed|repack|proper|extended|unrated|theatrical|remastered|remux|internal|yify|yts|rarbg|sparks|etrg|mkvcage|psa|ganool|moviesmod|vega|vegamovies|filmyzilla|katmoviehd|bolly4u|cineb|hin|hindi|eng|english|tam|tamil|tel|telugu|mal|malayalam|kan|kannada|kor|korean|jpn|japanese|spa|spanish|fre|french)\b"""
    )

    private val BRACKET_CONTENT_REGEX = Regex("""\[[^\]]*]""")
    private val EMPTY_PARENS_REGEX = Regex("""\(\s*[-_.]*\s*\)""")
    private val DASH_TAIL_GROUP_REGEX = Regex("""\s+-[a-zA-Z0-9]{2,12}$""")

    fun parseFilename(rawNameOrTitle: String, fallbackYear: Int = 0): ParsedVideoFilename {
        var text = rawNameOrTitle.trim()
        text = text.replace(EXTENSION_REGEX, "")
        text = text.replace(DOMAIN_PREFIX_REGEX, "")
        var prev: String
        do {
            prev = text
            text = text.replace(LEADING_SITE_BRACKET_REGEX, "").trim()
        } while (text != prev && text.isNotEmpty())

        // Detect series / episode markers before cleaning away tokens
        var seriesName: String? = null
        var season: Int? = null
        var episode: Int? = null
        var hasEpisodePattern = false
        var cutIndex = -1

        SXXEXX_REGEX.find(text)?.let { match ->
            season = match.groupValues[1].toIntOrNull()
            episode = match.groupValues[2].toIntOrNull()
            hasEpisodePattern = true
            cutIndex = match.range.first
        }
        if (!hasEpisodePattern) {
            X_EPISODE_REGEX.find(text)?.let { match ->
                season = match.groupValues[1].toIntOrNull()
                episode = match.groupValues[2].toIntOrNull()
                hasEpisodePattern = true
                cutIndex = match.range.first
            }
        }
        if (!hasEpisodePattern) {
            SEASON_EPISODE_WORDS_REGEX.find(text)?.let { match ->
                season = match.groupValues[1].toIntOrNull()
                episode = match.groupValues[2].toIntOrNull()
                hasEpisodePattern = true
                cutIndex = match.range.first
            }
        }
        if (!hasEpisodePattern) {
            EPISODE_WORD_REGEX.find(text)?.let { match ->
                season = 1
                episode = match.groupValues[1].toIntOrNull()
                hasEpisodePattern = true
                cutIndex = match.range.first
            }
        }
        if (!hasEpisodePattern) {
            TRAILING_EXX_REGEX.find(text)?.let { match ->
                season = 1
                episode = match.groupValues[1].toIntOrNull()
                hasEpisodePattern = true
                cutIndex = match.range.first
            }
        }
        if (!hasEpisodePattern) {
            SEASON_ONLY_REGEX.find(text)?.let { match ->
                val s = match.groupValues[1].toIntOrNull()
                if (s != null && s in 1..40) {
                    season = s
                    cutIndex = match.range.first
                }
            }
        }

        val rawSeriesCandidate = if (cutIndex > 0) {
            text.substring(0, cutIndex)
        } else if (hasEpisodePattern) {
            ""
        } else {
            null
        }

        // Extract release year (prefer the last plausible year match, avoiding film titles like "1917 (2019)")
        val yearMatches = YEAR_REGEX.findAll(text).toList()
        var extractedYear = 0
        var yearMatchToStrip: MatchResult? = null
        if (yearMatches.isNotEmpty()) {
            val chosen = if (yearMatches.size > 1) {
                yearMatches.last()
            } else {
                val only = yearMatches.first()
                // If the year is literally the whole title (e.g. "1984" or "2012") don't strip it as a release tag unless in parens
                val withoutSpaces = cleanBasicSpaces(text.replace(only.value, " "))
                if (withoutSpaces.length >= 2) only else null
            }
            if (chosen != null) {
                extractedYear = chosen.groupValues[1].toIntOrNull() ?: 0
                yearMatchToStrip = chosen
            }
        }
        if (extractedYear == 0 && fallbackYear in 1920..2035) {
            extractedYear = fallbackYear
        }

        fun cleanSegment(input: String, stripYearMatch: MatchResult?): String {
            var working = input
            val yearDigitsRange = stripYearMatch?.groups?.get(1)?.range
            if (yearDigitsRange != null && working.length > yearDigitsRange.last) {
                val before = working.substring(0, yearDigitsRange.first)
                val after = working.substring(yearDigitsRange.last + 1)
                working = "$before $after"
            }
            working = working.replace(BRACKET_CONTENT_REGEX, " ")
            working = working.replace(NOISE_TOKEN_REGEX, " ")
            working = working.replace(Regex("""\(\s*[-_.\s]*\)"""), " ")
            working = cleanBasicSpaces(working)
            working = working.replace(DASH_TAIL_GROUP_REGEX, "")
            return working.trim(' ', '-', '_', '.', ':', '|')
        }

        if (rawSeriesCandidate != null) {
            val cleanedSeries = cleanSegment(rawSeriesCandidate, null)
                .replace(YEAR_REGEX) { if (cleanBasicSpaces(rawSeriesCandidate.replace(it.value, " ")).length >= 2) " " else it.value }
                .let { cleanBasicSpaces(it) }
            if (cleanedSeries.isNotBlank()) {
                seriesName = cleanedSeries
            }
        }

        val cleanedTitle = if (hasEpisodePattern && !seriesName.isNullOrBlank()) {
            seriesName!!
        } else {
            val cleaned = cleanSegment(text, yearMatchToStrip)
            cleaned.ifBlank { cleanBasicSpaces(rawNameOrTitle.replace(EXTENSION_REGEX, "")) }
        }

        return ParsedVideoFilename(
            cleanedTitle = cleanedTitle.ifBlank { rawNameOrTitle.trim() },
            year = extractedYear,
            seriesName = seriesName,
            season = season,
            episode = episode,
            hasEpisodePattern = hasEpisodePattern
        )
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
