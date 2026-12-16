package com.kibelenny.scry.share

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kibelenny.scry.MainActivity
import com.kibelenny.scry.app
import com.kibelenny.scry.ui.theme.ScryTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The share-sheet target: a YouTube link shared from any app plays on the paired TV. Shown as a
 * card over the app the link came from, not as a full scry launch.
 */
class ShareActivity : ComponentActivity() {
    private val vm: ShareViewModel by viewModels {
        viewModelFactory {
            initializer {
                ShareViewModel(
                    app,
                    intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
                    intent.getStringExtra(Intent.EXTRA_SUBJECT),
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScryTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                LaunchedEffect(state) {
                    if (state is ShareState.Played) {
                        delay(1500)
                        finish()
                    }
                }
                ShareSheet(
                    state = state,
                    onDismiss = { if (state !is ShareState.Playing) finish() },
                    onRetry = vm::play,
                    onOpenScry = ::openScry,
                )
            }
        }
    }

    /**
     * The connection is closed when no scry activity is left on screen, after any play in
     * progress has gone through. If the user opened scry from here, MainActivity has started
     * already and keeps it.
     */
    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        val pending = vm.pending
        app.appScope.launch {
            pending?.join()
            if (app.startedActivities == 0) app.tv.disconnect()
        }
    }

    private fun openScry() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}

@Composable
private fun ShareSheet(
    state: ShareState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onOpenScry: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.32f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        ElevatedCard(
            Modifier
                .navigationBarsPadding()
                .padding(16.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                // Taps on the card itself don't dismiss it.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (state) {
                    ShareState.NotYouTube -> {
                        Heading(Icons.Filled.LinkOff, "That's not a YouTube link")
                        Body("scry can play links to YouTube videos. Share a video from the YouTube app or a browser.")
                        Actions { TextButton(onClick = onDismiss) { Text("Close") } }
                    }
                    ShareState.NoTv -> {
                        Heading(Icons.Filled.Tv, "No TV paired yet")
                        Body("Open scry and pair it with your TV, then share the link again.")
                        Actions {
                            TextButton(onClick = onDismiss) { Text("Close") }
                            Button(onClick = onOpenScry) { Text("Open scry") }
                        }
                    }
                    is ShareState.Playing -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                            Spacer(Modifier.size(12.dp))
                            Text("Playing on ${state.tvName}", style = MaterialTheme.typography.titleMedium)
                        }
                        VideoTitle(state.title)
                    }
                    is ShareState.Played -> {
                        Heading(Icons.Filled.CheckCircle, "Playing on ${state.tvName}", MaterialTheme.colorScheme.primary)
                        VideoTitle(state.title)
                    }
                    is ShareState.Failed -> {
                        Heading(Icons.Filled.ErrorOutline, "Couldn't play on ${state.tvName}", MaterialTheme.colorScheme.error)
                        VideoTitle(state.title)
                        Body(state.message)
                        Actions {
                            TextButton(onClick = onOpenScry) { Text("Open scry") }
                            Button(onClick = onRetry) { Text("Retry") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(icon: ImageVector, text: String, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.size(12.dp))
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun VideoTitle(title: String) {
    Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Actions(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) { content() }
}
