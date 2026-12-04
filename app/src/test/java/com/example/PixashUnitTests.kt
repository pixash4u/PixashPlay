package com.example

import com.example.data.lyrics.LrcParser
import com.example.data.lyrics.LrcRepository
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.data.model.resolveResolutionBadge
import com.example.data.subtitle.SubtitleParser
import com.example.playback.AudioEffectsManager
import com.example.ui.viewmodel.calculateSwipeSeekTarget
import com.example.ui.viewmodel.formatSeekOverlayText
import com.example.ui.viewmodel.parseJumpTimestampToMs
import com.example.data.model.VideoEffectsConfig
import com.example.data.model.VideoFilterPreset
import com.example.data.subtitle.SubtitleSearchRepository
import com.example.playback.VideoAudioDspConfig
import com.example.util.VideoEffectsUtils
import com.example.data.model.MediaItemModel
import com.example.data.model.computeWatchedFraction
import com.example.data.model.isMediaNewBadge
import com.example.data.network.StreamType
import com.example.data.network.classifyStreamType
import com.example.playback.VideoQueueManager
import com.example.util.ChapterParser
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.example.data.local.DamagedVideoRangeEntity
import com.example.data.local.FolderPreferencesEntity
import com.example.data.local.PixashDatabase
import com.example.data.model.AccentColorMode
import com.example.data.model.AspectRatioMode
import com.example.data.model.DamagedVideoAction
import com.example.data.model.MediaTab
import com.example.data.model.PixashAccentPresets
import com.example.data.model.PlayButtonStyle
import com.example.data.model.PlayerBackgroundStyle
import com.example.data.model.PlayerCustomizeConfig
import com.example.data.model.PlayerLayoutStyle
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VolumeBoostOption
import com.example.data.repository.MediaEditHelper
import com.example.ui.screens.computeVideoTargetBoxSizeDp
import com.example.ui.screens.resolveCustomizedAccentColor
import com.example.ui.screens.shouldAllowVideoPip
import com.example.ui.screens.shouldPauseVideoControlsAutoHide
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.extractor.mkv.MatroskaExtractor
import com.example.data.repository.UserPreferences
import com.example.data.repository.decodeAudioQueueJson
import com.example.data.repository.encodeAudioQueueJson
import com.example.data.repository.resolveRestoredAudioQueue
import com.example.playback.ForegroundDispatchAction
import com.example.playback.decideForegroundServiceDispatch
import com.example.ui.viewmodel.DAMAGED_FORWARD_SKIP_OFFSETS_MS
import com.example.ui.viewmodel.IO_RETRY_DELAYS_MS
import com.example.ui.viewmodel.PlaybackErrorCategory
import com.example.ui.viewmodel.SmartRetryAction
import com.example.ui.viewmodel.VideoRecoveryAction
import com.example.ui.viewmodel.buildVideoExtractorsFactory
import com.example.ui.viewmodel.clampSeekTargetMs
import com.example.ui.viewmodel.classifyPlaybackError
import com.example.ui.viewmodel.computeSmartRetryPlan
import com.example.ui.viewmodel.computeVideoLoadControlConfig
import com.example.ui.viewmodel.decideVideoRecoveryAction
import com.example.ui.viewmodel.findNextSafePosition
import com.example.ui.viewmodel.findMatchingVideoForAudio
import com.example.ui.viewmodel.isAudioDecoderFailure
import com.example.ui.viewmodel.isContainerOrParseError
import com.example.ui.viewmodel.isLocalMediaUri
import com.example.ui.viewmodel.nextIoRetryDelayMs
import com.example.ui.viewmodel.nextUntriedAudioTrack
import com.example.ui.viewmodel.prioritizeDecoderInfos
import com.example.ui.viewmodel.resolveFolderViewForTab
import com.example.ui.viewmodel.resolvePreferredLocalUri
import com.example.ui.viewmodel.shouldFallbackToCompatAfterSeek
import com.example.ui.viewmodel.shouldSkipObserverRescan
import com.example.util.CrashLogManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException

class PixashUnitTests {

    @Test
    fun parseSrt_and_lookupWithDelay() {
        val srt = """
            1
            00:00:01,000 --> 00:00:04,500
            <i>Hello Pixash</i>

            2
            00:00:06,000 --> 00:00:08,200
            Second line
            on two rows
        """.trimIndent()

        val cues = SubtitleParser.parseText(srt)
        assertEquals(2, cues.size)
        assertEquals("Hello Pixash", cues[0].text)
        assertEquals(1000L, cues[0].startMs)
        assertEquals(4500L, cues[0].endMs)

        assertEquals("Hello Pixash", SubtitleParser.findActiveCue(cues, 2000L, 0L))
        assertNull(SubtitleParser.findActiveCue(cues, 500L, 0L))
        // With +1000ms subtitle delay, cue starting at 1000ms appears at 2000ms
        assertNull(SubtitleParser.findActiveCue(cues, 1500L, 1000L))
        assertEquals("Hello Pixash", SubtitleParser.findActiveCue(cues, 2500L, 1000L))
    }

    @Test
    fun parseVtt_handlesShortTimestamps() {
        val vtt = """
            WEBVTT

            00:02.500 --> 00:05.000
            Welcome to Liquid Glass
        """.trimIndent()

        val cues = SubtitleParser.parseText(vtt)
        assertEquals(1, cues.size)
        assertEquals(2500L, cues[0].startMs)
        assertEquals(5000L, cues[0].endMs)
        assertEquals("Welcome to Liquid Glass", cues[0].text)
    }

    @Test
    fun parseAssAndSsa_stripsOverrideTagsHandlesNewlinesAndOverlaps() {
        val ass = """
            [Script Info]
            Title: Pixash Sample

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.25,0:00:04.50,Default,,0,0,0,,{\an8\i1}First line, with comma\N{\b0}Second row
            Dialogue: 0,0:00:02.00,0:00:03.50,Sign,,0,0,0,,Simultaneous sign
        """.trimIndent()

        val cues = SubtitleParser.parseText(ass)
        assertEquals(2, cues.size)
        assertEquals(1250L, cues[0].startMs)
        assertEquals(4500L, cues[0].endMs)
        assertEquals("First line, with comma\nSecond row", cues[0].text)
        assertEquals(2000L, cues[1].startMs)
        assertEquals("Simultaneous sign", cues[1].text)

        val overlapping = SubtitleParser.findActiveCue(cues, 2500L, 0L)
        assertEquals("First line, with comma\nSecond row\nSimultaneous sign", overlapping)
    }

    @Test
    fun onlineSubtitleQueryCleaner_removesReleaseJunkTags() {
        assertEquals(
            "Interstellar 2014",
            SubtitleSearchRepository.buildCleanQueryFromTitle("Interstellar.2014.1080p.BluRay.x265.HEVC-YTS.mkv")
        )
    }

    @Test
    fun videoAudioPresets_haveTenIsoBands() {
        assertEquals(10, VideoAudioDspConfig.TEN_BAND_FREQS_HZ.size)
        assertTrue(VideoAudioDspConfig.DEFAULT_PRESETS.all { it.bandLevelsMb.size == 10 })
        assertEquals("31", VideoAudioDspConfig.formatFreqLabel(31))
        assertEquals("16k", VideoAudioDspConfig.formatFreqLabel(16000))
    }

    @Test
    fun videoEffectsPresets_preserveRotationAndFlip() {
        val rotated = VideoEffectsConfig(rotationDegrees = 90, flipHorizontal = true)
        val bw = VideoEffectsConfig.fromPreset(VideoFilterPreset.BLACK_AND_WHITE, rotated)
        assertEquals(0f, bw.saturation, 0.001f)
        assertEquals(90, bw.rotationDegrees)
        assertTrue(bw.flipHorizontal)
        assertFalse(VideoEffectsConfig().isActive)
        assertTrue(bw.isActive)
        assertEquals(0.5f, VideoEffectsUtils.computeRotationFitScale(1920f, 960f, 90), 0.01f)
        assertEquals(1f, VideoEffectsUtils.computeRotationFitScale(1920f, 960f, 180), 0.01f)
    }

    @Test
    fun formattingHelpers_produceExpectedLabels() {
        assertEquals("0:00", formatDuration(0L))
        assertEquals("3:45", formatDuration(225_000L))
        assertEquals("1:01:05", formatDuration(3_665_000L))
        assertEquals("1.5 MB", formatFileSize(1_572_864L))
        assertEquals("4K • MKV", resolveResolutionBadge(3840, 2160, "video/x-matroska"))
    }

    @Test
    fun computeWaveformSamples_normalizesUnsignedPcmBytes() {
        val raw = byteArrayOf(0x80.toByte(), 0xFF.toByte(), 0x00.toByte(), 0xC0.toByte())
        val samples = AudioEffectsManager.computeWaveformSamples(raw, sampleCount = 4)

        assertEquals(4, samples.size)
        assertEquals(0f, samples[0], 0.001f)
        assertEquals(127f / 128f, samples[1], 0.001f)
        assertEquals(-1f, samples[2], 0.001f)
        assertEquals(64f / 128f, samples[3], 0.001f)
        assertTrue(AudioEffectsManager.computeWaveformSamples(byteArrayOf(), 8).isEmpty())
    }

