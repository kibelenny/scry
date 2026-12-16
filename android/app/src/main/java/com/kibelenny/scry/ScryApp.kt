package com.kibelenny.scry

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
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

    /** Set while the remote screen is showing: the phone's volume keys then go to the TV. */
    @Volatile var volumeKeysToTv = false

    /**
     * How many of scry's activities are started (visible). MainActivity and ShareActivity both use
     * the TV connection; whichever stops last closes it.
     */
    var startedActivities = 0
        private set

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) { startedActivities++ }
            override fun onActivityStopped(activity: Activity) { startedActivities-- }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}

val Context.app: ScryApp get() = applicationContext as ScryApp
