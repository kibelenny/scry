package com.kibelenny.scry.tv

import com.kibelenny.scry.atv.Direction
import com.kibelenny.scry.atv.TvState
import com.kibelenny.scry.atv.youtubeLink
import kotlinx.coroutines.flow.StateFlow

/** The command connection, as screens see it. */
sealed interface Connection {
    /** No TV paired yet. */
    data object NoTv : Connection
    data object Idle : Connection
    data object Connecting : Connection
    data class Connected(val tv: TvState) : Connection
    /** [needsPairing]: the TV no longer accepts this phone, or it isn't the TV that was paired. */
    data class Failed(val message: String, val needsPairing: Boolean = false) : Connection
}

/**
 * Everything the app does to the TV goes through here. Commands connect first if needed and run
 * off the main thread; they return a failure instead of throwing.
 */
interface TvController {
    val connection: StateFlow<Connection>
    val savedTv: StateFlow<SavedTv?>

    /** Connects in the background if a TV is paired and not connected already. */
    fun connect()

    /** Closes the connection (the app went to the background). */
    fun disconnect()

    /** A key by alias or name: "ok", "home", "pause", "DPAD_UP", "VOLUME_UP"; see atv.KEY_CODES. */
    suspend fun key(key: String, direction: Direction = Direction.SHORT): Result<Unit>

    /** Opens a link on the TV: a package name opens that app, vnd.youtube:<id> plays a video. */
    suspend fun launch(link: String): Result<Unit>

    /** Replaces the text in the TV's focused text field. */
    suspend fun text(text: String): Result<Unit>

    suspend fun playYouTube(videoId: String): Result<Unit> = launch(youtubeLink(videoId))

    /** Pairing, step 1: the TV shows a code. */
    suspend fun startPairing(host: String, name: String): Result<Unit>

    /** Pairing, step 2: checks [code], saves the TV and connects. */
    suspend fun finishPairing(code: String): Result<SavedTv>

    fun cancelPairing()

    /** Forgets the paired TV (the TV itself keeps trusting this phone until its remote service data is cleared). */
    fun forget()
}
