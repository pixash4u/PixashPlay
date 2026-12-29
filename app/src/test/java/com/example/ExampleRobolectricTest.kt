package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import com.example.data.local.FolderPreferencesEntity
import com.example.data.local.PixashDatabase
import com.example.data.local.SavedAudioSessionEntity
import com.example.data.model.ThemeMode
import com.example.ui.theme.PixashTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit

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
        PixashDatabase.MIGRATION_11_12,
        PixashDatabase.MIGRATION_12_13,
        PixashDatabase.MIGRATION_13_14,
        PixashDatabase.MIGRATION_14_15,
        PixashDatabase.MIGRATION_15_16,
        PixashDatabase.MIGRATION_16_17,
        PixashDatabase.MIGRATION_17_18,
        PixashDatabase.MIGRATION_18_19,
        PixashDatabase.MIGRATION_19_20,
        PixashDatabase.MIGRATION_20_21,
        PixashDatabase.MIGRATION_21_22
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

        val tableNames = buildSet {
          migratedDb.openHelper.writableDatabase
            .query("SELECT name FROM sqlite_master WHERE type='table'")
            .use { cursor ->
              while (cursor.moveToNext()) {
                add(cursor.getString(0))
              }
            }
        }
        val removedPrefix = "tele" + "gram"
        assertTrue("${removedPrefix}_channels should be dropped", "${removedPrefix}_channels" !in tableNames)
        assertTrue("${removedPrefix}_media should be dropped", "${removedPrefix}_media" !in tableNames)
        assertTrue("${removedPrefix}_played_items should be dropped", "${removedPrefix}_played_items" !in tableNames)
        assertTrue("playlists" in tableNames)
        assertTrue("favorites" in tableNames)
        assertTrue("saved_audio_session" in tableNames)
        assertTrue("cached_media" in tableNames)
        assertTrue("private_items" in tableNames)
        assertTrue("private_folder_rules" in tableNames)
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

  @Test
  fun `room migration v14 to v15 preserves existing data and tracks play counts and listening history`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "test_pixash_v14_to_v15.db"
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
      legacyDb.execSQL("CREATE TABLE `video_preferences` (`mediaUri` TEXT NOT NULL, `playbackSpeed` REAL NOT NULL, `aspectRatioMode` TEXT NOT NULL, `preferredAudioLanguage` TEXT, `preferredAudioLabel` TEXT, `preferredAudioGroupIndex` INTEGER NOT NULL, `preferredAudioTrackIndex` INTEGER NOT NULL, `preferredSubtitleLanguage` TEXT, `preferredSubtitleLabel` TEXT, `preferredSubtitleGroupIndex` INTEGER NOT NULL, `preferredSubtitleTrackIndex` INTEGER NOT NULL, `subtitlesDisabled` INTEGER NOT NULL, `useCompatibilityEngine` INTEGER NOT NULL DEFAULT 0, `useTolerantExtractor` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      legacyDb.execSQL("CREATE TABLE `video_bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaUri` TEXT NOT NULL, `label` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      legacyDb.execSQL("CREATE INDEX `index_video_bookmarks_mediaUri` ON `video_bookmarks` (`mediaUri`)")
      legacyDb.execSQL("CREATE TABLE `network_sources` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `protocol` TEXT NOT NULL, `host` TEXT NOT NULL, `port` INTEGER NOT NULL, `basePath` TEXT NOT NULL, `username` TEXT NOT NULL, `password` TEXT NOT NULL, `useTls` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      legacyDb.execSQL("CREATE TABLE `saved_audio_session` (`id` INTEGER NOT NULL, `currentMediaUri` TEXT NOT NULL, `currentIndex` INTEGER NOT NULL, `positionMs` INTEGER NOT NULL, `shuffleEnabled` INTEGER NOT NULL, `repeatMode` INTEGER NOT NULL, `playbackSpeed` REAL NOT NULL, `sourceLabel` TEXT NOT NULL, `queueJson` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      legacyDb.execSQL("CREATE TABLE `folder_preferences` (`folderPath` TEXT NOT NULL, `customDisplayName` TEXT, `isHidden` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`folderPath`))")
      legacyDb.execSQL("CREATE TABLE `video_damaged_ranges` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaUri` TEXT NOT NULL, `startMs` INTEGER NOT NULL, `endMs` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      legacyDb.execSQL("CREATE INDEX `index_video_damaged_ranges_mediaUri` ON `video_damaged_ranges` (`mediaUri`)")
      legacyDb.execSQL("CREATE TABLE `cached_media` (`uri` TEXT NOT NULL, `id` INTEGER NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `albumArtUri` TEXT, `durationMs` INTEGER NOT NULL, `sizeBytes` INTEGER NOT NULL, `dateAddedSec` INTEGER NOT NULL, `folderName` TEXT NOT NULL, `folderPath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `formatLabel` TEXT NOT NULL, `filePath` TEXT NOT NULL, `displayName` TEXT NOT NULL, `genre` TEXT NOT NULL, `year` INTEGER NOT NULL, `bitrateKbps` INTEGER NOT NULL, PRIMARY KEY(`uri`))")
      legacyDb.execSQL("CREATE INDEX `index_cached_media_isVideo` ON `cached_media` (`isVideo`)")

      legacyDb.execSQL("INSERT INTO favorites (mediaUri, mediaId, isVideo, title, subtitle, durationMs, albumArtUri, addedAt) VALUES ('content://media/external/audio/media/55', 55, 0, 'Existing Song', 'Artist A', 210000, NULL, 1000)")
      legacyDb.execSQL("INSERT INTO cached_media (uri, id, title, artist, album, albumArtUri, durationMs, sizeBytes, dateAddedSec, folderName, folderPath, mimeType, width, height, isVideo, formatLabel, filePath, displayName, genre, year, bitrateKbps) VALUES ('content://media/external/audio/media/55', 55, 'Existing Song', 'Artist A', 'Album A', NULL, 210000, 4096000, 1700000000, 'Music', '/Music', 'audio/mpeg', 0, 0, 0, 'MP3', '/Music/Existing.mp3', 'Existing.mp3', 'Indie', 2022, 320)")
      legacyDb.version = 14
    } finally {
      legacyDb.close()
    }

    val migratedDb = Room.databaseBuilder(context, PixashDatabase::class.java, dbName)
      .addMigrations(
        PixashDatabase.MIGRATION_14_15,
        PixashDatabase.MIGRATION_15_16,
        PixashDatabase.MIGRATION_16_17,
        PixashDatabase.MIGRATION_17_18,
        PixashDatabase.MIGRATION_18_19,
        PixashDatabase.MIGRATION_19_20,
        PixashDatabase.MIGRATION_20_21,
        PixashDatabase.MIGRATION_21_22
      )
      .allowMainThreadQueries()
      .build()
    try {
      runBlocking {
        val dao = migratedDb.pixashDao()
        assertEquals(listOf("content://media/external/audio/media/55"), dao.observeFavoriteUris().first())
        val cachedAudio = dao.getCachedSongsSnapshot()
        assertEquals(1, cachedAudio.size)
        assertEquals("Existing Song", cachedAudio[0].title)
        assertEquals(0, cachedAudio[0].trackNumber)

        val now = 1_750_000_000_000L
        dao.recordSongPlay(
          mediaUri = "content://media/external/audio/media/55",
          playedAt = now,
          firstAddedCandidateMs = 1_700_000_000_000L,
          durationListenedMs = 35_000L
        )
        dao.addSongListeningTime(
          mediaUri = "content://media/external/audio/media/55",
          nowMs = now + 15_000L,
          firstAddedCandidateMs = 1_700_000_000_000L,
          deltaMs = 15_000L
        )

        val stats = dao.observeSongPlayStats().first()
        assertEquals(1, stats.size)
        assertEquals(1, stats[0].playCount)
        assertEquals(now + 15_000L, stats[0].lastPlayedAt)
        assertEquals(50_000L, stats[0].totalListeningTimeMs)

        val events = dao.observeAllSongPlayEvents().first()
        assertEquals(1, events.size)
        assertEquals("content://media/external/audio/media/55", events[0].mediaUri)
        assertEquals(now, events[0].playedAt)

        dao.clearSongListeningHistory()
        assertTrue(dao.observeSongPlayStats().first().isEmpty())
        assertTrue(dao.observeAllSongPlayEvents().first().isEmpty())
        // Favorites and cached media stay intact after clearing listening history
        assertEquals(listOf("content://media/external/audio/media/55"), dao.observeFavoriteUris().first())
      }
    } finally {
      migratedDb.close()
      dbFile.delete()
    }
  }

  @Test
  fun `room migration v15 to v16 adds video_metadata and tmdb_cache and preserves existing tables`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "test_pixash_v15_to_v16.db"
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
      legacyDb.execSQL("CREATE TABLE `video_preferences` (`mediaUri` TEXT NOT NULL, `playbackSpeed` REAL NOT NULL, `aspectRatioMode` TEXT NOT NULL, `preferredAudioLanguage` TEXT, `preferredAudioLabel` TEXT, `preferredAudioGroupIndex` INTEGER NOT NULL, `preferredAudioTrackIndex` INTEGER NOT NULL, `preferredSubtitleLanguage` TEXT, `preferredSubtitleLabel` TEXT, `preferredSubtitleGroupIndex` INTEGER NOT NULL, `preferredSubtitleTrackIndex` INTEGER NOT NULL, `subtitlesDisabled` INTEGER NOT NULL, `useCompatibilityEngine` INTEGER NOT NULL DEFAULT 0, `useTolerantExtractor` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      legacyDb.execSQL("CREATE TABLE `video_bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaUri` TEXT NOT NULL, `label` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      legacyDb.execSQL("CREATE INDEX `index_video_bookmarks_mediaUri` ON `video_bookmarks` (`mediaUri`)")
      legacyDb.execSQL("CREATE TABLE `network_sources` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `protocol` TEXT NOT NULL, `host` TEXT NOT NULL, `port` INTEGER NOT NULL, `basePath` TEXT NOT NULL, `username` TEXT NOT NULL, `password` TEXT NOT NULL, `useTls` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      legacyDb.execSQL("CREATE TABLE `saved_audio_session` (`id` INTEGER NOT NULL, `currentMediaUri` TEXT NOT NULL, `currentIndex` INTEGER NOT NULL, `positionMs` INTEGER NOT NULL, `shuffleEnabled` INTEGER NOT NULL, `repeatMode` INTEGER NOT NULL, `playbackSpeed` REAL NOT NULL, `sourceLabel` TEXT NOT NULL, `queueJson` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      legacyDb.execSQL("CREATE TABLE `folder_preferences` (`folderPath` TEXT NOT NULL, `customDisplayName` TEXT, `isHidden` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`folderPath`))")
      legacyDb.execSQL("CREATE TABLE `video_damaged_ranges` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaUri` TEXT NOT NULL, `startMs` INTEGER NOT NULL, `endMs` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      legacyDb.execSQL("CREATE INDEX `index_video_damaged_ranges_mediaUri` ON `video_damaged_ranges` (`mediaUri`)")
      legacyDb.execSQL("CREATE TABLE `cached_media` (`uri` TEXT NOT NULL, `id` INTEGER NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `albumArtUri` TEXT, `durationMs` INTEGER NOT NULL, `sizeBytes` INTEGER NOT NULL, `dateAddedSec` INTEGER NOT NULL, `folderName` TEXT NOT NULL, `folderPath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `formatLabel` TEXT NOT NULL, `filePath` TEXT NOT NULL, `displayName` TEXT NOT NULL, `genre` TEXT NOT NULL, `year` INTEGER NOT NULL, `bitrateKbps` INTEGER NOT NULL, `trackNumber` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`uri`))")
      legacyDb.execSQL("CREATE INDEX `index_cached_media_isVideo` ON `cached_media` (`isVideo`)")
      legacyDb.execSQL("CREATE TABLE `song_play_stats` (`mediaUri` TEXT NOT NULL, `playCount` INTEGER NOT NULL DEFAULT 0, `lastPlayedAt` INTEGER NOT NULL DEFAULT 0, `totalListeningTimeMs` INTEGER NOT NULL DEFAULT 0, `firstAddedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`mediaUri`))")
      legacyDb.execSQL("CREATE TABLE `song_play_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaUri` TEXT NOT NULL, `playedAt` INTEGER NOT NULL, `durationListenedMs` INTEGER NOT NULL DEFAULT 0)")
      legacyDb.execSQL("CREATE INDEX `index_song_play_events_mediaUri` ON `song_play_events` (`mediaUri`)")
      legacyDb.execSQL("CREATE INDEX `index_song_play_events_playedAt` ON `song_play_events` (`playedAt`)")

      legacyDb.execSQL("INSERT INTO favorites (mediaUri, mediaId, isVideo, title, subtitle, durationMs, albumArtUri, addedAt) VALUES ('content://media/external/video/media/77', 77, 1, 'Dune.2021.1080p.mkv', 'Movies', 9300000, NULL, 5000)")
      legacyDb.execSQL("INSERT INTO song_play_stats (mediaUri, playCount, lastPlayedAt, totalListeningTimeMs, firstAddedAt) VALUES ('content://media/external/audio/media/12', 9, 1740000000000, 1200000, 1700000000000)")
      legacyDb.version = 15
    } finally {
      legacyDb.close()
    }

    val migratedDb = Room.databaseBuilder(context, PixashDatabase::class.java, dbName)
      .addMigrations(
        PixashDatabase.MIGRATION_15_16,
        PixashDatabase.MIGRATION_16_17,
        PixashDatabase.MIGRATION_17_18,
        PixashDatabase.MIGRATION_18_19,
        PixashDatabase.MIGRATION_19_20,
        PixashDatabase.MIGRATION_20_21,
        PixashDatabase.MIGRATION_21_22
      )
      .allowMainThreadQueries()
      .build()
    try {
      runBlocking {
        val dao = migratedDb.pixashDao()
        assertEquals(listOf("content://media/external/video/media/77"), dao.observeFavoriteUris().first())
        val stats = dao.observeSongPlayStats().first()
        assertEquals(1, stats.size)
        assertEquals(9, stats[0].playCount)

        dao.upsertTmdbCache(
          com.example.data.local.TmdbCacheEntity(
            cacheKey = "movie|dune|2021",
            tmdbId = 438631L,
            mediaType = "movie",
            title = "Dune",
            year = 2021,
            overview = "Desert planet epic",
            genres = "Sci-Fi",
            voteAverage = 7.9f,
            runtimeMinutes = 155
          )
        )
        dao.upsertVideoMetadata(
          com.example.data.local.VideoMetadataEntity(
            mediaUri = "content://media/external/video/media/77",
            cleanedTitle = "Dune",
            extractedYear = 2021,
            tmdbCacheKey = "movie|dune|2021",
            tmdbId = 438631L,
            tmdbMediaType = "movie"
          )
        )
        val storedMeta = dao.getVideoMetadata("content://media/external/video/media/77")
        assertNotNull(storedMeta)
        assertEquals("Dune", storedMeta?.cleanedTitle)
        assertEquals(438631L, storedMeta?.tmdbId)

        val storedTmdb = dao.getTmdbCache("movie|dune|2021")
        assertNotNull(storedTmdb)
        assertEquals("Sci-Fi", storedTmdb?.genres)
      }
    } finally {
      migratedDb.close()
      dbFile.delete()
    }
  }

  @Test
  fun `room migration v16 to v17 preserves video metadata and adds titleOverride and customTitle`() {
    val context = ApplicationProvider.getApplicationContext<PixashApplication>()
    val dbName = "migration_test_v16_v17.db"
    val dbFile = context.getDatabasePath(dbName)
    dbFile.delete()

    val helper = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    try {
      helper.execSQL("CREATE TABLE `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
      helper.execSQL("CREATE TABLE `playlist_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `playlistId` INTEGER NOT NULL, `mediaId` INTEGER NOT NULL, `mediaUri` TEXT NOT NULL, `isVideo` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `albumArtUri` TEXT, `addedAt` INTEGER NOT NULL, FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
      helper.execSQL("CREATE INDEX `index_playlist_items_playlistId` ON `playlist_items` (`playlistId`)")
      helper.execSQL("CREATE UNIQUE INDEX `index_playlist_items_playlistId_mediaUri` ON `playlist_items` (`playlistId`, `mediaUri`)")
      helper.execSQL("CREATE TABLE `favorites` (`mediaUri` TEXT NOT NULL, `mediaId` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `albumArtUri` TEXT, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE UNIQUE INDEX `index_favorites_mediaUri` ON `favorites` (`mediaUri`)")
      helper.execSQL("CREATE TABLE `playback_history` (`mediaUri` TEXT NOT NULL, `mediaId` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `albumArtUri` TEXT, `lastPositionMs` INTEGER NOT NULL, `lastPlayedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE TABLE `picked_media` (`mediaUri` TEXT NOT NULL, `mediaId` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `albumArtUri` TEXT, `durationMs` INTEGER NOT NULL, `sizeBytes` INTEGER NOT NULL, `dateAddedSec` INTEGER NOT NULL, `folderName` TEXT NOT NULL, `folderPath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, `formatLabel` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE TABLE `track_metadata` (`mediaUri` TEXT NOT NULL, `title` TEXT, `artist` TEXT, `album` TEXT, `genre` TEXT, `year` INTEGER, `customArtUri` TEXT, `customDisplayName` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE TABLE `video_preferences` (`mediaUri` TEXT NOT NULL, `playbackSpeed` REAL NOT NULL, `aspectRatioMode` TEXT NOT NULL, `preferredAudioLanguage` TEXT, `preferredAudioLabel` TEXT, `preferredAudioGroupIndex` INTEGER NOT NULL, `preferredAudioTrackIndex` INTEGER NOT NULL, `preferredSubtitleLanguage` TEXT, `preferredSubtitleLabel` TEXT, `preferredSubtitleGroupIndex` INTEGER NOT NULL, `preferredSubtitleTrackIndex` INTEGER NOT NULL, `subtitlesDisabled` INTEGER NOT NULL, `useCompatibilityEngine` INTEGER NOT NULL DEFAULT 0, `useTolerantExtractor` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE TABLE `video_bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaUri` TEXT NOT NULL, `label` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      helper.execSQL("CREATE INDEX `index_video_bookmarks_mediaUri` ON `video_bookmarks` (`mediaUri`)")
      helper.execSQL("CREATE TABLE `network_sources` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `protocol` TEXT NOT NULL, `host` TEXT NOT NULL, `port` INTEGER NOT NULL, `basePath` TEXT NOT NULL, `username` TEXT NOT NULL, `password` TEXT NOT NULL, `useTls` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      helper.execSQL("CREATE TABLE `saved_audio_session` (`id` INTEGER NOT NULL, `currentMediaUri` TEXT NOT NULL, `currentIndex` INTEGER NOT NULL, `positionMs` INTEGER NOT NULL, `shuffleEnabled` INTEGER NOT NULL, `repeatMode` INTEGER NOT NULL, `playbackSpeed` REAL NOT NULL, `sourceLabel` TEXT NOT NULL, `queueJson` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      helper.execSQL("CREATE TABLE `folder_preferences` (`folderPath` TEXT NOT NULL, `customDisplayName` TEXT, `isHidden` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`folderPath`))")
      helper.execSQL("CREATE TABLE `video_damaged_ranges` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaUri` TEXT NOT NULL, `startMs` INTEGER NOT NULL, `endMs` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      helper.execSQL("CREATE INDEX `index_video_damaged_ranges_mediaUri` ON `video_damaged_ranges` (`mediaUri`)")
      helper.execSQL("CREATE TABLE `cached_media` (`uri` TEXT NOT NULL, `id` INTEGER NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `albumArtUri` TEXT, `durationMs` INTEGER NOT NULL, `sizeBytes` INTEGER NOT NULL, `dateAddedSec` INTEGER NOT NULL, `folderName` TEXT NOT NULL, `folderPath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `formatLabel` TEXT NOT NULL, `filePath` TEXT NOT NULL, `displayName` TEXT NOT NULL, `genre` TEXT NOT NULL, `year` INTEGER NOT NULL, `bitrateKbps` INTEGER NOT NULL, `trackNumber` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`uri`))")
      helper.execSQL("CREATE INDEX `index_cached_media_isVideo` ON `cached_media` (`isVideo`)")
      helper.execSQL("CREATE TABLE `song_play_stats` (`mediaUri` TEXT NOT NULL, `playCount` INTEGER NOT NULL DEFAULT 0, `lastPlayedAt` INTEGER NOT NULL DEFAULT 0, `totalListeningTimeMs` INTEGER NOT NULL DEFAULT 0, `firstAddedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE TABLE `song_play_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaUri` TEXT NOT NULL, `playedAt` INTEGER NOT NULL, `durationListenedMs` INTEGER NOT NULL DEFAULT 0)")
      helper.execSQL("CREATE INDEX `index_song_play_events_mediaUri` ON `song_play_events` (`mediaUri`)")
      helper.execSQL("CREATE INDEX `index_song_play_events_playedAt` ON `song_play_events` (`playedAt`)")
      helper.execSQL("CREATE TABLE `video_metadata` (`mediaUri` TEXT NOT NULL, `manualClassification` TEXT, `manualSeriesName` TEXT, `manualSeason` INTEGER, `manualEpisode` INTEGER, `autoClassification` TEXT NOT NULL DEFAULT 'OTHER', `cleanedTitle` TEXT NOT NULL DEFAULT '', `extractedYear` INTEGER NOT NULL DEFAULT 0, `parsedSeriesName` TEXT, `parsedSeason` INTEGER, `parsedEpisode` INTEGER, `tmdbCacheKey` TEXT, `tmdbId` INTEGER NOT NULL DEFAULT 0, `tmdbMediaType` TEXT, `tmdbNoMatch` INTEGER NOT NULL DEFAULT 0, `dontFetchTmdb` INTEGER NOT NULL DEFAULT 0, `useVideoFrameOverride` INTEGER NOT NULL DEFAULT 0, `autoThumbPath` TEXT, `autoThumbFingerprint` TEXT NOT NULL DEFAULT '', `tmdbLastAttemptAt` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE INDEX `index_video_metadata_tmdbCacheKey` ON `video_metadata` (`tmdbCacheKey`)")
      helper.execSQL("CREATE INDEX `index_video_metadata_manualSeriesName` ON `video_metadata` (`manualSeriesName`)")
      helper.execSQL("CREATE TABLE `tmdb_cache` (`cacheKey` TEXT NOT NULL, `tmdbId` INTEGER NOT NULL DEFAULT 0, `mediaType` TEXT NOT NULL DEFAULT 'movie', `title` TEXT NOT NULL DEFAULT '', `year` INTEGER NOT NULL DEFAULT 0, `overview` TEXT NOT NULL DEFAULT '', `genres` TEXT NOT NULL DEFAULT '', `voteAverage` REAL NOT NULL DEFAULT 0.0, `runtimeMinutes` INTEGER NOT NULL DEFAULT 0, `posterRemotePath` TEXT, `backdropRemotePath` TEXT, `posterLocalPath` TEXT, `posterLargeLocalPath` TEXT, `backdropLocalPath` TEXT, `noMatch` INTEGER NOT NULL DEFAULT 0, `fetchedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`cacheKey`))")
      helper.execSQL("CREATE INDEX `index_tmdb_cache_tmdbId` ON `tmdb_cache` (`tmdbId`)")

      helper.execSQL("INSERT INTO video_metadata (mediaUri, cleanedTitle, extractedYear, tmdbId) VALUES ('content://media/external/video/media/99', 'Thunderbolts', 2025, 986056)")
      helper.version = 16
    } finally {
      helper.close()
    }

    val migratedDb = Room.databaseBuilder(context, PixashDatabase::class.java, dbName)
      .addMigrations(PixashDatabase.MIGRATION_16_17, PixashDatabase.MIGRATION_17_18, PixashDatabase.MIGRATION_18_19, PixashDatabase.MIGRATION_19_20, PixashDatabase.MIGRATION_20_21, PixashDatabase.MIGRATION_21_22)
      .allowMainThreadQueries()
      .build()
    try {
      runBlocking {
        val dao = migratedDb.pixashDao()
        val existing = dao.getVideoMetadata("content://media/external/video/media/99")
        assertNotNull(existing)
        assertEquals("Thunderbolts", existing?.cleanedTitle)
        assertEquals(null, existing?.titleOverride)
        assertEquals(null, existing?.customTitle)

        dao.upsertVideoMetadata(
          existing!!.copy(
            titleOverride = com.example.data.model.VideoItemTitleOverride.CUSTOM.name,
            customTitle = "Custom Movie Name"
          )
        )
        val updated = dao.getVideoMetadata("content://media/external/video/media/99")
        assertEquals("CUSTOM", updated?.titleOverride)
        assertEquals("Custom Movie Name", updated?.customTitle)
      }
    } finally {
      migratedDb.close()
      dbFile.delete()
    }
  }

  @Test
  fun `room migration v17 to v18 preserves video_metadata and tmdb_cache and adds track columns and certification`() {
    val context = ApplicationProvider.getApplicationContext<PixashApplication>()
    val dbName = "migration_test_v17_v18.db"
    val dbFile = context.getDatabasePath(dbName)
    dbFile.delete()

    val helper = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    try {
      helper.execSQL("CREATE TABLE `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
      helper.execSQL("CREATE TABLE `playlist_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `playlistId` INTEGER NOT NULL, `mediaId` INTEGER NOT NULL, `mediaUri` TEXT NOT NULL, `isVideo` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `albumArtUri` TEXT, `addedAt` INTEGER NOT NULL, FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
      helper.execSQL("CREATE INDEX `index_playlist_items_playlistId` ON `playlist_items` (`playlistId`)")
      helper.execSQL("CREATE UNIQUE INDEX `index_playlist_items_playlistId_mediaUri` ON `playlist_items` (`playlistId`, `mediaUri`)")
      helper.execSQL("CREATE TABLE `favorites` (`mediaUri` TEXT NOT NULL, `mediaId` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `albumArtUri` TEXT, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE UNIQUE INDEX `index_favorites_mediaUri` ON `favorites` (`mediaUri`)")
      helper.execSQL("CREATE TABLE `playback_history` (`mediaUri` TEXT NOT NULL, `mediaId` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `albumArtUri` TEXT, `lastPositionMs` INTEGER NOT NULL, `lastPlayedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE TABLE `picked_media` (`mediaUri` TEXT NOT NULL, `mediaId` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `albumArtUri` TEXT, `durationMs` INTEGER NOT NULL, `sizeBytes` INTEGER NOT NULL, `dateAddedSec` INTEGER NOT NULL, `folderName` TEXT NOT NULL, `folderPath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, `formatLabel` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE TABLE `track_metadata` (`mediaUri` TEXT NOT NULL, `title` TEXT, `artist` TEXT, `album` TEXT, `genre` TEXT, `year` INTEGER, `customArtUri` TEXT, `customDisplayName` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE TABLE `video_preferences` (`mediaUri` TEXT NOT NULL, `playbackSpeed` REAL NOT NULL, `aspectRatioMode` TEXT NOT NULL, `preferredAudioLanguage` TEXT, `preferredAudioLabel` TEXT, `preferredAudioGroupIndex` INTEGER NOT NULL, `preferredAudioTrackIndex` INTEGER NOT NULL, `preferredSubtitleLanguage` TEXT, `preferredSubtitleLabel` TEXT, `preferredSubtitleGroupIndex` INTEGER NOT NULL, `preferredSubtitleTrackIndex` INTEGER NOT NULL, `subtitlesDisabled` INTEGER NOT NULL, `useCompatibilityEngine` INTEGER NOT NULL DEFAULT 0, `useTolerantExtractor` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE TABLE `video_bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaUri` TEXT NOT NULL, `label` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      helper.execSQL("CREATE INDEX `index_video_bookmarks_mediaUri` ON `video_bookmarks` (`mediaUri`)")
      helper.execSQL("CREATE TABLE `network_sources` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `protocol` TEXT NOT NULL, `host` TEXT NOT NULL, `port` INTEGER NOT NULL, `basePath` TEXT NOT NULL, `username` TEXT NOT NULL, `password` TEXT NOT NULL, `useTls` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      helper.execSQL("CREATE TABLE `saved_audio_session` (`id` INTEGER NOT NULL, `currentMediaUri` TEXT NOT NULL, `currentIndex` INTEGER NOT NULL, `positionMs` INTEGER NOT NULL, `shuffleEnabled` INTEGER NOT NULL, `repeatMode` INTEGER NOT NULL, `playbackSpeed` REAL NOT NULL, `sourceLabel` TEXT NOT NULL, `queueJson` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      helper.execSQL("CREATE TABLE `folder_preferences` (`folderPath` TEXT NOT NULL, `customDisplayName` TEXT, `isHidden` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`folderPath`))")
      helper.execSQL("CREATE TABLE `video_damaged_ranges` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaUri` TEXT NOT NULL, `startMs` INTEGER NOT NULL, `endMs` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
      helper.execSQL("CREATE INDEX `index_video_damaged_ranges_mediaUri` ON `video_damaged_ranges` (`mediaUri`)")
      helper.execSQL("CREATE TABLE `cached_media` (`uri` TEXT NOT NULL, `id` INTEGER NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `albumArtUri` TEXT, `durationMs` INTEGER NOT NULL, `sizeBytes` INTEGER NOT NULL, `dateAddedSec` INTEGER NOT NULL, `folderName` TEXT NOT NULL, `folderPath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, `isVideo` INTEGER NOT NULL, `formatLabel` TEXT NOT NULL, `filePath` TEXT NOT NULL, `displayName` TEXT NOT NULL, `genre` TEXT NOT NULL, `year` INTEGER NOT NULL, `bitrateKbps` INTEGER NOT NULL, `trackNumber` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`uri`))")
      helper.execSQL("CREATE INDEX `index_cached_media_isVideo` ON `cached_media` (`isVideo`)")
      helper.execSQL("CREATE TABLE `song_play_stats` (`mediaUri` TEXT NOT NULL, `playCount` INTEGER NOT NULL DEFAULT 0, `lastPlayedAt` INTEGER NOT NULL DEFAULT 0, `totalListeningTimeMs` INTEGER NOT NULL DEFAULT 0, `firstAddedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE TABLE `song_play_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaUri` TEXT NOT NULL, `playedAt` INTEGER NOT NULL, `durationListenedMs` INTEGER NOT NULL DEFAULT 0)")
      helper.execSQL("CREATE INDEX `index_song_play_events_mediaUri` ON `song_play_events` (`mediaUri`)")
      helper.execSQL("CREATE INDEX `index_song_play_events_playedAt` ON `song_play_events` (`playedAt`)")
      helper.execSQL("CREATE TABLE `video_metadata` (`mediaUri` TEXT NOT NULL, `manualClassification` TEXT, `manualSeriesName` TEXT, `manualSeason` INTEGER, `manualEpisode` INTEGER, `autoClassification` TEXT NOT NULL DEFAULT 'OTHER', `cleanedTitle` TEXT NOT NULL DEFAULT '', `extractedYear` INTEGER NOT NULL DEFAULT 0, `parsedSeriesName` TEXT, `parsedSeason` INTEGER, `parsedEpisode` INTEGER, `tmdbCacheKey` TEXT, `tmdbId` INTEGER NOT NULL DEFAULT 0, `tmdbMediaType` TEXT, `tmdbNoMatch` INTEGER NOT NULL DEFAULT 0, `dontFetchTmdb` INTEGER NOT NULL DEFAULT 0, `useVideoFrameOverride` INTEGER NOT NULL DEFAULT 0, `autoThumbPath` TEXT, `autoThumbFingerprint` TEXT NOT NULL DEFAULT '', `tmdbLastAttemptAt` INTEGER NOT NULL DEFAULT 0, `titleOverride` TEXT, `customTitle` TEXT, `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`mediaUri`))")
      helper.execSQL("CREATE INDEX `index_video_metadata_tmdbCacheKey` ON `video_metadata` (`tmdbCacheKey`)")
      helper.execSQL("CREATE INDEX `index_video_metadata_manualSeriesName` ON `video_metadata` (`manualSeriesName`)")
      helper.execSQL("CREATE TABLE `tmdb_cache` (`cacheKey` TEXT NOT NULL, `tmdbId` INTEGER NOT NULL DEFAULT 0, `mediaType` TEXT NOT NULL DEFAULT 'movie', `title` TEXT NOT NULL DEFAULT '', `year` INTEGER NOT NULL DEFAULT 0, `overview` TEXT NOT NULL DEFAULT '', `genres` TEXT NOT NULL DEFAULT '', `voteAverage` REAL NOT NULL DEFAULT 0.0, `runtimeMinutes` INTEGER NOT NULL DEFAULT 0, `posterRemotePath` TEXT, `backdropRemotePath` TEXT, `posterLocalPath` TEXT, `posterLargeLocalPath` TEXT, `backdropLocalPath` TEXT, `noMatch` INTEGER NOT NULL DEFAULT 0, `fetchedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`cacheKey`))")
      helper.execSQL("CREATE INDEX `index_tmdb_cache_tmdbId` ON `tmdb_cache` (`tmdbId`)")

      helper.execSQL("INSERT INTO video_metadata (mediaUri, cleanedTitle, extractedYear, tmdbCacheKey, tmdbId, autoThumbPath) VALUES ('content://media/external/video/media/500', 'Interstellar', 2014, 'movie|interstellar|2014', 157336, 'file:///thumb.jpg')")
      helper.execSQL("INSERT INTO tmdb_cache (cacheKey, tmdbId, mediaType, title, year, genres, voteAverage, runtimeMinutes) VALUES ('movie|interstellar|2014', 157336, 'movie', 'Interstellar', 2014, 'Sci-Fi', 8.6, 169)")
      helper.version = 17
    } finally {
      helper.close()
    }

    val migratedDb = Room.databaseBuilder(context, PixashDatabase::class.java, dbName)
      .addMigrations(PixashDatabase.MIGRATION_17_18, PixashDatabase.MIGRATION_18_19, PixashDatabase.MIGRATION_19_20, PixashDatabase.MIGRATION_20_21, PixashDatabase.MIGRATION_21_22)
      .allowMainThreadQueries()
      .build()
    try {
      runBlocking {
        val dao = migratedDb.pixashDao()
        dao.updateVideoTracksMetadata(
          mediaUri = "content://media/external/video/media/500",
          audioLanguagesCsv = "EN,HI",
          subtitleLanguagesCsv = "EN",
          tracksFileFingerprint = "1234:1700000:10140000",
          tracksScannedAt = 999_000L,
          cleanedTitle = "Interstellar",
          extractedYear = 2014,
          parsedSeriesName = null,
          parsedSeason = null,
          parsedEpisode = null
        )
        val stored = dao.getVideoMetadata("content://media/external/video/media/500")
        assertNotNull(stored)
        assertEquals("file:///thumb.jpg", stored?.autoThumbPath)
        assertEquals("EN,HI", stored?.audioLanguagesCsv)
        assertEquals("EN", stored?.subtitleLanguagesCsv)
        assertEquals(999_000L, stored?.tracksScannedAt)

        val cached = dao.getTmdbCache("movie|interstellar|2014")
        assertNotNull(cached)
        assertEquals("", cached?.certification)
      }
    } finally {
      migratedDb.close()
      dbFile.delete()
    }
  }

  @Test
  fun `tmdbRepository parses json search and detail responses under Android org json`() {
    val searchJson = """
      {
        "results": [
          {
            "id": 100,
            "title": "Dune Part Two",
            "original_title": "Dune: Part Two",
            "release_date": "2024-02-27",
            "overview": "Paul Atreides unites with the Fremen.",
            "poster_path": "/posterA.jpg",
            "backdrop_path": "/bgA.jpg",
            "vote_average": 8.3
          },
          {
            "id": 999,
            "title": "Unrelated Documentary",
            "release_date": "2005-01-01",
            "overview": "Noise",
            "vote_average": 5.0
          }
        ]
      }
    """.trimIndent()
    val parsed = com.example.data.video.TmdbRepository.parseSearchResults(searchJson, "movie")
    assertEquals(2, parsed.size)
    assertEquals(2024, parsed[0].year)
    val best = com.example.data.video.TmdbRepository.pickBestMatch("Dune Part Two", 2024, parsed)
    assertNotNull(best)
    assertEquals(100L, best?.tmdbId)

    val detailsJson = """
      {
        "id": 100,
        "title": "Dune: Part Two",
        "release_date": "2024-02-27",
        "overview": "Epic sequel.",
        "genres": [{"name": "Sci-Fi"}, {"name": "Adventure"}],
        "runtime": 166,
        "vote_average": 8.3,
        "poster_path": "/posterA.jpg"
      }
    """.trimIndent()
    val details = com.example.data.video.TmdbRepository.parseDetailsResult(detailsJson, "movie")
    assertNotNull(details)
    assertEquals("Sci-Fi • Adventure", details?.genres)
    assertEquals(166, details?.runtimeMinutes)
  }

  @Test
  fun `libraryViewModel initializes safely with tmdbRepository and emits initial state`() {
    val app = ApplicationProvider.getApplicationContext<PixashApplication>()
    val viewModel = com.example.ui.viewmodel.LibraryViewModel(
      appContext = app,
      mediaRepository = app.mediaRepository,
      preferencesRepository = app.preferencesRepository,
      videoQueueManager = app.videoQueueManager,
      localStreamProxyServer = app.localStreamProxyServer,
      videoTimelineThumbnailer = app.videoTimelineThumbnailer,
      tmdbRepository = app.tmdbRepository
    )
    assertNotNull(viewModel.uiState.value)
  }

  @Test
  fun `mainActivity launches and completes startup splash without crashing`() {
    val app = ApplicationProvider.getApplicationContext<PixashApplication>()
    shadowOf(app).declareComponentUnbindable(
      android.content.ComponentName(app, com.example.playback.PixashPlaybackService::class.java)
    )
    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    assertNotNull(activity)
    // Advance main looper past the 450ms startup timeout so PixashRoot & LibraryScreen mount cleanly
    shadowOf(Looper.getMainLooper()).idleFor(700, TimeUnit.MILLISECONDS)
    shadowOf(Looper.getMainLooper()).idle()
    assertTrue(!activity.isFinishing)
    controller.pause().stop().destroy()
  }

  @Test
  fun `libraryScreen renders populated songs and videos OTT hub across all tabs and chips without exceptions`() {
    val video1 = com.example.data.model.MediaItemModel(
      id = 101L,
      uri = "content://media/external/video/media/101",
      title = "Dune.Part.Two.2024.1080p.mkv",
      artist = "Movies",
      album = "",
      albumArtUri = null,
      durationMs = 9_960_000L,
      sizeBytes = 4_000_000_000L,
      dateAddedSec = 1_740_000_000L,
      folderName = "Movies",
      folderPath = "/storage/emulated/0/Movies",
      mimeType = "video/x-matroska",
      isVideo = true,
      width = 1920,
      height = 1080,
      formatLabel = "MKV"
    )
    val ep1 = com.example.data.model.MediaItemModel(
      id = 102L,
      uri = "content://media/external/video/media/102",
      title = "Severance.S01E01.Good.News.About.Hell.mkv",
      artist = "Series",
      album = "",
      albumArtUri = null,
      durationMs = 3_300_000L,
      sizeBytes = 1_200_000_000L,
      dateAddedSec = 1_740_000_100L,
      folderName = "Series",
      folderPath = "/storage/emulated/0/Series",
      mimeType = "video/x-matroska",
      isVideo = true,
      width = 1920,
      height = 1080,
      formatLabel = "MKV"
    )
    val enrichedMovie = com.example.data.model.VideoEnrichedItem(
      mediaItem = video1,
      cleanedTitle = "Dune Part Two",
      effectiveYear = 2024,
      classification = com.example.data.model.VideoClassification.MOVIE,
      displayTitle = "Dune: Part Two",
      overview = "Paul Atreides unites with the Fremen.",
      genres = "Sci-Fi",
      rating = 8.4f,
      lastPositionMs = 1_200_000L,
      lastPlayedAt = 1_740_005_000L
    )
    val enrichedEp = com.example.data.model.VideoEnrichedItem(
      mediaItem = ep1,
      cleanedTitle = "Severance",
      displayTitle = "Good News About Hell",
      classification = com.example.data.model.VideoClassification.SERIES_EPISODE,
      seriesName = "Severance",
      seasonNumber = 1,
      episodeNumber = 1
    )
    val seriesCol = com.example.data.model.SeriesCollection(
      key = "severance",
      title = "Severance",
      seasons = listOf(
        com.example.data.model.SeriesSeasonGroup(
          seasonNumber = 1,
          label = "Season 1",
          episodes = listOf(
            com.example.data.model.SeriesEpisodeItem(
              item = enrichedEp,
              seasonNumber = 1,
              episodeNumber = 1,
              episodeLabel = "S01E01"
            )
          )
        )
      ),
      allEpisodesOrdered = listOf(enrichedEp),
      posterUri = null,
      backdropUri = null,
      overview = "Work-life balance",
      genres = "Drama",
      rating = 8.7f,
      episodeCount = 1,
      seasonCount = 1
    )
    val folderCol = com.example.data.model.VideoFolderCollection(
      name = "Movies",
      path = "/storage/emulated/0/Movies",
      videos = listOf(enrichedMovie),
      itemCount = 1,
      totalDurationMs = video1.durationMs,
      totalSizeBytes = video1.sizeBytes,
      collageArtUris = listOf(video1.uri)
    )
    val videosCollections = com.example.data.model.VideosCollectionsData(
      heroItem = enrichedMovie,
      homeRows = listOf(
        com.example.data.model.VideosHomeRow(
          key = "cw",
          title = "Continue Watching",
          type = com.example.data.model.VideosHomeRowType.CONTINUE_WATCHING,
          items = listOf(enrichedMovie)
        ),
        com.example.data.model.VideosHomeRow(
          key = "movies",
          title = "Movies",
          type = com.example.data.model.VideosHomeRowType.MOVIES,
          items = listOf(enrichedMovie)
        ),
        com.example.data.model.VideosHomeRow(
          key = "series",
          title = "Series",
          type = com.example.data.model.VideosHomeRowType.SERIES,
          seriesItems = listOf(seriesCol)
        )
      ),
      continueWatching = listOf(enrichedMovie),
      movies = listOf(enrichedMovie),
      series = listOf(seriesCol),
      unsureItems = emptyList(),
      folders = listOf(folderCol),
      allEnriched = listOf(enrichedMovie, enrichedEp),
      enrichedByUri = mapOf(video1.uri to enrichedMovie, ep1.uri to enrichedEp)
    )

    var appModeState by androidx.compose.runtime.mutableStateOf(com.example.data.model.AppMode.AUDIO)
    var audioNavTabState by androidx.compose.runtime.mutableStateOf(com.example.data.model.AudioNavTab.HOME)
    var audioLibChipState by androidx.compose.runtime.mutableStateOf(com.example.data.model.AudioLibraryChip.ALBUMS)
    var videoNavTabState by androidx.compose.runtime.mutableStateOf(com.example.data.model.VideoNavTab.HOME)
    var audioSearchActive by androidx.compose.runtime.mutableStateOf(false)
    var videoSearchActive by androidx.compose.runtime.mutableStateOf(false)
    var audioQuery by androidx.compose.runtime.mutableStateOf("")
    var videoQuery by androidx.compose.runtime.mutableStateOf("")
    var videoFilterState by androidx.compose.runtime.mutableStateOf(com.example.data.model.VideoFilterOption.ALL)
    var videoQualityState by androidx.compose.runtime.mutableStateOf<String?>(null)
    var videoLangState by androidx.compose.runtime.mutableStateOf<String?>(null)
    var settingsClicks = 0

    composeTestRule.setContent {
      PixashTheme(themeMode = ThemeMode.DARK, activeMedia = null) {
        com.example.ui.screens.LibraryScreen(
          uiState = com.example.ui.viewmodel.LibraryUiState(
            appMode = appModeState,
            audioNavTab = audioNavTabState,
            audioLibraryChip = audioLibChipState,
            videoNavTab = videoNavTabState,
            isAudioSearchActive = audioSearchActive,
            isVideoSearchActive = videoSearchActive,
            audioSearchQuery = audioQuery,
            videoSearchQuery = videoQuery,
            audioSearchHistory = listOf("Mozart", "Synth"),
            videoSearchHistory = listOf("Dune", "Severance"),
            videoFilter = videoFilterState,
            videoQualityFilter = videoQualityState,
            videoLanguageFilter = videoLangState,
            watchLaterUris = setOf(video1.uri),
            videos = listOf(video1, ep1),
            videosCollections = videosCollections,
            hasAudioAccess = true,
            hasVideoAccess = true,
            hasLoadedCache = true,
            hasCompletedInitialScan = true,
            permissionState = com.example.ui.viewmodel.PermissionState.GRANTED
          ),
          audioState = com.example.playback.AudioPlaybackState(),
          onSelectAppMode = { appModeState = it },
          onSelectAudioNavTab = { audioNavTabState = it },
          onSelectAudioLibraryChip = { audioLibChipState = it },
          onSelectVideoNavTab = { videoNavTabState = it },
          onSelectVideoFilter = { videoFilterState = it },
          onSelectVideoQualityFilter = { videoQualityState = it },
          onSelectVideoLanguageFilter = { videoLangState = it },
          onClearAllVideoFilters = {
            videoFilterState = com.example.data.model.VideoFilterOption.ALL
            videoQualityState = null
            videoLangState = null
          },
          onToggleSearchForMode = { mode, active ->
            if (mode == com.example.data.model.AppMode.AUDIO) audioSearchActive = active
            else videoSearchActive = active
          },
          onSearchQueryChangeForMode = { mode, q ->
            if (mode == com.example.data.model.AppMode.AUDIO) audioQuery = q
            else videoQuery = q
          },
          onSelectSearchHistory = { mode, q ->
            if (mode == com.example.data.model.AppMode.AUDIO) audioQuery = q
            else videoQuery = q
          },
          onOpenSort = {},
          onToggleFolderView = {},
          onSelectFolder = {},
          onCycleTheme = {},
          onOpenSettings = { settingsClicks += 1 },
          onRefresh = {},
          onOpenExternalFile = {},
          onRequestPermissions = {},
          onOpenAppSettings = {},
          onPlaySong = { _, _ -> },
          onPlayVideo = {},
          onOpenRecent = {},
          onToggleFavorite = {},
          onToggleWatchLater = {},
          onItemMoreClick = {},
          onCreatePlaylistClick = {},
          onOpenPlaylist = {},
          onPlaylistMoreClick = {},
          onOpenNowPlaying = {},
          onToggleAudioPlayPause = {},
          onNextAudio = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    // Compact slim top bar: mode switch icons + Search + More (no extra Settings button)
    composeTestRule.onNodeWithTag("audio_video_mode_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_toggle_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_more_menu_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_settings_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("nav_tab_audio_home").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_audio_songs").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_audio_library").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_audio_playlists").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_audio_favorites").assertIsDisplayed()

    // Open More menu -> access Stats dialog and Settings
    composeTestRule.onNodeWithTag("library_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("more_menu_view_options").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("more_menu_customize").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("more_menu_diagnostics").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("more_menu_stats").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_stats_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_stats_close_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("library_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("more_menu_settings").performScrollTo().performClick()
    assertEquals(1, settingsClicks)

    // Traverse all Audio tabs + Audio Library sub-chips
    composeTestRule.onNodeWithTag("nav_tab_audio_library").performClick()
    composeTestRule.waitForIdle()
    com.example.data.model.AudioLibraryChip.entries.forEach { chip ->
      composeTestRule.onNodeWithTag("audio_library_chip_${chip.name.lowercase()}").assertIsDisplayed()
      audioLibChipState = chip
      composeTestRule.waitForIdle()
    }
    com.example.data.model.AudioNavTab.entries.forEach { tab ->
      audioNavTabState = tab
      composeTestRule.waitForIdle()
    }

    // Audio mode-scoped search history
    composeTestRule.onNodeWithTag("search_toggle_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("search_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_history_chip_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_history_clear").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_toggle_button").performClick()
    composeTestRule.waitForIdle()

    // Switch to Video mode via top switch -> clean Video Home (no inline search bar or chip row)
    composeTestRule.onNodeWithTag("mode_switch_video").performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.data.model.AppMode.VIDEO, appModeState)
    composeTestRule.onNodeWithTag("nav_tab_video_home").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_video_movies").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_video_series").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_video_folders").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_video_my_list").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_instant_search_input").assertDoesNotExist()
    composeTestRule.onNodeWithTag("video_chip_home").assertDoesNotExist()
    composeTestRule.onNodeWithTag("continue_watching_clear_all").assertIsDisplayed()
    composeTestRule.onNodeWithTag("videos_home_list")
      .performScrollToNode(hasTestTag("videos_latest_heading"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("videos_latest_heading").assertIsDisplayed()
    composeTestRule.onNodeWithTag("videos_latest_count").assertIsDisplayed()

    // Apply a filter via More menu -> Filters dialog -> active chip & indicator dot appear, then clear
    composeTestRule.onNodeWithTag("library_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("more_menu_filters").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("filters_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("filter_opt_hd_plus").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("filters_apply_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("more_menu_active_dot").assertIsDisplayed()
    composeTestRule.onNodeWithTag("active_filter_chip_video_filter").assertIsDisplayed()
    composeTestRule.onNodeWithTag("active_filter_chip_clear_all").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("active_filter_chip_video_filter").assertDoesNotExist()

    // Visit My List & verify All / Watch Later / Favorites filter pills
    composeTestRule.onNodeWithTag("nav_tab_video_my_list").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("my_list_filter_all").assertIsDisplayed()
    composeTestRule.onNodeWithTag("my_list_filter_watch_later").assertIsDisplayed()
    composeTestRule.onNodeWithTag("my_list_filter_favorites").assertIsDisplayed()

    com.example.data.model.VideoNavTab.entries.forEach { vTab ->
      videoNavTabState = vTab
      composeTestRule.waitForIdle()
    }
  }

  @Test
  fun `compact video player overlay switches control modes and opens combined tracks and more panels`() {
    val sampleVideo = com.example.data.model.MediaItemModel(
      id = 201L,
      uri = "content://media/external/video/media/201",
      title = "Sample Cinema Clip.mkv",
      artist = "Movies",
      album = "",
      albumArtUri = null,
      durationMs = 600_000L,
      sizeBytes = 500_000_000L,
      dateAddedSec = 1_740_000_000L,
      folderName = "Movies",
      folderPath = "/storage/emulated/0/Movies",
      mimeType = "video/x-matroska",
      isVideo = true,
      width = 1920,
      height = 1080,
      formatLabel = "MKV"
    )
    var controlsModeState by androidx.compose.runtime.mutableStateOf(
      com.example.data.model.VideoPlayerControlsMode.MINIMAL
    )
    var showTracks by androidx.compose.runtime.mutableStateOf(false)
    var showMore by androidx.compose.runtime.mutableStateOf(false)
    val baseUiState = com.example.ui.viewmodel.VideoPlayerUiState(
      mediaItem = sampleVideo,
      durationMs = 600_000L,
      positionMs = 120_000L,
      videoWidth = 1920,
      videoHeight = 1080,
      audioTracks = listOf(com.example.data.model.TrackOption(0, 0, "English AC3", "en", true)),
      embeddedSubtitleTracks = listOf(com.example.data.model.TrackOption(2, 0, "English SRT", "en", false))
    )

    composeTestRule.setContent {
      PixashTheme(themeMode = ThemeMode.DARK, activeMedia = null) {
        val activeState = baseUiState.copy(playerControlsMode = controlsModeState)
        androidx.compose.foundation.layout.Box(
          modifier = androidx.compose.ui.Modifier.fillMaxSize()
        ) {
          com.example.ui.components.VideoCompactControlsOverlay(
            uiState = activeState,
            isSeekingFromGesture = false,
            gestureSeekPreviewMs = 0L,
            moreMenuOpen = showMore,
            onOpenMoreMenu = { showMore = true },
            onScrubbingChanged = {},
            onBack = {},
            onTogglePlayPause = {},
            onSeekBy = {},
            onSeekTo = {},
            onSetPositionUpdatesPaused = {},
            onPreviousVideo = {},
            onNextVideo = {},
            onStepFrame = {},
            onToggleLock = {},
            onCycleAspectRatio = {},
            onResetAspectRatio = {},
            onCycleAbRepeat = {},
            onCycleOrientation = {},
            onOpenSpeedSheet = {},
            onOpenTracksSheet = { showTracks = true },
            onOpenSleepDialog = {},
            onOpenAudioSheet = {},
            onOpenSubtitlesSheet = {},
            onOpenEffectsSheet = {},
            onOpenToolsSheet = {},
            onOpenJumpDialog = {},
            onEnterPip = {},
            onShowTooltip = {}
          )

          if (showTracks) {
            com.example.ui.components.VideoTracksSheet(
              audioTracks = activeState.audioTracks,
              audioDelayMs = 0L,
              embeddedSubtitleTracks = activeState.embeddedSubtitleTracks,
              externalSubtitlesEnabled = false,
              externalSubtitleName = null,
              subtitleDelayMs = 0L,
              onSelectAudioTrack = {},
              onOpenAudioEqSync = {},
              onSelectEmbeddedSubtitle = {},
              onLoadExternalSubtitle = {},
              onOpenOnlineSubtitleSearch = {},
              onOpenSubtitleDelayStyle = {},
              onDismiss = { showTracks = false }
            )
          }

          if (showMore) {
            com.example.ui.components.VideoMoreMenuOverlay(
              uiState = activeState,
              onTakeScreenshot = {},
              onCycleOrientation = {},
              onOpenEffectsSheet = {},
              onToggleNightMode = {},
              onToggleBackgroundAudio = {},
              onOpenCast = {},
              onToggleCompatibilityEngine = {},
              onOpenChaptersSheet = {},
              onOpenQueueSheet = {},
              onOpenJumpDialog = {},
              onOpenSleepDialog = {},
              onCycleRepeat = {},
              onToggleShuffle = {},
              onOpenMediaInfoDialog = {},
              onOpenToolsSheet = {},
              onDismiss = { showMore = false }
            )
          }
        }
      }
    }
    composeTestRule.waitForIdle()

    // Slim top bar: Back + single-line title (no info metadata line) + 3 action icons (Tracks, PiP, More)
    composeTestRule.onNodeWithTag("video_back_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_top_title").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_top_info_line").assertDoesNotExist()
    composeTestRule.onNodeWithTag("video_tracks_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_pip_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_more_menu_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_top_audio_button").assertDoesNotExist()

    // Center controls must not contain +10 / -10 skip buttons
    composeTestRule.onNodeWithContentDescription("Rewind 10s").assertDoesNotExist()
    composeTestRule.onNodeWithContentDescription("Forward 10s").assertDoesNotExist()

    // Default MINIMAL bottom row (6 icons: Lock, Aspect, Speed, Video Effects, Rotate, More)
    composeTestRule.onNodeWithTag("video_bottom_action_row_minimal").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_lock_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_aspect_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_speed_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_effects_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_ab_quick_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("video_rotate_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_bottom_more_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_bottom_sleep_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("video_audio_pill").assertDoesNotExist()

    // STANDARD bottom row adds Tracks + Sleep timer (8 icons)
    controlsModeState = com.example.data.model.VideoPlayerControlsMode.STANDARD
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("video_bottom_action_row_standard").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_bottom_tracks_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_bottom_sleep_button").assertIsDisplayed()

    // FULL bottom row shows Audio, Subtitles, Sleep timer (scrolls when viewport is narrow)
    controlsModeState = com.example.data.model.VideoPlayerControlsMode.FULL
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("video_bottom_action_row_full").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_audio_pill").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_subtitles_pill").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_effects_pill").performScrollTo().assertIsDisplayed()

    // Combined Tracks sheet
    composeTestRule.onNodeWithTag("video_tracks_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("video_tracks_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tracks_open_audio_eq_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tracks_open_sub_style_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_overlay_close_button").performClick()
    composeTestRule.waitForIdle()

    // Grouped More menu overlay keeps Lock, A-B repeat, Sleep, and Video Effects accessible
    composeTestRule.onNodeWithTag("video_more_menu_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("video_more_menu_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_more_lock_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_more_ab_set_a").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_more_ab_repeat_row", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("video_more_sleep_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_more_effects_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_more_popout_pip_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `youtube style portrait detail section and docked floating video mini player render cleanly`() {
    val sampleVideo = com.example.data.model.MediaItemModel(
      id = 11L,
      uri = "content://media/external/video/11",
      title = "Interstellar (2014)",
      artist = "",
      album = "Movies",
      albumArtUri = null,
      durationMs = 600_000L,
      sizeBytes = 250_000_000L,
      dateAddedSec = 1000L,
      folderName = "Movies",
      folderPath = "/Movies",
      mimeType = "video/x-matroska",
      width = 1920,
      height = 1080,
      isVideo = true,
      formatLabel = "MKV"
    )
    val nextVideo = sampleVideo.copy(id = 12L, uri = "content://media/external/video/12", title = "Inception (2010)")

    var miniStyle by androidx.compose.runtime.mutableStateOf(com.example.data.model.VideoMiniPlayerStyle.FLOATING)
    var fullscreenToggled by androidx.compose.runtime.mutableStateOf(false)
    var selectedUpNextUri by androidx.compose.runtime.mutableStateOf<String?>(null)
    val positionFlow = kotlinx.coroutines.flow.MutableStateFlow(120_000L)

    val uiState = com.example.ui.viewmodel.VideoPlayerUiState(
      mediaItem = sampleVideo,
      isPlaying = true,
      durationMs = 600_000L,
      videoWidth = 1920,
      videoHeight = 1080,
      audioTracks = listOf(
        com.example.data.model.TrackOption(0, 0, "English", "EN", isSelected = true)
      ),
      upNextVideos = listOf(
        com.example.ui.viewmodel.UpNextVideoItem(
          mediaItem = nextVideo,
          displayTitle = nextVideo.title,
          subtitle = "Movies",
          badge = "1080p",
          thumbnailUri = null,
          durationMs = nextVideo.durationMs,
          lastPositionMs = 150_000L
        )
      ),
      videoMiniPlayerStyle = miniStyle
    )

    composeTestRule.setContent {
      PixashTheme(themeMode = ThemeMode.DARK) {
        androidx.compose.foundation.layout.Box(
          modifier = androidx.compose.ui.Modifier.fillMaxSize()
        ) {
          androidx.compose.foundation.layout.Column(
            modifier = androidx.compose.ui.Modifier.fillMaxSize()
          ) {
            androidx.compose.foundation.layout.Box(
              modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .weight(0.35f)
            ) {
              com.example.ui.components.VideoCompactControlsOverlay(
                uiState = uiState,
                isSeekingFromGesture = false,
                gestureSeekPreviewMs = 0L,
                moreMenuOpen = false,
                onOpenMoreMenu = {},
                onScrubbingChanged = {},
                onBack = {},
                onTogglePlayPause = {},
                onSeekBy = {},
                onSeekTo = {},
                onSetPositionUpdatesPaused = {},
                onPreviousVideo = {},
                onNextVideo = {},
                onStepFrame = {},
                onToggleLock = {},
                onCycleAspectRatio = {},
                onResetAspectRatio = {},
                onCycleAbRepeat = {},
                onCycleOrientation = {},
                onOpenSpeedSheet = {},
                onOpenTracksSheet = {},
                onOpenSleepDialog = {},
                onOpenAudioSheet = {},
                onOpenSubtitlesSheet = {},
                onOpenEffectsSheet = {},
                onOpenToolsSheet = {},
                onOpenJumpDialog = {},
                onEnterPip = {},
                isPortraitCompact = true,
                isFullscreen = fullscreenToggled,
                onToggleFullscreen = { fullscreenToggled = !fullscreenToggled },
                onMinimizeToMiniPlayer = {},
                onShowTooltip = {}
              )
            }
            com.example.ui.components.VideoPortraitDetailSection(
              uiState = uiState,
              resolvedDurationMs = 600_000L,
              onOpenTracks = {},
              onOpenSpeed = {},
              onOpenEffects = {},
              onOpenSleepTimer = {},
              onOpenMore = {},
              onOpenMediaInfo = {},
              onSelectUpNext = { selectedUpNextUri = it.uri },
              modifier = androidx.compose.ui.Modifier.weight(0.65f)
            )
          }

          com.example.ui.components.VideoMiniPlayer(
            uiState = uiState.copy(isMiniPlayerActive = true, videoMiniPlayerStyle = miniStyle),
            exoPlayer = null,
            positionMsFlow = positionFlow,
            customizeConfig = com.example.data.model.PlayerCustomizeConfig(),
            isLibraryRouteActive = true,
            isWideScreen = false,
            onExpand = {},
            onTogglePlayPause = {},
            onClose = {}
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    // Portrait compact video overlay omits top title and bottom icon row
    composeTestRule.onNodeWithTag("video_top_title").assertDoesNotExist()
    composeTestRule.onNodeWithTag("video_portrait_bottom_action_row").assertDoesNotExist()
    composeTestRule.onNodeWithTag("video_back_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_tracks_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_pip_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_more_menu_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_fullscreen_toggle_button").performClick()
    assertTrue(fullscreenToggled)

    composeTestRule.onNodeWithTag("video_portrait_title").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_portrait_chip_tracks").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_portrait_chip_speed").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_portrait_chip_effects").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_portrait_chip_sleep").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_portrait_chip_more").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_portrait_info_row").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_up_next_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_up_next_item_12").performScrollTo().performClick()
    assertEquals(nextVideo.uri, selectedUpNextUri)

    // Default YouTube-style floating mini player: no title, corner controls + external expand pill
    composeTestRule.onNodeWithTag("video_mini_player_floating").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_mini_play_pause").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_mini_close").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_mini_expand").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_mini_title").assertDoesNotExist()

    miniStyle = com.example.data.model.VideoMiniPlayerStyle.DOCKED
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("video_mini_player_docked").assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_mini_title", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun secureApiKeyStore_encryptsAndMasksWithoutExposingPlaintext() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("test_secure_secrets", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    val testCipher = object : com.example.util.SecretCipher {
      override fun encrypt(plainText: String): String =
        "enc:" + java.util.Base64.getEncoder().encodeToString(plainText.reversed().toByteArray(Charsets.UTF_8))

      override fun decrypt(encoded: String): String? {
        if (!encoded.startsWith("enc:")) return null
        return runCatching {
          String(java.util.Base64.getDecoder().decode(encoded.removePrefix("enc:")), Charsets.UTF_8).reversed()
        }.getOrNull()
      }
    }
    val store = com.example.util.SecureApiKeyStore(context = context, cipher = testCipher, prefs = prefs)
    val secret = "tmdb_super_secret_key_abc123"
    assertTrue(!store.hasKey(com.example.util.SecretKeyId.TMDB_API_KEY))

    assertTrue(store.saveKey(com.example.util.SecretKeyId.TMDB_API_KEY, secret))
    assertTrue(store.hasKey(com.example.util.SecretKeyId.TMDB_API_KEY))
    val storedRaw = prefs.getString(com.example.util.SecretKeyId.TMDB_API_KEY.prefKey, null)
    assertNotNull(storedRaw)
    assertNotEquals(secret, storedRaw)
    assertTrue(storedRaw!!.startsWith("enc:"))
    assertEquals(secret, store.getKey(com.example.util.SecretKeyId.TMDB_API_KEY))
    assertTrue(com.example.util.CrashLogManager.redactSecrets("leak=$secret").contains("[REDACTED]"))

    store.removeKey(com.example.util.SecretKeyId.TMDB_API_KEY)
    assertTrue(!store.hasKey(com.example.util.SecretKeyId.TMDB_API_KEY))
    assertEquals("", store.getKey(com.example.util.SecretKeyId.TMDB_API_KEY))
    assertEquals("••••••••••••", com.example.util.SecureApiKeyStore.MASKED_DISPLAY_VALUE)
  }

  @Test
  fun preferencesRepository_storesApiKeyOnlyInSecureStoreAndReportsPresenceFlag() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("test_repo_secure_secrets", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    val testCipher = object : com.example.util.SecretCipher {
      override fun encrypt(plainText: String): String =
        "vtest:" + java.util.Base64.getEncoder().encodeToString(plainText.toByteArray(Charsets.UTF_8))

      override fun decrypt(encoded: String): String? =
        if (encoded.startsWith("vtest:")) {
          String(java.util.Base64.getDecoder().decode(encoded.removePrefix("vtest:")), Charsets.UTF_8)
        } else null
    }
    val store = com.example.util.SecureApiKeyStore(context = context, cipher = testCipher, prefs = prefs)
    val repo = com.example.data.repository.PreferencesRepository(context = context, secureApiKeyStore = store)

    val secret = "v3_demo_key_77889900"
    assertTrue(repo.setTmdbApiKey(secret))
    assertTrue(repo.preferencesFlow.first().hasTmdbApiKey)
    assertEquals(secret, repo.getTmdbApiKey())
    assertNotEquals(secret, prefs.getString(com.example.util.SecretKeyId.TMDB_API_KEY.prefKey, null))

    assertTrue(repo.setTmdbApiKey(""))
    assertTrue(!repo.preferencesFlow.first().hasTmdbApiKey)
    assertEquals("", repo.getTmdbApiKey())
  }

  @Test
  fun videoMiniPlayer_compatEngine_showsSurfaceAndThumbnailFallbackOnLoadingAndError() {
    val item = com.example.data.model.MediaItemModel(
      id = 77L,
      uri = "content://media/video/77",
      title = "HEVC.10bit.Sample.mkv",
      artist = "",
      album = "Series",
      albumArtUri = null,
      durationMs = 1_200_000L,
      sizeBytes = 900_000_000L,
      dateAddedSec = 1_740_000_000L,
      folderName = "Series",
      folderPath = "/Series",
      mimeType = "video/x-matroska",
      width = 1920,
      height = 1080,
      isVideo = true,
      formatLabel = "MKV"
    )
    val positionFlow = kotlinx.coroutines.flow.MutableStateFlow(12_000L)
    var compatAttachCount = 0
    var state by androidx.compose.runtime.mutableStateOf(
      com.example.ui.viewmodel.VideoPlayerUiState(
        mediaItem = item,
        isPlaying = true,
        isMiniPlayerActive = true,
        isUsingCompatibilityEngine = true,
        hasRenderedFirstFrame = false,
        videoSurfaceError = null,
        videoMiniPlayerStyle = com.example.data.model.VideoMiniPlayerStyle.FLOATING
      )
    )

    composeTestRule.setContent {
      PixashTheme(themeMode = ThemeMode.DARK) {
        androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
          com.example.ui.components.VideoMiniPlayer(
            uiState = state,
            exoPlayer = null,
            positionMsFlow = positionFlow,
            customizeConfig = com.example.data.model.PlayerCustomizeConfig(),
            isLibraryRouteActive = true,
            isWideScreen = false,
            fallbackThumbUri = null,
            onAttachCompatSurface = { compatAttachCount++ },
            onUpdateCompatSurfaceSize = { _, _ -> },
            onDetachCompatSurface = {},
            onReportSurfaceError = {},
            onExpand = {},
            onTogglePlayPause = {},
            onClose = {}
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    assertTrue("libVLC TextureView must be attached", compatAttachCount > 0)
    composeTestRule.onNodeWithTag("video_mini_surface_compat", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("video_mini_fallback_thumb", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_mini_loading_indicator", useUnmergedTree = true).assertIsDisplayed()

    state = state.copy(hasRenderedFirstFrame = true)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("video_mini_loading_indicator", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("video_mini_surface_compat", useUnmergedTree = true).assertExists()

    state = state.copy(hasRenderedFirstFrame = false, videoSurfaceError = "Codec surface unsupported")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("video_mini_surface_compat", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("video_mini_fallback_thumb", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_mini_play_pause", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("video_mini_close", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun settingsContent_masksSavedApiKeyAndOpensEmptyFieldOnReplace() {
    var removedKey = false
    composeTestRule.setContent {
      PixashTheme(themeMode = ThemeMode.DARK) {
        com.example.ui.screens.SettingsContent(
          uiState = com.example.ui.viewmodel.LibraryUiState(hasTmdbApiKey = true),
          onSelectDecoderMode = {},
          onSetAutoPlayNext = {},
          onSelectSeekStepSeconds = {},
          onSetAutoPip = {},
          onSelectDefaultAudioLanguage = {},
          onSelectDefaultSubtitleLanguage = {},
          onSetGestureSeek = {},
          onSetGestureBrightness = {},
          onSetGestureVolume = {},
          onSetGestureDoubleTap = {},
          onSetGesturePinchZoom = {},
          onSelectThemeMode = {},
          onSelectSubtitleSize = {},
          onSaveTmdbApiKey = { if (it.isEmpty()) removedKey = true }
        )
      }
    }
    composeTestRule.waitForIdle()

    val listNode = composeTestRule.onNode(androidx.compose.ui.test.hasScrollToKeyAction())
    listNode.performScrollToNode(hasTestTag("settings_tmdb_key_saved_label"))
    composeTestRule.onNodeWithTag("settings_tmdb_key_saved_label").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_tmdb_key_masked_value").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_tmdb_key_replace").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_tmdb_key_remove").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_tmdb_api_key_input").assertDoesNotExist()

    composeTestRule.onNodeWithTag("settings_tmdb_key_replace").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_tmdb_api_key_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_tmdb_key_cancel").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_tmdb_key_saved_label").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("settings_tmdb_key_remove").performScrollTo().performClick()
    assertTrue(removedKey)
  }

  @Test
  fun privateVaultManager_setupLockoutRecoveryHideRestoreAndDeleteWork() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, PixashDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    val prefs = context.getSharedPreferences("test_vault_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    var nowMs = 1_000_000L
    val fakeCipher = object : com.example.vault.VaultSecretCipher {
      override fun encrypt(plaintext: String): String = "enc:" + plaintext.reversed()
      override fun decrypt(encoded: String): String? =
        if (encoded.startsWith("enc:")) encoded.removePrefix("enc:").reversed() else null
    }
    val manager = com.example.vault.PrivateVaultManager(
      context = context,
      dao = db.pixashDao(),
      cipher = fakeCipher,
      clockMs = { nowMs },
      prefs = prefs
    )
    try {
      runBlocking {
        val recovery = com.example.vault.PrivateVaultCrypto.generateRecoveryCode()
        assertTrue(
          manager.setupVault(
            secret = "482910",
            type = com.example.vault.VaultSecretType.PIN,
            recoveryCode = recovery,
            enableBiometric = false,
            allowDeviceCredentialResetHideOnly = true
          ).isSuccess
        )
        assertTrue(manager.isConfigured.value)
        assertTrue(manager.isUnlocked.value)

        // Lock and test 5 failed attempts triggering 30s lockout
        manager.lock("manual")
        assertTrue(!manager.isUnlocked.value)
        repeat(4) {
          val res = manager.unlockWithSecret("000000")
          assertTrue(res is com.example.vault.VaultUnlockResult.WrongSecret)
        }
        val lockedRes = manager.unlockWithSecret("000000")
        assertTrue(lockedRes is com.example.vault.VaultUnlockResult.LockedOut)
        assertEquals(30_000L, (lockedRes as com.example.vault.VaultUnlockResult.LockedOut).remainingMs)

        // Still locked even with right PIN
        assertTrue(manager.unlockWithSecret("482910") is com.example.vault.VaultUnlockResult.LockedOut)

        // After 30s, right PIN unlocks and resets failed count
        nowMs += 31_000L
        assertEquals(com.example.vault.VaultUnlockResult.Success, manager.unlockWithSecret("482910"))
        assertEquals(0, manager.lockoutState.value.failedAttempts)

        // Recovery code resets secret
        manager.lock("manual")
        assertTrue(
          manager.resetSecretWithRecoveryCode(
            recoveryCode = recovery,
            newSecret = "NewVault!99",
            newType = com.example.vault.VaultSecretType.PASSWORD
          ).isSuccess
        )
        manager.lock("manual")
        assertEquals(com.example.vault.VaultUnlockResult.Success, manager.unlockWithSecret("NewVault!99"))

        // Add item to favorites & playlist, then hide in app
        val dao = db.pixashDao()
        val sampleUri = "content://media/external/video/media/501"
        val playlistId = dao.insertPlaylist(
          com.example.data.local.PlaylistEntity(name = "Watch Later")
        )
        dao.insertPlaylistItem(
          com.example.data.local.PlaylistItemEntity(
            playlistId = playlistId,
            mediaId = 501L,
            mediaUri = sampleUri,
            isVideo = true,
            title = "Secret Clip",
            subtitle = "Movies",
            durationMs = 60_000L,
            albumArtUri = null
          )
        )
        dao.insertFavorite(
          com.example.data.local.FavoriteEntity(
            mediaUri = sampleUri,
            mediaId = 501L,
            isVideo = true,
            title = "Secret Clip",
            subtitle = "Movies",
            durationMs = 60_000L,
            albumArtUri = null
          )
        )

        val item = com.example.data.model.MediaItemModel(
          id = 501L,
          uri = sampleUri,
          title = "Secret Clip",
          artist = "",
          album = "Movies",
          albumArtUri = null,
          durationMs = 60_000L,
          sizeBytes = 2048L,
          dateAddedSec = 1000L,
          folderName = "Movies",
          folderPath = "/storage/emulated/0/Movies",
          mimeType = "video/mp4",
          isVideo = true,
          formatLabel = "MP4"
        )
        val hideRes = manager.makeItemsPrivate(listOf(item), com.example.vault.PrivateStorageMode.HIDE_IN_APP)
        assertTrue(hideRes is com.example.vault.MakePrivateResult.Completed)
        assertEquals(1, (hideRes as com.example.vault.MakePrivateResult.Completed).removedFromPlaylistsCount)
        assertTrue(dao.observeFavoriteUris().first().isEmpty())
        assertEquals(1, dao.getPrivateItemsSnapshot().size)
        assertTrue(manager.canResetWithDeviceCredential())

        // Adding a MOVE_TO_VAULT row must disallow device-credential reset
        val hiddenItem = dao.getPrivateItemsSnapshot().first()
        dao.upsertPrivateItem(hiddenItem.copy(id = "pv_moved", storageMode = com.example.vault.PrivateStorageMode.MOVE_TO_VAULT.name))
        assertTrue(!manager.canResetWithDeviceCredential())

        // Remove original hidden item and delete vault restoring remaining
        manager.removeFromPrivate(listOf(hiddenItem.id))
        assertEquals(1, dao.getPrivateItemsSnapshot().size)
        assertTrue(manager.deleteVault(restoreItems = true).isSuccess)
        assertTrue(!manager.isConfigured.value)
        assertTrue(dao.getPrivateItemsSnapshot().isEmpty())
      }
    } finally {
      db.close()
      prefs.edit().clear().commit()
    }
  }

  @Test
  fun makePrivateDialog_showsBothModesAndSwitchesConfirmButton() {
    var confirmedMode: com.example.vault.PrivateStorageMode? = null
    composeTestRule.setContent {
      PixashTheme(themeMode = ThemeMode.DARK) {
        com.example.ui.vault.MakePrivateDialog(
          targetLabel = "Vacation.mp4",
          onDismiss = {},
          onConfirm = { confirmedMode = it }
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("make_private_mode_hide").assertIsDisplayed()
    composeTestRule.onNodeWithTag("make_private_mode_move").assertIsDisplayed()
    composeTestRule.onNodeWithTag("make_private_mode_move").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("make_private_confirm_button").performClick()
    assertEquals(com.example.vault.PrivateStorageMode.MOVE_TO_VAULT, confirmedMode)
  }

  @Test
  fun onlinePostsCache_supportsCompositeBucketKeysReplaceAndDelete() {
    val context = ApplicationProvider.getApplicationContext<PixashApplication>()
    val db = Room.inMemoryDatabaseBuilder(context, PixashDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      runBlocking {
        val dao = db.pixashDao()
        val pubRow = com.example.data.local.OnlinePostCacheEntity(
          postId = "post_1",
          feedBucket = com.example.online.OnlineFeedBuckets.PUBLIC,
          title = "Public Video",
          type = "VIDEO",
          playUrl = "https://cdn.example.com/v.mp4",
          sourceUrl = "https://cdn.example.com/v.mp4",
          provider = "DIRECT",
          visibility = "PUBLIC",
          status = "APPROVED",
          ownerUid = "user_a",
          ownerName = "Tester",
          showName = true,
          createdAtMs = 1000L,
          updatedAtMs = 1000L,
          cachedAtMs = 1000L
        )
        val mineRow = pubRow.copy(
          feedBucket = com.example.online.OnlineFeedBuckets.MINE,
          title = "My Copy"
        )
        dao.upsertOnlinePosts(listOf(pubRow, mineRow))
        assertEquals(1, dao.getOnlinePostsByBucketSnapshot(com.example.online.OnlineFeedBuckets.PUBLIC, 20).size)
        assertEquals(1, dao.getOnlinePostsByBucketSnapshot(com.example.online.OnlineFeedBuckets.MINE, 20).size)
        assertEquals("Public Video", dao.getOnlinePostsByBucketSnapshot(com.example.online.OnlineFeedBuckets.PUBLIC, 20).first().title)
        assertEquals("My Copy", dao.getOnlinePostsByBucketSnapshot(com.example.online.OnlineFeedBuckets.MINE, 20).first().title)

        dao.replaceOnlinePostBucket(com.example.online.OnlineFeedBuckets.PUBLIC, listOf(pubRow.copy(postId = "post_2", title = "Replaced")))
        assertEquals(listOf("post_2"), dao.getOnlinePostsByBucketSnapshot(com.example.online.OnlineFeedBuckets.PUBLIC, 20).map { it.postId })
        assertEquals(listOf("post_1"), dao.getOnlinePostsByBucketSnapshot(com.example.online.OnlineFeedBuckets.MINE, 20).map { it.postId })

        dao.deleteOnlinePostById("post_1")
        assertTrue(dao.getOnlinePostsByBucketSnapshot(com.example.online.OnlineFeedBuckets.MINE, 20).isEmpty())
      }
    } finally {
      db.close()
    }
  }

  @Test
  fun onlineNotConfiguredContent_rendersGracefullyAndOpensNetworkFallback() {
    var fallbackClicked = false
    composeTestRule.setContent {
      PixashTheme(themeMode = ThemeMode.DARK) {
        com.example.ui.online.OnlineNotConfiguredContent(
          onOpenNetworkStream = { fallbackClicked = true }
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("online_not_configured_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("online_open_network_fallback").performScrollTo().performClick()
    assertTrue(fallbackClicked)
  }

  @Test
  fun lrclibClient_parsesSyncedAndPlainJsonUnderAndroidOrgJson() {
    val parsed = com.example.data.lyrics.LrclibClient.parseLrclibJson(
      """{"syncedLyrics":"[00:05.00] Hello world","plainLyrics":"Hello world"}"""
    )
    assertNotNull(parsed)
    assertEquals("[00:05.00] Hello world", parsed?.syncedLyrics)
    assertEquals("Hello world", parsed?.plainLyrics)
    assertTrue(parsed?.hasAnyLyrics == true)
    assertEquals(null, com.example.data.lyrics.LrclibClient.parseLrclibJson("""{"syncedLyrics":null,"plainLyrics":""}"""))
  }

  @Test
  fun darkenForNowPlayingBackdrop_mixesIntoNearBlackWithControlledSaturation() {
    val brightGreen = com.example.ui.screens.darkenForNowPlayingBackdrop(android.graphics.Color.GREEN)
    val brightOrange = com.example.ui.screens.darkenForNowPlayingBackdrop(android.graphics.Color.rgb(255, 140, 0))
    val pureBlack = com.example.ui.screens.darkenForNowPlayingBackdrop(android.graphics.Color.BLACK)
    val hsl = FloatArray(3)
    listOf(brightGreen, brightOrange).forEach { c ->
      androidx.core.graphics.ColorUtils.colorToHSL(
        android.graphics.Color.rgb((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt()),
        hsl
      )
      assertTrue("Expected lightness in 0.07..0.13, got ${hsl[2]}", hsl[2] in 0.07f..0.13f)
      assertTrue("Expected saturation in 0.27..0.44, got ${hsl[1]}", hsl[1] in 0.27f..0.44f)
    }
    androidx.core.graphics.ColorUtils.colorToHSL(
      android.graphics.Color.rgb((pureBlack.red * 255).toInt(), (pureBlack.green * 255).toInt(), (pureBlack.blue * 255).toInt()),
      hsl
    )
    assertTrue("Expected lightness in 0.07..0.13, got ${hsl[2]}", hsl[2] in 0.07f..0.13f)
    assertTrue("Expected neutral gray low saturation <= 0.10, got ${hsl[1]}", hsl[1] <= 0.10f)
  }

  @Test
  fun lyricsCacheDao_roundTripsAndDeletesCachedLyrics() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, PixashDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      runBlocking {
        val dao = db.pixashDao()
        val entry = com.example.data.local.LyricsCacheEntity(
          mediaUri = "content://audio/1",
          title = "Midnight City",
          artist = "M83",
          syncedLyrics = "[00:01.00] Test",
          plainLyrics = "Test",
          sourceName = "LRCLIB",
          notFound = false,
          fetchedAtMs = 1_750_000_000_000L
        )
        dao.upsertLyricsCache(entry)
        val loaded = dao.getLyricsCache(entry.mediaUri)
        assertNotNull(loaded)
        assertEquals("[00:01.00] Test", loaded?.syncedLyrics)
        assertEquals("LRCLIB", loaded?.sourceName)
        dao.deleteLyricsCache(entry.mediaUri)
        assertEquals(null, dao.getLyricsCache(entry.mediaUri))
      }
    } finally {
      db.close()
    }
  }

  @Test
  fun redesignedNowPlayingScreen_rendersKeyControlsHidesCommentsForLocalAndOpensThreeTabQueueSheet() {
    val track = com.example.data.model.MediaItemModel(
      id = 701L,
      uri = "content://media/external/audio/media/701",
      title = "Neon Horizon",
      artist = "Synth Pilot",
      album = "Night Drive",
      albumArtUri = null,
      durationMs = 215_000L,
      sizeBytes = 6_000_000L,
      dateAddedSec = 1_740_000_000L,
      folderName = "Music",
      folderPath = "/Music",
      mimeType = "audio/mpeg",
      isVideo = false,
      formatLabel = "MP3"
    )
    composeTestRule.setContent {
      PixashTheme(themeMode = ThemeMode.LIGHT) {
        com.example.ui.screens.NowPlayingScreen(
          audioState = com.example.playback.AudioPlaybackState(
            currentItem = track,
            queue = listOf(track),
            currentIndex = 0,
            isPlaying = false,
            durationMs = track.durationMs,
            sourceLabel = "Night Drive"
          ),
          equalizerState = com.example.playback.EqualizerUiState(),
          lyricsState = com.example.ui.viewmodel.LyricsUiState(),
          isFavorite = false,
          onBack = {},
          onTogglePlayPause = {},
          onNext = {},
          onPrevious = {},
          onSeekTo = {},
          onToggleShuffle = {},
          onCycleRepeat = {},
          onSetSpeed = {},
          onToggleFavorite = {},
          onAddToPlaylist = {},
          onSetEqualizerEnabled = {},
          onSelectPreset = {},
          onSetBandLevel = { _, _ -> },
          onSetBassBoost = {},
          onSetSleepTimer = {},
          onSetSleepTimerMinutes = {},
          onSkipToQueueIndex = {},
          onLoadManualLrc = {},
          onLinkLyricsFolder = {},
          onRescanLyrics = {},
          onAdjustLyricSync = {},
          onResetLyricSync = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("now_playing_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("now_playing_song_video_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("now_playing_like_dislike_chip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("now_playing_chip_comments").assertDoesNotExist()
    composeTestRule.onNodeWithTag("now_playing_bottom_queue_handle").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("now_playing_queue_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sheet_tab_up_next").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sheet_tab_lyrics").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sheet_tab_related").assertIsDisplayed()
  }

  @Test
  fun nowPlayingScreen_centersPillAndFitsSmallAndTallPhonesWithoutClipping() {
    val longTrack = com.example.data.model.MediaItemModel(
      id = 702L,
      uri = "content://media/external/audio/media/702",
      title = "An Extraordinarily Long Track Title That Scrolls Smoothly With Marquee Fade",
      artist = "Midnight Symphony Orchestra",
      album = "Late Night Sessions",
      albumArtUri = null,
      durationMs = 295_000L,
      sizeBytes = 8_000_000L,
      dateAddedSec = 1_740_000_000L,
      folderName = "Music",
      folderPath = "/Music",
      mimeType = "audio/mpeg",
      isVideo = false,
      formatLabel = "MP3"
    )
    composeTestRule.setContent {
      PixashTheme(themeMode = ThemeMode.DARK) {
        androidx.compose.foundation.layout.Box(
          modifier = androidx.compose.ui.Modifier.size(width = 360.dp, height = 640.dp)
        ) {
          com.example.ui.screens.NowPlayingScreen(
            audioState = com.example.playback.AudioPlaybackState(
              currentItem = longTrack,
              queue = listOf(longTrack),
              currentIndex = 0,
              isPlaying = true,
              shuffleEnabled = true,
              repeatMode = androidx.media3.common.Player.REPEAT_MODE_ALL,
              durationMs = longTrack.durationMs,
              positionMs = 95_000L,
              sourceLabel = "Late Night Sessions"
            ),
            equalizerState = com.example.playback.EqualizerUiState(),
            lyricsState = com.example.ui.viewmodel.LyricsUiState(),
            isFavorite = true,
            onBack = {},
            onTogglePlayPause = {},
            onNext = {},
            onPrevious = {},
            onSeekTo = {},
            onToggleShuffle = {},
            onCycleRepeat = {},
            onSetSpeed = {},
            onToggleFavorite = {},
            onAddToPlaylist = {},
            onSetEqualizerEnabled = {},
            onSelectPreset = {},
            onSetBandLevel = { _, _ -> },
            onSetBassBoost = {},
            onSetSleepTimer = {},
            onSetSleepTimerMinutes = {},
            onSkipToQueueIndex = {},
            onLoadManualLrc = {},
            onLinkLyricsFolder = {},
            onRescanLyrics = {},
            onAdjustLyricSync = {},
            onResetLyricSync = {}
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    val screenBounds = composeTestRule.onNodeWithTag("now_playing_screen").fetchSemanticsNode().boundsInRoot
    val pillBounds = composeTestRule.onNodeWithTag("now_playing_song_video_switch").fetchSemanticsNode().boundsInRoot
    val handleBounds = composeTestRule.onNodeWithTag("now_playing_bottom_queue_handle").fetchSemanticsNode().boundsInRoot
    val playBounds = composeTestRule.onNodeWithTag("now_playing_play_pause_button").fetchSemanticsNode().boundsInRoot

    // Song | Video pill must sit exactly at screen center
    assertTrue(
      "Expected pill center (${pillBounds.center.x}) near screen center (${screenBounds.center.x})",
      kotlin.math.abs(pillBounds.center.x - screenBounds.center.x) <= 2f
    )
    // Play circle must sit centered at screen center
    assertTrue(
      "Expected play center (${playBounds.center.x}) near screen center (${screenBounds.center.x})",
      kotlin.math.abs(playBounds.center.x - screenBounds.center.x) <= 2f
    )
    // Bottom handle must fit inside the small 360x640 phone with safe bottom gap
    assertTrue(
      "Expected handle bottom (${handleBounds.bottom}) comfortably above screen bottom (${screenBounds.bottom})",
      handleBounds.bottom <= screenBounds.bottom - 16f
    )
  }

  @Test
  fun nowPlayingScreen_tallPhoneLightTheme_centersPillAndControlsWithoutClipping() {
    val track = com.example.data.model.MediaItemModel(
      id = 703L,
      uri = "content://media/external/audio/media/703",
      title = "Echoes",
      artist = "Aurora Trio",
      album = "Glass",
      albumArtUri = null,
      durationMs = 240_000L,
      sizeBytes = 6_000_000L,
      dateAddedSec = 1_740_000_000L,
      folderName = "Music",
      folderPath = "/Music",
      mimeType = "audio/mpeg",
      isVideo = false,
      formatLabel = "MP3"
    )
    composeTestRule.setContent {
      PixashTheme(themeMode = ThemeMode.LIGHT) {
        androidx.compose.foundation.layout.Box(
          modifier = androidx.compose.ui.Modifier.size(width = 412.dp, height = 915.dp)
        ) {
          com.example.ui.screens.NowPlayingScreen(
            audioState = com.example.playback.AudioPlaybackState(
              currentItem = track,
              queue = listOf(track),
              currentIndex = 0,
              isPlaying = false,
              shuffleEnabled = false,
              repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE,
              durationMs = track.durationMs,
              positionMs = 45_000L,
              sourceLabel = "Glass"
            ),
            equalizerState = com.example.playback.EqualizerUiState(),
            lyricsState = com.example.ui.viewmodel.LyricsUiState(),
            isFavorite = false,
            onBack = {},
            onTogglePlayPause = {},
            onNext = {},
            onPrevious = {},
            onSeekTo = {},
            onToggleShuffle = {},
            onCycleRepeat = {},
            onSetSpeed = {},
            onToggleFavorite = {},
            onAddToPlaylist = {},
            onSetEqualizerEnabled = {},
            onSelectPreset = {},
            onSetBandLevel = { _, _ -> },
            onSetBassBoost = {},
            onSetSleepTimer = {},
            onSetSleepTimerMinutes = {},
            onSkipToQueueIndex = {},
            onLoadManualLrc = {},
            onLinkLyricsFolder = {},
            onRescanLyrics = {},
            onAdjustLyricSync = {},
            onResetLyricSync = {}
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    val screenBounds = composeTestRule.onNodeWithTag("now_playing_screen").fetchSemanticsNode().boundsInRoot
    val pillBounds = composeTestRule.onNodeWithTag("now_playing_song_video_switch").fetchSemanticsNode().boundsInRoot
    val playBounds = composeTestRule.onNodeWithTag("now_playing_play_pause_button").fetchSemanticsNode().boundsInRoot
    val handleBounds = composeTestRule.onNodeWithTag("now_playing_bottom_queue_handle").fetchSemanticsNode().boundsInRoot
    val prevBounds = composeTestRule.onNodeWithTag("now_playing_previous_button").fetchSemanticsNode().boundsInRoot
    val nextBounds = composeTestRule.onNodeWithTag("now_playing_next_button").fetchSemanticsNode().boundsInRoot

    assertTrue(kotlin.math.abs(pillBounds.center.x - screenBounds.center.x) <= 2f)
    assertTrue(kotlin.math.abs(playBounds.center.x - screenBounds.center.x) <= 2f)
    // Previous and Next should sit symmetrically around the center
    val prevDist = screenBounds.center.x - prevBounds.center.x
    val nextDist = nextBounds.center.x - screenBounds.center.x
    assertTrue("Expected symmetric prev/next ($prevDist vs $nextDist)", kotlin.math.abs(prevDist - nextDist) <= 2f)
    assertTrue(handleBounds.bottom <= screenBounds.bottom - 16f)
  }
}
