package com.example.data.video

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.example.data.local.PixashDao
import com.example.data.model.MediaItemModel
import com.example.playback.PlaybackContentionGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class ScannedVideoTracks(
    val audioLanguages: List<String>,
    val subtitleLanguages: List<String>
)

class VideoTrackScanner(
    private val context: Context,
    private val dao: PixashDao
) {
    private val concurrencyGate = Semaphore(permits = 2)
    private val inFlight = ConcurrentHashMap<String, Boolean>()

    fun computeFingerprint(item: MediaItemModel): String =
        "${item.sizeBytes}:${item.dateAddedSec}:${item.durationMs}"

    suspend fun requestScan(item: MediaItemModel) {
        if (!item.isVideo || PlaybackContentionGuard.isVideoPlaybackActive) return
        val fingerprint = computeFingerprint(item)
        val existing = withContext(Dispatchers.IO) { dao.getVideoMetadata(item.uri) }
        if (existing != null &&
            existing.tracksFileFingerprint == fingerprint &&
            existing.tracksScannedAt > 0L
        ) {
            return
        }
        if (inFlight.putIfAbsent(item.uri, true) != null) return

        try {
            concurrencyGate.withPermit {
                if (PlaybackContentionGuard.isVideoPlaybackActive) return
                val scanned = extractTracks(item) ?: return
                val parsed = VideoFilenameClassifier.parseFilename(
                    rawNameOrTitle = item.displayName.ifBlank { item.title },
                    fallbackYear = item.year
                )
                withContext(Dispatchers.IO) {
                    dao.updateVideoTracksMetadata(
                        mediaUri = item.uri,
                        audioLanguagesCsv = scanned.audioLanguages.joinToString(","),
                        subtitleLanguagesCsv = scanned.subtitleLanguages.joinToString(","),
                        tracksFileFingerprint = fingerprint,
                        tracksScannedAt = System.currentTimeMillis(),
                        cleanedTitle = parsed.cleanedTitle,
                        extractedYear = parsed.year,
                        parsedSeriesName = parsed.seriesName,
                        parsedSeason = parsed.season,
                        parsedEpisode = parsed.episode
                    )
                }
            }
        } finally {
            inFlight.remove(item.uri)
        }
    }

    private suspend fun extractTracks(item: MediaItemModel): ScannedVideoTracks? =
        withContext(Dispatchers.IO) {
            val extractor = MediaExtractor()
            try {
                val parsedUri = Uri.parse(item.uri)
                when {
                    parsedUri.scheme == "content" || parsedUri.scheme == "file" -> {
                        extractor.setDataSource(context, parsedUri, null)
                    }
                    item.filePath.isNotBlank() -> {
                        extractor.setDataSource(item.filePath)
                    }
                    else -> return@withContext null
                }

                val audioLangs = linkedSetOf<String>()
                val subLangs = linkedSetOf<String>()
                val count = extractor.trackCount.coerceAtMost(32)
                for (i in 0 until count) {
                    if (PlaybackContentionGuard.isVideoPlaybackActive) return@withContext null
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME)?.lowercase().orEmpty()
                    val rawLang = if (format.containsKey(MediaFormat.KEY_LANGUAGE)) {
                        format.getString(MediaFormat.KEY_LANGUAGE)
                    } else {
                        null
                    }
                    val code = normalizeLanguageCode(rawLang)
                    when {
                        mime.startsWith("audio/") -> {
                            if (code != null) audioLangs.add(code)
                        }
                        isSubtitleMime(mime) -> {
                            if (code != null) subLangs.add(code)
                        }
                    }
                }
                ScannedVideoTracks(
                    audioLanguages = audioLangs.toList(),
                    subtitleLanguages = subLangs.toList()
                )
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { extractor.release() }
            }
        }

    companion object {
        private val ISO3_TO_ISO2 = mapOf(
            "eng" to "EN",
            "hin" to "HI",
            "ben" to "BN",
            "tam" to "TA",
            "tel" to "TE",
            "mal" to "ML",
            "mar" to "MR",
            "kan" to "KN",
            "guj" to "GU",
            "pan" to "PA",
            "urd" to "UR",
            "ori" to "OR",
            "asm" to "AS",
            "spa" to "ES",
            "fra" to "FR",
            "fre" to "FR",
            "deu" to "DE",
            "ger" to "DE",
            "jpn" to "JA",
            "kor" to "KO",
            "zho" to "ZH",
            "chi" to "ZH",
            "rus" to "RU",
            "ara" to "AR",
            "por" to "PT",
            "ita" to "IT",
            "tur" to "TR",
            "tha" to "TH",
            "ind" to "ID",
            "vie" to "VI",
            "msa" to "MS",
            "may" to "MS",
            "nld" to "NL",
            "dut" to "NL",
            "pol" to "PL",
            "ukr" to "UK",
            "swe" to "SV",
            "nor" to "NO",
            "dan" to "DA",
            "fin" to "FI",
            "fas" to "FA",
            "per" to "FA",
            "heb" to "HE"
        )

        private val CODE_DISPLAY_NAMES = mapOf(
            "EN" to "English",
            "HI" to "Hindi",
            "BN" to "Bengali",
            "TA" to "Tamil",
            "TE" to "Telugu",
            "ML" to "Malayalam",
            "MR" to "Marathi",
            "KN" to "Kannada",
            "GU" to "Gujarati",
            "PA" to "Punjabi",
            "UR" to "Urdu",
            "OR" to "Odia",
            "AS" to "Assamese",
            "ES" to "Spanish",
            "FR" to "French",
            "DE" to "German",
            "JA" to "Japanese",
            "KO" to "Korean",
            "ZH" to "Chinese",
            "RU" to "Russian",
            "AR" to "Arabic",
            "PT" to "Portuguese",
            "IT" to "Italian",
            "TR" to "Turkish",
            "TH" to "Thai",
            "ID" to "Indonesian",
            "VI" to "Vietnamese",
            "MS" to "Malay",
            "NL" to "Dutch",
            "PL" to "Polish",
            "UK" to "Ukrainian",
            "SV" to "Swedish",
            "NO" to "Norwegian",
            "DA" to "Danish",
            "FI" to "Finnish",
            "FA" to "Persian",
            "HE" to "Hebrew"
        )

        private val IGNORED_LANG_CODES = setOf("", "und", "unk", "none", "null", "mul", "zxx", "mis")

        fun normalizeLanguageCode(raw: String?): String? {
            val cleaned = raw?.trim()?.lowercase().orEmpty()
                .substringBefore('-')
                .substringBefore('_')
                .trim()
            if (cleaned in IGNORED_LANG_CODES) return null
            ISO3_TO_ISO2[cleaned]?.let { return it }
            if (cleaned.length == 2 && cleaned.all { it.isLetter() }) {
                return cleaned.uppercase()
            }
            if (cleaned.length == 3 && cleaned.all { it.isLetter() }) {
                return cleaned.uppercase()
            }
            return null
        }

        fun languageDisplayName(code: String): String {
            val upper = code.trim().uppercase()
            return CODE_DISPLAY_NAMES[upper] ?: upper
        }

        fun parseLanguagesCsv(csv: String?): List<String> {
            if (csv.isNullOrBlank()) return emptyList()
            return csv.split(',')
                .mapNotNull { part -> normalizeLanguageCode(part) }
                .distinct()
        }

        private fun isSubtitleMime(mime: String): Boolean {
            return mime.startsWith("text/") ||
                mime.startsWith("application/x-subrip") ||
                mime.startsWith("application/ttml") ||
                mime.startsWith("application/dvbsubs") ||
                mime.startsWith("application/pgs") ||
                mime.startsWith("application/vobsub") ||
                mime.startsWith("application/cea-") ||
                mime.contains("subtitle")
        }
    }
}
