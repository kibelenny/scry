package com.kibelenny.scry.ui.apps

import com.kibelenny.scry.atv.APPS
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppLabelsTest {
    @Test
    fun labels() {
        assertEquals("YouTube", appLabel("youtube"))
        assertEquals("SmartTube", appLabel("smarttube"))
        assertEquals("YouTube Music", appLabel("youtube music"))
        assertEquals("Prime Video", appLabel("prime video"))
        assertEquals("Spotify", appLabel("spotify"))
        assertEquals("DStv", appLabel("dstv"))
        APPS.keys.forEach { assertTrue(appLabel(it).first().isUpperCase(), it) }
    }

    @Test
    fun relativeTimes() {
        val utc = ZoneOffset.UTC
        val now = LocalDateTime.of(2026, 12, 16, 12, 0).toInstant(utc).toEpochMilli()
        val min = 60_000L
        val hour = 60 * min
        val day = 24 * hour
        assertEquals("Just now", relativeTime(now - 30_000, now, utc))
        assertEquals("Just now", relativeTime(now + 5_000, now, utc)) // clock skew
        assertEquals("5 min ago", relativeTime(now - 5 * min, now, utc))
        assertEquals("3 h ago", relativeTime(now - 3 * hour, now, utc))
        assertEquals("Yesterday", relativeTime(now - 30 * hour, now, utc))
        assertEquals("4 days ago", relativeTime(now - 4 * day, now, utc))
        val old = Locale.getDefault()
        Locale.setDefault(Locale.UK)
        try {
            assertEquals("2 Dec", relativeTime(now - 14 * day, now, utc))
            assertEquals("16 Nov 2025", relativeTime(now - 395 * day, now, utc))
        } finally {
            Locale.setDefault(old)
        }
    }
}
