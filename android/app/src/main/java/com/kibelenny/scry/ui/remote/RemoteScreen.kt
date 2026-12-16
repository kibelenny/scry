package com.kibelenny.scry.ui.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kibelenny.scry.app
import com.kibelenny.scry.tv.Connection
import kotlinx.coroutines.launch

/** Phase 1 placeholder: connection status and a few keys. The full remote replaces the body. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteScreen(onPairAgain: () -> Unit, onOpenApps: () -> Unit) {
    val tv = LocalContext.current.app.tv
    val saved by tv.savedTv.collectAsStateWithLifecycle()
    val connection by tv.connection.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var menu by remember { mutableStateOf(false) }

    fun press(key: String) = scope.launch {
        tv.key(key).onFailure { snackbar.showSnackbar(it.message ?: "Couldn't send $key") }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(saved?.name ?: "scry") },
                actions = {
                    IconButton(onClick = onOpenApps) { Icon(Icons.Filled.Apps, "Apps") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Pair another TV") }, onClick = {
                            menu = false; tv.forget(); onPairAgain()
                        })
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            StatusChip(connection, onRetry = tv::connect, onPairAgain = { tv.forget(); onPairAgain() })
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KeyButton("Back", Icons.AutoMirrored.Filled.ArrowBack) { press("BACK") }
                KeyButton("Home", Icons.Filled.Home) { press("HOME") }
                KeyButton("Play/Pause", Icons.Filled.PlayArrow) { press("pause") }
            }
        }
    }
}

@Composable
private fun StatusChip(connection: Connection, onRetry: () -> Unit, onPairAgain: () -> Unit) {
    val label = when (connection) {
        Connection.NoTv -> "No TV paired"
        Connection.Idle -> "Not connected"
        Connection.Connecting -> "Connecting…"
        is Connection.Connected -> when (connection.tv.on) {
            false -> "Connected · TV is off"
            else -> "Connected" + (connection.tv.currentApp?.let { " · $it" } ?: "")
        }
        is Connection.Failed -> connection.message
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AssistChip(onClick = onRetry, label = { Text(label) }, modifier = Modifier.testTag("status"))
        if (connection is Connection.Failed) {
            if (connection.needsPairing) TextButton(onClick = onPairAgain) { Text("Pair again") }
            else TextButton(onClick = onRetry) { Text("Retry") }
        }
    }
}

@Composable
private fun KeyButton(label: String, icon: ImageVector, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = Modifier.testTag("key-$label")) {
        Icon(icon, contentDescription = null)
        Text(" $label", style = MaterialTheme.typography.labelLarge)
    }
}
