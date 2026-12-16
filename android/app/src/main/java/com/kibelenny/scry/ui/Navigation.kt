package com.kibelenny.scry.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kibelenny.scry.app
import com.kibelenny.scry.ui.apps.AppsScreen
import com.kibelenny.scry.ui.pair.PairScreen
import com.kibelenny.scry.ui.remote.RemoteScreen
import com.kibelenny.scry.ui.search.SearchScreen
import com.kibelenny.scry.ui.settings.SettingsScreen
import kotlinx.serialization.Serializable

// Type-safe routes: each destination is a @Serializable object or data class.
@Serializable object PairRoute

@Serializable object RemoteRoute

@Serializable object AppsRoute

@Serializable object SearchRoute

@Serializable object SettingsRoute

@Composable
fun AppNavHost() {
    val nav = rememberNavController()
    // Decided once, at launch: later pairing changes navigate explicitly.
    val app = LocalContext.current.app
    val start: Any = remember { if (app.tv.savedTv.value == null) PairRoute else RemoteRoute }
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
                onOpenSearch = { nav.navigate(SearchRoute) },
                onOpenSettings = { nav.navigate(SettingsRoute) },
            )
        }
        composable<AppsRoute> {
            AppsScreen(onBack = { nav.popBackStack() })
        }
        composable<SearchRoute> {
            SearchScreen(onBack = { nav.popBackStack() }, onOpenSettings = { nav.navigate(SettingsRoute) })
        }
        composable<SettingsRoute> {
            SettingsScreen(
                onBack = { nav.popBackStack() },
                onPairAgain = { nav.navigate(PairRoute) { popUpTo(nav.graph.id) { inclusive = true } } },
            )
        }
    }
}
