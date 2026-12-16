package com.kibelenny.scry.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kibelenny.scry.app
import com.kibelenny.scry.ui.apps.AppsScreen
import com.kibelenny.scry.ui.pair.PairScreen
import com.kibelenny.scry.ui.remote.RemoteScreen
import kotlinx.serialization.Serializable

// Type-safe routes: each destination is a @Serializable object or data class.
@Serializable object PairRoute

@Serializable object RemoteRoute

@Serializable object AppsRoute

@Composable
fun AppNavHost() {
    val nav = rememberNavController()
    val start: Any = if (LocalContext.current.app.tv.savedTv.value == null) PairRoute else RemoteRoute
    NavHost(navController = nav, startDestination = start) {
        composable<PairRoute> {
            PairScreen(onPaired = {
                nav.navigate(RemoteRoute) { popUpTo(PairRoute) { inclusive = true } }
            })
        }
        composable<RemoteRoute> {
            RemoteScreen(
                onPairAgain = { nav.navigate(PairRoute) { popUpTo(RemoteRoute) { inclusive = true } } },
                onOpenApps = { nav.navigate(AppsRoute) },
            )
        }
        composable<AppsRoute> {
            AppsScreen(onBack = { nav.popBackStack() })
        }
    }
}
