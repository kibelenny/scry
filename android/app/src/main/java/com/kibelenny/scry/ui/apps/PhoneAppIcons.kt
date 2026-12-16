package com.kibelenny.scry.ui.apps

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/**
 * The phone's own apps that match the TV apps, so a tile can show the real logo without scry shipping
 * anyone's trademarks: the icon comes from the app already installed on this phone. Apps with no phone
 * version (SmartTube) or not installed here fall back to a symbol. The packages are also listed in the
 * manifest's <queries>, which Android 11+ needs before it shows another app's icon.
 */
private val PHONE_PACKAGES = mapOf(
    "youtube" to listOf("com.google.android.youtube"),
    "youtube music" to listOf("com.google.android.apps.youtube.music"),
    "spotify" to listOf("com.spotify.music"),
    "netflix" to listOf("com.netflix.mediaclient"),
    "prime video" to listOf("com.amazon.avod.thirdpartyclient"),
    "plex" to listOf("com.plexapp.android"),
    "dstv" to listOf("com.dstvmobile.android", "com.dstv.now"),
    "play store" to listOf("com.android.vending"),
    "settings" to listOf("com.android.settings"),
)

private val cache = HashMap<String, ImageBitmap?>()

/** The logo for an APPS key, from the matching app on this phone, or null. Cached; call off the main thread. */
fun phoneAppIcon(context: Context, name: String, sizePx: Int): ImageBitmap? = synchronized(cache) {
    cache.getOrPut(name) {
        PHONE_PACKAGES[name].orEmpty().firstNotNullOfOrNull { pkg ->
            try {
                context.packageManager.getApplicationIcon(pkg).toBitmap(sizePx, sizePx).asImageBitmap()
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
    }
}