    @Test
    fun computeFrequencyBars_mapsFftToNormalizedBarRange() {
        val silentFft = ByteArray(64) { 0 }
        val silentBars = AudioEffectsManager.computeFrequencyBars(silentFft, barCount = 16)
        assertEquals(16, silentBars.size)
        assertTrue(silentBars.all { it == 0f })

        val energeticFft = ByteArray(64) { idx ->
            if (idx % 2 == 0) 80.toByte() else 60.toByte()
        }
        val activeBars = AudioEffectsManager.computeFrequencyBars(energeticFft, barCount = 16)
        assertEquals(16, activeBars.size)
        assertTrue(activeBars.all { it in 0.0f..1.0f })
        assertTrue(activeBars.any { it > 0.3f })
    }

    @Test
    fun parseLrc_supportsMetadataMultipleTimestampsAndSyncLookup() {
        val lrcRaw = """
            [ti:Neon Echoes]
            [ar:Pixash]
            [al:Liquid Glass]
            [offset:500]
            [00:10.50][00:40.000]Glowing through the glass
            [00:20.25]Dancing <00:20.60>waves of light
            [00:30.00]
        """.trimIndent()

        val parsed = LrcParser.parse(lrcRaw, sourceName = "Neon Echoes.lrc")
        assertEquals("Neon Echoes", parsed.title)
        assertEquals("Pixash", parsed.artist)
        assertEquals("Liquid Glass", parsed.album)
        assertEquals(500L, parsed.offsetMs)
        assertEquals(4, parsed.lines.size)

        // Timestamps shifted earlier by offset 500ms and sorted
        assertEquals(10_000L, parsed.lines[0].timestampMs)
        assertEquals("Glowing through the glass", parsed.lines[0].text)
        assertEquals(19_750L, parsed.lines[1].timestampMs)
        assertEquals("Dancing waves of light", parsed.lines[1].text)
        assertEquals(29_500L, parsed.lines[2].timestampMs)
        assertEquals("", parsed.lines[2].text)
        assertEquals(39_500L, parsed.lines[3].timestampMs)
        assertEquals("Glowing through the glass", parsed.lines[3].text)

        assertEquals(-1, LrcParser.findActiveLineIndex(parsed.lines, 9_500L))
        assertEquals(0, LrcParser.findActiveLineIndex(parsed.lines, 10_000L))
        assertEquals(1, LrcParser.findActiveLineIndex(parsed.lines, 24_000L))
        assertEquals(2, LrcParser.findActiveLineIndex(parsed.lines, 31_000L))
        assertEquals(3, LrcParser.findActiveLineIndex(parsed.lines, 42_000L))
        // Delaying lyrics by +2000ms holds line 0 until 12,000ms
        assertEquals(-1, LrcParser.findActiveLineIndex(parsed.lines, 11_000L, syncDelayMs = 2000L))
        assertEquals(0, LrcParser.findActiveLineIndex(parsed.lines, 12_500L, syncDelayMs = 2000L))
    }

    @Test
    fun lrcRepository_scoresSameFolderCandidatesByPriority() {
        val exact = LrcRepository.scoreCandidate("01_Track_Name", "01_Track_Name", "Track Name", "Artist")
        val normalized = LrcRepository.scoreCandidate("01 Track Name", "01_Track_Name", "Track Name", "Artist")
        val titleOnly = LrcRepository.scoreCandidate("Track Name", "01_Track_Name", "Track Name", "Artist")
        val artistTitle = LrcRepository.scoreCandidate("Artist - Track Name", "01_Track_Name", "Track Name", "Artist")
        val unrelated = LrcRepository.scoreCandidate("Other Song", "01_Track_Name", "Track Name", "Artist")

        assertTrue(exact > normalized)
        assertTrue(normalized > titleOnly)
        assertTrue(titleOnly > artistTitle)
        assertTrue(artistTitle > 0)
        assertEquals(0, unrelated)
    }

    @Test
    fun calculateSwipeSeekTarget_scalesWithFingerDistanceAndClampsToDuration() {
        // Full width swipe = 90s forward
        val fullForward = calculateSwipeSeekTarget(
            startPosMs = 70_000L,
            durationMs = 300_000L,
            dragDxPx = 1080f,
            containerWidthPx = 1080f
        )
        assertEquals(160_000L, fullForward.targetPositionMs)
        assertEquals(90_000L, fullForward.deltaMs)

        // Small swipe = small delta (~15s for 1/6 of screen width)
        val partialForward = calculateSwipeSeekTarget(
            startPosMs = 70_000L,
            durationMs = 300_000L,
            dragDxPx = 180f,
            containerWidthPx = 1080f
        )
        assertEquals(85_000L, partialForward.targetPositionMs)
        assertEquals(15_000L, partialForward.deltaMs)
        assertEquals("01:25 [+00:15]", formatSeekOverlayText(partialForward.targetPositionMs, partialForward.deltaMs))

        // Swipe right-to-left seeks backward and formats negative offset
        val backward = calculateSwipeSeekTarget(
            startPosMs = 95_000L,
            durationMs = 300_000L,
            dragDxPx = -200f,
            containerWidthPx = 1800f // 200/1800 * 90s = 10s
        )
        assertEquals(85_000L, backward.targetPositionMs)
        assertEquals(-10_000L, backward.deltaMs)
        assertEquals("01:25 [-00:10]", formatSeekOverlayText(backward.targetPositionMs, backward.deltaMs))

        // Clamped to 0..duration
        val clampZero = calculateSwipeSeekTarget(
            startPosMs = 5_000L,
            durationMs = 120_000L,
            dragDxPx = -540f,
            containerWidthPx = 1080f
        )
        assertEquals(0L, clampZero.targetPositionMs)
        assertEquals(-5_000L, clampZero.deltaMs)

        val clampEnd = calculateSwipeSeekTarget(
            startPosMs = 110_000L,
            durationMs = 120_000L,
            dragDxPx = 540f,
            containerWidthPx = 1080f
        )
        assertEquals(120_000L, clampEnd.targetPositionMs)
        assertEquals(10_000L, clampEnd.deltaMs)
    }

    @Test
    fun parseJumpTimestampToMs_parsesHhMmSsAndClamps() {
        assertEquals(3_723_000L, parseJumpTimestampToMs("01:02:03"))
        assertEquals(85_000L, parseJumpTimestampToMs("1:25"))
        assertEquals(45_000L, parseJumpTimestampToMs("45"))
        assertEquals(120_000L, parseJumpTimestampToMs("05:00", maxDurationMs = 120_000L))
        assertNull(parseJumpTimestampToMs(""))
        assertNull(parseJumpTimestampToMs("01:75"))
        assertNull(parseJumpTimestampToMs("1:2:3:4"))
        assertNull(parseJumpTimestampToMs("abc"))
    }

    @Test
    fun chapterParser_parsesMp4ChplVersionsAndMkvEbml() {
        // Version 0 chpl: version(1)=0, flags(3)=0, count(1)=2
        val t1 = "Intro".toByteArray(Charsets.UTF_8)
        val t2 = "Act I".toByteArray(Charsets.UTF_8)
        val chplV0 = ByteBuffer.allocate(5 + (9 + t1.size) + (9 + t2.size))
            .order(ByteOrder.BIG_ENDIAN)
            .put(0).put(0).put(0).put(0) // version + flags
            .put(2) // count
            .putLong(0L).put(t1.size.toByte()).put(t1)
            .putLong(30_000L * 10_000L).put(t2.size.toByte()).put(t2)
            .array()

        val v0Chapters = ChapterParser.parseMp4Chpl(chplV0)
        assertEquals(2, v0Chapters.size)
        assertEquals("Intro", v0Chapters[0].title)
        assertEquals(0L, v0Chapters[0].startMs)
        assertEquals(30_000L, v0Chapters[0].endMs)
        assertEquals("Act I", v0Chapters[1].title)
        assertEquals(30_000L, v0Chapters[1].startMs)

        // Version 1 chpl: version(1)=1, flags(3)=0, reserved(4)=0, count(1)=1
        val t3 = "Finale".toByteArray(Charsets.UTF_8)
        val chplV1 = ByteBuffer.allocate(9 + 9 + t3.size)
            .order(ByteOrder.BIG_ENDIAN)
            .put(1).put(0).put(0).put(0)
            .putInt(0)
            .put(1)
            .putLong(90_000L * 10_000L).put(t3.size.toByte()).put(t3)
            .array()

        val v1Chapters = ChapterParser.parseMp4Chpl(chplV1)
        assertEquals(1, v1Chapters.size)
        assertEquals("Finale", v1Chapters[0].title)
        assertEquals(90_000L, v1Chapters[0].startMs)

        // Synthetic MKV Chapters payload: EditionEntry(0x45B9) -> ChapterAtom(0xB6)
        fun ebmlElem(id: ByteArray, body: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(id)
            out.write(0x80 or body.size) // 1-byte VINT size (<127)
            out.write(body)
            return out.toByteArray()
        }
        val chapStr = ebmlElem(byteArrayOf(0x85.toByte()), "Prologue".toByteArray(Charsets.UTF_8))
        val disp = ebmlElem(byteArrayOf(0x80.toByte()), chapStr)
        val timeStartNs = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(12_500L * 1_000_000L).array()
        val timeEndNs = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(45_000L * 1_000_000L).array()
        val tsElem = ebmlElem(byteArrayOf(0x91.toByte()), timeStartNs)
        val teElem = ebmlElem(byteArrayOf(0x92.toByte()), timeEndNs)
        val atomBody = ByteArrayOutputStream().apply {
            write(tsElem); write(teElem); write(disp)
        }.toByteArray()
        val atom = ebmlElem(byteArrayOf(0xB6.toByte()), atomBody)
        val edition = ebmlElem(byteArrayOf(0x45, 0xB9.toByte()), atom)

        val mkvChapters = ChapterParser.parseMkvChapters(edition)
        assertEquals(1, mkvChapters.size)
        assertEquals("Prologue", mkvChapters[0].title)
        assertEquals(12_500L, mkvChapters[0].startMs)
        assertEquals(45_000L, mkvChapters[0].endMs)
    }

