package com.rideos.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class OnlineTrack(
    val id: String,
    val title: String,
    val artist: String,
    val streamUrl: String,
    val imageUrl: String?
)

/**
 * Thin wrapper around the public JioSaavn unofficial API instance hosted at saavn.dev
 * (https://github.com/sumitkolhe/jiosaavn-api). Used only for in-app streaming of
 * search results. No auth required.
 *
 * NOTE: this is an unofficial endpoint; treat as best-effort. Failures must
 * degrade gracefully (empty result list).
 */
object JioSaavnApi {

    private const val BASE = "https://saavn.dev/api"
    private const val TIMEOUT_MS = 8000

    suspend fun search(query: String, limit: Int = 5): List<OnlineTrack> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            try {
                val q = URLEncoder.encode(query.trim(), "UTF-8")
                val url = URL("$BASE/search/songs?query=$q&limit=$limit")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Accept", "application/json")
                }
                conn.inputStream.bufferedReader().use { reader ->
                    val body = reader.readText()
                    parseSearch(body)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                emptyList()
            }
        }

    private fun parseSearch(body: String): List<OnlineTrack> {
        val root = JSONObject(body)
        val data = root.optJSONObject("data") ?: return emptyList()
        val results = data.optJSONArray("results") ?: return emptyList()
        val out = mutableListOf<OnlineTrack>()
        for (i in 0 until results.length()) {
            val song = results.optJSONObject(i) ?: continue
            val id = song.optString("id").ifEmpty { continue }
            val title = decodeHtml(song.optString("name", "Unknown"))
            val artist = extractArtist(song)
            val streamUrl = pickStreamUrl(song) ?: continue
            val imageUrl = pickImageUrl(song)
            out += OnlineTrack(id, title, artist, streamUrl, imageUrl)
        }
        return out
    }

    private fun extractArtist(song: JSONObject): String {
        // Prefer artists.primary[].name, fall back to top-level "primaryArtists" string.
        song.optJSONObject("artists")?.optJSONArray("primary")?.let { primary ->
            val names = mutableListOf<String>()
            for (i in 0 until primary.length()) {
                primary.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }
                    ?.let { names += it }
            }
            if (names.isNotEmpty()) return decodeHtml(names.joinToString(", "))
        }
        song.optString("primaryArtists").takeIf { it.isNotBlank() }
            ?.let { return decodeHtml(it) }
        return "Unknown artist"
    }

    private fun pickStreamUrl(song: JSONObject): String? {
        // downloadUrl is an array of { quality, url } — pick highest available.
        val arr = song.optJSONArray("downloadUrl") ?: return null
        val qualityOrder = listOf("320kbps", "160kbps", "96kbps", "48kbps", "12kbps")
        val byQuality = mutableMapOf<String, String>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val q = obj.optString("quality")
            val u = obj.optString("url").ifEmpty { continue }
            byQuality[q] = u
        }
        if (byQuality.isEmpty()) return null
        for (q in qualityOrder) byQuality[q]?.let { return it }
        return byQuality.values.first()
    }

    private fun pickImageUrl(song: JSONObject): String? {
        val arr = song.optJSONArray("image") ?: return null
        var best: String? = null
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val u = obj.optString("url").ifEmpty { continue }
            best = u // last (usually highest-res) wins
        }
        return best
    }

    private fun decodeHtml(s: String): String =
        s.replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
}
