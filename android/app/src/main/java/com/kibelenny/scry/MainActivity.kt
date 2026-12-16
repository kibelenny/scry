package com.kibelenny.scry

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kibelenny.scry.ui.AppNavHost
import com.kibelenny.scry.ui.theme.ScryTheme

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

    // The TV connection is held only while scry is on screen.
    override fun onStart() {
        super.onStart()
        app.tv.connect()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) app.tv.disconnect()
    }
}