    @Test
    fun watchedFractionAndNewBadge_computeExpectedStates() {
        assertEquals(0f, computeWatchedFraction(0L, 100_000L), 0.001f)
        assertEquals(0.5f, computeWatchedFraction(50_000L, 100_000L), 0.001f)
        assertEquals(1f, computeWatchedFraction(150_000L, 100_000L), 0.001f)
        assertEquals(0f, computeWatchedFraction(10_000L, 0L), 0.001f)

        val now = 1_700_000_000L
        assertTrue(isMediaNewBadge(dateAddedSec = now - 3600L, lastPositionMs = 0L, nowSec = now))
        assertFalse(isMediaNewBadge(dateAddedSec = now - 3600L, lastPositionMs = 5_000L, nowSec = now))
        assertFalse(isMediaNewBadge(dateAddedSec = now - (10L * 24L * 3600L), lastPositionMs = 0L, nowSec = now))
    }

    @Test
    fun videoQueueManager_supportsPlayNextAddToQueueReorderAndClear() {
        fun sampleVideo(idx: Int) = MediaItemModel(
            id = idx.toLong(),
            uri = "content://media/$idx",
            title = "Video $idx",
            artist = "Pixash",
            album = "Movies",
            albumArtUri = null,
            durationMs = 60_000L,
            sizeBytes = 1024L,
            dateAddedSec = 1000L,
            folderName = "Movies",
            folderPath = "/Movies",
            mimeType = "video/mp4",
            isVideo = true,
            formatLabel = "MP4"
        )

        val mgr = VideoQueueManager()
        val v1 = sampleVideo(1)
        val v2 = sampleVideo(2)
        val v3 = sampleVideo(3)
        val v4 = sampleVideo(4)

        mgr.setQueue(listOf(v1, v2, v3), currentIndex = 0)
        mgr.playNext(v4)
        assertEquals(listOf(v1, v4, v2, v3), mgr.state.value.queue)
        assertEquals(0, mgr.state.value.currentIndex)

        // Duplicate addToQueue should be ignored
        mgr.addToQueue(v2)
        assertEquals(4, mgr.state.value.queue.size)

        // Move current item (index 0 -> 2)
        mgr.reorder(fromIndex = 0, toIndex = 2)
        assertEquals(listOf(v4, v2, v1, v3), mgr.state.value.queue)
        assertEquals(2, mgr.state.value.currentIndex)

        mgr.removeAt(1)
        assertEquals(listOf(v4, v1, v3), mgr.state.value.queue)
        assertEquals(1, mgr.state.value.currentIndex)

        mgr.clearQueueKeepingCurrent()
        assertEquals(listOf(v1), mgr.state.value.queue)
        assertEquals(0, mgr.state.value.currentIndex)
    }

    @Test
    fun classifyStreamType_detectsHlsDashRtspFtpSmbAndHttp() {
        assertEquals(StreamType.HLS, classifyStreamType("https://example.com/live/master.m3u8?token=abc"))
        assertEquals(StreamType.DASH, classifyStreamType("https://cdn.example.org/stream/manifest.mpd"))
        assertEquals(StreamType.RTSP, classifyStreamType("rtsp://192.168.1.25:554/stream1"))
        assertEquals(StreamType.FTP, classifyStreamType("ftp://192.168.1.10/Movies/film.mkv"))
        assertEquals(StreamType.SMB, classifyStreamType("smb://nas.local/Media/video.mp4"))
        assertEquals(StreamType.DIRECT_HTTP, classifyStreamType("https://example.com/video.mp4"))
    }

    @Test
    fun resolveFolderViewForTab_tracksSongsAndVideosIndependently() {
        assertFalse(resolveFolderViewForTab(MediaTab.SONGS, folderViewSongs = false, folderViewVideos = true))
        assertTrue(resolveFolderViewForTab(MediaTab.VIDEOS, folderViewSongs = false, folderViewVideos = true))
        assertFalse(resolveFolderViewForTab(MediaTab.PLAYLISTS, folderViewSongs = true, folderViewVideos = true))
        assertFalse(resolveFolderViewForTab(MediaTab.TELEGRAM, folderViewSongs = true, folderViewVideos = true))
        assertFalse(resolveFolderViewForTab(MediaTab.SETTINGS, folderViewSongs = true, folderViewVideos = true))

        assertTrue(resolveFolderViewForTab(MediaTab.SONGS, folderViewSongs = true, folderViewVideos = false))
        assertFalse(resolveFolderViewForTab(MediaTab.VIDEOS, folderViewSongs = true, folderViewVideos = false))
    }

    @Test
    fun findMatchingVideoForAudio_matchesUriOrCleanTitle() {
        fun sampleItem(id: Long, uri: String, title: String, isVideo: Boolean) = MediaItemModel(
            id = id,
            uri = uri,
            title = title,
            artist = "Artist",
            album = "Album",
            albumArtUri = null,
            durationMs = 120_000L,
            sizeBytes = 2048L,
            dateAddedSec = 1000L,
            folderName = "Media",
            folderPath = "/Media",
            mimeType = if (isVideo) "video/mp4" else "audio/mpeg",
            isVideo = isVideo,
            formatLabel = if (isVideo) "MP4" else "MP3"
        )

        val videoByTitle = sampleItem(10L, "content://video/10", "Midnight City (Official Video)", isVideo = true)
        val otherVideo = sampleItem(11L, "content://video/11", "Another Clip", isVideo = true)
        val videos = listOf(otherVideo, videoByTitle)

        val audioExactBase = sampleItem(1L, "content://audio/1", "Midnight City", isVideo = false)
        assertEquals(videoByTitle, findMatchingVideoForAudio(audioExactBase, videos))

        val audioSameUri = sampleItem(2L, "content://video/11", "Unrelated Name", isVideo = false)
        assertEquals(otherVideo, findMatchingVideoForAudio(audioSameUri, videos))

        val audioNoMatch = sampleItem(3L, "content://audio/3", "Acoustic Demo", isVideo = false)
        assertNull(findMatchingVideoForAudio(audioNoMatch, videos))
        assertNull(findMatchingVideoForAudio(null, videos))
    }

    @Test
    fun shouldAllowVideoPip_requiresOpenVideoScreenAndActiveVideoPlayback() {
        assertTrue(
            shouldAllowVideoPip(
                autoPipEnabled = true,
                isPlaying = true,
                backgroundAudioOnly = false,
                isVideoScreenOpen = true
            )
        )
        assertFalse(
            shouldAllowVideoPip(
                autoPipEnabled = true,
                isPlaying = true,
                backgroundAudioOnly = false,
                isVideoScreenOpen = false
            )
        )
        assertFalse(
            shouldAllowVideoPip(
                autoPipEnabled = false,
                isPlaying = true,
                backgroundAudioOnly = false,
                isVideoScreenOpen = true
            )
        )
        assertFalse(
            shouldAllowVideoPip(
                autoPipEnabled = true,
                isPlaying = false,
                backgroundAudioOnly = false,
                isVideoScreenOpen = true
            )
        )
        assertFalse(
            shouldAllowVideoPip(
                autoPipEnabled = true,
                isPlaying = true,
                backgroundAudioOnly = true,
                isVideoScreenOpen = true
            )
        )
    }

    @Test
    fun shouldPauseVideoControlsAutoHide_staysVisibleWhileMenuScrubOrHudActive() {
        assertFalse(
            shouldPauseVideoControlsAutoHide(
                isLocked = false,
                isPlaying = true,
                backgroundAudioOnly = false,
                hasActiveGestureHud = false,
                isSeekBarScrubbing = false,
                hasOpenMenuOrSheetOrDialog = false,
                hasError = false
            )
        )
        assertTrue(
            shouldPauseVideoControlsAutoHide(
                isLocked = false,
                isPlaying = true,
                backgroundAudioOnly = false,
                hasActiveGestureHud = false,
                isSeekBarScrubbing = false,
                hasOpenMenuOrSheetOrDialog = true,
                hasError = false
            )
        )
        assertTrue(
            shouldPauseVideoControlsAutoHide(
                isLocked = false,
                isPlaying = true,
                backgroundAudioOnly = false,
                hasActiveGestureHud = false,
                isSeekBarScrubbing = true,
                hasOpenMenuOrSheetOrDialog = false,
                hasError = false
            )
        )
        assertTrue(
            shouldPauseVideoControlsAutoHide(
                isLocked = false,
                isPlaying = true,
                backgroundAudioOnly = false,
                hasActiveGestureHud = true,
                isSeekBarScrubbing = false,
                hasOpenMenuOrSheetOrDialog = false,
                hasError = false
            )
        )
    }

