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
import kotlinx.coroutines.Dispatchers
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

    override fun connect() {
        if (_savedTv.value == null || remote?.isConnected == true) return
        scope.launch { runCatching { ensureConnected() } }
    }

    override fun disconnect() {
        scope.launch {
            lock.withLock {
                remote?.close()
                remote = null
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
                    }
                },
            )
            try {
                r.connect()
            } catch (e: Exception) {
                _connection.value = Connection.Failed(describe(e), needsPairing = e is NotPairedException || e is UntrustedTvException)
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
                lock.withLock { remote?.close(); remote = null }
                action(ensureConnected())
            }
        }
    }

    override suspend fun key(key: String, direction: Direction) = send { it.sendKey(keyCode(key), direction) }

    override suspend fun launch(link: String) = send { it.launch(link) }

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
            lock.withLock { remote?.close(); remote = null }
            _savedTv.value = tv
            _connection.value = Connection.Idle
            ensureConnected()
            tv
        }
    }

    override fun cancelPairing() {
        pairing?.close()
        pairing = null
    }

    override fun forget() {
        scope.launch {
            lock.withLock { remote?.close(); remote = null }
            store.clear()
            _savedTv.value = null
            _connection.value = Connection.NoTv
        }
    }

    companion object {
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
