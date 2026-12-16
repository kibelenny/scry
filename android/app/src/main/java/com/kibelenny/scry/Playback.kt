package com.kibelenny.scry

import com.kibelenny.scry.data.PlayedVideo
import com.kibelenny.scry.share.DEFAULT_TITLE

/**
 * Plays a YouTube video on the TV and, if the TV took it, records it in "Recently played". A link
 * without a title keeps the title already recorded for that video.
 */
suspend fun ScryApp.playVideo(videoId: String, title: String): Result<Unit> =
    tv.playYouTube(videoId).onSuccess {
        val dao = database.playedVideos()
        val known = if (title == DEFAULT_TITLE) dao.find(videoId)?.title else null
        dao.upsert(PlayedVideo(videoId, known ?: title, System.currentTimeMillis()))
    }