    @Test
    fun volumeBoostOption_defaultsOffAndClampsBoostLevels() {
        assertEquals(VolumeBoostOption.OFF, UserPreferences().volumeBoostOption)
        assertEquals(100, VolumeBoostOption.OFF.maxPercent)
        assertEquals(100, VolumeBoostOption.OFF.clampVolumePercent(240))
        assertEquals(150, VolumeBoostOption.BOOST_150.clampVolumePercent(180))
        assertEquals(200, VolumeBoostOption.BOOST_200.clampVolumePercent(250))
        assertEquals(300, VolumeBoostOption.BOOST_300.clampVolumePercent(300))
        assertEquals(0, VolumeBoostOption.OFF.clampVolumePercent(-20))
    }

    @Test
    fun playerCustomizeConfig_defaultsAndAccentResolutionWorkCleanly() {
        val cfg = PlayerCustomizeConfig()
        assertEquals(PlayerLayoutStyle.CLASSIC, cfg.layoutStyle)
        assertEquals(PlayerBackgroundStyle.SOFT_GRADIENT, cfg.backgroundStyle)
        assertEquals(AccentColorMode.PRESET, cfg.accentColorMode)
        assertEquals(PlayButtonStyle.CIRCLE, cfg.playButtonStyle)
        assertTrue(PixashAccentPresets.isNotEmpty())

        val albumAccent = Color(0xFF123456)
        assertEquals(
            Color(PixashAccentPresets[0]),
            resolveCustomizedAccentColor(cfg, albumAccent)
        )
        assertEquals(
            albumAccent,
            resolveCustomizedAccentColor(cfg.copy(accentColorMode = AccentColorMode.ALBUM_ART), albumAccent)
        )
        assertEquals(
            Color(0xFFABCDEF),
            resolveCustomizedAccentColor(
                cfg.copy(accentColorMode = AccentColorMode.CUSTOM, customAccentArgb = 0xFFABCDEF),
                albumAccent
            )
        )
    }

    @Test
    fun renameAndFolderPreferences_preserveOriginalExtensionAndSchema() {
        assertEquals(
            "My Holiday Clip.mkv",
            MediaEditHelper.buildRenamedFileNameKeepingExtension(
                requestedName = "My Holiday Clip",
                originalDisplayName = "VID_001.mkv",
                originalFilePath = "/storage/emulated/0/Movies/VID_001.mkv",
                isVideo = true
            )
        )
        assertEquals(
            "Night Drive.mp3",
            MediaEditHelper.buildRenamedFileNameKeepingExtension(
                requestedName = "Night Drive.mp3",
                originalDisplayName = "track01.mp3",
                originalFilePath = "/storage/emulated/0/Music/track01.mp3",
                isVideo = false
            )
        )
        assertNull(
            MediaEditHelper.buildRenamedFileNameKeepingExtension(
                requestedName = ".mkv",
                originalDisplayName = "clip.mkv",
                originalFilePath = "",
                isVideo = true
            )
        )

        val pref = FolderPreferencesEntity(
            folderPath = "/storage/emulated/0/Movies",
            customDisplayName = "Cinema",
            isHidden = true,
            updatedAt = 1_700_000_000L
        )
        assertEquals("/storage/emulated/0/Movies", pref.folderPath)
        assertEquals("Cinema", pref.customDisplayName)
        assertTrue(pref.isHidden)
        assertEquals(7, PixashDatabase.MIGRATION_7_8.startVersion)
        assertEquals(8, PixashDatabase.MIGRATION_7_8.endVersion)
        assertEquals(8, PixashDatabase.MIGRATION_8_9.startVersion)
        assertEquals(9, PixashDatabase.MIGRATION_8_9.endVersion)
    }

    @Test
    fun computeVideoTargetBoxSizeDp_handlesAllSevenAspectModes() {
        val (fitW, fitH) = computeVideoTargetBoxSizeDp(800f, 400f, 1920, 1080, AspectRatioMode.FIT, 640f, 360f)
        assertEquals(400f, fitH, 0.5f)
        assertEquals(400f * (16f / 9f), fitW, 1f)

        val (fillW, fillH) = computeVideoTargetBoxSizeDp(800f, 400f, 1920, 1080, AspectRatioMode.FILL, 640f, 360f)
        assertEquals(800f, fillW, 0.5f)
        assertEquals(450f, fillH, 1f)

        val (stretchW, stretchH) = computeVideoTargetBoxSizeDp(800f, 400f, 1920, 1080, AspectRatioMode.STRETCH, 640f, 360f)
        assertEquals(800f, stretchW, 0.5f)
        assertEquals(400f, stretchH, 0.5f)

        val (r43W, r43H) = computeVideoTargetBoxSizeDp(800f, 400f, 1920, 1080, AspectRatioMode.RATIO_4_3, 640f, 360f)
        assertEquals(400f, r43H, 0.5f)
        assertEquals(533.3f, r43W, 1f)

        val (origW, origH) = computeVideoTargetBoxSizeDp(800f, 400f, 1920, 1080, AspectRatioMode.ORIGINAL, 320f, 180f)
        assertEquals(320f, origW, 0.5f)
        assertEquals(180f, origH, 0.5f)
    }

    @Test
    fun crashLogManager_formatsReportAndTrimsRollingLog() {
        val report = CrashLogManager.formatCrashReport(
            timestamp = "2026-11-15 01:00:00.000",
            appVersion = "1.0 (1)",
            androidVersion = "15 (API 35)",
            deviceModel = "Google Pixel",
            threadName = "main",
            stackTrace = "java.lang.IllegalStateException: Boom\n\tat com.example.Main.run(Main.kt:10)"
        )
        assertTrue(report.contains("App: 1.0 (1)"))
        assertTrue(report.contains("Thread: main"))
        assertTrue(report.contains("IllegalStateException: Boom"))

        val longLog = "line1\nline2\nline3\nline4\nline5\n"
        val trimmed = CrashLogManager.trimRollingLog(longLog, maxBytes = 14)
        assertTrue(trimmed.toByteArray(Charsets.UTF_8).size <= 14)
        assertTrue(trimmed.endsWith("line5\n"))
        assertEquals("", CrashLogManager.trimRollingLog(longLog, maxBytes = 0))
    }

    @Test
    fun shouldSkipObserverRescan_enforcesCooldownAndScanningGuard() {
        // Skip while scan is active
        assertTrue(shouldSkipObserverRescan(nowMs = 20_000L, lastScanCompletedAtMs = 0L, isScanning = true))
        // Do not skip on first scan
        assertFalse(shouldSkipObserverRescan(nowMs = 10_000L, lastScanCompletedAtMs = 0L, isScanning = false))
        // Skip within 5000ms cooldown
        assertTrue(shouldSkipObserverRescan(nowMs = 14_999L, lastScanCompletedAtMs = 10_000L, isScanning = false, minCooldownMs = 5_000L))
        // Allow after 5000ms cooldown
        assertFalse(shouldSkipObserverRescan(nowMs = 15_000L, lastScanCompletedAtMs = 10_000L, isScanning = false, minCooldownMs = 5_000L))
    }

    @Test
    fun videoErrorRecovery_retriesThenFallsBackToSoftwareThenShowsUi() {
        assertEquals(
            VideoRecoveryAction.RETRY_SAME_DECODER,
            decideVideoRecoveryAction(retryStage = 0, currentDecoderMode = VideoDecoderMode.HARDWARE)
        )
        assertEquals(
            VideoRecoveryAction.SWITCH_TO_SOFTWARE,
            decideVideoRecoveryAction(retryStage = 1, currentDecoderMode = VideoDecoderMode.HARDWARE)
        )
        assertEquals(
            VideoRecoveryAction.SHOW_ERROR_UI,
            decideVideoRecoveryAction(retryStage = 1, currentDecoderMode = VideoDecoderMode.SOFTWARE)
        )
        assertEquals(
            VideoRecoveryAction.SHOW_ERROR_UI,
            decideVideoRecoveryAction(retryStage = 2, currentDecoderMode = VideoDecoderMode.HARDWARE)
        )
    }

