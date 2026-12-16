package com.kibelenny.scry.tv

import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * The paired TV. [pin] is the SHA-256 of the TV's certificate, seen when pairing: later
 * connections are refused if the TV presents another one. None of this is secret.
 */
data class SavedTv(val host: String, val name: String, val pin: String)

class TvStore(private val prefs: SharedPreferences) {
    fun load(): SavedTv? {
        val host = prefs.getString("tv_host", null) ?: return null
        val pin = prefs.getString("tv_pin", null) ?: return null
        return SavedTv(host, prefs.getString("tv_name", null) ?: host, pin)
    }

    fun save(tv: SavedTv) = prefs.edit {
        putString("tv_host", tv.host)
        putString("tv_name", tv.name)
        putString("tv_pin", tv.pin)
    }

    /** The TV moved to another IP address (found again by name); its certificate is unchanged. */
    fun updateHost(host: String) = prefs.edit { putString("tv_host", host) }

    fun clear() = prefs.edit { remove("tv_host"); remove("tv_name"); remove("tv_pin") }
}
