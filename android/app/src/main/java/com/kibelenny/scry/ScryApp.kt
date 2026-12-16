package com.kibelenny.scry

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.content.pm.PackageManager
import android.os.Build
import com.kibelenny.scry.data.AppDatabase
import com.kibelenny.scry.secure.SecretStore
import com.kibelenny.scry.youtube.CachedYouTubeSearch
import com.kibelenny.scry.youtube.YouTubeApi
import com.kibelenny.scry.youtube.YouTubeSearch
import java.security.MessageDigest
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

    /** API keys, encrypted with a Keystore key. */
    val secrets by lazy { SecretStore(prefs) }

    val youtube: YouTubeSearch by lazy {
        val key = { secrets.get(SecretStore.YOUTUBE_API_KEY) }
        val api = YouTubeApi(key, packageName, signingCertSha1())
        CachedYouTubeSearch({ api.search(it) }, database.searches(), { key() != null })
    }

    /** SHA-1 of the APK signing certificate, uppercase hex: what Google Cloud's Android app key restriction checks. */
    private fun signingCertSha1(): String? = runCatching {
        val cert = if (Build.VERSION.SDK_INT >= 28) {
            packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo!!.apkContentsSigners.first()
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES).signatures!!.first()
        }
        MessageDigest.getInstance("SHA-1").digest(cert.toByteArray()).joinToString("") { "%02X".format(it) }
    }.getOrNull()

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