    @Test
    fun prioritizeDecoderInfos_reordersWithoutDroppingFallbacks() {
        val codecs = listOf("c2.qti.avc.decoder", "c2.android.avc.decoder", "omx.google.h264.decoder")
        val isSw: (String) -> Boolean = { it.startsWith("c2.android.") || it.startsWith("omx.google.") }

        val hwOrder = prioritizeDecoderInfos(codecs, VideoDecoderMode.HARDWARE, isSw)
        assertEquals(listOf("c2.qti.avc.decoder", "c2.android.avc.decoder", "omx.google.h264.decoder"), hwOrder)

        val swOrder = prioritizeDecoderInfos(codecs, VideoDecoderMode.SOFTWARE, isSw)
        assertEquals(listOf("c2.android.avc.decoder", "omx.google.h264.decoder", "c2.qti.avc.decoder"), swOrder)
    }

    @Test
    fun shouldSkipObserverRescan_skipsWhileVideoIsPlaying() {
        assertTrue(
            shouldSkipObserverRescan(
                nowMs = 50_000L,
                lastScanCompletedAtMs = 10_000L,
                isScanning = false,
                minCooldownMs = 5_000L,
                isVideoPlaying = true
            )
        )
    }

    @Test
    fun crashLogManager_formatsNestedExceptionCauseChain() {
        val root = FileNotFoundException("open failed: ENOENT")
        val mid = IOException("Read failure at offset 4096", root)
        val top = IllegalStateException("Source error", mid)
        val formatted = CrashLogManager.formatExceptionCauseChain(top)
        assertTrue(formatted.contains("IllegalStateException: Source error"))
        assertTrue(formatted.contains("IOException: Read failure at offset 4096"))
        assertTrue(formatted.contains("FileNotFoundException: open failed: ENOENT"))
        assertEquals("Unknown cause", CrashLogManager.formatExceptionCauseChain(null))
    }

    @Test
    fun classifyPlaybackError_distinguishesMissingIoTransientAndDecoder() {
        assertEquals(
            PlaybackErrorCategory.MISSING_OR_NO_ACCESS,
            classifyPlaybackError(
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                IOException("wrapper", FileNotFoundException("gone"))
            )
        )
        assertEquals(
            PlaybackErrorCategory.MISSING_OR_NO_ACCESS,
            classifyPlaybackError(
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                SecurityException("permission denied")
            )
        )
        assertEquals(
            PlaybackErrorCategory.IO_TRANSIENT,
            classifyPlaybackError(
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                IOException("transient stall")
            )
        )
        assertEquals(
            PlaybackErrorCategory.DECODER_OR_FORMAT,
            classifyPlaybackError(
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                IllegalStateException("codec init")
            )
        )
    }

    @Test
    fun ioRetryDelays_match500ms1000ms2000msSchedule() {
        assertEquals(listOf(500L, 1000L, 2000L), IO_RETRY_DELAYS_MS.toList())
        assertEquals(500L, nextIoRetryDelayMs(0))
        assertEquals(1000L, nextIoRetryDelayMs(1))
        assertEquals(2000L, nextIoRetryDelayMs(2))
        assertNull(nextIoRetryDelayMs(3))
    }

    @Test
    fun localMediaUriDetection_neverTreatsLocalM3u8OrFileAsProxyTarget() {
        assertTrue(isLocalMediaUri("content://media/external/video/media/42"))
        assertTrue(isLocalMediaUri("file:///storage/emulated/0/Movies/playlist.m3u8"))
        assertTrue(isLocalMediaUri("/storage/emulated/0/Movies/clip.mp4"))
        assertFalse(isLocalMediaUri("https://cdn.example.com/live/master.m3u8"))
        assertFalse(isLocalMediaUri("smb://nas.local/movies/clip.mkv"))

        val item = MediaItemModel(
            id = 42L,
            uri = "content://media/external/video/media/42",
            title = "Clip",
            artist = "",
            album = "",
            albumArtUri = null,
            durationMs = 10_000L,
            sizeBytes = 1024L,
            dateAddedSec = 100L,
            folderName = "Movies",
            folderPath = "/Movies",
            mimeType = "video/mp4",
            isVideo = true,
            formatLabel = "MP4",
            filePath = "/storage/emulated/0/Movies/Clip.mp4"
        )
        assertEquals("content://media/external/video/media/42", resolvePreferredLocalUri(item))
    }

    @Test
    fun computeVideoLoadControlConfig_scalesBufferByResolutionAndBitrate() {
        val sd = computeVideoLoadControlConfig(width = 1280, height = 720, bitrateKbps = 2_500)
        assertEquals(15_000, sd.minBufferMs)
        assertEquals(50_000, sd.maxBufferMs)
        assertEquals(2_500, sd.bufferForPlaybackMs)
        assertEquals(5_000, sd.bufferForPlaybackAfterRebufferMs)
        assertTrue(sd.prioritizeTimeOverSizeThresholds)
        assertEquals(32 * 1024 * 1024, sd.targetBufferBytes)

        val hd1080 = computeVideoLoadControlConfig(width = 1920, height = 1080, bitrateKbps = 10_000)
        assertEquals(48 * 1024 * 1024, hd1080.targetBufferBytes)

        val uhd4k = computeVideoLoadControlConfig(width = 3840, height = 2160, bitrateKbps = 25_000)
        assertEquals(64 * 1024 * 1024, uhd4k.targetBufferBytes)
    }

    @Test
    fun damagedVideoRecovery_skipsForwardProgressivelyAndHandsOverToLibVlcWithoutResettingToZero() {
        val varintErr = IllegalStateException("No valid varint length mask found")
        assertTrue(isContainerOrParseError(PlaybackException.ERROR_CODE_IO_UNSPECIFIED, varintErr))
        assertTrue(isContainerOrParseError(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, null))
        assertEquals(listOf(2_000L, 5_000L, 10_000L, 30_000L, 60_000L), DAMAGED_FORWARD_SKIP_OFFSETS_MS.toList())
        assertEquals(DamagedVideoAction.SKIP_AUTO, UserPreferences().damagedVideoAction)

        val anchorMs = 758_000L // 12:38
        val expectedOffsets = listOf(2_000L, 5_000L, 10_000L, 30_000L, 60_000L)
        expectedOffsets.forEachIndexed { idx, offset ->
            val attempt = idx + 1
            val plan = computeSmartRetryPlan(
                attemptNumber = attempt,
                currentPositionMs = anchorMs + (idx * 1_000L),
                errorCode = PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                isParseError = true,
                damagedVideoAction = DamagedVideoAction.SKIP_AUTO,
                damagedAnchorMs = anchorMs,
                durationMs = 3_600_000L
            )
            assertEquals(SmartRetryAction.REPREPARE_AT_POSITION, plan.action)
            assertEquals(anchorMs + offset, plan.targetPositionMs)
            assertFalse(plan.enableTolerantExtractors)
            assertFalse(plan.markSeekBroken)
        }

        // After +60s fails, hand over to libVLC at the same anchor position (never 0)
        val handover = computeSmartRetryPlan(
            attemptNumber = 6,
            currentPositionMs = anchorMs + 60_000L,
            errorCode = PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            isParseError = true,
            damagedVideoAction = DamagedVideoAction.SKIP_AUTO,
            damagedAnchorMs = anchorMs,
            durationMs = 3_600_000L
        )
        assertEquals(SmartRetryAction.SWITCH_TO_COMPAT_ENGINE, handover.action)
        assertEquals(anchorMs, handover.targetPositionMs)

        // USE_COMPAT_ENGINE switches directly to libVLC on attempt 1
        val directCompat = computeSmartRetryPlan(
            attemptNumber = 1,
            currentPositionMs = anchorMs,
            errorCode = PlaybackException.ERROR_CODE_DECODING_FAILED,
            isParseError = false,
            damagedVideoAction = DamagedVideoAction.USE_COMPAT_ENGINE,
            damagedAnchorMs = anchorMs,
            durationMs = 3_600_000L
        )
        assertEquals(SmartRetryAction.SWITCH_TO_COMPAT_ENGINE, directCompat.action)
        assertEquals(anchorMs, directCompat.targetPositionMs)

        // Unsupported container goes directly to compatibility engine on attempt 1
        val unsupported = computeSmartRetryPlan(
            attemptNumber = 1,
            currentPositionMs = 30_000L,
            errorCode = PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            isParseError = true,
            damagedAnchorMs = 30_000L,
            durationMs = 300_000L
        )
        assertEquals(SmartRetryAction.SWITCH_TO_COMPAT_ENGINE, unsupported.action)
        assertEquals(30_000L, unsupported.targetPositionMs)
    }

    @Test
    fun findNextSafePosition_proactivelySkipsSingleAndAdjacentDamagedRanges() {
        val ranges = listOf(
            DamagedVideoRangeEntity(id = 1, mediaUri = "content://v/1", startMs = 60_000L, endMs = 70_000L),
            DamagedVideoRangeEntity(id = 2, mediaUri = "content://v/1", startMs = 70_200L, endMs = 85_000L),
            DamagedVideoRangeEntity(id = 3, mediaUri = "content://v/1", startMs = 150_000L, endMs = 160_000L)
        )
        assertNull(findNextSafePosition(20_000L, ranges, 300_000L))
        // Approaching within 500ms of first range chains smoothly past adjacent range to 85_000ms
        assertEquals(85_000L, findNextSafePosition(59_600L, ranges, 300_000L))
        // Inside third range jumps cleanly to 160_000ms
        assertEquals(160_000L, findNextSafePosition(154_000L, ranges, 300_000L))
        // After end of third range does not re-skip
        assertNull(findNextSafePosition(160_500L, ranges, 300_000L))
    }

