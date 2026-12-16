package com.kibelenny.scry.atv

import java.io.Closeable
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocket

/** What the TV reports while connected. */
data class TvState(
    val on: Boolean? = null,
    val currentApp: String? = null,
    val volume: Int? = null,
    val volumeMax: Int? = null,
    val muted: Boolean? = null,
)

/**
 * A command connection to a paired TV on port 6466. [connect] blocks until the TV is ready; a
 * background thread then answers the TV's pings (it drops clients that don't) and reports state.
 * Commands may be sent from any thread.
 *
 * @param pin the TV certificate's SHA-256 from [AtvPairing.finish]; the connection is refused if the
 *   TV presents another certificate. Null skips the check (only for tools that pair elsewhere).
 */
class AtvRemote(
    private val host: String,
    private val identity: ClientIdentity,
    private val pin: String?,
    private val port: Int = 6466,
    private val timeoutMs: Int = 10_000,
    private val onState: (TvState) -> Unit = {},
    private val onDisconnected: (Throwable?) -> Unit = {},
) : Closeable {
    @Volatile private var socket: SSLSocket? = null
    @Volatile private var closed = false
    private val sendLock = Any()
    private var features = Features.WANTED
    private var imeCounter = 0
    private var fieldCounter = 0

    @Volatile var state = TvState()
        private set

    val isConnected: Boolean get() = socket?.isClosed == false

    fun connect() {
        val s = openTls(host, port, identity, timeoutMs)
        if (pin != null) {
            val seen = s.tvCertificate.sha256()
            if (!seen.equals(pin, ignoreCase = true)) {
                s.close()
                throw UntrustedTvException(seen)
            }
        }
        // The TV pings every 5 s; 16 s of silence means the connection is gone.
        s.soTimeout = 16_000
        socket = s
        val ready = CountDownLatch(1)
        var failure: Throwable? = null
        Thread({
            try {
                while (true) handle(s, Remote.parse(s.inputStream.readFrame()), ready)
            } catch (e: Throwable) {
                // A TV that rejects the certificate closes the connection during setup.
                failure = if (ready.count > 0 && e is IOException) NotPairedException(e) else e
                ready.countDown()
                s.close()
                if (!closed) onDisconnected(e)
            }
        }, "atv-remote-reader").apply { isDaemon = true }.start()
        if (!ready.await(timeoutMs.toLong(), TimeUnit.MILLISECONDS)) {
            close()
            throw AtvException("The TV didn't finish connecting in time.")
        }
        failure?.let { close(); throw it }
    }

    private fun handle(s: SSLSocket, msg: Remote.Incoming, ready: CountDownLatch) {
        when (msg) {
            is Remote.Incoming.Configure -> {
                features = Features.WANTED and msg.features
                send(s, Remote.configure(features))
            }
            Remote.Incoming.SetActive -> send(s, Remote.setActive(features))
            is Remote.Incoming.Ping -> send(s, Remote.pingResponse(msg.value))
            is Remote.Incoming.Started -> {
                update(state.copy(on = msg.on))
                ready.countDown()
            }
            is Remote.Incoming.ImeKey -> {
                imeCounter = msg.imeCounter
                fieldCounter = msg.fieldCounter
                if (msg.app.isNotEmpty()) update(state.copy(currentApp = msg.app))
            }
            is Remote.Incoming.ImeShow -> msg.fieldCounter?.let { fieldCounter = it }
            is Remote.Incoming.ImeBatch -> {
                if (imeCounter == 0) imeCounter = msg.imeCounter
                if (fieldCounter == 0) fieldCounter = msg.fieldCounter
            }
            is Remote.Incoming.Volume -> update(state.copy(volume = msg.level, volumeMax = msg.max, muted = msg.muted))
            Remote.Incoming.Error, Remote.Incoming.Other -> Unit
        }
    }

    private fun update(new: TvState) {
        state = new
        onState(new)
    }

    private fun send(s: SSLSocket, frame: ByteArray) = synchronized(sendLock) { s.outputStream.writeFrame(frame) }

    private fun send(frame: ByteArray) {
        val s = socket?.takeIf { !it.isClosed } ?: throw AtvException("Not connected to the TV.")
        send(s, frame)
    }

    /** Presses a key by Android key code; see [KEY_CODES] and [keyCode]. */
    fun sendKey(code: Int, direction: Direction = Direction.SHORT) = send(Remote.key(code, direction))

    fun sendKey(name: String, direction: Direction = Direction.SHORT) = sendKey(keyCode(name), direction)

    /** Opens a link on the TV: an app's Play Store URL opens the app, vnd.youtube:<id> plays a video. */
    /** Opens [link] (a URL, "vnd.youtube:<id>") or an app by its package name; see [launchLink]. */
    fun launch(link: String) = send(Remote.appLink(launchLink(link)))

    /** Replaces the text in the focused text field (the TV's keyboard must be showing). */
    fun sendText(text: String) = send(Remote.imeText(imeCounter, fieldCounter, text))

    override fun close() {
        closed = true
        socket?.close()
        socket = null
    }
}
