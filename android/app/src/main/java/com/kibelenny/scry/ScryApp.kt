package com.kibelenny.scry

import android.app.Application
import android.content.Context
import com.kibelenny.scry.data.AppDatabase
import com.kibelenny.scry.tv.TvConnection
import com.kibelenny.scry.tv.TvController
import com.kibelenny.scry.tv.TvDiscovery
import com.kibelenny.scry.tv.TvStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * App-wide singletons, created lazily. Screens reach them through [Context.app]; this keeps
 * dependency wiring explicit without a DI framework.
 */
class ScryApp : Application() {
    /** Lives as long as the process; for work that must outlast a screen (the TV connection). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val database by lazy { AppDatabase.create(this) }
    val prefs by lazy { getSharedPreferences("prefs", MODE_PRIVATE) }
    val tv: TvController by lazy { TvConnection(TvStore(prefs), appScope) }
    val discovery by lazy { TvDiscovery(this) }
}

val Context.app: ScryApp get() = applicationContext as ScryApp
