package com.kibelenny.scry.youtube

import com.kibelenny.scry.data.CachedSearch
import com.kibelenny.scry.data.SearchDao
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class YouTubeTest {
    @Test fun durations() {
        assertEquals("4:13", formatDuration("PT4M13S"))
        assertEquals("0:45", formatDuration("PT45S"))
        assertEquals("1:02:05", formatDuration("PT1H2M5S"))
        assertEquals("1:00:00", formatDuration("PT1H"))
        assertEquals("25:00:00", formatDuration("P1DT1H"))
        assertEquals("", formatDuration("P0D")) // live
        assertEquals("", formatDuration("nonsense"))
    }

    @Test fun entities() {
        assertEquals("Rock & Roll", decodeEntities("Rock &amp; Roll"))
        assertEquals("Don't \"stop\"", decodeEntities("Don&#39;t &quot;stop&quot;"))
        assertEquals("é", decodeEntities("&#xe9;"))
        assertEquals("a &nbsp; b", decodeEntities("a &nbsp; b")) // unknown entities are left alone
    }

    @Test fun queries() {
        assertEquals("omoka bien", normalizeQuery("  Omoka   BIEN "))
    }

    @Test fun errorsSayWhatToDo() {
        val api = YouTubeApi({ "k" }, "pkg", null)
        val quota = """{"error":{"code":403,"errors":[{"reason":"quotaExceeded"}]}}"""
        assertEquals(SearchException.Kind.QUOTA, api.errorFor(403, quota).kind)
        val bad = """{"error":{"code":400,"message":"API key not valid. Please pass a valid API key.","errors":[{"reason":"badRequest"}]}}"""
        assertEquals(SearchException.Kind.BAD_KEY, api.errorFor(400, bad).kind)
        assertEquals(SearchException.Kind.BAD_KEY, api.errorFor(403, """{"error":{"errors":[{"reason":"forbidden"}]}}""").kind)
        assertEquals(SearchException.Kind.OTHER, api.errorFor(500, "oops").kind)
    }

    @Test fun repeatSearchUsesTheCache() = runBlocking {
        val dao = FakeDao()
        var calls = 0
        var now = 1_000L
        val search = CachedYouTubeSearch(
            fetch = { q -> calls++; listOf(Video("J6Rg8rZ2sAo", "Omoka &", "Bien", "", "3:10")).also { assert(q == "Omoka Bien") } },
            dao = dao, keyPresent = { true }, maxAgeMs = 10_000, now = { now },
        )
        assertEquals("Omoka &", search.search("Omoka  Bien").getOrThrow().single().title)
        now += 5_000
        search.search(" omoka bien ").getOrThrow()
        assertEquals(1, calls, "the second search came from the cache")
        now += 20_000
        search.search("Omoka Bien").getOrThrow()
        assertEquals(2, calls, "an expired entry is fetched again")
        assertEquals(listOf("Omoka Bien"), search.recentQueries())
    }

    private class FakeDao : SearchDao {
        val rows = LinkedHashMap<String, CachedSearch>()
        override suspend fun find(query: String) = rows[query]
        override suspend fun upsert(search: CachedSearch) { rows[search.query] = search }
        override suspend fun touch(query: String, display: String, at: Long) {
            rows[query]?.let { rows[query] = it.copy(display = display, usedAt = at) }
        }
        override suspend fun recent(limit: Int) = rows.values.sortedByDescending { it.usedAt }.take(limit).map { it.display }
        override suspend fun clear() = rows.clear()
    }
}
