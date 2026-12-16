package com.kibelenny.scry.tv

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.net.Inet4Address
import java.util.concurrent.Executors

/** A TV that advertises the Android TV Remote service on this network. */
data class FoundTv(val name: String, val host: String)

/**
 * Finds TVs by mDNS (`_androidtvremote2._tcp`, the service behind Google's phone remote). Emits
 * the full list each time it changes. Needs the local network permission on Android 17+.
 */
class TvDiscovery(context: Context) {
    private val nsd = context.getSystemService(NsdManager::class.java)

    fun tvs(): Flow<List<FoundTv>> = callbackFlow {
        val found = LinkedHashMap<String, FoundTv>()
        val executor = Executors.newSingleThreadExecutor()
        // Callbacks arrive on the NSD thread and on [executor]; every access to [found] is synchronized.
        fun publish() = trySend(synchronized(found) { found.values.sortedBy { it.name.lowercase() } })

        val listener = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(info: NsdServiceInfo) = resolve(info) { host ->
                synchronized(found) { found[info.serviceName] = FoundTv(info.serviceName, host) }
                publish()
            }
            override fun onServiceLost(info: NsdServiceInfo) {
                if (synchronized(found) { found.remove(info.serviceName) } != null) publish()
            }
            override fun onStartDiscoveryFailed(type: String?, code: Int) { close(IllegalStateException("Discovery failed ($code)")) }
            override fun onStopDiscoveryFailed(type: String?, code: Int) = Unit
            override fun onDiscoveryStarted(type: String?) { publish() }
            override fun onDiscoveryStopped(type: String?) = Unit

            private fun resolve(info: NsdServiceInfo, onHost: (String) -> Unit) {
                if (Build.VERSION.SDK_INT >= 34) {
                    nsd.registerServiceInfoCallback(info, executor, object : NsdManager.ServiceInfoCallback {
                        override fun onServiceUpdated(s: NsdServiceInfo) {
                            val ip = s.hostAddresses.firstOrNull { it is Inet4Address } ?: s.hostAddresses.firstOrNull()
                            ip?.hostAddress?.let(onHost)
                            runCatching { nsd.unregisterServiceInfoCallback(this) }
                        }
                        override fun onServiceInfoCallbackRegistrationFailed(code: Int) = Unit
                        override fun onServiceLost() = Unit
                        override fun onServiceInfoCallbackUnregistered() = Unit
                    })
                } else {
                    @Suppress("DEPRECATION")
                    nsd.resolveService(info, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(s: NsdServiceInfo?, code: Int) = Unit
                        override fun onServiceResolved(s: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            s.host?.hostAddress?.let(onHost)
                        }
                    })
                }
            }
        }
        nsd.discoverServices("_androidtvremote2._tcp", NsdManager.PROTOCOL_DNS_SD, listener)
        awaitClose {
            runCatching { nsd.stopServiceDiscovery(listener) }
            executor.shutdown()
        }
    }
}
