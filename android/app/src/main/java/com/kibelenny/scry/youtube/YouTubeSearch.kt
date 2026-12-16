package com.kibelenny.scry.youtube

import kotlinx.serialization.Serializable

/** One search result. [duration] is "4:13" or "1:02:45", empty for live streams or if unknown. */
@Serializable
data class Video(
    val id: String,
    val title: String,
    val channel: String,
    val thumbnailUrl: String,
    val duration: String = "",
)

/** Why a search failed, in words a person can act on. */
class SearchException(message: String, val kind: Kind, cause: Throwable? = null) : Exception(message, cause) {
    enum class Kind { NO_KEY, BAD_KEY, QUOTA, NETWORK, OTHER }
}

/** YouTube search, as the search screen sees it. */
interface YouTubeSearch {
    /** True when an API key is set. */
    val hasKey: Boolean

    /** Searches, using the cache when the same query was searched recently (no quota used). */
    suspend fun search(query: String): Result<List<Video>>

    /** Recent queries, newest first. */
    suspend fun recentQueries(limit: Int = 10): List<String>

    suspend fun clearHistory()
}
