package com.kibelenny.scry.atv

import java.net.URI

/** Friendly key names, the same as scry.py's. */
val KEY_ALIASES: Map<String, String> = mapOf(
    "up" to "DPAD_UP", "down" to "DPAD_DOWN", "left" to "DPAD_LEFT", "right" to "DPAD_RIGHT",
    "ok" to "DPAD_CENTER", "select" to "DPAD_CENTER", "enter" to "DPAD_CENTER",
    "pause" to "MEDIA_PLAY_PAUSE", "play" to "MEDIA_PLAY_PAUSE", "playpause" to "MEDIA_PLAY_PAUSE",
    "next" to "MEDIA_NEXT", "previous" to "MEDIA_PREVIOUS", "stop" to "MEDIA_STOP",
    "ff" to "MEDIA_FAST_FORWARD", "rewind" to "MEDIA_REWIND",
)

/** The key name for an alias or a raw name ("ok" -> DPAD_CENTER, "home" -> HOME). */
fun keyName(key: String): String = KEY_ALIASES[key.lowercase()] ?: key.uppercase().removePrefix("KEYCODE_")

/** The Android key code for an alias or a key name. */
fun keyCode(key: String): Int =
    KEY_CODES[keyName(key)] ?: throw IllegalArgumentException("Unknown key: $key")

/** App shortcuts: name -> package. Sending a package name as an app link opens that app. */
val APPS: Map<String, String> = linkedMapOf(
    "youtube" to "com.google.android.youtube.tv",
    "smarttube" to "org.smarttube.stable",
    "youtube music" to "com.google.android.youtube.tvmusic",
    "spotify" to "com.spotify.tv.android",
    "netflix" to "com.netflix.ninja",
    "prime video" to "com.amazon.amazonvideo.livingroom",
    "plex" to "com.plexapp.android",
    "dstv" to "com.dstvmobile.android",
    "play store" to "com.android.vending",
    "settings" to "com.android.tv.settings",
)

/**
 * What the TV's launch command expects: a link with a scheme as it is ("vnd.youtube:…", "https://…"),
 * and a bare package name as "market://launch?id=<package>", which opens the installed app (the TV
 * ignores a bare package name). Matches androidtvremote2's send_launch_app_command.
 */
fun launchLink(target: String): String =
    if (Regex("^[A-Za-z][A-Za-z0-9+.-]*:").containsMatchIn(target)) target else "market://launch?id=$target"

/** The link that plays a YouTube video in the TV's default app for YouTube links. */
fun youtubeLink(videoId: String) = "vnd.youtube:$videoId"

private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
private val YT_HOSTS = setOf(
    "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com",
    "youtube-nocookie.com", "www.youtube-nocookie.com",
)

/**
 * The video ID from a YouTube link or a bare 11-character ID; null if it's neither (a search).
 * The same rules as scry.py's video_id_from_link. Text shared from the YouTube app may carry a
 * title before the link, so the first YouTube-looking URL in the text is used.
 */
fun videoIdFromLink(input: String): String? {
    val text = input.trim()
    if (VIDEO_ID.matches(text) && !(text.all { it.isLetter() } && text.all { it.isLowerCase() })) return text
    val url = Regex("""(?:https?://)?\S*(?:youtube(?:-nocookie)?\.com|youtu\.be)\S*""", RegexOption.IGNORE_CASE)
        .find(text)?.value ?: return null
    val uri = try {
        URI(if ("://" in url) url else "https://$url")
    } catch (_: Exception) {
        return null
    }
    val host = uri.host?.lowercase() ?: return null
    val path = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
    val candidate = when (host) {
        "youtu.be", "www.youtu.be" -> path.firstOrNull()
        in YT_HOSTS -> query(uri.rawQuery)["v"]
            ?: path.takeIf { it.size >= 2 && it[0] in setOf("shorts", "embed", "live", "v") }?.get(1)
        else -> null
    }
    return candidate?.takeIf { VIDEO_ID.matches(it) }
}

private fun query(raw: String?): Map<String, String> =
    raw.orEmpty().split('&').mapNotNull { part ->
        val i = part.indexOf('=')
        if (i > 0) part.substring(0, i) to part.substring(i + 1) else null
    }.asReversed().toMap() // the first value wins, as in parse_qs
