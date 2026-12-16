package com.kibelenny.scry.youtube

import com.kibelenny.scry.data.CachedSearch
import com.kibelenny.scry.data.SearchDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * [YouTubeSearch] over [fetch] (YouTubeApi.search), with results kept in Room for [maxAgeMs] (3 days by default):
 * searching the same thing again, from any family member's habit of replaying a song, costs nothing.
 */
class CachedYouTubeSearch(
    private val fetch: (String) -> List<Video>,
    private val dao: SearchDao,
    private val keyPresent: () -> Boolean,
    private val maxAgeMs: Long = 3L * 24 * 3600 * 1000,
    private val now: () -> Long = System::currentTimeMillis,
) : YouTubeSearch {
    private val serializer = ListSerializer(Video.serializer())

    override val hasKey: Boolean get() = keyPresent()

    override suspend fun search(query: String): Result<List<Video>> = runCatching {
        val display = query.trim().replace(Regex("\\s+"), " ")
        val key = normalizeQuery(display)
        require(key.isNotEmpty()) { "Type something to search for." }
        withContext(Dispatchers.IO) {
            val cached = dao.find(key)
            if (cached != null && now() - cached.fetchedAt < maxAgeMs) {
                dao.touch(key, display, now())
                return@withContext Json.decodeFromString(serializer, cached.resultsJson)
            }
            val videos = fetch(display)
            val t = now()
            dao.upsert(CachedSearch(key, display, Json.encodeToString(serializer, videos), fetchedAt = t, usedAt = t))
            videos
        }
    }

    override suspend fun recentQueries(limit: Int): List<String> = withContext(Dispatchers.IO) { dao.recent(limit) }

    override suspend fun clearHistory() = withContext(Dispatchers.IO) { dao.clear() }
}