    @Test
    fun audioDecoderFailure_detectsAudioCodecAndSelectsUntriedTrack() {
        val audioErr = IllegalStateException("MediaCodecAudioRenderer error, format=audio/mp4a-latm")
        assertTrue(isAudioDecoderFailure(PlaybackException.ERROR_CODE_DECODING_FAILED, audioErr))
        assertFalse(
            isAudioDecoderFailure(
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                IllegalStateException("MediaCodecVideoRenderer error, format=video/hevc")
            )
        )

        val tracks = listOf(
            "0:0" to true,
            "1:0" to false,
            "2:0" to false
        )
        val next = nextUntriedAudioTrack(
            tracks = tracks,
            isSelected = { it.second },
            trackKey = { it.first },
            triedKeys = setOf("0:0")
        )
        assertEquals("1:0", next?.first)
    }

    @Test
    fun buildPlaybackErrorDetails_includesCauseChainAndRecoveryStep() {
        val details = CrashLogManager.buildPlaybackErrorDetails(
            errorCodeName = "ERROR_CODE_IO_UNSPECIFIED",
            errorCode = PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            throwable = IllegalStateException("No valid varint length mask found"),
            mediaUri = "content://media/external/video/media/99",
            positionFormatted = "12:38",
            durationFormatted = "03:04:00",
            elapsedPlaybackSeconds = 3L,
            decoderLabel = "HW",
            attemptCount = 3,
            recoveryStep = "Retry #3: Auto-switched to compatibility engine (libVLC)"
        )
        assertTrue(details.contains("Cause: IllegalStateException: No valid varint length mask found"))
        assertTrue(details.contains("Recovery step: Retry #3: Auto-switched to compatibility engine (libVLC)"))
    }

    @Test
    fun decideForegroundServiceDispatch_neverStartsForegroundWhenPausedOrForegroundOnly() {
        // Paused or idle -> NEVER startForegroundService
        assertEquals(
            ForegroundDispatchAction.NONE,
            decideForegroundServiceDispatch(
                isForegroundActive = false,
                isPlaying = false,
                audioOnlyMode = true,
                inPipMode = false
            )
        )
        // Playing in normal foreground player -> NEVER startForegroundService
        assertEquals(
            ForegroundDispatchAction.NONE,
            decideForegroundServiceDispatch(
                isForegroundActive = false,
                isPlaying = true,
                audioOnlyMode = false,
                inPipMode = false
            )
        )
        // Playing in audio-only background or PiP -> start foreground
        assertEquals(
            ForegroundDispatchAction.START_FOREGROUND,
            decideForegroundServiceDispatch(
                isForegroundActive = false,
                isPlaying = true,
                audioOnlyMode = true,
                inPipMode = false
            )
        )
        assertEquals(
            ForegroundDispatchAction.START_FOREGROUND,
            decideForegroundServiceDispatch(
                isForegroundActive = false,
                isPlaying = true,
                audioOnlyMode = false,
                inPipMode = true
            )
        )
        // Already foreground active -> UPDATE_SERVICE (never re-calls startForegroundService)
        assertEquals(
            ForegroundDispatchAction.UPDATE_SERVICE,
            decideForegroundServiceDispatch(
                isForegroundActive = true,
                isPlaying = false,
                audioOnlyMode = true,
                inPipMode = false
            )
        )
        // Exiting audio-only and PiP -> schedule debounced stop
        assertEquals(
            ForegroundDispatchAction.SCHEDULE_STOP,
            decideForegroundServiceDispatch(
                isForegroundActive = true,
                isPlaying = true,
                audioOnlyMode = false,
                inPipMode = false
            )
        )
    }

    @Test
    fun seekClampingAndDefaultExtractorConfig_preserveNonZeroTargets() {
        // Normal default extractors must NOT enable constant bitrate seeking or disable cue seeking
        val defaultFactory = buildVideoExtractorsFactory(useTolerantExtractors = false)
        val tolerantFactory = buildVideoExtractorsFactory(useTolerantExtractors = true)
        val defaultMkvField = runCatching {
            defaultFactory.javaClass.getDeclaredField("matroskaFlags").apply { isAccessible = true }.getInt(defaultFactory)
        }.getOrNull()
        val tolerantMkvField = runCatching {
            tolerantFactory.javaClass.getDeclaredField("matroskaFlags").apply { isAccessible = true }.getInt(tolerantFactory)
        }.getOrNull()
        if (defaultMkvField != null && tolerantMkvField != null) {
            assertEquals(0, defaultMkvField and MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES)
            assertTrue((tolerantMkvField and MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES) != 0)
        }

        // Seeking to 02:00 (120_000ms) on a 10m MP4 or MKV must stay 120_000ms and never reset to 0
        assertEquals(120_000L, clampSeekTargetMs(120_000L, 600_000L))
        assertEquals(120_000L, clampSeekTargetMs(120_000L, C.TIME_UNSET))
        assertEquals(600_000L, clampSeekTargetMs(999_999L, 600_000L))
        assertEquals(0L, clampSeekTargetMs(C.TIME_UNSET, 600_000L))
        assertEquals(0L, clampSeekTargetMs(-5_000L, 600_000L))
    }

    @Test
    fun audioSessionSerializationAndRestoration_handlesValidMissingAndAllMissingTracks() = runTest {
        fun sampleSong(idx: Int) = MediaItemModel(
            id = idx.toLong(),
            uri = "content://media/external/audio/media/$idx",
            title = "Track $idx",
            artist = "Artist $idx",
            album = "Album",
            albumArtUri = null,
            durationMs = 210_000L,
            sizeBytes = 4_000_000L,
            dateAddedSec = 1000L + idx,
            folderName = "Music",
            folderPath = "/Music",
            mimeType = "audio/mpeg",
            isVideo = false,
            formatLabel = "MP3"
        )

        val queue = listOf(sampleSong(1), sampleSong(2), sampleSong(3))
        val encoded = encodeAudioQueueJson(queue)
        val decoded = decodeAudioQueueJson(encoded)
        assertEquals(queue, decoded)

        // All files readable -> preserves index 1 and saved position 42_500ms
        val exactRestore = resolveRestoredAudioQueue(
            queue = decoded,
            savedIndex = 1,
            savedPositionMs = 42_500L,
            isReadable = { true }
        )
        assertNotNull(exactRestore)
        assertEquals(3, exactRestore!!.validQueue.size)
        assertEquals(1, exactRestore.startIndex)
        assertEquals(42_500L, exactRestore.startPositionMs)

        // Current track (index 1) deleted -> advances to next valid track (Track 3) at 0ms
        val skipMissing = resolveRestoredAudioQueue(
            queue = decoded,
            savedIndex = 1,
            savedPositionMs = 42_500L,
            isReadable = { uri -> !uri.endsWith("/2") }
        )
        assertNotNull(skipMissing)
        assertEquals(2, skipMissing!!.validQueue.size)
        assertEquals("Track 3", skipMissing.validQueue[skipMissing.startIndex].title)
        assertEquals(0L, skipMissing.startPositionMs)

        // Last track (index 2) deleted -> wraps to first valid track (Track 1) at 0ms
        val wrapMissing = resolveRestoredAudioQueue(
            queue = decoded,
            savedIndex = 2,
            savedPositionMs = 15_000L,
            isReadable = { uri -> !uri.endsWith("/3") }
        )
        assertNotNull(wrapMissing)
        assertEquals("Track 1", wrapMissing!!.validQueue[wrapMissing.startIndex].title)
        assertEquals(0L, wrapMissing.startPositionMs)

        // No files readable -> clears cleanly by returning null
        val allMissing = resolveRestoredAudioQueue(
            queue = decoded,
            savedIndex = 0,
            savedPositionMs = 10_000L,
            isReadable = { false }
        )
        assertNull(allMissing)
    }

    @Test
    fun userPreferences_restoreLastSessionDefaultsToTrue() {
        assertTrue(UserPreferences().restoreLastSessionOnLaunch)
    }

    @Test
    fun shouldFallbackToCompatAfterSeek_detectsStuckMkvSeekAndIgnoresNormalSeeks() {
        // Stalled at 0 when seeking to 01:00 -> triggers libVLC switch
        assertTrue(
            shouldFallbackToCompatAfterSeek(
                targetMs = 60_000L,
                actualPosMs = 0L,
                durationMs = 300_000L,
                isReadyOrPlaying = true,
                isEnded = false,
                hasError = false
            )
        )
        // Normal seek landed close to target -> stays on ExoPlayer
        assertFalse(
            shouldFallbackToCompatAfterSeek(
                targetMs = 60_000L,
                actualPosMs = 58_500L,
                durationMs = 300_000L,
                isReadyOrPlaying = true,
                isEnded = false,
                hasError = false
            )
        )
        // Seeking to 0 -> never switches
        assertFalse(
            shouldFallbackToCompatAfterSeek(
                targetMs = 0L,
                actualPosMs = 0L,
                durationMs = 300_000L,
                isReadyOrPlaying = true,
                isEnded = false,
                hasError = false
            )
        )
        // Ended or error -> never triggers seek fallback
        assertFalse(
            shouldFallbackToCompatAfterSeek(
                targetMs = 120_000L,
                actualPosMs = 0L,
                durationMs = 300_000L,
                isReadyOrPlaying = false,
                isEnded = true,
                hasError = false
            )
        )
    }

