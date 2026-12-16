package com.kibelenny.scry

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kibelenny.scry.ui.AppNavHost
import com.kibelenny.scry.ui.theme.ScryTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScryTheme {
                AppNavHost()
            }
        }
    }

    // The TV connection is held only while scry is on screen. The share sheet may hold it too, so
    // it's closed only when no scry activity is started (the counter is updated in super.onStop()).
    override fun onStart() {
        super.onStart()
        app.tv.connect()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && app.startedActivities == 0) app.tv.disconnect()
    }

    /**
     * On the remote screen, the phone's volume keys change the TV's volume instead of the phone's.
     * Both the press and the release are consumed, so the phone's volume panel doesn't appear;
     * holding the key repeats, like on a real remote.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val tvKey = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> "VOLUME_UP"
            KeyEvent.KEYCODE_VOLUME_DOWN -> "VOLUME_DOWN"
            else -> null
        }
        if (tvKey == null || !app.volumeKeysToTv) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) app.appScope.launch { app.tv.key(tvKey) }
        return true
    }
}
