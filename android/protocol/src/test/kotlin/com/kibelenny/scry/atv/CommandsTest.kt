package com.kibelenny.scry.atv

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The same cases as test_scry.py, plus text shared from the YouTube app. */
class CommandsTest {
    private val id = "J6Rg8rZ2sAo"

    @Test fun linksGiveTheId() {
        listOf(
            "https://www.youtube.com/watch?v=$id",
            "https://www.youtube.com/watch?v=$id&t=42s&list=RDabc",
            "youtube.com/watch?v=$id",
            "https://youtu.be/$id?si=abc",
            "https://m.youtube.com/watch?v=$id",
            "https://music.youtube.com/watch?v=$id",
            "https://www.youtube.com/shorts/$id",
            "https://www.youtube.com/embed/$id",
            "https://www.youtube.com/live/$id",
            id,
            "Bien - Omoka (Official Video)\nhttps://youtu.be/$id?si=xyz",
            "Watch \"Omoka\" on YouTube https://www.youtube.com/watch?v=$id",
        ).forEach { assertEquals(id, videoIdFromLink(it), it) }
    }

    @Test fun searchesAndOtherLinksGiveNull() {
        listOf(
            "kaumbete by bien",
            "dancehallxx",
            "https://example.com/watch?v=$id",
            "https://www.youtube.com/watch?v=short",
            "https://www.youtube.com/@bien",
            "https://evil.example/youtube.com/watch?v=$id",
        ).forEach { assertNull(videoIdFromLink(it), it) }
    }

    @Test fun keyNames() {
        assertEquals("DPAD_CENTER", keyName("ok"))
        assertEquals("MEDIA_PLAY_PAUSE", keyName("Pause"))
        assertEquals("HOME", keyName("home"))
        assertEquals(3, keyCode("home"))
        assertEquals(23, keyCode("ok"))
        assertEquals(26, keyCode("KEYCODE_POWER"))
    }

    @Test fun launchLinks() {
        assertEquals("market://launch?id=com.spotify.tv.android", launchLink("com.spotify.tv.android"))
        assertEquals("vnd.youtube:J6Rg8rZ2sAo", launchLink("vnd.youtube:J6Rg8rZ2sAo"))
        assertEquals("https://www.netflix.com/title/80057281", launchLink("https://www.netflix.com/title/80057281"))
    }
}
