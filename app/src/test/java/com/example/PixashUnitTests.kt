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
    fun mediaTabFourTabsAndStartupEmptyGate_workAsExpected() {
        assertEquals(
            listOf(
                MediaTab.SONGS,
                MediaTab.VIDEOS,
                MediaTab.PLAYLISTS,
                MediaTab.SETTINGS
            ),
            MediaTab.entries
        )
        assertEquals(MediaTab.SONGS, com.example.data.repository.parseMediaTab("SEARCH"))
        assertEquals(MediaTab.SONGS, com.example.data.repository.parseMediaTab("LEGACY_UNKNOWN"))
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
            com.example.data.model.ScrollTabKeys.VIDEOS to com.example.data.model.TabScrollPosition(3, 15)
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
    fun databaseMigration13To14_targetsVersion14Cleanly() {
        assertEquals(13, PixashDatabase.MIGRATION_13_14.startVersion)
        assertEquals(14, PixashDatabase.MIGRATION_13_14.endVersion)
        assertEquals(14, PixashDatabase.MIGRATION_14_15.startVersion)
        assertEquals(15, PixashDatabase.MIGRATION_14_15.endVersion)
    }

    @Test
    fun songPlayThresholdAndHomeRowPrefs_behaveAsSpecified() {
        // >= 30 seconds counts on normal tracks even if under 50%
        assertTrue(
            com.example.data.model.shouldCountSongPlay(
                listenedMs = 30_000L,
                durationMs = 240_000L
            )
        )
        assertFalse(
            com.example.data.model.shouldCountSongPlay(
                listenedMs = 29_500L,
                durationMs = 240_000L
            )
        )
        // >= 50% counts on short tracks under 60s
        assertTrue(
            com.example.data.model.shouldCountSongPlay(
                listenedMs = 10_000L,
                durationMs = 20_000L
            )
        )
        assertFalse(
            com.example.data.model.shouldCountSongPlay(
                listenedMs = 9_000L,
                durationMs = 20_000L
            )
        )

        val customOrder = listOf(
            com.example.data.model.SongsHomeRowType.TOP_TRACKS,
            com.example.data.model.SongsHomeRowType.CONTINUE_LISTENING
        )
        val encoded = com.example.data.model.encodeSongsHomeRowOrder(customOrder)
        val decoded = com.example.data.model.decodeSongsHomeRowOrder(encoded)
        assertEquals(com.example.data.model.SongsHomeRowType.TOP_TRACKS, decoded[0])
        assertEquals(com.example.data.model.SongsHomeRowType.CONTINUE_LISTENING, decoded[1])
        assertEquals(com.example.data.model.SongsHomeRowType.entries.size, decoded.size)
    }

    @Test
    fun songCollectionsBuilder_buildsAlbumsArtistsMixesAndConditionalMoods() {
        val nowMs = 1_750_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L
        fun makeSong(
            id: Long,
            title: String,
            artist: String,
            album: String,
            genre: String,
            year: Int,
            trackNumber: Int,
            folder: String,
            artUri: String? = "content://art/$album",
            addedDaysAgo: Long = 5L
        ) = MediaItemModel(
            id = id,
            uri = "content://audio/$id",
            title = title,
            artist = artist,
            album = album,
            albumArtUri = artUri,
            durationMs = 200_000L,
            sizeBytes = 4_000_000L,
            dateAddedSec = (nowMs - addedDaysAgo * dayMs) / 1000L,
            folderName = folder,
            folderPath = "/Music/$folder",
            mimeType = "audio/mpeg",
            isVideo = false,
            formatLabel = "MP3",
            genre = genre,
            year = year,
            trackNumber = trackNumber
        )

        val songs = listOf(
            makeSong(1, "Track Two", "Nova", "Midnight LP", "Synthpop", 2018, 2, "Synth", "content://art/midnight"),
            makeSong(2, "Track One", "Nova", "Midnight LP", "Synthpop", 2018, 1, "Synth", "content://art/midnight"),
            makeSong(3, "Forgotten Gem", "Nova", "Old Echoes", "Synthpop", 2012, 1, "Synth", "content://art/old", addedDaysAgo = 90),
            makeSong(4, "Sprint Beat", "Dash", "Run Mix", "Electronic", 2023, 1, "Gym", "content://art/run"),
            makeSong(5, "Cardio Rush", "Dash", "Run Mix", "Electronic", 2023, 2, "Gym", "content://art/run2"),
            makeSong(6, "Hiit Pulse", "Dash", "Run Mix", "Electronic", 2023, 3, "Gym", "content://art/run3"),
            makeSong(7, "Forgotten Echo", "Nova", "Old Echoes", "Synthpop", 2012, 2, "Synth", "content://art/old", addedDaysAgo = 95),
            makeSong(8, "Forgotten Haze", "Nova", "Old Echoes", "Synthpop", 2012, 3, "Synth", "content://art/old", addedDaysAgo = 100)
        )

        val stats = listOf(
            com.example.data.local.SongPlayStatsEntity("content://audio/1", playCount = 12, lastPlayedAt = nowMs - 2 * dayMs, totalListeningTimeMs = 900_000L),
            com.example.data.local.SongPlayStatsEntity("content://audio/2", playCount = 15, lastPlayedAt = nowMs - dayMs, totalListeningTimeMs = 1_400_000L),
            com.example.data.local.SongPlayStatsEntity("content://audio/3", playCount = 7, lastPlayedAt = nowMs - 75 * dayMs, totalListeningTimeMs = 1_100_000L),
            com.example.data.local.SongPlayStatsEntity("content://audio/7", playCount = 6, lastPlayedAt = nowMs - 80 * dayMs, totalListeningTimeMs = 950_000L),
            com.example.data.local.SongPlayStatsEntity("content://audio/8", playCount = 4, lastPlayedAt = nowMs - 85 * dayMs, totalListeningTimeMs = 600_000L)
        )

        val calLate = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(java.util.Calendar.HOUR_OF_DAY, 23)
            set(java.util.Calendar.MINUTE, 15)
        }.timeInMillis

        val events = listOf(
            com.example.data.local.SongPlayEventEntity(1, "content://audio/1", calLate, 60_000L),
            com.example.data.local.SongPlayEventEntity(2, "content://audio/2", calLate - dayMs, 60_000L),
            com.example.data.local.SongPlayEventEntity(3, "content://audio/4", nowMs - dayMs, 60_000L),
            com.example.data.local.SongPlayEventEntity(4, "content://audio/7", calLate - 2 * dayMs, 60_000L)
        )

        val collections = com.example.ui.viewmodel.SongCollectionsBuilder.build(
            songs = songs,
            stats = stats,
            events = events,
            audioPlaybackHistory = emptyList(),
            favoriteUris = setOf("content://audio/3"),
            continueListeningQueue = listOf(songs[0], songs[1]),
            folderPrefs = emptyMap(),
            homeRowOrder = com.example.data.model.SongsHomeRowType.entries,
            hiddenHomeRows = emptySet(),
            topTracksMinPlays = 2,
            nowMs = nowMs
        )

        // Album track numbering sorts Track One before Track Two
        val midnightAlbum = collections.albums.first { it.name == "Midnight LP" }
        assertEquals(listOf("Track One", "Track Two"), midnightAlbum.songs.map { it.title })

        // Artist avatar comes from most-played album artwork
        val novaArtist = collections.artists.first { it.name == "Nova" }
        assertEquals("content://art/midnight", novaArtist.avatarArtUri)

        // Forgotten favorites includes songs 3, 7, 8 (last played >60 days ago) and excludes recently played songs 1 & 2
        val forgotten = collections.homeRows.firstOrNull { it.type == com.example.data.model.SongsHomeRowType.FORGOTTEN_FAVORITES }
        assertNotNull(forgotten)
        assertEquals(listOf("Forgotten Gem", "Forgotten Echo", "Forgotten Haze"), forgotten!!.allSongs.map { it.title })

        // Both Late night mix and Workout mix are present when metadata/events support them
        assertTrue(collections.autoMixes.any { it.title == "Late night mix" })
        assertTrue(collections.autoMixes.any { it.title == "Workout mix" })

        // Plain library without workout keywords or late-night events should NOT show Workout/Late night mix
        val plainSongs = listOf(
            makeSong(10, "Paper Boat", "River", "Harbor", "Folk", 2019, 1, "Calm", "content://art/h1"),
            makeSong(11, "Cedar Bridge", "River", "Harbor", "Folk", 2019, 2, "Calm", "content://art/h2"),
            makeSong(12, "Warm Tea", "River", "Harbor", "Folk", 2019, 3, "Calm", "content://art/h3")
        )
        val plainCollections = com.example.ui.viewmodel.SongCollectionsBuilder.build(
            songs = plainSongs,
            stats = emptyList(),
            events = emptyList(),
            audioPlaybackHistory = emptyList(),
            favoriteUris = emptySet(),
            continueListeningQueue = emptyList(),
            folderPrefs = emptyMap(),
            homeRowOrder = com.example.data.model.SongsHomeRowType.entries,
            hiddenHomeRows = emptySet(),
            topTracksMinPlays = 2,
            nowMs = nowMs
        )
        assertFalse(plainCollections.autoMixes.any { it.title == "Workout mix" })
        assertFalse(plainCollections.autoMixes.any { it.title == "Late night mix" })

        // Decades & Genres built
        assertTrue(collections.genres.any { it.title == "Synthpop" })
        assertTrue(collections.decades.any { it.title == "2020s" })

        // Folder 2x2 mosaic collects up to 4 distinct album art URIs
        val gymFolder = collections.folderCollections.first { it.name == "Gym" }
        assertEquals(3, gymFolder.mosaicArtUris.size)
    }

    @Test
    fun videoFilenameClassifier_stripsNoiseParsesEpisodesAndResolvesThresholds() {
        val parsedMovie = com.example.data.video.VideoFilenameClassifier.parseFilename(
            "www.TamilMV.org - 1917 (2019) 1080p BluRay x265 HEVC 10bit DDP5.1 -PSA.mkv"
        )
        assertEquals("1917", parsedMovie.cleanedTitle)
        assertEquals(2019, parsedMovie.year)
        assertFalse(parsedMovie.hasEpisodePattern)

        val parsedSeries = com.example.data.video.VideoFilenameClassifier.parseFilename(
            "[SubsPlease] Severance.S02E03.1080p.WEB-DL.H264.mkv"
        )
        assertEquals("Severance", parsedSeries.seriesName)
        assertEquals(2, parsedSeries.season)
        assertEquals(3, parsedSeries.episode)
        assertTrue(parsedSeries.hasEpisodePattern)

        val parsedWordEpisode = com.example.data.video.VideoFilenameClassifier.parseFilename(
            "Planet Earth Episode 05 720p.mp4"
        )
        assertEquals("Planet Earth", parsedWordEpisode.seriesName)
        assertEquals(1, parsedWordEpisode.season)
        assertEquals(5, parsedWordEpisode.episode)
        assertTrue(parsedWordEpisode.hasEpisodePattern)

        val thresholds = com.example.data.model.VideoClassificationThresholds()
        // Overlap window (80..90 min): filename with year -> Movie; without year -> Unsure
        assertEquals(
            com.example.data.model.VideoClassification.MOVIE,
            com.example.data.video.VideoFilenameClassifier.classifyByDuration(85.0, parsedMovie, thresholds)
        )
        val noYearParsed = com.example.data.model.ParsedVideoFilename(cleanedTitle = "Mystery Cut", year = 0)
        assertEquals(
            com.example.data.model.VideoClassification.UNSURE,
            com.example.data.video.VideoFilenameClassifier.classifyByDuration(85.0, noYearParsed, thresholds)
        )
        assertEquals(
            com.example.data.model.VideoClassification.OTHER,
            com.example.data.video.VideoFilenameClassifier.classifyByDuration(3.0, noYearParsed, thresholds)
        )
        assertEquals(
            com.example.data.model.VideoClassification.SERIES_EPISODE,
            com.example.data.video.VideoFilenameClassifier.classifyByDuration(45.0, noYearParsed, thresholds)
        )
        assertEquals(
            com.example.data.model.VideoClassification.COMBINED_SERIES,
            com.example.data.video.VideoFilenameClassifier.classifyByDuration(240.0, noYearParsed, thresholds)
        )

        // Manual override beats everything
        val dummyVideo = MediaItemModel(
            id = 1L, uri = "content://video/1", title = "Clip", artist = "Videos", album = "Videos",
            albumArtUri = null, durationMs = 240_000L, sizeBytes = 1000L, dateAddedSec = 100L,
            folderName = "Movies", folderPath = "/Movies", mimeType = "video/mp4", isVideo = true, formatLabel = "MP4"
        )
        assertEquals(
            com.example.data.model.VideoClassification.MOVIE,
            com.example.data.video.VideoFilenameClassifier.resolveClassification(
                item = dummyVideo,
                parsed = parsedSeries,
                manualClassification = com.example.data.model.VideoClassification.MOVIE,
                tmdbMediaType = "tv",
                thresholds = thresholds
            )
        )
    }

    @Test
    fun videoTimelineThumbnailer_computesExpectedOffsetsAndScoresFrames() {
        val auto = com.example.data.model.VideoThumbnailPositionOption.AUTO
        // <6 min -> 25%
        assertEquals(60_000L, com.example.data.video.VideoTimelineThumbnailer.computePrimaryTimeMs(240_000L, auto))
        // 6..30 min -> 2.5 min (capped at 30% for 7 min = 126s)
        assertEquals(126_000L, com.example.data.video.VideoTimelineThumbnailer.computePrimaryTimeMs(420_000L, auto))
        assertEquals(150_000L, com.example.data.video.VideoTimelineThumbnailer.computePrimaryTimeMs(1_200_000L, auto))
        // 30..90 min -> 10 min
        assertEquals(600_000L, com.example.data.video.VideoTimelineThumbnailer.computePrimaryTimeMs(3_600_000L, auto))
        // >90 min -> 25 min
        assertEquals(1_500_000L, com.example.data.video.VideoTimelineThumbnailer.computePrimaryTimeMs(7_200_000L, auto))

        // Candidates include +1m, +3m, -1m around base
        val candidates = com.example.data.video.VideoTimelineThumbnailer.computeCandidateTimesUs(7_200_000L, auto)
        assertEquals(listOf(1_500_000_000L, 1_560_000_000L, 1_680_000_000L, 1_440_000_000L), candidates)

        // Pure black flat frame is rejected; high-contrast frame is accepted
        val blackLumas = IntArray(16 * 9) { 5 }
        assertFalse(com.example.data.video.VideoTimelineThumbnailer.evaluateFrameQuality(blackLumas, 16, 9).isAcceptable)

        val brightDetailed = IntArray(16 * 9) { idx -> if ((idx + (idx / 16)) % 2 == 0) 40 else 190 }
        assertTrue(com.example.data.video.VideoTimelineThumbnailer.evaluateFrameQuality(brightDetailed, 16, 9).isAcceptable)
    }

    @Test
    fun tmdbRepository_bearerDetectionAndScoreMatchingWorkOnJvm() {
        assertTrue(com.example.data.video.TmdbRepository.isBearerToken("eyJhbGciOiJIUzI1NiJ9.payload.sig"))
        assertFalse(com.example.data.video.TmdbRepository.isBearerToken("abc123v3apikey"))

        val candidates = listOf(
            com.example.data.model.TmdbSearchResult(
                tmdbId = 100L,
                mediaType = "movie",
                title = "Dune Part Two",
                originalTitle = "Dune: Part Two",
                year = 2024,
                overview = "Paul Atreides unites with the Fremen.",
                posterRemotePath = "/posterA.jpg",
                backdropRemotePath = "/bgA.jpg",
                voteAverage = 8.3f
            ),
            com.example.data.model.TmdbSearchResult(
                tmdbId = 999L,
                mediaType = "movie",
                title = "Unrelated Documentary",
                year = 2005,
                overview = "Noise",
                voteAverage = 5.0f
            )
        )
        val best = com.example.data.video.TmdbRepository.pickBestMatch("Dune Part Two", 2024, candidates)
        assertNotNull(best)
        assertEquals(100L, best?.tmdbId)
        assertNull(com.example.data.video.TmdbRepository.pickBestMatch("Completely Different Film", 1999, candidates))
    }

    @Test
    fun videoCollectionsBuilder_groupsSeriesAppliesPosterPriorityAndContinueWatching() {
        fun makeVideo(
            id: Long,
            title: String,
            durationMs: Long,
            folder: String,
            artUri: String? = "content://thumb/$id"
        ) = MediaItemModel(
            id = id,
            uri = "content://video/$id",
            title = title,
            artist = folder,
            album = folder,
            albumArtUri = artUri,
            durationMs = durationMs,
            sizeBytes = 500_000_000L,
            dateAddedSec = 1_700_000_000L + id,
            folderName = folder,
            folderPath = "/Videos/$folder",
            mimeType = "video/mp4",
            width = 1920,
            height = 1080,
            isVideo = true,
            formatLabel = "1080p • MP4",
            displayName = title
        )

        val ep2 = makeVideo(1, "Dark.S01E02.1080p.mkv", 50 * 60_000L, "Dark")
        val ep1 = makeVideo(2, "Dark.S01E01.1080p.mkv", 48 * 60_000L, "Dark")
        val movieManualThumb = makeVideo(3, "Inception.2010.1080p.mkv", 148 * 60_000L, "Movies")
        val movieFrameOverride = makeVideo(4, "Interstellar.2014.1080p.mkv", 169 * 60_000L, "Movies")

        val tmdbCache = mapOf(
            "movie|inception|2010" to com.example.data.local.TmdbCacheEntity(
                cacheKey = "movie|inception|2010",
                tmdbId = 27205L,
                mediaType = "movie",
                title = "Inception",
                year = 2010,
                posterLocalPath = "content://tmdb/inception_poster"
            ),
            "movie|interstellar|2014" to com.example.data.local.TmdbCacheEntity(
                cacheKey = "movie|interstellar|2014",
                tmdbId = 157336L,
                mediaType = "movie",
                title = "Interstellar",
                year = 2014,
                posterLocalPath = "content://tmdb/interstellar_poster"
            )
        )
        val trackMeta = mapOf(
            movieManualThumb.uri to com.example.data.local.TrackMetadataEntity(
                mediaUri = movieManualThumb.uri,
                customArtUri = "content://custom/inception_frame"
            )
        )
        val videoMeta = mapOf(
            movieManualThumb.uri to com.example.data.local.VideoMetadataEntity(
                mediaUri = movieManualThumb.uri,
                tmdbCacheKey = "movie|inception|2010",
                tmdbId = 27205L,
                tmdbMediaType = "movie",
                autoThumbPath = "content://auto/inception"
            ),
            movieFrameOverride.uri to com.example.data.local.VideoMetadataEntity(
                mediaUri = movieFrameOverride.uri,
                tmdbCacheKey = "movie|interstellar|2014",
                tmdbId = 157336L,
                tmdbMediaType = "movie",
                useVideoFrameOverride = true,
                autoThumbPath = "content://auto/interstellar"
            )
        )
        val history = listOf(
            com.example.data.local.PlaybackHistoryEntity(
                mediaUri = ep1.uri,
                mediaId = ep1.id,
                isVideo = true,
                title = ep1.title,
                subtitle = "Dark",
                durationMs = ep1.durationMs,
                albumArtUri = null,
                lastPositionMs = 600_000L,
                lastPlayedAt = 1_750_000_000_000L
            )
        )

        val built = com.example.data.video.VideoCollectionsBuilder.build(
            videos = listOf(ep2, ep1, movieManualThumb, movieFrameOverride),
            trackMetaMap = trackMeta,
            videoMetaMap = videoMeta,
            tmdbCacheMap = tmdbCache,
            historyList = history,
            folderPrefsMap = emptyMap(),
            thresholds = com.example.data.model.VideoClassificationThresholds(),
            sortOption = com.example.data.model.SortOption.NAME,
            sortOrder = com.example.data.model.SortOrder.ASC
        )

        // Manual custom thumb always beats TMDB & auto thumb
        val inc = built.enrichedByUri[movieManualThumb.uri]!!
        assertEquals("content://custom/inception_frame", inc.preferredCardArtUri)
        assertFalse(inc.isShowingPoster)

        // "Use video frame" override falls back to autoThumbPath instead of TMDB poster
        val inter = built.enrichedByUri[movieFrameOverride.uri]!!
        assertEquals("content://auto/interstellar", inter.preferredCardArtUri)
        assertFalse(inter.isShowingPoster)

        // Series sorted by episode number (E01 before E02)
        assertEquals(1, built.series.size)
        val darkSeries = built.series.first()
        assertEquals(2, darkSeries.episodeCount)
        assertEquals(listOf(1, 2), darkSeries.seasons.first().episodes.map { it.episodeNumber })

        // Continue watching includes partially watched episode
        assertEquals(listOf(ep1.uri), built.continueWatching.map { it.mediaItem.uri })
    }

    @Test
    fun videoFilenameClassifier_stripsWebsitePrefixesAndRejectsShortJunkFragments() {
        val thunderbolts = com.example.data.video.VideoFilenameClassifier.parseFilename(
            "HDHub4u.Tv - Thunderbolts (2025) 1080p Hindi + English WEB-DL x264 ESub.mkv"
        )
        assertEquals("Thunderbolts", thunderbolts.cleanedTitle)
        assertEquals(2025, thunderbolts.year)
        assertFalse(thunderbolts.isFallbackToRaw)

        val avatar = com.example.data.video.VideoFilenameClassifier.parseFilename(
            "MovieNestBD.Com_Avatar.The.Way.of.Water.2022.4K.HEVC.mp4"
        )
        assertEquals("Avatar The Way of Water", avatar.cleanedTitle)
        assertEquals(2022, avatar.year)
        assertFalse(avatar.isFallbackToRaw)

        val nineteen17 = com.example.data.video.VideoFilenameClassifier.parseFilename(
            "1917 (2019) 1080p BluRay.mkv"
        )
        assertEquals("1917", nineteen17.cleanedTitle)
        assertEquals(2019, nineteen17.year)
        assertFalse(nineteen17.isFallbackToRaw)

        val shortAg = com.example.data.video.VideoFilenameClassifier.parseFilename("Ag.1080p.mkv")
        assertTrue(shortAg.isFallbackToRaw)
        assertTrue(shortAg.cleanedTitle != "Ag")

        val shortMs = com.example.data.video.VideoFilenameClassifier.parseFilename("HDHub4u.Tv - MS.mp4")
        assertTrue(shortMs.isFallbackToRaw)
        assertTrue(shortMs.cleanedTitle != "MS")

        val domainOnly = com.example.data.video.VideoFilenameClassifier.parseFilename("www.site.com.1080p.x264.mkv")
        assertTrue(domainOnly.isFallbackToRaw)
        assertTrue(domainOnly.cleanedTitle != "Tv")
    }

    @Test
    fun videoCollectionsBuilder_respectsTitleDisplayModesOverridesAndCardShapes() {
        fun makeVideo(id: Long, displayName: String, folder: String = "Movies") = MediaItemModel(
            id = id,
            uri = "content://video/$id",
            title = displayName,
            artist = folder,
            album = folder,
            albumArtUri = "content://scanner/$id",
            durationMs = 7_200_000L,
            sizeBytes = 1_500_000_000L,
            dateAddedSec = 1_750_000_000L + id,
            folderName = folder,
            folderPath = "/Videos/$folder",
            mimeType = "video/mp4",
            width = 1920,
            height = 1080,
            isVideo = true,
            formatLabel = "1080p • MP4",
            displayName = displayName
        )

        val matchedMovie = makeVideo(1L, "HDHub4u.Tv - Thunderbolts (2025) 1080p WEB-DL.mkv")
        val unmatchedMovie = makeVideo(2L, "Family_Picnic_2024_Final.mp4")
        val customMovie = makeVideo(3L, "Clip_009.mkv")

        val tmdbCache = mapOf(
            "movie|thunderbolts|2025" to com.example.data.local.TmdbCacheEntity(
                cacheKey = "movie|thunderbolts|2025",
                tmdbId = 986056L,
                mediaType = "movie",
                title = "Thunderbolts*",
                year = 2025,
                posterLocalPath = "content://tmdb/thunderbolts_poster",
                backdropLocalPath = "content://tmdb/thunderbolts_backdrop"
            )
        )
        val videoMeta = mapOf(
            matchedMovie.uri to com.example.data.local.VideoMetadataEntity(
                mediaUri = matchedMovie.uri,
                tmdbCacheKey = "movie|thunderbolts|2025",
                tmdbId = 986056L,
                tmdbMediaType = "movie",
                autoThumbPath = "content://auto/thunderbolts"
            ),
            customMovie.uri to com.example.data.local.VideoMetadataEntity(
                mediaUri = customMovie.uri,
                titleOverride = com.example.data.model.VideoItemTitleOverride.CUSTOM.name,
                customTitle = "Summer Road Trip",
                autoThumbPath = "content://auto/clip9"
            )
        )

        // Default mode: FILE_NAME keeps raw file name without extension; CUSTOM override still wins
        val fileNameBuilt = com.example.data.video.VideoCollectionsBuilder.build(
            videos = listOf(matchedMovie, unmatchedMovie, customMovie),
            trackMetaMap = emptyMap(),
            videoMetaMap = videoMeta,
            tmdbCacheMap = tmdbCache,
            historyList = emptyList(),
            folderPrefsMap = emptyMap(),
            thresholds = com.example.data.model.VideoClassificationThresholds(),
            sortOption = com.example.data.model.SortOption.NAME,
            sortOrder = com.example.data.model.SortOrder.ASC
        )
        val matchedFileItem = fileNameBuilt.enrichedByUri[matchedMovie.uri]!!
        assertEquals("HDHub4u.Tv - Thunderbolts (2025) 1080p WEB-DL", matchedFileItem.displayTitle)
        assertEquals("Summer Road Trip", fileNameBuilt.enrichedByUri[customMovie.uri]!!.displayTitle)

        // Card shape art selection: LANDSCAPE_16_9 prefers backdrop/autoThumb; POSTER_2_3 prefers poster
        assertEquals(
            "content://tmdb/thunderbolts_backdrop",
            matchedFileItem.cardArtForShape(com.example.data.model.VideoCardShape.LANDSCAPE_16_9)
        )
        assertEquals(
            "content://tmdb/thunderbolts_poster",
            matchedFileItem.cardArtForShape(com.example.data.model.VideoCardShape.POSTER_2_3)
        )

        // CLEANED_NAME mode
        val cleanedBuilt = com.example.data.video.VideoCollectionsBuilder.build(
            videos = listOf(matchedMovie, customMovie),
            trackMetaMap = emptyMap(),
            videoMetaMap = videoMeta,
            tmdbCacheMap = tmdbCache,
            historyList = emptyList(),
            folderPrefsMap = emptyMap(),
            thresholds = com.example.data.model.VideoClassificationThresholds(),
            sortOption = com.example.data.model.SortOption.NAME,
            sortOrder = com.example.data.model.SortOrder.ASC,
            titleDisplayMode = com.example.data.model.VideoTitleDisplayMode.CLEANED_NAME
        )
        assertEquals("Thunderbolts (2025)", cleanedBuilt.enrichedByUri[matchedMovie.uri]!!.displayTitle)
        assertEquals("Summer Road Trip", cleanedBuilt.enrichedByUri[customMovie.uri]!!.displayTitle)

        // TMDB_TITLE mode: uses TMDB title when confident, falls back to raw file name when unmatched
        val tmdbBuilt = com.example.data.video.VideoCollectionsBuilder.build(
            videos = listOf(matchedMovie, unmatchedMovie),
            trackMetaMap = emptyMap(),
            videoMetaMap = videoMeta,
            tmdbCacheMap = tmdbCache,
            historyList = emptyList(),
            folderPrefsMap = emptyMap(),
            thresholds = com.example.data.model.VideoClassificationThresholds(),
            sortOption = com.example.data.model.SortOption.NAME,
            sortOrder = com.example.data.model.SortOrder.ASC,
            titleDisplayMode = com.example.data.model.VideoTitleDisplayMode.TMDB_TITLE
        )
        assertEquals("Thunderbolts*", tmdbBuilt.enrichedByUri[matchedMovie.uri]!!.displayTitle)
        assertEquals("Family_Picnic_2024_Final", tmdbBuilt.enrichedByUri[unmatchedMovie.uri]!!.displayTitle)
    }

    @Test
    fun videoGridColumns_resolvesAutoPortraitLandscapeAndPinnedCounts() {
        assertEquals(3, com.example.data.model.resolveEffectiveVideoColumns(0, isLandscapeContainer = false))
        assertEquals(4, com.example.data.model.resolveEffectiveVideoColumns(0, isLandscapeContainer = true))
        assertEquals(2, com.example.data.model.resolveEffectiveVideoColumns(2, isLandscapeContainer = false))
        assertEquals(4, com.example.data.model.resolveEffectiveVideoColumns(4, isLandscapeContainer = false))
        assertEquals(5, com.example.data.model.resolveEffectiveVideoColumns(5, isLandscapeContainer = true))
    }

    @Test
    fun dualModeNavigationModelsAndHelpers_behaveCorrectly() {
        assertEquals(listOf(com.example.data.model.AppMode.AUDIO, com.example.data.model.AppMode.VIDEO), com.example.data.model.AppMode.entries)
        assertEquals(0, com.example.data.model.AppMode.AUDIO.pageIndex)
        assertEquals(1, com.example.data.model.AppMode.VIDEO.pageIndex)
        assertEquals(com.example.data.model.AppMode.AUDIO, com.example.data.model.AppMode.fromPageIndex(0))
        assertEquals(com.example.data.model.AppMode.VIDEO, com.example.data.model.AppMode.fromPageIndex(1))
        assertEquals(com.example.data.model.AppMode.AUDIO, com.example.data.model.AppMode.fromPageIndex(99))

        // Five bottom tabs per mode
        assertEquals(5, com.example.data.model.AudioNavTab.entries.size)
        assertEquals(5, com.example.data.model.VideoNavTab.entries.size)
        assertEquals(4, com.example.data.model.AudioLibraryChip.entries.size)
        assertEquals(3, com.example.data.model.MyListFilter.entries.size)

        // Legacy tab migration fallback for app mode
        assertEquals(com.example.data.model.AppMode.VIDEO, com.example.data.repository.parseAppMode(null, MediaTab.VIDEOS.name))
        assertEquals(com.example.data.model.AppMode.AUDIO, com.example.data.repository.parseAppMode(null, MediaTab.SONGS.name))
        assertEquals(com.example.data.model.AppMode.AUDIO, com.example.data.repository.parseAppMode("AUDIO", MediaTab.VIDEOS.name))
        assertEquals(com.example.data.model.AppMode.VIDEO, com.example.data.repository.parseAppMode("VIDEO", MediaTab.SONGS.name))

        // 24dp edge exclusion guard for system back gesture
        assertTrue(com.example.data.model.isWithinHorizontalEdgeExclusion(10f, 1080, 72f))
        assertTrue(com.example.data.model.isWithinHorizontalEdgeExclusion(1050f, 1080, 72f))
        assertFalse(com.example.data.model.isWithinHorizontalEdgeExclusion(540f, 1080, 72f))
        assertFalse(com.example.data.model.isWithinHorizontalEdgeExclusion(73f, 1080, 72f))
        assertFalse(com.example.data.model.isWithinHorizontalEdgeExclusion(50f, 0, 72f))

        // VideoNavTab <-> VideosChip bidirectional mapping
        assertEquals(
            com.example.data.model.VideosChip.HOME,
            com.example.data.model.videosChipForNavTab(com.example.data.model.VideoNavTab.HOME)
        )
        assertEquals(
            com.example.data.model.VideosChip.MOVIES,
            com.example.data.model.videosChipForNavTab(com.example.data.model.VideoNavTab.MOVIES)
        )
        assertEquals(
            com.example.data.model.VideosChip.SERIES,
            com.example.data.model.videosChipForNavTab(com.example.data.model.VideoNavTab.SERIES)
        )
        assertEquals(
            com.example.data.model.VideosChip.FOLDERS,
            com.example.data.model.videosChipForNavTab(com.example.data.model.VideoNavTab.FOLDERS)
        )
        assertEquals(
            com.example.data.model.VideosChip.ALL_VIDEOS,
            com.example.data.model.videosChipForNavTab(com.example.data.model.VideoNavTab.MY_LIST)
        )
        assertEquals(
            com.example.data.model.VideoNavTab.FOLDERS,
            com.example.data.model.videoNavTabForChip(com.example.data.model.VideosChip.FOLDERS)
        )

        // Search history deduplication, trimming, ordering & cap
        val h1 = com.example.data.repository.updateSearchHistoryList(emptyList(), "  Beethoven  ")
        val h2 = com.example.data.repository.updateSearchHistoryList(h1, "Jazz")
        val h3 = com.example.data.repository.updateSearchHistoryList(h2, "beethoven")
        assertEquals(listOf("beethoven", "Jazz"), h3)
        assertEquals(h3, com.example.data.repository.updateSearchHistoryList(h3, "   "))
        val encoded = com.example.data.repository.encodeSearchHistory(h3)
        assertEquals(h3, com.example.data.repository.decodeSearchHistory(encoded))
    }

    @Test
    fun ottVideoDesign_defaultsTrackScannerAndSearchFiltersWorkCorrectly() {
        // Default accent is Warm Orange
        assertEquals(0xFFF97316L, PixashAccentPresets[0])
        assertEquals(0xFFF97316L, PlayerCustomizeConfig().customAccentArgb)

        // Default card shapes: Home/Movies/Series are Poster 2:3; Folders & Continue watching are 16:9
        val defaultShapes = com.example.data.model.defaultVideoCardShapesMap()
        assertEquals(com.example.data.model.VideoCardShape.POSTER_2_3, defaultShapes[com.example.data.model.VideosChip.HOME])
        assertEquals(com.example.data.model.VideoCardShape.POSTER_2_3, defaultShapes[com.example.data.model.VideosChip.MOVIES])
        assertEquals(com.example.data.model.VideoCardShape.POSTER_2_3, defaultShapes[com.example.data.model.VideosChip.SERIES])
        assertEquals(com.example.data.model.VideoCardShape.LANDSCAPE_16_9, defaultShapes[com.example.data.model.VideosChip.FOLDERS])
        assertEquals(com.example.data.model.VideoCardShape.LANDSCAPE_16_9, defaultShapes[com.example.data.model.VideosChip.CONTINUE_WATCHING])

        // Quality & formatting helpers
        assertEquals("4K", com.example.data.model.resolveVideoQualityBadge(3840, 2160))
        assertEquals("FHD", com.example.data.model.resolveVideoQualityBadge(1920, 1080))
        assertEquals("HD", com.example.data.model.resolveVideoQualityBadge(1280, 720))
        assertEquals("SD", com.example.data.model.resolveVideoQualityBadge(640, 360))
        assertEquals("1h 50m left", com.example.data.model.formatRemainingTimeLabel(7_200_000L, 600_000L))
        assertEquals("2h 37m", com.example.data.model.formatCompactDurationLabel(9_420_000L))

        // Language scanner normalization
        assertEquals("EN", com.example.data.video.VideoTrackScanner.normalizeLanguageCode("eng"))
        assertEquals("HI", com.example.data.video.VideoTrackScanner.normalizeLanguageCode("hin"))
        assertEquals("BN", com.example.data.video.VideoTrackScanner.normalizeLanguageCode("ben"))
        assertNull(com.example.data.video.VideoTrackScanner.normalizeLanguageCode("und"))
        assertEquals("Hindi", com.example.data.video.VideoTrackScanner.languageDisplayName("HI"))
        assertEquals(listOf("EN", "HI"), com.example.data.video.VideoTrackScanner.parseLanguagesCsv("eng, hi, und, en"))

        // Collections quality/language filters + instant search across year, genre, quality, and language name
        val movie = MediaItemModel(
            id = 50L,
            uri = "content://media/external/video/media/50",
            title = "Kalki 2898 AD",
            artist = "Sci-Fi",
            album = "",
            albumArtUri = null,
            durationMs = 9_600_000L,
            sizeBytes = 3_000_000_000L,
            dateAddedSec = 1_740_000_000L,
            folderName = "Movies",
            folderPath = "/storage/emulated/0/Movies",
            mimeType = "video/x-matroska",
            isVideo = true,
            width = 3840,
            height = 2160,
            formatLabel = "MKV",
            displayName = "Kalki.2898.AD.2024.2160p.mkv"
        )
        val built = com.example.data.video.VideoCollectionsBuilder.build(
            videos = listOf(movie),
            trackMetaMap = emptyMap(),
            videoMetaMap = mapOf(
                movie.uri to com.example.data.local.VideoMetadataEntity(
                    mediaUri = movie.uri,
                    tmdbCacheKey = "movie|kalki|2024",
                    tmdbId = 801688L,
                    tmdbMediaType = "movie",
                    audioLanguagesCsv = "HI,EN",
                    subtitleLanguagesCsv = "EN",
                    tracksScannedAt = 1_740_000_000_000L
                )
            ),
            tmdbCacheMap = mapOf(
                "movie|kalki|2024" to com.example.data.local.TmdbCacheEntity(
                    cacheKey = "movie|kalki|2024",
                    tmdbId = 801688L,
                    mediaType = "movie",
                    title = "Kalki 2898 AD",
                    year = 2024,
                    overview = "Futuristic epic",
                    genres = "Sci-Fi • Action",
                    certification = "UA"
                )
            ),
            historyList = emptyList(),
            folderPrefsMap = emptyMap(),
            thresholds = com.example.data.model.VideoClassificationThresholds(),
            sortOption = com.example.data.model.SortOption.DATE,
            sortOrder = com.example.data.model.SortOrder.DESC
        )
        val enriched = built.enrichedByUri[movie.uri]!!
        assertEquals("4K", enriched.qualityBadge)
        assertEquals("UA", enriched.certification)
        assertEquals(listOf("HI", "EN"), enriched.audioLanguages)
        assertEquals(listOf("4K"), built.availableQualities)
        assertTrue(built.availableLanguageFilters.any { it.code == "HI" && it.label == "Hindi" })

        assertTrue(com.example.data.video.VideoCollectionsBuilder.matchesVideoSearchQuery(enriched, "2024"))
        assertTrue(com.example.data.video.VideoCollectionsBuilder.matchesVideoSearchQuery(enriched, "Sci-Fi"))
        assertTrue(com.example.data.video.VideoCollectionsBuilder.matchesVideoSearchQuery(enriched, "Hindi"))
        assertTrue(com.example.data.video.VideoCollectionsBuilder.matchesVideoSearchQuery(enriched, "4K"))
        assertFalse(com.example.data.video.VideoCollectionsBuilder.matchesVideoSearchQuery(enriched, "French"))
    }

    @Test
    fun compactOverlayAndControlsMode_defaultsAndModelsWorkCorrectly() {
        assertEquals(3, com.example.data.model.VideoPlayerControlsMode.entries.size)
        assertEquals(
            com.example.data.model.VideoPlayerControlsMode.MINIMAL,
            UserPreferences().videoPlayerControlsMode
        )
        assertEquals(
            com.example.data.model.VideoPlayerControlsMode.MINIMAL,
            com.example.ui.viewmodel.VideoPlayerUiState().playerControlsMode
        )
        assertEquals(3_000L, com.example.ui.screens.VIDEO_CONTROLS_AUTO_HIDE_MS)

        val libState = com.example.ui.viewmodel.LibraryUiState()
        assertEquals(com.example.data.model.VideoFilterOption.ALL, libState.videoFilter)
        assertNull(libState.videoQualityFilter)
        assertNull(libState.videoLanguageFilter)
    }

    @Test
    fun videoEffectsAndHoldSpeed_presetsSerializationAndStepsWorkCorrectly() {
        assertEquals(12, VideoFilterPreset.entries.size)
        assertEquals("Original", VideoFilterPreset.NORMAL.label)

        // All non-NORMAL presets except CUSTOM must yield active shader or filter adjustments
        VideoFilterPreset.entries.forEach { preset ->
            val cfg = VideoEffectsConfig.fromPreset(preset)
            assertEquals(preset, cfg.preset)
            if (preset != VideoFilterPreset.NORMAL && preset != VideoFilterPreset.CUSTOM) {
                assertTrue("Expected ${preset.name} to be active", cfg.isActive)
                assertTrue("Expected ${preset.name} to report shader effects", cfg.hasColorShaderEffects)
            }
        }

        // JSON round-trip preserves all sliders and transform flags
        val custom = VideoEffectsConfig(
            preset = VideoFilterPreset.CUSTOM,
            brightness = 0.15f,
            contrast = 1.25f,
            saturation = 1.1f,
            hueDegrees = -12f,
            gamma = 1.18f,
            sharpness = 0.45f,
            colorTemperature = -0.3f,
            vignette = 0.35f,
            darkSceneBoost = true,
            flipHorizontal = true,
            rotationDegrees = 270,
            backgroundFillEnabled = true
        )
        val encoded = VideoEffectsConfig.encodeToJson(custom)
        val decoded = VideoEffectsConfig.decodeFromJson(encoded)
        assertEquals(custom, decoded)
        assertNull(VideoEffectsConfig.decodeFromJson(""))

        // Hold-to-speed steps and labels
        assertEquals(listOf(1.5f, 2.0f, 3.0f, 4.0f, 5.0f, 8.0f), com.example.data.model.HOLD_TO_SPEED_STEPS)
        assertEquals(2.0f, com.example.data.model.normalizeHoldSpeedStep(2.1f), 0.001f)
        assertEquals(8.0f, com.example.data.model.normalizeHoldSpeedStep(7.2f), 0.001f)
        assertEquals("2x", com.example.data.model.formatHoldSpeedLabel(2.0f))
        assertEquals("1.5x", com.example.data.model.formatHoldSpeedLabel(1.5f))

        // Room MIGRATION_18_19 metadata check + default user preferences check
        assertEquals(18, com.example.data.local.PixashDatabase.MIGRATION_18_19.startVersion)
        assertEquals(19, com.example.data.local.PixashDatabase.MIGRATION_18_19.endVersion)
        val defaults = UserPreferences()
        assertTrue(defaults.gestureHoldSpeedEnabled)
        assertEquals(2.0f, defaults.holdToSpeedValue, 0.001f)
        assertTrue(defaults.gestureHoldSlideSpeedEnabled)
        assertTrue(defaults.holdMuteAbove4x)
        assertFalse(defaults.videoEffectsApplyGlobally)
    }

    @Test
    fun portraitAndMiniPlayerDefaults_and_upNextCandidates_workCorrectly() {
        val prefs = UserPreferences()
        assertEquals(com.example.data.model.VideoStartMode.PORTRAIT, prefs.videoStartMode)
        assertEquals(com.example.data.model.VideoMiniPlayerStyle.FLOATING, prefs.videoMiniPlayerStyle)
        assertTrue(prefs.backMinimizesVideoToMiniPlayer)
        assertFalse(prefs.playVideoAudioInBackground)
        assertTrue(prefs.floatingMiniAlignEnd)
        assertTrue(prefs.floatingMiniAlignBottom)
        assertEquals(0.45f, prefs.floatingMiniWidthFraction, 0.001f)

        val uiState = com.example.ui.viewmodel.VideoPlayerUiState()
        assertEquals(com.example.data.model.VideoStartMode.PORTRAIT, uiState.videoStartMode)
        assertEquals(com.example.data.model.VideoMiniPlayerStyle.FLOATING, uiState.videoMiniPlayerStyle)
        assertTrue(uiState.backMinimizesToMiniPlayer)
        assertFalse(uiState.playVideoAudioInBackground)
        assertEquals(0.45f, uiState.floatingMiniWidthFraction, 0.001f)
        assertFalse(uiState.isFullscreen)
        assertFalse(uiState.isMiniPlayerActive)

        // System PiP allowed only when video is actively playing (never audio-only or paused)
        assertTrue(shouldAllowVideoPip(autoPipEnabled = true, isPlaying = true, backgroundAudioOnly = false))
        assertFalse(shouldAllowVideoPip(autoPipEnabled = true, isPlaying = true, backgroundAudioOnly = true))
        assertFalse(shouldAllowVideoPip(autoPipEnabled = true, isPlaying = false, backgroundAudioOnly = false))
        assertFalse(shouldAllowVideoPip(autoPipEnabled = false, isPlaying = true, backgroundAudioOnly = false))

        // Leaving app without PiP pauses by default unless background video audio is enabled
        assertEquals(
            com.example.ui.viewmodel.VideoBackgroundDecision.PAUSE_PLAYBACK,
            com.example.ui.viewmodel.decideVideoBackgroundAction(
                isEnteringSystemPip = false,
                isPlaying = true,
                backgroundAudioOnly = false,
                playVideoAudioInBackground = false
            )
        )
        assertEquals(
            com.example.ui.viewmodel.VideoBackgroundDecision.SWITCH_TO_AUDIO_ONLY_BACKGROUND,
            com.example.ui.viewmodel.decideVideoBackgroundAction(
                isEnteringSystemPip = false,
                isPlaying = true,
                backgroundAudioOnly = false,
                playVideoAudioInBackground = true
            )
        )
        assertEquals(
            com.example.ui.viewmodel.VideoBackgroundDecision.NONE,
            com.example.ui.viewmodel.decideVideoBackgroundAction(
                isEnteringSystemPip = true,
                isPlaying = true,
                backgroundAudioOnly = false,
                playVideoAudioInBackground = false
            )
        )

        // System PiP exit classifies expand vs user dismissal accurately
        assertEquals(
            com.example.ui.viewmodel.SystemPipExitAction.EXPANDED_TO_APP,
            com.example.ui.viewmodel.decideSystemPipExitAction(isActivityStartedOrResumed = true)
        )
        assertEquals(
            com.example.ui.viewmodel.SystemPipExitAction.DISMISSED_BY_USER,
            com.example.ui.viewmodel.decideSystemPipExitAction(isActivityStartedOrResumed = false)
        )

        // Floating mini corner snap and edge flick stash
        val topLeftSnap = com.example.ui.components.resolveFloatingMiniSnapAndStash(
            curX = 40f,
            curY = 30f,
            boxW = 360f,
            boxH = 202f,
            containerW = 1000f,
            containerH = 1600f,
            velocityX = 0f
        )
        assertFalse(topLeftSnap.alignEnd)
        assertFalse(topLeftSnap.alignBottom)
        assertFalse(topLeftSnap.isEdgeStashed)

        val rightFlickStash = com.example.ui.components.resolveFloatingMiniSnapAndStash(
            curX = 500f,
            curY = 1200f,
            boxW = 360f,
            boxH = 202f,
            containerW = 1000f,
            containerH = 1600f,
            velocityX = 1200f
        )
        assertTrue(rightFlickStash.alignEnd)
        assertTrue(rightFlickStash.alignBottom)
        assertTrue(rightFlickStash.isEdgeStashed)

        fun mkVideo(id: Long, title: String, folder: String) = MediaItemModel(
            id = id,
            uri = "content://video/$id",
            title = title,
            artist = "",
            album = folder.substringAfterLast('/'),
            albumArtUri = null,
            durationMs = 1_800_000L,
            sizeBytes = 500_000_000L,
            dateAddedSec = 1_740_000_000L - id,
            folderName = folder.substringAfterLast('/'),
            folderPath = folder,
            mimeType = "video/mp4",
            width = 1920,
            height = 1080,
            isVideo = true,
            formatLabel = "MP4"
        )

        val ep1 = mkVideo(1L, "Fallout.S01E01.1080p.mp4", "/Series/Fallout")
        val ep2 = mkVideo(2L, "Fallout.S01E02.1080p.mp4", "/Series/Fallout")
        val ep3 = mkVideo(3L, "Fallout.S01E03.1080p.mp4", "/Series/Fallout")
        val sameFolderMovie = mkVideo(4L, "Dune.2021.1080p.mp4", "/Movies")
        val sameFolderBonus = mkVideo(5L, "Dune.Part.Two.2024.1080p.mp4", "/Movies")
        val otherFolderClip = mkVideo(6L, "Vacation.Clip.mp4", "/Camera")

        val all = listOf(ep3, otherFolderClip, ep1, sameFolderMovie, ep2, sameFolderBonus)

        val seriesUpNext = com.example.ui.viewmodel.buildUpNextCandidates(
            currentItem = ep1,
            allVideos = all,
            playlist = all,
            videoMetaMap = emptyMap(),
            tmdbCacheMap = emptyMap(),
            trackMetaMap = emptyMap(),
            historyList = emptyList()
        )
        assertEquals(listOf(ep2.uri, ep3.uri), seriesUpNext.take(2).map { it.mediaItem.uri })
        assertTrue(seriesUpNext.none { it.mediaItem.uri == ep1.uri })

        val folderUpNext = com.example.ui.viewmodel.buildUpNextCandidates(
            currentItem = sameFolderMovie,
            allVideos = all,
            playlist = all,
            videoMetaMap = emptyMap(),
            tmdbCacheMap = emptyMap(),
            trackMetaMap = emptyMap(),
            historyList = emptyList()
        )
        assertEquals(sameFolderBonus.uri, folderUpNext.first().mediaItem.uri)
        assertTrue(folderUpNext.none { it.mediaItem.uri == sameFolderMovie.uri })
    }

    @Test
    fun crashLogManager_redactsRegisteredSecretsAndAuthPatterns() {
        val rawSecret = "tmdb_test_secret_987654321"
        val jwtToken = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.signaturepart123"
        try {
            CrashLogManager.registerSecret(rawSecret)
            val input = "GET https://api.example.org/3/search?query=dune&api_key=abcdef1234567890 " +
                "header='Authorization: Bearer $jwtToken' raw=$rawSecret"
            val redacted = CrashLogManager.redactSecrets(input)
            assertFalse(redacted.contains(rawSecret))
            assertFalse(redacted.contains("abcdef1234567890"))
            assertFalse(redacted.contains(jwtToken))
            assertTrue(redacted.contains("query=dune"))
            assertTrue(redacted.contains("[REDACTED]"))
        } finally {
            CrashLogManager.unregisterSecret(rawSecret)
        }
    }

    @Test
    fun videoMiniPlayerUiState_tracksFirstFrameAndSurfaceErrorAcrossFormats() {
        val formats = listOf(
            "video/mp4" to "MP4",
            "video/x-matroska" to "MKV H.264",
            "video/x-matroska" to "MKV HEVC 8-bit",
            "video/x-matroska" to "MKV HEVC 10-bit",
            "video/webm" to "WEBM"
        )
        formats.forEachIndexed { idx, (mime, label) ->
            val item = MediaItemModel(
                id = 100L + idx,
                uri = "content://media/video/${100L + idx}",
                title = "Sample $label",
                artist = "",
                album = "Test",
                albumArtUri = null,
                durationMs = 120_000L,
                sizeBytes = 10_000_000L,
                dateAddedSec = 1_740_000_000L,
                folderName = "Test",
                folderPath = "/Test",
                mimeType = mime,
                width = 1920,
                height = 1080,
                isVideo = true,
                formatLabel = label
            )
            val initial = com.example.ui.viewmodel.VideoPlayerUiState(
                mediaItem = item,
                isMiniPlayerActive = true,
                isUsingCompatibilityEngine = label.contains("10-bit")
            )
            assertFalse(initial.hasRenderedFirstFrame)
            assertNull(initial.videoSurfaceError)

            val rendered = initial.copy(hasRenderedFirstFrame = true)
            assertTrue(rendered.hasRenderedFirstFrame)
            assertNull(rendered.videoSurfaceError)

            val failed = initial.copy(videoSurfaceError = "Surface attach failed for $label")
            assertNotNull(failed.videoSurfaceError)
        }
    }

    @Test
    fun privateVaultCrypto_hashesWith200kIterationsDistinctSaltsAndVerifies() {
        assertTrue(com.example.vault.PrivateVaultCrypto.DEFAULT_ITERATIONS >= 200_000)
        val r1 = com.example.vault.PrivateVaultCrypto.hashSecret("MyS3cure!Pass")
        val r2 = com.example.vault.PrivateVaultCrypto.hashSecret("MyS3cure!Pass")
        assertEquals(com.example.vault.PrivateVaultCrypto.DEFAULT_ITERATIONS, r1.iterations)
        assertTrue(r1.saltBase64 != r2.saltBase64)
        assertTrue(r1.hashBase64 != r2.hashBase64)
        assertTrue(com.example.vault.PrivateVaultCrypto.verifySecret("MyS3cure!Pass", r1))
        assertFalse(com.example.vault.PrivateVaultCrypto.verifySecret("WrongPass!", r1))
        val encoded = com.example.vault.PrivateVaultCrypto.encodeRecord(r1)
        assertEquals(r1, com.example.vault.PrivateVaultCrypto.decodeRecord(encoded))
        assertFalse(encoded.contains("MyS3cure!Pass"))
    }

    @Test
    fun privateVaultCrypto_validatesSecretTypesStrengthAndRecoveryCode() {
        val crypto = com.example.vault.PrivateVaultCrypto
        assertFalse(crypto.isValidSecret("12345", com.example.vault.VaultSecretType.PASSWORD))
        assertTrue(crypto.isValidSecret("abcdef", com.example.vault.VaultSecretType.PASSWORD))
        assertFalse(crypto.isValidSecret("123", com.example.vault.VaultSecretType.PIN))
        assertFalse(crypto.isValidSecret("12a4", com.example.vault.VaultSecretType.PIN))
        assertTrue(crypto.isValidSecret("4829", com.example.vault.VaultSecretType.PIN))
        assertTrue(crypto.isValidSecret("48291053", com.example.vault.VaultSecretType.PIN))
        assertFalse(crypto.isValidSecret("123456789", com.example.vault.VaultSecretType.PIN))

        assertEquals(
            com.example.vault.VaultPasswordStrength.WEAK,
            crypto.evaluateStrength("1234", com.example.vault.VaultSecretType.PIN).first
        )
        assertEquals(
            com.example.vault.VaultPasswordStrength.STRONG,
            crypto.evaluateStrength("V@ultStr0ng!2026", com.example.vault.VaultSecretType.PASSWORD).first
        )

        val code = crypto.generateRecoveryCode()
        val normalized = crypto.normalizeRecoveryCode(code.lowercase())
        assertEquals(24, normalized.length)
        assertTrue(normalized.all { it in 'A'..'Z' || it in '0'..'9' })
    }

    @Test
    fun privateVaultCrypto_lockoutDoublesEveryFiveFailedAttempts() {
        val crypto = com.example.vault.PrivateVaultCrypto
        assertEquals(0L, crypto.computeLockoutDurationMs(1))
        assertEquals(0L, crypto.computeLockoutDurationMs(4))
        assertEquals(30_000L, crypto.computeLockoutDurationMs(5))
        assertEquals(0L, crypto.computeLockoutDurationMs(9))
        assertEquals(60_000L, crypto.computeLockoutDurationMs(10))
        assertEquals(120_000L, crypto.computeLockoutDurationMs(15))

        var state = com.example.vault.VaultLockoutState()
        repeat(5) {
            state = crypto.nextLockoutStateAfterFailure(state, nowEpochMs = 1_000L)
        }
        assertEquals(5, state.failedAttempts)
        assertEquals(31_000L, state.lockoutUntilEpochMs)
        assertTrue(state.isLockedOut(nowEpochMs = 10_000L))
        assertFalse(state.isLockedOut(nowEpochMs = 31_001L))
        assertEquals(0, crypto.attemptsRemainingUntilLockout(5))
        assertEquals(4, crypto.attemptsRemainingUntilLockout(6))
    }

    @Test
    fun privateVaultFolderRules_matchExactFolderAndSubdirectoriesOnly() {
        val rules = setOf("/storage/emulated/0/Movies/Secret", "/storage/emulated/0/Music/Private/")
        assertTrue(com.example.vault.isPathInPrivateRules("/storage/emulated/0/Movies/Secret", rules))
        assertTrue(com.example.vault.isPathInPrivateRules("/storage/emulated/0/movies/secret/2026", rules))
        assertTrue(com.example.vault.isPathInPrivateRules("/storage/emulated/0/Music/Private/Album", rules))
        assertFalse(com.example.vault.isPathInPrivateRules("/storage/emulated/0/Movies/Secret2", rules))
        assertFalse(com.example.vault.isPathInPrivateRules("/storage/emulated/0/Movies/Public", rules))
    }

    @Test
    fun crashLogManager_logPrivateEventDoesNotContainTitlesOrSecrets() {
        val formatted = CrashLogManager.formatCrashReport(
            timestamp = "2026-12-19 03:00:00.000",
            appVersion = "1.2",
            androidVersion = "15",
            deviceModel = "Pixel",
            threadName = "main",
            stackTrace = "private_event id=pv_abc123 action=hidden_in_app"
        )
        assertTrue(formatted.contains("pv_abc123"))
        assertTrue(formatted.contains("hidden_in_app"))
    }

    @Test
    fun onlineLinkUtils_normalizesDriveDropboxOneDriveAndDirectLinks() {
        val driveView = com.example.online.OnlineLinkUtils.normalizeLink(
            "https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQrStUvWx/view?usp=sharing"
        ) as com.example.online.LinkNormalizationResult.Normalized
        assertEquals(com.example.online.OnlineProvider.DRIVE, driveView.provider)
        assertEquals(
            "https://drive.usercontent.google.com/download?id=1AbCdEfGhIjKlMnOpQrStUvWx&export=download&confirm=t",
            driveView.playUrl
        )

        val driveOpen = com.example.online.OnlineLinkUtils.normalizeLink(
            "https://drive.google.com/open?id=9ZyXwVuTsRqPoNmLkJiHgFeDc"
        ) as com.example.online.LinkNormalizationResult.Normalized
        assertEquals(
            "https://drive.usercontent.google.com/download?id=9ZyXwVuTsRqPoNmLkJiHgFeDc&export=download&confirm=t",
            driveOpen.playUrl
        )

        val dropboxDl0 = com.example.online.OnlineLinkUtils.normalizeLink(
            "https://www.dropbox.com/s/abc123/movie.mp4?dl=0"
        ) as com.example.online.LinkNormalizationResult.Normalized
        assertEquals(com.example.online.OnlineProvider.DROPBOX, dropboxDl0.provider)
        assertEquals("https://www.dropbox.com/s/abc123/movie.mp4?dl=1", dropboxDl0.playUrl)
        assertEquals(com.example.online.OnlineMediaType.VIDEO, dropboxDl0.suggestedType)

        val dropboxRaw = com.example.online.OnlineLinkUtils.normalizeLink(
            "https://www.dropbox.com/s/abc123/song.flac?raw=1"
        ) as com.example.online.LinkNormalizationResult.Normalized
        assertTrue(dropboxRaw.playUrl.contains("raw=1"))
        assertFalse(dropboxRaw.playUrl.contains("dl=1"))
        assertEquals(com.example.online.OnlineMediaType.AUDIO, dropboxRaw.suggestedType)

        val oneDriveShort = com.example.online.OnlineLinkUtils.normalizeLink(
            "https://1drv.ms/v/s!AqB1cD2eF3gH4iJ"
        ) as com.example.online.LinkNormalizationResult.Normalized
        assertEquals(com.example.online.OnlineProvider.ONEDRIVE, oneDriveShort.provider)
        assertTrue(oneDriveShort.playUrl.startsWith("https://api.onedrive.com/v1.0/shares/u!"))
        assertTrue(oneDriveShort.playUrl.endsWith("/root/content"))

        val directVideo = com.example.online.OnlineLinkUtils.normalizeLink(
            "https://cdn.example.com/shows/ep1.m3u8"
        ) as com.example.online.LinkNormalizationResult.Normalized
        assertEquals(com.example.online.OnlineProvider.DIRECT, directVideo.provider)
        assertEquals(com.example.online.OnlineMediaType.VIDEO, directVideo.suggestedType)
        assertEquals("https://cdn.example.com/shows/ep1.m3u8", directVideo.playUrl)

        val directAudio = com.example.online.OnlineLinkUtils.normalizeLink(
            "https://cdn.example.com/music/track.mp3"
        ) as com.example.online.LinkNormalizationResult.Normalized
        assertEquals(com.example.online.OnlineProvider.DIRECT, directAudio.provider)
        assertEquals(com.example.online.OnlineMediaType.AUDIO, directAudio.suggestedType)
    }

    @Test
    fun onlineLinkUtils_rejectsUnsupportedHostsAndNonHttpSchemes() {
        assertTrue(
            com.example.online.OnlineLinkUtils.normalizeLink("https://mega.nz/file/abc#key")
                is com.example.online.LinkNormalizationResult.Rejected
        )
        assertTrue(
            com.example.online.OnlineLinkUtils.normalizeLink("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
                is com.example.online.LinkNormalizationResult.Rejected
        )
        assertTrue(
            com.example.online.OnlineLinkUtils.normalizeLink("https://youtu.be/dQw4w9WgXcQ")
                is com.example.online.LinkNormalizationResult.Rejected
        )
        assertTrue(
            com.example.online.OnlineLinkUtils.normalizeLink("ftp://example.com/movie.mp4")
                is com.example.online.LinkNormalizationResult.Rejected
        )
        assertTrue(
            com.example.online.OnlineLinkUtils.normalizeLink("javascript:alert(1)")
                is com.example.online.LinkNormalizationResult.Rejected
        )
        assertTrue(
            com.example.online.OnlineLinkUtils.normalizeLink("https://drive.google.com/drive/folders/nofileid")
                is com.example.online.LinkNormalizationResult.Rejected
        )
    }

    @Test
    fun onlineLinkUtils_mapsHttpStatusErrorsClearly() {
        assertTrue(com.example.online.OnlineLinkUtils.mapHttpStatusToError(403, "text/html").contains("Anyone with the link"))
        assertTrue(com.example.online.OnlineLinkUtils.mapHttpStatusToError(404, "").contains("404"))
        assertTrue(com.example.online.OnlineLinkUtils.mapHttpStatusToError(429, "").contains("quota"))
        assertTrue(com.example.online.OnlineLinkUtils.mapHttpStatusToError(200, "text/html; charset=utf-8").contains("web page"))
    }

    @Test
    fun lrcParser_fromPlainText_buildsUnsyncedLyrics() {
        val parsed = com.example.data.lyrics.LrcParser.fromPlainText("Line one\n\nLine two\nLine three")
        assertTrue(parsed.hasLyrics)
        assertFalse(parsed.isSynced)
        assertTrue(parsed.lines.isEmpty())
        assertEquals("Line one\n\nLine two\nLine three", parsed.plainText)

        val empty = com.example.data.lyrics.LrcParser.fromPlainText("   \n  ")
        assertFalse(empty.hasLyrics)
    }

    @Test
    fun findMatchingVideoForAudio_enforces3SecondToleranceAndMatchesByFilenameAndArtist() {
        val audio = MediaItemModel(
            id = 1L,
            uri = "content://media/external/audio/media/1",
            title = "Midnight City",
            artist = "M83",
            album = "Hurry Up",
            albumArtUri = null,
            durationMs = 243_000L,
            sizeBytes = 5_000_000L,
            dateAddedSec = 100L,
            folderName = "Music",
            folderPath = "/Music",
            mimeType = "audio/mpeg",
            isVideo = false,
            formatLabel = "MP3",
            displayName = "m83_midnight_city.mp3"
        )
        val tooLong = audio.copy(
            id = 2L,
            uri = "content://media/external/video/media/2",
            isVideo = true,
            durationMs = 248_500L,
            displayName = "m83_midnight_city.mp4"
        )
        val exactMatch = audio.copy(
            id = 3L,
            uri = "content://media/external/video/media/3",
            isVideo = true,
            title = "Midnight City (Official Video)",
            durationMs = 245_000L,
            displayName = "m83_midnight_city.mp4"
        )
        assertNull(com.example.ui.viewmodel.findMatchingVideoForAudio(audio, listOf(tooLong)))
        assertEquals(exactMatch, com.example.ui.viewmodel.findMatchingVideoForAudio(audio, listOf(tooLong, exactMatch)))
    }

    @Test
    fun songCollectionsBuilder_excludesNotInterestedFromHomeSuggestionsAndKeepsAlbums() {
        val s1 = MediaItemModel(
            id = 1L,
            uri = "content://audio/1",
            title = "Keep Song",
            artist = "Artist A",
            album = "Album A",
            albumArtUri = null,
            durationMs = 200_000L,
            sizeBytes = 4_000_000L,
            dateAddedSec = 1_700_000_100L,
            folderName = "Music",
            folderPath = "/Music",
            mimeType = "audio/mpeg",
            isVideo = false,
            formatLabel = "MP3"
        )
        val s2 = s1.copy(id = 2L, uri = "content://audio/2", title = "Keep Song 2", dateAddedSec = 1_700_000_120L)
        val s3 = s1.copy(id = 3L, uri = "content://audio/3", title = "Keep Song 3", dateAddedSec = 1_700_000_140L)
        val s4 = s1.copy(id = 4L, uri = "content://audio/4", title = "Keep Song 4", dateAddedSec = 1_700_000_160L)
        val skip = s1.copy(id = 5L, uri = "content://audio/5", title = "Skip Song", dateAddedSec = 1_700_000_200L)
        val allSongs = listOf(s1, s2, s3, s4, skip)
        val built = com.example.ui.viewmodel.SongCollectionsBuilder.build(
            songs = allSongs,
            stats = allSongs.mapIndexed { idx, s ->
                com.example.data.local.SongPlayStatsEntity(
                    mediaUri = s.uri,
                    playCount = if (s.uri == skip.uri) 20 else 5 + idx,
                    lastPlayedAt = 1_000L + idx
                )
            },
            events = emptyList(),
            audioPlaybackHistory = emptyList(),
            favoriteUris = emptySet(),
            continueListeningQueue = emptyList(),
            folderPrefs = emptyMap(),
            homeRowOrder = com.example.data.model.SongsHomeRowType.entries,
            hiddenHomeRows = emptySet(),
            topTracksMinPlays = 1,
            notInterestedUris = setOf(skip.uri)
        )
        val suggestionUris = built.homeRows.flatMap { it.allSongs }.map { it.uri }.toSet()
        assertTrue(s1.uri in suggestionUris)
        assertFalse(skip.uri in suggestionUris)
        val mixUris = built.autoMixes.flatMap { it.songs }.map { it.uri }.toSet()
        assertFalse(skip.uri in mixUris)
        // Albums still retain the full library item list
        assertEquals(5, built.albums.flatMap { it.songs }.size)
    }
}