    @Test
    fun mediaItemModel_preformatsDisplayStringsAndRoundTripsJson() {
        val video = MediaItemModel(
            id = 42L,
            uri = "content://media/external/video/media/42",
            title = "Sample Movie",
            artist = "Movies",
            album = "Downloads",
            albumArtUri = null,
            durationMs = 125_000L,
            sizeBytes = 5_242_880L,
            dateAddedSec = 1_700_000_000L,
            folderName = "Movies",
            folderPath = "/Movies",
            mimeType = "video/x-matroska",
            width = 1920,
            height = 1080,
            isVideo = true,
            formatLabel = "1080p • MKV"
        )
        assertEquals("2:05", video.formattedDuration)
        assertEquals("5.0 MB", video.formattedSize)
        assertEquals("Movies • 5.0 MB", video.videoGridSubtitle)
        assertEquals("1080p • MKV • Movies • 5.0 MB", video.videoListSubtitle)

        val decoded = decodeAudioQueueJson(encodeAudioQueueJson(listOf(video)))
        assertEquals(listOf(video), decoded)
        assertEquals("2:05", decoded.first().formattedDuration)
    }

    @Test
    fun telegramUriAndMediaFilters_handleVideoAudioDocumentsCorrectly() {
        assertTrue(com.example.data.telegram.isPlayableTelegramDocument("movie.mkv", "application/octet-stream"))
        assertTrue(com.example.data.telegram.isVideoTelegramMedia("movie.mkv", "application/octet-stream"))
        assertEquals("video/x-matroska", com.example.data.telegram.inferTelegramMimeType("movie.mkv", "application/octet-stream", true))

        assertTrue(com.example.data.telegram.isPlayableTelegramDocument("song.flac", "application/octet-stream"))
        assertFalse(com.example.data.telegram.isVideoTelegramMedia("song.flac", "application/octet-stream"))
        assertEquals("audio/flac", com.example.data.telegram.inferTelegramMimeType("song.flac", "application/octet-stream", false))

        assertFalse(com.example.data.telegram.isPlayableTelegramDocument("notes.pdf", "application/pdf"))
        assertFalse(com.example.data.telegram.isPlayableTelegramDocument("installer.apk", "application/vnd.android.package-archive"))

        val uri = com.example.data.telegram.buildTelegramUri(
            chatId = -100123456L,
            messageId = 9876L,
            fileId = 42,
            sizeBytes = 123_456_789L,
            mimeType = "video/x-matroska",
            fileName = "Sample Clip.mkv"
        )
        val parsed = com.example.data.telegram.parseTelegramUri(uri)
        assertNotNull(parsed)
        assertEquals(-100123456L, parsed?.chatId)
        assertEquals(9876L, parsed?.messageId)
        assertEquals(42, parsed?.fileId)
        assertEquals(123_456_789L, parsed?.sizeBytes)
        assertEquals("video/x-matroska", parsed?.mimeType)
        assertEquals("Sample Clip.mkv", parsed?.fileName)
    }

    @Test
    fun telegramSortingFloodWaitAndCredentialValidation_workAsExpected() {
        val ch1 = com.example.data.local.TelegramChannelEntity(
            chatId = 1L, title = "Alpha Movies", chatType = "CHANNEL",
            isPinned = false, hasUnseen = false, lastMessageDateSec = 200L
        )
        val ch2 = com.example.data.local.TelegramChannelEntity(
            chatId = 2L, title = "Zeta Audio", chatType = "CHANNEL",
            isPinned = true, hasUnseen = false, lastMessageDateSec = 100L
        )
        val ch3 = com.example.data.local.TelegramChannelEntity(
            chatId = 3L, title = "New Drops", chatType = "CHANNEL",
            isPinned = false, hasUnseen = true, lastMessageDateSec = 150L
        )
        val orderedChannels = com.example.data.telegram.sortAndFilterTelegramChannels(listOf(ch1, ch2, ch3), "")
        assertEquals(listOf(2L, 3L, 1L), orderedChannels.map { it.chatId })
        assertEquals(
            listOf(1L),
            com.example.data.telegram.sortAndFilterTelegramChannels(listOf(ch1, ch2, ch3), "alpha").map { it.chatId }
        )

        val m1 = com.example.data.local.TelegramMediaEntity(
            messageKey = "1_1", chatId = 1L, messageId = 1L, fileId = 10,
            title = "B Track", fileName = "b.mp3", mimeType = "audio/mpeg",
            isVideo = false, sizeBytes = 500L, dateSec = 100L
        )
        val m2 = com.example.data.local.TelegramMediaEntity(
            messageKey = "1_2", chatId = 1L, messageId = 2L, fileId = 11,
            title = "A Movie", fileName = "a.mkv", mimeType = "video/x-matroska",
            isVideo = true, sizeBytes = 5000L, dateSec = 200L
        )
        val byDateDesc = com.example.data.telegram.sortAndFilterTelegramMedia(
            listOf(m1, m2), com.example.data.model.SortOption.DATE, com.example.data.model.SortOrder.DESC, ""
        )
        assertEquals(listOf(2L, 1L), byDateDesc.map { it.messageId })
        val byNameAsc = com.example.data.telegram.sortAndFilterTelegramMedia(
            listOf(m1, m2), com.example.data.model.SortOption.NAME, com.example.data.model.SortOrder.ASC, ""
        )
        assertEquals(listOf(2L, 1L), byNameAsc.map { it.messageId })

        assertEquals(42, com.example.data.telegram.parseFloodWaitSeconds("FLOOD_WAIT_42"))
        assertEquals(15, com.example.data.telegram.parseFloodWaitSeconds("Too Many Requests: retry after 15"))
        assertNull(com.example.data.telegram.parseFloodWaitSeconds("Bad Request"))

        assertTrue(com.example.data.telegram.TelegramCredentialsStore.isValidApiHash("0123456789abcdef0123456789abcdef"))
        assertFalse(com.example.data.telegram.TelegramCredentialsStore.isValidApiHash("short"))
        assertEquals("12••••78", com.example.data.telegram.TelegramCredentialsStore.maskApiId(12345678))
        assertEquals("••••", com.example.data.telegram.TelegramCredentialsStore.maskApiId(1234))
    }

    @Test
    fun telegramPlaybackQueue_playAllAndShuffleAndChannelQueueing_workCorrectly() {
        fun sampleItem(key: String, title: String, isVideo: Boolean) = com.example.ui.viewmodel.TelegramMediaDisplayItem(
            messageKey = key,
            chatId = -1001L,
            messageId = key.substringAfter("_").toLong(),
            title = title,
            caption = "",
            fileName = "$title.${if (isVideo) "mkv" else "mp3"}",
            channelTitle = "Cinema",
            isVideo = isVideo,
            typeLabel = if (isVideo) "MKV" else "MP3",
            mimeType = if (isVideo) "video/x-matroska" else "audio/mpeg",
            formattedDuration = "1:00",
            formattedSize = "10 MB",
            formattedDate = "Today",
            thumbnailPath = null,
            miniThumbnailBase64 = null,
            isDownloaded = false,
            mediaModel = MediaItemModel(
                id = key.hashCode().toLong(),
                uri = "tg://-1001/${key.substringAfter("_")}/1",
                title = title,
                artist = "Cinema",
                album = "Telegram",
                albumArtUri = null,
                durationMs = 60_000L,
                sizeBytes = 10_000_000L,
                dateAddedSec = 100L,
                folderName = "Cinema",
                folderPath = "tg://-1001",
                mimeType = if (isVideo) "video/x-matroska" else "audio/mpeg",
                isVideo = isVideo,
                formatLabel = if (isVideo) "MKV" else "MP3"
            )
        )

        val items = listOf(
            sampleItem("1_10", "Video One", true),
            sampleItem("1_11", "Audio Track", false),
            sampleItem("1_12", "Video Two", true),
            sampleItem("1_13", "Video Three", true)
        )

        val fromSecondVideo = com.example.ui.viewmodel.buildChannelPlayQueue(items, startMessageKey = "1_12")
        assertNotNull(fromSecondVideo)
        assertTrue(fromSecondVideo!!.isVideo)
        assertEquals(listOf("Video One", "Video Two", "Video Three"), fromSecondVideo.queue.map { it.title })
        assertEquals(1, fromSecondVideo.startIndex)

        val playAll = com.example.ui.viewmodel.buildChannelPlayQueue(items, startMessageKey = null, shuffle = false)
        assertNotNull(playAll)
        assertEquals(3, playAll!!.queue.size)
        assertEquals(0, playAll.startIndex)

        val shuffled = com.example.ui.viewmodel.buildChannelPlayQueue(items, startMessageKey = null, shuffle = true)
        assertNotNull(shuffled)
        assertEquals(setOf("Video One", "Video Two", "Video Three"), shuffled!!.queue.map { it.title }.toSet())
    }

