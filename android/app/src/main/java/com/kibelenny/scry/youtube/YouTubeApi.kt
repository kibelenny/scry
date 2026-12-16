package com.kibelenny.scry.youtube

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * The two YouTube Data API v3 calls scry makes: search.list (its own quota of 100 calls a day per
 * Google Cloud project) and videos.list for durations (1 unit from the shared 10,000). The key is
 * sent with the Android package and signing certificate headers, so a key restricted to the scry app
 * in Google Cloud accepts it.
 */
class YouTubeApi(
    private val apiKey: () -> String?,
    private val packageName: String,
    private val certSha1: String?,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun search(query: String, maxResults: Int = 15): List<Video> {
        val key = apiKey() ?: throw SearchException("Add a YouTube API key in Settings to search.", SearchException.Kind.NO_KEY)
        val search = json.decodeFromString<SearchResponse>(
            get("search", key, "part" to "snippet", "type" to "video", "maxResults" to "$maxResults", "q" to query),
        )
        val items = search.items.filter { it.id.videoId != null }
        if (items.isEmpty()) return emptyList()
        // Durations are best-effort: a failure here still returns the results.
        val durations = runCatching {
            json.decodeFromString<VideosResponse>(
                get("videos", key, "part" to "contentDetails", "id" to items.joinToString(",") { it.id.videoId!! }),
            ).items.associate { it.id to formatDuration(it.contentDetails.duration) }
        }.getOrDefault(emptyMap())
        return items.map {
            val id = it.id.videoId!!
            Video(
                id = id,
                title = decodeEntities(it.snippet.title),
                channel = decodeEntities(it.snippet.channelTitle),
                thumbnailUrl = it.snippet.thumbnails.medium?.url ?: it.snippet.thumbnails.default?.url ?: "",
                duration = durations[id].orEmpty(),
            )
        }
    }

    private fun get(endpoint: String, key: String, vararg params: Pair<String, String>): String {
        val q = (params.toList() + ("key" to key)).joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        val conn = URL("https://www.googleapis.com/youtube/v3/$endpoint?$q").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("X-Android-Package", packageName)
            certSha1?.let { conn.setRequestProperty("X-Android-Cert", it) }
            val code = try {
                conn.responseCode
            } catch (e: IOException) {
                throw SearchException("Couldn't reach YouTube. Check the phone's internet connection.", SearchException.Kind.NETWORK, e)
            }
            if (code == 200) return conn.inputStream.bufferedReader().use { it.readText() }
            val body = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            throw errorFor(code, body)
        } finally {
            conn.disconnect()
        }
    }

    internal fun errorFor(code: Int, body: String): SearchException {
        val reason = runCatching { json.decodeFromString<ErrorResponse>(body).error.errors.firstOrNull()?.reason }.getOrNull()
        return when {
            reason == "quotaExceeded" || reason == "dailyLimitExceeded" || reason == "rateLimitExceeded" ->
                SearchException("Today's YouTube searches are used up. Sharing a link from the YouTube app still works.", SearchException.Kind.QUOTA)
            reason == "keyInvalid" || code == 400 && "API key not valid" in body ->
                SearchException("The YouTube API key isn't valid. Check it in Settings.", SearchException.Kind.BAD_KEY)
            code == 403 ->
                SearchException("YouTube refused the key (${reason ?: "forbidden"}). Check that the YouTube Data API is enabled and the key's app restriction matches scry.", SearchException.Kind.BAD_KEY)
            else -> SearchException("YouTube search failed (HTTP $code${reason?.let { ", $it" } ?: ""}).", SearchException.Kind.OTHER)
        }
    }

    @Serializable private data class SearchResponse(val items: List<SearchItem> = emptyList())
    @Serializable private data class SearchItem(val id: ItemId, val snippet: Snippet)
    @Serializable private data class ItemId(val videoId: String? = null)
    @Serializable private data class Snippet(val title: String = "", val channelTitle: String = "", val thumbnails: Thumbnails = Thumbnails())
    @Serializable private data class Thumbnails(val default: Thumb? = null, val medium: Thumb? = null)
    @Serializable private data class Thumb(val url: String)
    @Serializable private data class VideosResponse(val items: List<VideoItem> = emptyList())
    @Serializable private data class VideoItem(val id: String, val contentDetails: ContentDetails = ContentDetails())
    @Serializable private data class ContentDetails(val duration: String = "")
    @Serializable private data class ErrorResponse(val error: ErrorBody)
    @Serializable private data class ErrorBody(val errors: List<ErrorItem> = emptyList())
    @Serializable private data class ErrorItem(val reason: String? = null)
}

/** ISO 8601 duration ("PT1H2M5S") as "1:02:05"; "" for live (P0D) or unparseable values. */
internal fun formatDuration(iso: String): String {
    val m = Regex("""P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""").matchEntire(iso) ?: return ""
    val (d, h, min, s) = m.destructured
    val hours = (d.toLongOrNull() ?: 0) * 24 + (h.toLongOrNull() ?: 0)
    val minutes = min.toLongOrNull() ?: 0
    val seconds = s.toLongOrNull() ?: 0
    if (hours == 0L && minutes == 0L && seconds == 0L) return ""
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

/** search.list titles come HTML-escaped ("Rock &amp; Roll", "Don&#39;t"). */
internal fun decodeEntities(s: String): String =
    Regex("&(#\\d+|#x[0-9a-fA-F]+|amp|lt|gt|quot|apos);").replace(s) { m ->
        when (val e = m.groupValues[1]) {
            "amp" -> "&"; "lt" -> "<"; "gt" -> ">"; "quot" -> "\""; "apos" -> "'"
            else -> {
                val cp = if (e.startsWith("#x")) e.substring(2).toInt(16) else e.substring(1).toInt()
                String(Character.toChars(cp))
            }
        }
    }

/** Queries that differ only in case or spacing share a cache entry. */
internal fun normalizeQuery(q: String): String = q.trim().replace(Regex("\\s+"), " ").lowercase()
