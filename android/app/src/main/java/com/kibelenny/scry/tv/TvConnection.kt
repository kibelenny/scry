package com.kibelenny.scry.tv

import android.os.Build
import com.kibelenny.scry.atv.AtvException
import com.kibelenny.scry.atv.AtvPairing
import com.kibelenny.scry.atv.AtvRemote
import com.kibelenny.scry.atv.ClientIdentity
import com.kibelenny.scry.atv.Direction
import com.kibelenny.scry.atv.NotPairedException
import com.kibelenny.scry.atv.UntrustedTvException
import com.kibelenny.scry.atv.keyCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException

/** [TvController] over [AtvRemote], with the identity in the Keystore and the TV in [TvStore]. */
/** How long the TV gets to wake before an app is launched on it. */
private const val WAKE_SETTLE_MS = 800L

class TvConnection(private val store: TvStore, private val scope: CoroutineScope) : TvController {
    private val _savedTv = MutableStateFlow(store.load())
    override val savedTv: StateFlow<SavedTv?> = _savedTv.asStateFlow()

    private val _connection = MutableStateFlow<Connection>(if (_savedTv.value == null) Connection.NoTv else Connection.Idle)
    override val connection: StateFlow<Connection> = _connection.asStateFlow()

    private val lock = Mutex()
    private var remote: AtvRemote? = null
    private var pairing: AtvPairing? = null
    private var pairingTarget: Pair<String, String>? = null
    private val identity: ClientIdentity by lazy { KeystoreIdentity.getOrCreate() }

    /** True between connect() and disconnect(): the app is on screen and wants the TV. */
    @Volatile private var wanted = false

    /** Connects, retrying with backoff. Only touched on [scope]'s thread (the main thread). */
    private var reconnecting: Job? = null

    override fun connect() {
        if (_savedTv.value == null) return
        wanted = true
        if (remote?.isConnected == true) return
        startConnecting()
    }

    /**
     * Connects now, and while the app still wants the TV, tries again after 1 s, 2 s, 4 s … up to
     * 15 s between attempts. Stops for good when the TV no longer accepts this phone.
     */
    private fun startConnecting() {
        reconnecting?.cancel()
        reconnecting = scope.launch {
            var attempt = 0
            while (wanted && _savedTv.value != null) {
                try {
                    ensureConnected()
                    return@launch
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (needsPairing(e) || !wanted) return@launch
                    val wait = reconnectDelayMs(attempt++)
                    _connection.value = Connection.Failed("${describe(e)} Trying again in ${wait / 1000} s…")
                    delay(wait)
                }
            }
        }
    }

    override fun disconnect() {
        wanted = false
        reconnecting?.cancel()
        reconnecting = null
        scope.launch {
            lock.withLock {
                closeRemote()
                if (_savedTv.value != null) _connection.value = Connection.Idle
            }
        }
    }

    private suspend fun ensureConnected(): AtvRemote = lock.withLock {
        remote?.takeIf { it.isConnected }?.let { return it }
        val tv = _savedTv.value ?: throw AtvException("No TV is paired yet.")
        _connection.value = Connection.Connecting
        withContext(Dispatchers.IO) {
            lateinit var r: AtvRemote
            r = AtvRemote(
                tv.host, identity, tv.pin,
                onState = { if (remote === r) _connection.value = Connection.Connected(it) },
                onDisconnected = { e ->
                    if (remote === r) {
                        remote = null
                        _connection.value = Connection.Failed(describe(e))
                        // The TV slept or the Wi-Fi blinked: reconnect while scry is on screen.
                        scope.launch { if (wanted && remote == null) startConnecting() }
                    }
                },
            )
            try {
                r.connect()
            } catch (e: Exception) {
                _connection.value = Connection.Failed(describe(e), needsPairing = needsPairing(e))
                throw e
            }
            remote = r
            _connection.value = Connection.Connected(r.state)
            r
        }
    }

    /** Runs [action] on a connected remote; reconnects once if the connection had dropped. */
    private suspend fun send(action: (AtvRemote) -> Unit): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) {
            try {
                action(ensureConnected())
            } catch (e: IOException) {
                lock.withLock { closeRemote() }
                action(ensureConnected())
            }
        }
    }

    override suspend fun key(key: String, direction: Direction) = send { it.sendKey(keyCode(key), direction) }

    /**
     * Wakes the TV first: an asleep TV still reports itself as on and accepts the launch, then ignores
     * it. WAKEUP, unlike POWER, never turns an awake TV off, so it is safe to send every time.
     */
    override suspend fun launch(link: String) = send {
        it.sendKey(keyCode("WAKEUP"), Direction.SHORT)
        Thread.sleep(WAKE_SETTLE_MS)
        it.launch(link)
    }

    override suspend fun text(text: String) = send { it.sendText(text) }

    override suspend fun startPairing(host: String, name: String): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) {
            cancelPairing()
            val p = AtvPairing(host.trim(), identity, "scry (${Build.MODEL})")
            pairing = p
            pairingTarget = host.trim() to name
            try {
                p.start()
            } catch (e: Exception) {
                cancelPairing()
                throw AtvException(describe(e), e)
            }
        }
    }

    override suspend fun finishPairing(code: String): Result<SavedTv> = runCatching {
        withContext(Dispatchers.IO) {
            val p = pairing ?: throw AtvException("Pairing timed out. Start again.")
            val (host, name) = pairingTarget!!
            val pin = p.finish(code)
            cancelPairing()
            val tv = SavedTv(host, name, pin)
            store.save(tv)
            lock.withLock { closeRemote() }
            _savedTv.value = tv
            _connection.value = Connection.Idle
            wanted = true // pairing happens on screen
            ensureConnected()
            tv
        }
    }

    override fun cancelPairing() {
        val p = pairing ?: return
        pairing = null
        // Closing a TLS socket sends a close message: network, so never on the main thread.
        scope.launch(Dispatchers.IO) { p.close() }
    }

    /**
     * Drops the current connection. Call with [lock] held. Closing a TLS socket sends a close
     * message to the TV, which Android forbids on the main thread, so it happens on IO.
     */
    private suspend fun closeRemote() {
        val r = remote ?: return
        remote = null
        withContext(Dispatchers.IO) { r.close() }
    }

    override fun forget() {
        wanted = false
        reconnecting?.cancel()
        reconnecting = null
        scope.launch {
            lock.withLock { closeRemote() }
            store.clear()
            _savedTv.value = null
            _connection.value = Connection.NoTv
        }
    }

    companion object {
        fun needsPairing(e: Throwable): Boolean = e is NotPairedException || e is UntrustedTvException

        fun describe(e: Throwable?): String = when (e) {
            null -> "Disconnected."
            is AtvException -> e.message ?: "Something went wrong."
            is ConnectException, is NoRouteToHostException, is SocketTimeoutException ->
                "Can't reach the TV. Is it on, and is this phone on the same Wi-Fi?"
            is IOException -> "Lost the connection to the TV."
            else -> e.message ?: e.javaClass.simpleName
        }
    }
}