    @Test
    fun telegramDownloadStateBufferProgressLinksAndErrors_behaveSafely() {
        val dl = com.example.data.telegram.TelegramDownloadItemState(
            messageKey = "1_2",
            fileId = 99,
            title = "Clip",
            totalBytes = 1000L,
            downloadedBytes = 250L,
            status = com.example.data.telegram.TelegramDownloadStatus.DOWNLOADING
        )
        assertEquals(0.25f, dl.progress, 0.001f)

        val buf = com.example.data.telegram.TelegramStreamBufferState(
            totalBytes = 2000L,
            downloadedBytes = 1000L,
            isBuffering = true
        )
        assertEquals(0.5f, buf.progress, 0.001f)

        assertEquals(
            "https://t.me/c/1234567890/42",
            com.example.data.telegram.buildFallbackTelegramMessageLink(-1001234567890L, 42L shl 20)
        )
        assertNull(com.example.data.telegram.buildFallbackTelegramMessageLink(12345L, 42L))

        assertTrue(com.example.data.telegram.isFileUnavailableTdError(400, "FILE_ID_INVALID"))
        assertTrue(com.example.data.telegram.isFileUnavailableTdError(404, "Not found"))
        assertFalse(com.example.data.telegram.isFileUnavailableTdError(429, "FLOOD_WAIT_10"))

        val streamEx = com.example.data.telegram.TelegramStreamException(
            message = "Expired",
            isExpired = true
        )
        val wrapped = RuntimeException(IOException(streamEx))
        assertEquals(streamEx, com.example.data.telegram.extractTelegramStreamException(wrapped))
    }

    @Test
    fun mediaTabFiveTabsAndStartupEmptyGate_workAsExpected() {
        assertEquals(
            listOf(
                MediaTab.SONGS,
                MediaTab.VIDEOS,
                MediaTab.PLAYLISTS,
                MediaTab.TELEGRAM,
                MediaTab.SETTINGS
            ),
            MediaTab.entries
        )
        assertEquals(MediaTab.SONGS, com.example.data.repository.parseMediaTab("SEARCH"))
        assertEquals(MediaTab.TELEGRAM, com.example.data.repository.parseMediaTab("TELEGRAM"))
        assertEquals(MediaTab.VIDEOS, com.example.data.repository.parseMediaTab("VIDEOS"))

        assertFalse(
            com.example.ui.viewmodel.shouldShowEmptyLibraryState(
                isEmpty = true,
                isPermissionDenied = false,
                isScanning = true,
                hasLoadedCache = false,
                hasCompletedInitialScan = false
            )
        )
        assertFalse(
            com.example.ui.viewmodel.shouldShowEmptyLibraryState(
                isEmpty = true,
                isPermissionDenied = false,
                isScanning = false,
                hasLoadedCache = true,
                hasCompletedInitialScan = false
            )
        )
        assertTrue(
            com.example.ui.viewmodel.shouldShowEmptyLibraryState(
                isEmpty = true,
                isPermissionDenied = false,
                isScanning = false,
                hasLoadedCache = true,
                hasCompletedInitialScan = true
            )
        )
        assertFalse(
            com.example.ui.viewmodel.shouldShowEmptyLibraryState(
                isEmpty = false,
                isPermissionDenied = false,
                isScanning = false,
                hasLoadedCache = true,
                hasCompletedInitialScan = true
            )
        )
    }

    @Test
    fun scrollPositionsTaskRemovalAndSigningFingerprint_workCorrectly() {
        val initial = mapOf(
            com.example.data.model.ScrollTabKeys.SONGS to com.example.data.model.TabScrollPosition(12, 48),
            com.example.data.model.ScrollTabKeys.TELEGRAM_CHANNELS to com.example.data.model.TabScrollPosition(3, 15)
        )
        val encoded = com.example.data.repository.encodeScrollPositions(initial)
        val decoded = com.example.data.repository.decodeScrollPositions(encoded)
        assertEquals(initial, decoded)

        assertEquals(
            com.example.playback.TaskRemovedAction.KEEP_PLAYING,
            com.example.playback.resolveTaskRemovedDecision(hasPlayer = true, mediaItemCount = 2, playWhenReady = true)
        )
        assertEquals(
            com.example.playback.TaskRemovedAction.KEEP_PAUSED_WITH_GRACE,
            com.example.playback.resolveTaskRemovedDecision(hasPlayer = true, mediaItemCount = 2, playWhenReady = false)
        )
        assertEquals(
            com.example.playback.TaskRemovedAction.STOP_IMMEDIATELY,
            com.example.playback.resolveTaskRemovedDecision(hasPlayer = true, mediaItemCount = 0, playWhenReady = false)
        )

        val digest16 = com.example.util.SigningInfoHelper.formatSha256FingerprintPrefix16("pixash".toByteArray())
        assertEquals(16, digest16.length)
        assertTrue(digest16.all { it in '0'..'9' || it in 'A'..'F' })
    }

    @Test
    fun telegramStreamOnlyAndPlayedLists_workCorrectly() {
        assertEquals(11, PixashDatabase.MIGRATION_11_12.startVersion)
        assertEquals(12, PixashDatabase.MIGRATION_11_12.endVersion)

        // Low storage (< 500 MB free) clamps temp limit to 100 MB
        assertTrue(com.example.data.telegram.isLowDeviceStorageBytes(350L * 1024L * 1024L))
        assertFalse(com.example.data.telegram.isLowDeviceStorageBytes(600L * 1024L * 1024L))
        assertEquals(100, com.example.data.telegram.resolveEffectiveTempLimitMb(300, 250L * 1024L * 1024L))
        assertEquals(100, com.example.data.telegram.resolveEffectiveTempLimitMb(1024, 499L * 1024L * 1024L))
        assertEquals(500, com.example.data.telegram.resolveEffectiveTempLimitMb(500, 2000L * 1024L * 1024L))
        assertEquals(300, com.example.data.telegram.resolveEffectiveTempLimitMb(999, 2000L * 1024L * 1024L))

        // Bounded lookahead window (28 MB max or remaining file size)
        val lookaheadFull = com.example.data.telegram.computeStreamLookaheadLimit(0L, 500L * 1024L * 1024L)
        assertEquals(28L * 1024L * 1024L, lookaheadFull)
        val lookaheadTail = com.example.data.telegram.computeStreamLookaheadLimit(95L * 1024L * 1024L, 100L * 1024L * 1024L)
        assertEquals(5L * 1024L * 1024L, lookaheadTail)

        val p1 = com.example.data.local.TelegramPlayedItemEntity(
            messageKey = "-1001_10",
            chatId = -1001L,
            messageId = 10L,
            fileId = 55,
            title = "Zebra Song",
            fileName = "zebra.mp3",
            isVideo = false,
            mimeType = "audio/mpeg",
            channelTitle = "Alpha Radio",
            lastPlayedAt = 2000L,
            addedAt = 1000L
        )
        val p2 = com.example.data.local.TelegramPlayedItemEntity(
            messageKey = "-1002_20",
            chatId = -1002L,
            messageId = 20L,
            fileId = 66,
            title = "Alpha Track",
            fileName = "alpha.mp3",
            isVideo = false,
            mimeType = "audio/mpeg",
            channelTitle = "Zeta Club",
            lastPlayedAt = 5000L,
            addedAt = 500L
        )

        val byLastPlayed = com.example.data.telegram.sortAndFilterTelegramPlayedItems(
            listOf(p1, p2),
            com.example.data.model.TelegramPlayedSortOption.LAST_PLAYED,
            selectedChatId = null
        )
        assertEquals(listOf("-1002_20", "-1001_10"), byLastPlayed.map { it.messageKey })

        val byName = com.example.data.telegram.sortAndFilterTelegramPlayedItems(
            listOf(p1, p2),
            com.example.data.model.TelegramPlayedSortOption.NAME,
            selectedChatId = null
        )
        assertEquals(listOf("-1002_20", "-1001_10"), byName.map { it.messageKey })

        val byChannel = com.example.data.telegram.sortAndFilterTelegramPlayedItems(
            listOf(p1, p2),
            com.example.data.model.TelegramPlayedSortOption.CHANNEL,
            selectedChatId = null
        )
        assertEquals(listOf("-1001_10", "-1002_20"), byChannel.map { it.messageKey })

        val filteredByChannel = com.example.data.telegram.sortAndFilterTelegramPlayedItems(
            listOf(p1, p2),
            com.example.data.model.TelegramPlayedSortOption.LAST_PLAYED,
            selectedChatId = -1001L
        )
        assertEquals(listOf("-1001_10"), filteredByChannel.map { it.messageKey })

        val mappedModel = com.example.data.telegram.telegramPlayedItemToModel(p1)
        assertTrue(mappedModel.uri.startsWith("tg://"))
        assertEquals("", mappedModel.filePath)
        assertEquals(com.example.data.model.VirtualFolders.TELEGRAM_SONGS_PATH, mappedModel.folderPath)
    }
}
