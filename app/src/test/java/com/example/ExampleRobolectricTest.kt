package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.defaultDarkAuroraPalette
import com.example.ui.theme.extractPaletteFromBitmap
import com.example.ui.theme.fastStackBlur
import com.example.ui.theme.normalizeAuroraColor
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import com.example.ui.viewmodel.buildVideoExtractorsFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import android.database.sqlite.SQLiteDatabase
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import com.example.data.local.FolderPreferencesEntity
import com.example.data.local.PixashDatabase
import com.example.data.local.SavedAudioSessionEntity
import com.example.data.model.ThemeMode
import com.example.ui.theme.PixashTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Pixash Play", appName)
  }

  @Test
  fun `room migration v6 to v9 preserves playlists favorites saved session custom thumbnails and adds damaged ranges and cached media`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "test_pixash_v6_to_v9.db"
    val dbFile = context.getDatabasePath(dbName)
    dbFile.parentFile?.mkdirs()
    if (dbFile.exists()) dbFile.delete()

    val legacyDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    try {
      legacyDb.execSQL("CREATE TABLE `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
      legacyDb.execSQL("CREATE TABLE `playlist_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `playlistId` INTEGER NOT NULL, `mediaId` INTEGER NOT NULL, `mediaUri` TEXT NOT NULL, `isVideo` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `albumArtUri` TEXT, `addedAt` INTEGER NOT NULL, FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
      legacyDb.execSQL("CREATE INDEX `index_playlist_items_playlistId` ON `playlist_items` (`playlistId`)")
      legacyDb.execSQL("CREATE UNIQUE INDEX `index_playlist_items_playlistId_mediaUri` ON `playlist_items` (`playlistId`, `mediaUri`)")
      legacyDb.execSQL("CREATE TABLE `favorites` (`mediaUri` TEXT NOT NULL, `mediaId` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `albumArtUri` TEXT, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      legacyDb.execSQL("CREATE UNIQUE INDEX `index_favorites_mediaUri` ON `favorites` (`mediaUri`)")
      legacyDb.execSQL("CREATE TABLE `playback_history` (`mediaUri` TEXT NOT NULL, `mediaId` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `albumArtUri` TEXT, `lastPositionMs` INTEGER NOT NULL, `lastPlayedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      legacyDb.execSQL("CREATE TABLE `picked_media` (`mediaUri` TEXT NOT NULL, `mediaId` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `albumArtUri` TEXT, `durationMs` INTEGER NOT NULL, `sizeBytes` INTEGER NOT NULL, `dateAddedSec` INTEGER NOT NULL, `folderName` TEXT NOT NULL, `folderPath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, `formatLabel` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      legacyDb.execSQL("CREATE TABLE `track_metadata` (`mediaUri` TEXT NOT NULL, `title` TEXT, `artist` TEXT, `album` TEXT, `genre` TEXT, `year` INTEGER, `customArtUri` TEXT, `customDisplayName` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      legacyDb.execSQL("CREATE TABLE `video_preferences` (`mediaUri` TEXT NOT NULL, `playbackSpeed` REAL NOT NULL, `aspectRatioMode` TEXT NOT NULL, `preferredAudioLanguage` TEXT, `preferredAudioLabel` TEXT, `preferredAudioGroupIndex` INTEGER NOT NULL, `preferredAudioTrackIndex` INTEGER NOT NULL, `preferredSubtitleLanguage` TEXT, `preferredSubtitleLabel` TEXT, `preferredSubtitleGroupIndex` INTEGER NOT NULL, `preferredSubtitleTrackIndex` INTEGER NOT NULL, `subtitlesDisabled` INTEGER NOT NULL, `useCompatibilityEngine` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      legacyDb.execSQL("CREATE TABLE `video_bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaUri` TEXT NOT NULL, `label` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      legacyDb.execSQL("CREATE INDEX `index_video_bookmarks_mediaUri` ON `video_bookmarks` (`mediaUri`)")
      legacyDb.execSQL("CREATE TABLE `network_sources` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `protocol` TEXT NOT NULL, `host` TEXT NOT NULL, `port` INTEGER NOT NULL, `basePath` TEXT NOT NULL, `username` TEXT NOT NULL, `password` TEXT NOT NULL, `useTls` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")

      legacyDb.execSQL("INSERT INTO playlists (id, name, createdAt, updatedAt) VALUES (1, 'Road Trip', 1000, 2000)")
      legacyDb.execSQL("INSERT INTO playlist_items (id, playlistId, mediaId, mediaUri, isVideo, title, subtitle, durationMs, albumArtUri, addedAt) VALUES (10, 1, 7, 'content://media/external/audio/media/7', 0, 'Night Drive', 'Artist', 240000, NULL, 2000)")
      legacyDb.execSQL("INSERT INTO favorites (mediaUri, mediaId, isVideo, title, subtitle, durationMs, albumArtUri, addedAt) VALUES ('content://media/external/video/media/9', 9, 1, 'Sunset Clip', 'Movies', 95000, NULL, 3000)")
      legacyDb.execSQL("INSERT INTO track_metadata (mediaUri, title, artist, album, genre, year, customArtUri, customDisplayName, updatedAt) VALUES ('content://media/external/video/media/9', NULL, NULL, NULL, NULL, NULL, 'file:///data/user/0/com.example/files/custom_thumb_9.jpg', 'Sunset_Custom.mp4', 4000)")
      legacyDb.version = 6
    } finally {
      legacyDb.close()
    }

    val migratedDb = Room.databaseBuilder(context, PixashDatabase::class.java, dbName)
      .addMigrations(
        PixashDatabase.MIGRATION_6_7,
        PixashDatabase.MIGRATION_7_8,
        PixashDatabase.MIGRATION_8_9,
        PixashDatabase.MIGRATION_9_10,
        PixashDatabase.MIGRATION_10_11,
        PixashDatabase.MIGRATION_11_12
      )
      .allowMainThreadQueries()
      .build()
    try {
      runBlocking {
        val dao = migratedDb.pixashDao()
        val playlists = dao.observePlaylists().first()
        assertEquals(1, playlists.size)
        assertEquals("Road Trip", playlists[0].name)
        assertEquals(1, playlists[0].itemCount)

        val favUris = dao.observeFavoriteUris().first()
        assertEquals(listOf("content://media/external/video/media/9"), favUris)

        val thumbMeta = dao.getTrackMetadata("content://media/external/video/media/9")
        assertNotNull(thumbMeta)
        assertEquals("file:///data/user/0/com.example/files/custom_thumb_9.jpg", thumbMeta?.customArtUri)
        assertEquals("Sunset_Custom.mp4", thumbMeta?.customDisplayName)

        dao.upsertSavedAudioSession(
          SavedAudioSessionEntity(
            id = 0,
            currentMediaUri = "content://media/external/audio/media/7",
            currentIndex = 0,
            positionMs = 45_000L,
            shuffleEnabled = false,
            repeatMode = 0,
            playbackSpeed = 1.0f,
            sourceLabel = "Road Trip",
            queueJson = "[]"
          )
        )
        assertEquals(45_000L, dao.getSavedAudioSession()?.positionMs)

        dao.upsertFolderPreference(
          FolderPreferencesEntity(
            folderPath = "/storage/emulated/0/Movies",
            customDisplayName = "My Clips",
            isHidden = true
          )
        )
        assertEquals("My Clips", dao.getFolderPreference("/storage/emulated/0/Movies")?.customDisplayName)

        dao.insertDamagedRange(
          com.example.data.local.DamagedVideoRangeEntity(
            mediaUri = "content://media/external/video/media/9",
            startMs = 20_000L,
            endMs = 25_000L
          )
        )
        val damaged = dao.getDamagedRangesForMedia("content://media/external/video/media/9")
        assertEquals(1, damaged.size)
        assertEquals(20_000L, damaged[0].startMs)
        assertEquals(25_000L, damaged[0].endMs)

        dao.replaceCachedVideos(
          listOf(
            com.example.data.local.CachedMediaEntity(
              uri = "content://media/external/video/media/9",
              id = 9L,
              title = "Sunset Clip",
              artist = "Movies",
              album = "Movies",
              albumArtUri = null,
              durationMs = 95_000L,
              sizeBytes = 1024L,
              dateAddedSec = 1000L,
              folderName = "Movies",
              folderPath = "/storage/emulated/0/Movies",
              mimeType = "video/mp4",
              width = 1920,
              height = 1080,
              isVideo = true,
              formatLabel = "MP4",
              filePath = "/storage/emulated/0/Movies/Sunset Clip.mp4",
              displayName = "Sunset Clip.mp4",
              genre = "",
              year = 0,
              bitrateKbps = 0
            )
          )
        )
        assertEquals(1, dao.getCachedVideosSnapshot().size)

        dao.upsertTelegramChannels(
          listOf(
            com.example.data.local.TelegramChannelEntity(
              chatId = -100999L,
              title = "Cinema Hub",
              chatType = "CHANNEL",
              isPinned = true,
              hasUnseen = true,
              newFilesCount = 2,
              lastMessageDateSec = 5000L
            )
          )
        )
        dao.upsertTelegramMedia(
          listOf(
            com.example.data.local.TelegramMediaEntity(
              messageKey = "-100999_44",
              chatId = -100999L,
              messageId = 44L,
              fileId = 700,
              title = "Trailer 4K",
              fileName = "trailer.mkv",
              mimeType = "video/x-matroska",
              isVideo = true,
              durationSec = 120,
              sizeBytes = 12_345_678L,
              dateSec = 5000L,
              channelTitle = "Cinema Hub"
            )
          )
        )
        val channels = dao.observeTelegramChannels().first()
        assertEquals(1, channels.size)
        assertEquals(2, channels.sumOf { if (it.hasUnseen) it.newFilesCount else 0 })
        assertEquals(1, dao.observeTelegramMediaForChat(-100999L).first().size)
        dao.clearTelegramChannelUnseen(-100999L)
        assertEquals(0, dao.getTelegramChannel(-100999L)?.newFilesCount)

        dao.setTelegramMediaOfflinePinned("-100999_44", true)
        dao.updateTelegramMediaDownloadProgress(
          fileId = 700,
          path = "/tmp/trailer.mkv",
          downloadedBytes = 12_345_678L,
          completed = true,
          accessedAt = 99_999L
        )
        val offlineItem = dao.getTelegramMediaByKey("-100999_44")
        assertNotNull(offlineItem)
        assertTrue(offlineItem!!.isOfflinePinned)
        assertTrue(offlineItem.isDownloaded)
        assertEquals(12_345_678L, offlineItem.downloadedBytes)
        assertEquals(1, dao.observeTelegramOfflineAndDownloaded().first().size)
      }
    } finally {
      migratedDb.close()
      dbFile.delete()
    }
  }

  @Test
  fun `pixashTheme renders cleanly in both light and dark mode`() {
    val themeModeState = androidx.compose.runtime.mutableStateOf(ThemeMode.LIGHT)
    composeTestRule.setContent {
      PixashTheme(themeMode = themeModeState.value) {
        Surface(color = MaterialTheme.colorScheme.background) {
          Text("Theme OK", color = MaterialTheme.colorScheme.onBackground)
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.runOnUiThread {
      themeModeState.value = ThemeMode.DARK
    }
    composeTestRule.waitForIdle()
  }

  @Test
  fun `normalizeAuroraColor prevents muddy darks and keeps airy light pastels`() {
    val nearBlack = Color(0xFF0A0508)
    val darkNormalized = normalizeAuroraColor(nearBlack, isLightTheme = false)
    val darkHsl = FloatArray(3)
    ColorUtils.colorToHSL(darkNormalized.toArgb(), darkHsl)
    assertTrue("Dark theme aurora lightness should stay >= 0.45", darkHsl[2] in 0.45f..0.67f)

    val deepBlue = Color(0xFF0A1E6E)
    val lightNormalized = normalizeAuroraColor(deepBlue, isLightTheme = true)
    val lightHsl = FloatArray(3)
    ColorUtils.colorToHSL(lightNormalized.toArgb(), lightHsl)
    assertTrue("Light theme aurora lightness should be pastel >= 0.67", lightHsl[2] in 0.67f..0.85f)
  }

  @Test
  fun `extractPaletteFromBitmap extracts vivid colors from artwork`() {
    val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint()
    paint.color = AndroidColor.rgb(220, 40, 30)
    canvas.drawRect(0f, 0f, 32f, 64f, paint)
    paint.color = AndroidColor.rgb(255, 195, 20)
    canvas.drawRect(32f, 0f, 64f, 64f, paint)

    val extracted = extractPaletteFromBitmap(bmp, isLightTheme = false)
    val defaultPalette = defaultDarkAuroraPalette()
    assertNotEquals(defaultPalette.primary, extracted.primary)
    assertNotEquals(defaultPalette.accent, extracted.accent)
  }

  @Test
  fun `fastStackBlur preserves bitmap dimensions cleanly`() {
    val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(AndroidColor.MAGENTA)
    val blurred = fastStackBlur(bmp, radius = 12)
    assertEquals(48, blurred.width)
    assertEquals(48, blurred.height)
  }

  @Test
  fun `defaultExtractorsFactory seeks to 120 seconds for both MKV and MP4 without resetting to zero`() {
    val defaultFactory = buildVideoExtractorsFactory(useTolerantExtractors = false)
    val mkvBytes = buildMinimalSeekableMkv240s()
    val mp4Bytes = buildMinimalSeekableMp4240s()

    val mkvSeekMap = extractSeekMap(defaultFactory.createExtractors(), mkvBytes)
    assertNotNull("MKV SeekMap must be emitted by default extractors", mkvSeekMap)
    assertTrue("MKV SeekMap must be seekable", mkvSeekMap!!.isSeekable)
    val mkvSeek120s = mkvSeekMap.getSeekPoints(120_000_000L).first
    assertEquals("MKV seekTo(120000ms) must resolve near 120s, not 0", 120_000_000L, mkvSeek120s.timeUs)

    val mp4SeekMap = extractSeekMap(defaultFactory.createExtractors(), mp4Bytes)
    assertNotNull("MP4 SeekMap must be emitted by default extractors", mp4SeekMap)
    assertTrue("MP4 SeekMap must be seekable", mp4SeekMap!!.isSeekable)
    val mp4Seek120s = mp4SeekMap.getSeekPoints(120_000_000L).first
    assertEquals("MP4 seekTo(120000ms) must resolve near 120s, not 0", 120_000_000L, mp4Seek120s.timeUs)
  }

  private fun extractSeekMap(extractors: Array<Extractor>, data: ByteArray): SeekMap? {
    val dataSource = object : BaseDataSource(false) {
      private var pos = 0
      override fun open(dataSpec: DataSpec): Long {
        pos = dataSpec.position.toInt().coerceIn(0, data.size)
        return (data.size - pos).toLong()
      }
      override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (pos >= data.size) return C.RESULT_END_OF_INPUT
        val count = minOf(length, data.size - pos)
        System.arraycopy(data, pos, buffer, offset, count)
        pos += count
        return count
      }
      override fun getUri(): Uri = Uri.EMPTY
      override fun close() {}
    }

    val matched = extractors.firstOrNull { ext ->
      dataSource.open(DataSpec(Uri.EMPTY))
      val sniffInput = DefaultExtractorInput(dataSource, 0L, data.size.toLong())
      try {
        ext.sniff(sniffInput)
      } catch (_: java.io.EOFException) {
        false
      }
    } ?: return null

    var capturedSeekMap: SeekMap? = null
    val dummyTrack = object : TrackOutput {
      override fun format(format: Format) {}
      override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int {
        if (length <= 0) return 0
        val scratch = ByteArray(minOf(length, 1024))
        var remaining = length
        var totalRead = 0
        while (remaining > 0) {
          val r = input.read(scratch, 0, minOf(remaining, scratch.size))
          if (r == C.RESULT_END_OF_INPUT) {
            if (totalRead > 0) return totalRead
            if (allowEndOfInput) return C.RESULT_END_OF_INPUT
            throw java.io.EOFException("Unexpected end of input in test TrackOutput")
          }
          remaining -= r
          totalRead += r
        }
        return totalRead
      }
      override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
        data.skipBytes(length)
      }
      override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {}
    }
    val output = object : ExtractorOutput {
      override fun track(id: Int, type: Int): TrackOutput = dummyTrack
      override fun endTracks() {}
      override fun seekMap(seekMap: SeekMap) {
        capturedSeekMap = seekMap
      }
    }
    matched.init(output)

    var position = 0L
    val seekHolder = PositionHolder()
    dataSource.open(DataSpec(Uri.EMPTY, position, C.LENGTH_UNSET.toLong()))
    var input = DefaultExtractorInput(dataSource, position, data.size.toLong())
    var steps = 0
    while (capturedSeekMap == null && steps < 128) {
      steps++
      val res = try {
        matched.read(input, seekHolder)
      } catch (_: java.io.EOFException) {
        Extractor.RESULT_END_OF_INPUT
      }
      when (res) {
        Extractor.RESULT_CONTINUE -> position = input.position
        Extractor.RESULT_SEEK -> {
          position = seekHolder.position
          dataSource.open(DataSpec(Uri.EMPTY, position, C.LENGTH_UNSET.toLong()))
          input = DefaultExtractorInput(dataSource, position, data.size.toLong())
        }
        Extractor.RESULT_END_OF_INPUT -> break
      }
    }
    return capturedSeekMap
  }

  private fun buildMinimalSeekableMkv240s(): ByteArray {
    fun vintSize(size: Int): ByteArray {
      return when {
        size < 127 -> byteArrayOf((0x80 or size).toByte())
        else -> byteArrayOf((0x40 or (size ushr 8)).toByte(), (size and 0xFF).toByte())
      }
    }
    fun elem(id: ByteArray, body: ByteArray): ByteArray {
      val out = ByteArrayOutputStream()
      out.write(id)
      out.write(vintSize(body.size))
      out.write(body)
      return out.toByteArray()
    }
    fun uIntBytes(v: Long): ByteArray {
      if (v == 0L) return byteArrayOf(0)
      val tmp = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(v).array()
      val firstNonZero = tmp.indexOfFirst { it != 0.toByte() }
      return tmp.copyOfRange(firstNonZero, 8)
    }
    fun mkvSimpleBlock(trackNum: Int, relTime: Short, keyframe: Boolean, payload: ByteArray): ByteArray {
      val out = ByteArrayOutputStream()
      out.write(0x80 or trackNum)
      out.write((relTime.toInt() ushr 8) and 0xFF)
      out.write(relTime.toInt() and 0xFF)
      out.write(if (keyframe) 0x80 else 0x00)
      out.write(payload)
      return out.toByteArray()
    }

    val ebmlHeader = elem(
      byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte()),
      elem(byteArrayOf(0x42, 0x82.toByte()), "matroska".toByteArray(Charsets.US_ASCII)) +
        elem(byteArrayOf(0x42, 0x87.toByte()), byteArrayOf(4)) +
        elem(byteArrayOf(0x42, 0x85.toByte()), byteArrayOf(2))
    )

    val durationFloat64 = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putDouble(240_000.0).array()
    val infoElem = elem(
      byteArrayOf(0x15, 0x49, 0xA9.toByte(), 0x66),
      elem(byteArrayOf(0x2A, 0xD7.toByte(), 0xB1.toByte()), uIntBytes(1_000_000L)) +
        elem(byteArrayOf(0x44, 0x89.toByte()), durationFloat64)
    )

    val videoElem = elem(
      byteArrayOf(0xE0.toByte()),
      elem(byteArrayOf(0xB0.toByte()), uIntBytes(640)) +
        elem(byteArrayOf(0xBA.toByte()), uIntBytes(360))
    )
    val trackEntry = elem(
      byteArrayOf(0xAE.toByte()),
      elem(byteArrayOf(0xD7.toByte()), byteArrayOf(1)) +
        elem(byteArrayOf(0x73, 0xC5.toByte()), byteArrayOf(1)) +
        elem(byteArrayOf(0x83.toByte()), byteArrayOf(1)) +
        elem(byteArrayOf(0x86.toByte()), "V_VP8".toByteArray(Charsets.US_ASCII)) +
        videoElem
    )
    val tracksElem = elem(byteArrayOf(0x16, 0x54, 0xAE.toByte(), 0x6B), trackEntry)

    val cluster0 = elem(
      byteArrayOf(0x1F, 0x43, 0xB6.toByte(), 0x75),
      elem(byteArrayOf(0xE7.toByte()), uIntBytes(0L)) +
        elem(byteArrayOf(0xA3.toByte()), mkvSimpleBlock(1, 0, true, byteArrayOf(1, 2, 3, 4)))
    )
    val cluster1 = elem(
      byteArrayOf(0x1F, 0x43, 0xB6.toByte(), 0x75),
      elem(byteArrayOf(0xE7.toByte()), uIntBytes(120_000L)) +
        elem(byteArrayOf(0xA3.toByte()), mkvSimpleBlock(1, 0, true, byteArrayOf(5, 6, 7, 8)))
    )

    fun buildCues(pos0: Long, pos1: Long): ByteArray {
      val cp0 = elem(
        byteArrayOf(0xBB.toByte()),
        elem(byteArrayOf(0xB3.toByte()), uIntBytes(0L)) +
          elem(
            byteArrayOf(0xB7.toByte()),
            elem(byteArrayOf(0xF7.toByte()), byteArrayOf(1)) +
              elem(byteArrayOf(0xF1.toByte()), uIntBytes(pos0))
          )
      )
      val cp1 = elem(
        byteArrayOf(0xBB.toByte()),
        elem(byteArrayOf(0xB3.toByte()), uIntBytes(120_000L)) +
          elem(
            byteArrayOf(0xB7.toByte()),
            elem(byteArrayOf(0xF7.toByte()), byteArrayOf(1)) +
              elem(byteArrayOf(0xF1.toByte()), uIntBytes(pos1))
          )
      )
      return elem(byteArrayOf(0x1C, 0x53, 0xBB.toByte(), 0x6B), cp0 + cp1)
    }

    var cuesElem = buildCues(0L, 0L)
    repeat(4) {
      val pos0 = (infoElem.size + tracksElem.size + cuesElem.size).toLong()
      val pos1 = pos0 + cluster0.size
      cuesElem = buildCues(pos0, pos1)
    }

    val segmentBody = infoElem + tracksElem + cuesElem + cluster0 + cluster1
    val segmentElem = elem(byteArrayOf(0x18, 0x53, 0x80.toByte(), 0x67), segmentBody)
    return ebmlHeader + segmentElem
  }

  private fun buildMinimalSeekableMp4240s(): ByteArray {
    fun box(type: String, payload: ByteArray): ByteArray {
      val out = ByteBuffer.allocate(8 + payload.size).order(ByteOrder.BIG_ENDIAN)
      out.putInt(8 + payload.size)
      out.put(type.toByteArray(Charsets.US_ASCII))
      out.put(payload)
      return out.array()
    }
    fun fullBox(type: String, version: Int, flags: Int, payload: ByteArray): ByteArray {
      val hdr = ByteBuffer.allocate(4 + payload.size).order(ByteOrder.BIG_ENDIAN)
      hdr.putInt((version shl 24) or (flags and 0xFFFFFF))
      hdr.put(payload)
      return box(type, hdr.array())
    }

    val ftyp = box("ftyp", ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN).apply {
      put("isom".toByteArray(Charsets.US_ASCII))
      putInt(512)
      put("isom".toByteArray(Charsets.US_ASCII))
    }.array())

    val mvhd = fullBox("mvhd", 0, 0, ByteBuffer.allocate(96).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(0); putInt(0)
      putInt(1000)
      putInt(240_000)
      putInt(0x00010000)
      putShort(0x0100)
      put(ByteArray(10))
      putInt(0x00010000); putInt(0); putInt(0)
      putInt(0); putInt(0x00010000); putInt(0)
      putInt(0); putInt(0); putInt(0x40000000)
      put(ByteArray(24))
      putInt(2)
    }.array())

    val tkhd = fullBox("tkhd", 0, 3, ByteBuffer.allocate(80).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(0); putInt(0)
      putInt(1)
      putInt(0)
      putInt(240_000)
      putInt(0); putInt(0)
      putShort(0); putShort(0); putShort(0); putShort(0)
      putInt(0x00010000); putInt(0); putInt(0)
      putInt(0); putInt(0x00010000); putInt(0)
      putInt(0); putInt(0); putInt(0x40000000)
      putInt(640 shl 16)
      putInt(360 shl 16)
    }.array())

    val mdhd = fullBox("mdhd", 0, 0, ByteBuffer.allocate(20).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(0); putInt(0)
      putInt(1000)
      putInt(240_000)
      putShort(0x55C4.toShort())
      putShort(0)
    }.array())

    val hdlr = fullBox("hdlr", 0, 0, ByteBuffer.allocate(24).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(0)
      put("vide".toByteArray(Charsets.US_ASCII))
      putInt(0); putInt(0); putInt(0)
      putInt(0)
    }.array())

    val vmhd = fullBox("vmhd", 0, 1, ByteArray(8))
    val urlBox = fullBox("url ", 0, 1, ByteArray(0))
    val dref = fullBox("dref", 0, 0, ByteBuffer.allocate(4 + urlBox.size).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(1)
      put(urlBox)
    }.array())
    val dinf = box("dinf", dref)

    val avcC = box("avcC", byteArrayOf(
      1, 0x42, 0xC0.toByte(), 0x1E, 0xFF.toByte(),
      0xE1.toByte(), 0x00, 0x09,
      0x67, 0x42, 0xC0.toByte(), 0x1E, 0xF4.toByte(), 0x05, 0x01, 0x78, 0x80.toByte(),
      0x01, 0x00, 0x04, 0x68, 0xCE.toByte(), 0x3C, 0x80.toByte()
    ))
    val avc1 = box("avc1", ByteBuffer.allocate(78 + avcC.size).order(ByteOrder.BIG_ENDIAN).apply {
      put(ByteArray(6))
      putShort(1)
      put(ByteArray(16))
      putShort(640); putShort(360)
      putInt(0x00480000); putInt(0x00480000)
      putInt(0); putShort(1)
      put(ByteArray(32))
      putShort(24); putShort((-1).toShort())
      put(avcC)
    }.array())
    val stsd = fullBox("stsd", 0, 0, ByteBuffer.allocate(4 + avc1.size).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(1)
      put(avc1)
    }.array())

    val stts = fullBox("stts", 0, 0, ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(1)
      putInt(2)
      putInt(120_000)
    }.array())
    val stss = fullBox("stss", 0, 0, ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(2)
      putInt(1)
      putInt(2)
    }.array())
    val stsc = fullBox("stsc", 0, 0, ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(1)
      putInt(1); putInt(1); putInt(1)
    }.array())
    val stsz = fullBox("stsz", 0, 0, ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(8)
      putInt(2)
    }.array())

    fun buildMoovWithOffsets(chunk0Offset: Int, chunk1Offset: Int): ByteArray {
      val stco = fullBox("stco", 0, 0, ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN).apply {
        putInt(2)
        putInt(chunk0Offset)
        putInt(chunk1Offset)
      }.array())
      val stbl = box("stbl", stsd + stts + stss + stsc + stsz + stco)
      val minf = box("minf", vmhd + dinf + stbl)
      val mdia = box("mdia", mdhd + hdlr + minf)
      val trak = box("trak", tkhd + mdia)
      return box("moov", mvhd + trak)
    }

    val initialMoov = buildMoovWithOffsets(0, 0)
    val mdatDataStart = ftyp.size + initialMoov.size + 8
    val moov = buildMoovWithOffsets(mdatDataStart, mdatDataStart + 8)
    val mdat = box(
      "mdat",
      byteArrayOf(
        0x00, 0x00, 0x00, 0x04, 0x65, 0x88.toByte(), 0x84.toByte(), 0x21,
        0x00, 0x00, 0x00, 0x04, 0x65, 0x88.toByte(), 0x84.toByte(), 0x21
      )
    )
    return ftyp + moov + mdat
  }
}
