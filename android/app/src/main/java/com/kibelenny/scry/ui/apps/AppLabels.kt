package com.kibelenny.scry.ui.apps

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SPECIAL_NAMES = mapOf(
    "youtube" to "YouTube",
    "smarttube" to "SmartTube",
    "youtube music" to "YouTube Music",
    "dstv" to "DStv",
)

/** How an APPS key is shown: "spotify" -> "Spotify", "smarttube" -> "SmartTube". */
fun appLabel(name: String): String =
    SPECIAL_NAMES[name] ?: name.split(' ').joinToString(" ") { word -> word.replaceFirstChar { it.titlecase(Locale.ROOT) } }

/** "Just now", "5 min ago", "3 h ago", "Yesterday", "4 days ago", then a date: "2 Dec". */
fun relativeTime(then: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val minutes = (now - then).coerceAtLeast(0) / 60_000
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 24 * 60 -> "${minutes / 60} h ago"
        minutes < 2 * 24 * 60 -> "Yesterday"
        minutes < 7 * 24 * 60 -> "${minutes / (24 * 60)} days ago"
        else -> {
            val date = Instant.ofEpochMilli(then).atZone(zone)
            val sameYear = date.year == Instant.ofEpochMilli(now).atZone(zone).year
            date.format(DateTimeFormatter.ofPattern(if (sameYear) "d MMM" else "d MMM yyyy", Locale.getDefault()))
        }
    }
}
