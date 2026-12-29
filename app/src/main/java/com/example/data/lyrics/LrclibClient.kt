package com.example.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class LrclibResult(
    val syncedLyrics: String?,
    val plainLyrics: String?
) {
    val hasAnyLyrics: Boolean
        get() = !syncedLyrics.isNullOrBlank() || !plainLyrics.isNullOrBlank()
}

class LrclibClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchLyrics(
        title: String,
        artist: String,
        durationMs: Long
    ): LrclibResult? = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim().takeIf {
            it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true)
        }.orEmpty()
        if (cleanTitle.isEmpty() || cleanArtist.isEmpty()) return@withContext null

        runCatching {
            val urlBuilder = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", cleanTitle)
                .addQueryParameter("artist_name", cleanArtist)
            if (durationMs > 1_000L) {
                urlBuilder.addQueryParameter("duration", (durationMs / 1000.0).roundToInt().toString())
            }
            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("User-Agent", "PixashPlay/1.2 (Android)")
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                parseLrclibJson(body)
            }
        }.getOrNull()
    }

    companion object {
        fun parseLrclibJson(rawJson: String): LrclibResult? {
            return runCatching {
                val obj = JSONObject(rawJson)
                val synced = obj.optString("syncedLyrics")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?.trim()
                val plain = obj.optString("plainLyrics")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?.trim()
                if (synced == null && plain == null) null
                else LrclibResult(syncedLyrics = synced, plainLyrics = plain)
            }.getOrNull()
        }
    }
}
