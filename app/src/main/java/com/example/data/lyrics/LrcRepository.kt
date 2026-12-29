package com.example.data.lyrics

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.local.LyricsCacheEntity
import com.example.data.local.PixashDao
import com.example.data.model.MediaItemModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class LrcRepository(
    private val context: Context,
    private val dao: PixashDao? = null,
    private val lrclibClient: LrclibClient = LrclibClient()
) {

    private data class AudioLocationInfo(
        val parentDir: File?,
        val relativePath: String,
        val baseName: String?
    )

    private val manualTrackLrcUris = ConcurrentHashMap<String, String>()

    fun setManualLrcForTrack(trackUri: String, lrcUri: String) {
        manualTrackLrcUris[trackUri] = lrcUri
    }

    suspend fun findAndLoadLyrics(
        item: MediaItemModel,
        linkedTreeUris: Set<String>,
        fetchOnline: Boolean = false
    ): ParsedLrc? = withContext(Dispatchers.IO) {
        // 1. Check user-selected manual LRC/TXT override for this track in current session
        manualTrackLrcUris[item.uri]?.let { manualUriStr ->
            val manualUri = Uri.parse(manualUriStr)
            val displayName = resolveDisplayName(manualUri) ?: "lyrics.lrc"
            LrcParser.parseFromUri(context, manualUri, displayName).getOrNull()?.let {
                return@withContext it
            }
        }

        val location = resolveAudioLocation(item)

        // 2. Direct filesystem search in the same folder as the audio track (.lrc)
        location.parentDir?.let { dir ->
            findInDirectory(dir, location.baseName, item)?.let { lrcFile ->
                val text = runCatching { lrcFile.readText(Charsets.UTF_8) }.getOrNull()
                if (!text.isNullOrBlank()) {
                    val parsed = LrcParser.parse(text, lrcFile.name)
                    if (parsed.hasLyrics) return@withContext parsed
                }
            }
        }

        // 3. MediaStore.Files query for .lrc files in the same folder / RELATIVE_PATH
        findInMediaStore(location, item)?.let { return@withContext it }

        // 4. Persisted SAF linked folder trees (Android 11+ Scoped Storage friendly)
        for (treeUriStr in linkedTreeUris) {
            findInSafTree(Uri.parse(treeUriStr), location, item)?.let {
                return@withContext it
            }
        }

        // 5. Plain .txt sidecar file in the same folder
        location.parentDir?.let { dir ->
            findPlainTxtInDirectory(dir, location.baseName, item)?.let { txtFile ->
                val text = runCatching { txtFile.readText(Charsets.UTF_8) }.getOrNull()
                if (!text.isNullOrBlank()) {
                    val parsed = LrcParser.fromPlainText(text, txtFile.name)
                    if (parsed.hasLyrics) return@withContext parsed
                }
            }
        }

        // 6. Embedded ID3v2 SYLT (synced) or USLT (plain) lyrics tag
        EmbeddedLyricsReader.readEmbeddedLyrics(context, item)?.let { embedded ->
            if (embedded.hasLyrics) return@withContext embedded
        }

        // 7. Opt-in Room cache + LRCLIB online lookup
        if (fetchOnline) {
            loadFromCacheOrLrclib(item)?.let { return@withContext it }
        } else {
            // Still check existing Room cache in case user previously fetched lyrics for this track
            loadCachedLyricsOnly(item.uri)?.let { return@withContext it }
        }

        null
    }

    private suspend fun loadCachedLyricsOnly(mediaUri: String): ParsedLrc? {
        val cached = runCatching { dao?.getLyricsCache(mediaUri) }.getOrNull() ?: return null
        return cachedToParsedLrc(cached)
    }

    private suspend fun loadFromCacheOrLrclib(item: MediaItemModel): ParsedLrc? {
        val cached = runCatching { dao?.getLyricsCache(item.uri) }.getOrNull()
        val now = System.currentTimeMillis()
        if (cached != null) {
            if (!cached.notFound) {
                cachedToParsedLrc(cached)?.let { return it }
            } else if (now - cached.fetchedAtMs < NOT_FOUND_TTL_MS) {
                return null
            }
        }

        val fetched = lrclibClient.fetchLyrics(
            title = item.title,
            artist = item.artist,
            durationMs = item.durationMs
        )
        val entity = if (fetched != null && fetched.hasAnyLyrics) {
            LyricsCacheEntity(
                mediaUri = item.uri,
                title = item.title,
                artist = item.artist,
                syncedLyrics = fetched.syncedLyrics,
                plainLyrics = fetched.plainLyrics,
                sourceName = "LRCLIB",
                notFound = false,
                fetchedAtMs = now
            )
        } else {
            LyricsCacheEntity(
                mediaUri = item.uri,
                title = item.title,
                artist = item.artist,
                sourceName = "LRCLIB",
                notFound = true,
                fetchedAtMs = now
            )
        }
        runCatching { dao?.upsertLyricsCache(entity) }
        return cachedToParsedLrc(entity)
    }

    private fun cachedToParsedLrc(cached: LyricsCacheEntity): ParsedLrc? {
        if (cached.notFound) return null
        val syncedRaw = cached.syncedLyrics
        if (!syncedRaw.isNullOrBlank()) {
            val parsed = LrcParser.parse(syncedRaw, sourceName = cached.sourceName)
            if (parsed.isSynced) {
                return parsed.copy(plainText = cached.plainLyrics?.takeIf { it.isNotBlank() })
            }
        }
        val plainRaw = cached.plainLyrics
        if (!plainRaw.isNullOrBlank()) {
            return LrcParser.fromPlainText(plainRaw, sourceName = cached.sourceName)
        }
        return null
    }

    private fun findPlainTxtInDirectory(
        dir: File,
        audioBaseName: String?,
        item: MediaItemModel
    ): File? {
        if (!dir.exists() || !dir.isDirectory) return null
        val names = buildList {
            if (!audioBaseName.isNullOrBlank()) {
                add("$audioBaseName.txt")
                add("$audioBaseName.TXT")
            }
            if (item.title.isNotBlank()) {
                add("${item.title}.txt")
            }
        }.distinct()
        return names.map { File(dir, it) }
            .firstOrNull { it.exists() && it.isFile && it.canRead() }
    }

    suspend fun loadFromUri(uri: Uri): Result<ParsedLrc> {
        val displayName = withContext(Dispatchers.IO) { resolveDisplayName(uri) }
            ?: uri.lastPathSegment
            ?: "lyrics.lrc"
        return LrcParser.parseFromUri(context, uri, displayName)
    }

    private fun resolveAudioLocation(item: MediaItemModel): AudioLocationInfo {
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull()
        var dataPath = ""
        var displayName = ""
        var relativePath = ""

        if (uri != null && uri.scheme == "file") {
            uri.path?.let { filePath ->
                val file = File(filePath)
                dataPath = filePath
                displayName = file.name
            }
        } else if (uri != null && uri.scheme == "content") {
            val projection = buildList {
                add(MediaStore.Audio.Media.DATA)
                add(MediaStore.Audio.Media.DISPLAY_NAME)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Audio.Media.RELATIVE_PATH)
                }
            }.toTypedArray()

            runCatching {
                context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val dataIdx = c.getColumnIndex(MediaStore.Audio.Media.DATA)
                        val nameIdx = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                        val relIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                        } else -1

                        if (dataIdx >= 0) dataPath = c.getString(dataIdx) ?: ""
                        if (nameIdx >= 0) displayName = c.getString(nameIdx) ?: ""
                        if (relIdx >= 0) relativePath = c.getString(relIdx) ?: ""
                    }
                }
            }

            if (displayName.isBlank()) {
                displayName = resolveDisplayName(uri) ?: ""
            }
        }

        val effectiveRelPath = relativePath.ifBlank {
            if (!item.folderPath.startsWith("/") && item.folderPath != "Picked Files") {
                item.folderPath
            } else ""
        }

        val parentDir = when {
            dataPath.isNotBlank() -> File(dataPath).parentFile
            item.folderPath.startsWith("/") -> File(item.folderPath)
            effectiveRelPath.isNotBlank() -> {
                @Suppress("DEPRECATION")
                File(Environment.getExternalStorageDirectory(), effectiveRelPath.trim('/'))
            }
            else -> null
        }

        val baseName = displayName.substringBeforeLast('.', "").ifBlank { null }
        return AudioLocationInfo(
            parentDir = parentDir,
            relativePath = effectiveRelPath,
            baseName = baseName
        )
    }

    private fun findInDirectory(
        dir: File,
        audioBaseName: String?,
        item: MediaItemModel
    ): File? {
        if (!dir.exists() || !dir.isDirectory) return null

        // Fast exact-name checks first (works even if directory listing is restricted)
        val directNames = buildList {
            if (!audioBaseName.isNullOrBlank()) {
                add("$audioBaseName.lrc")
                add("$audioBaseName.LRC")
            }
            if (item.title.isNotBlank()) {
                add("${item.title}.lrc")
                if (item.artist.isNotBlank() && item.artist != "Unknown Artist") {
                    add("${item.artist} - ${item.title}.lrc")
                }
            }
        }.distinct()

        for (candidateName in directNames) {
            val file = File(dir, candidateName)
            if (file.exists() && file.isFile && file.canRead()) {
                return file
            }
        }

        // Case-insensitive & fuzzy match among .lrc files in the same folder
        val lrcFiles = runCatching {
            dir.listFiles { f ->
                f.isFile && f.extension.equals("lrc", ignoreCase = true) && f.canRead()
            }?.toList()
        }.getOrNull().orEmpty()

        return lrcFiles
            .map { file ->
                file to scoreCandidate(
                    lrcBaseName = file.nameWithoutExtension,
                    audioBaseName = audioBaseName,
                    title = item.title,
                    artist = item.artist
                )
            }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
    }

    private suspend fun findInMediaStore(
        location: AudioLocationInfo,
        item: MediaItemModel
    ): ParsedLrc? {
        val collection = MediaStore.Files.getContentUri("external")
        val projection = buildList {
            add(MediaStore.Files.FileColumns._ID)
            add(MediaStore.Files.FileColumns.DISPLAY_NAME)
            add(MediaStore.Files.FileColumns.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%.lrc")

        val candidates = mutableListOf<Triple<Uri, String, Int>>()
        val targetParentPath = location.parentDir?.absolutePath?.trimEnd('/')
        val targetRelPath = location.relativePath.trim('/')

        runCatching {
            context.contentResolver.query(collection, projection, selection, selectionArgs, null)?.use { c ->
                val idCol = c.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val nameCol = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataCol = c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else -1

                while (c.moveToNext()) {
                    if (idCol < 0 || nameCol < 0) continue
                    val id = c.getLong(idCol)
                    val name = c.getString(nameCol) ?: continue
                    val data = if (dataCol >= 0) c.getString(dataCol) ?: "" else ""
                    val rel = if (relCol >= 0) (c.getString(relCol) ?: "").trim('/') else ""

                    val sameFolderByPath = !targetParentPath.isNullOrBlank() &&
                        data.isNotBlank() &&
                        File(data).parent?.trimEnd('/')?.equals(targetParentPath, ignoreCase = true) == true
                    val sameFolderByRel = targetRelPath.isNotBlank() &&
                        rel.equals(targetRelPath, ignoreCase = true)

                    if (!sameFolderByPath && !sameFolderByRel) continue

                    val score = scoreCandidate(
                        lrcBaseName = name.substringBeforeLast('.', name),
                        audioBaseName = location.baseName,
                        title = item.title,
                        artist = item.artist
                    )
                    if (score > 0) {
                        val contentUri = ContentUris.withAppendedId(collection, id)
                        candidates.add(Triple(contentUri, name, score))
                    }
                }
            }
        }

        val best = candidates.maxByOrNull { it.third } ?: return null
        return LrcParser.parseFromUri(context, best.first, best.second).getOrNull()
    }

    private suspend fun findInSafTree(
        treeUri: Uri,
        location: AudioLocationInfo,
        item: MediaItemModel
    ): ParsedLrc? {
        return runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val candidates = mutableListOf<Triple<Uri, String, Int>>()

            scanSafFolder(
                treeUri = treeUri,
                folderDocId = rootDocId,
                location = location,
                item = item,
                depthRemaining = 2,
                outCandidates = candidates
            )

            val best = candidates.maxByOrNull { it.third } ?: return@runCatching null
            LrcParser.parseFromUri(context, best.first, best.second).getOrNull()
        }.getOrNull()
    }

    private fun scanSafFolder(
        treeUri: Uri,
        folderDocId: String,
        location: AudioLocationInfo,
        item: MediaItemModel,
        depthRemaining: Int,
        outCandidates: MutableList<Triple<Uri, String, Int>>
    ) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )

        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
            val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

            while (c.moveToNext()) {
                if (idIdx < 0 || nameIdx < 0) continue
                val docId = c.getString(idIdx) ?: continue
                val name = c.getString(nameIdx) ?: continue
                val mime = if (mimeIdx >= 0) c.getString(mimeIdx) ?: "" else ""

                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    if (depthRemaining > 0 && (
                            name.equals(item.folderName, ignoreCase = true) ||
                                location.relativePath.contains(name, ignoreCase = true)
                            )
                    ) {
                        scanSafFolder(
                            treeUri = treeUri,
                            folderDocId = docId,
                            location = location,
                            item = item,
                            depthRemaining = depthRemaining - 1,
                            outCandidates = outCandidates
                        )
                    }
                } else if (name.endsWith(".lrc", ignoreCase = true)) {
                    val score = scoreCandidate(
                        lrcBaseName = name.substringBeforeLast('.', name),
                        audioBaseName = location.baseName,
                        title = item.title,
                        artist = item.artist
                    )
                    if (score > 0) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        outCandidates.add(Triple(docUri, name, score))
                    }
                }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.path?.let { File(it).name }
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    companion object {
        private const val NOT_FOUND_TTL_MS = 7L * 24L * 3600L * 1000L // 7 days

        internal fun scoreCandidate(
            lrcBaseName: String,
            audioBaseName: String?,
            title: String,
            artist: String
        ): Int {
            val lrcTrim = lrcBaseName.trim()
            if (lrcTrim.isEmpty()) return 0

            val audioTrim = audioBaseName?.trim().orEmpty()
            val titleTrim = title.trim()
            val artistTrim = artist.trim().takeIf { it.isNotEmpty() && !it.equals("Unknown Artist", true) }

            if (audioTrim.isNotEmpty() && lrcTrim.equals(audioTrim, ignoreCase = true)) return 100
            val normLrc = normalizeName(lrcTrim)
            if (audioTrim.isNotEmpty() && normLrc.isNotEmpty() && normLrc == normalizeName(audioTrim)) return 90

            if (titleTrim.isNotEmpty() && lrcTrim.equals(titleTrim, ignoreCase = true)) return 80
            if (artistTrim != null && titleTrim.isNotEmpty()) {
                if (lrcTrim.equals("$artistTrim - $titleTrim", ignoreCase = true) ||
                    lrcTrim.equals("$titleTrim - $artistTrim", ignoreCase = true)
                ) {
                    return 75
                }
                val normCombo1 = normalizeName("$artistTrim$titleTrim")
                val normCombo2 = normalizeName("$titleTrim$artistTrim")
                if (normLrc.isNotEmpty() && (normLrc == normCombo1 || normLrc == normCombo2)) {
                    return 70
                }
            }

            if (titleTrim.isNotEmpty() && normLrc.isNotEmpty() && normLrc == normalizeName(titleTrim)) {
                return 65
            }

            return 0
        }

        private fun normalizeName(input: String): String {
            return input
                .lowercase()
                .replace(Regex("""[^\p{L}\p{N}]"""), "")
        }
    }
}
