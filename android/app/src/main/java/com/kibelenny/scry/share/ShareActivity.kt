package com.kibelenny.scry.share

import com.kibelenny.scry.ui.common.RemoteImage
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
/** A played card closes itself after this long; Done closes it sooner. */
private const val AUTO_CLOSE_MS = 4_000L

/** The scrim over the app that shared the link. */
private const val SCRIM_ALPHA = 0.55f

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
                        delay(AUTO_CLOSE_MS)
                        finish()
                    }
                }
                ShareSheet(
                    state = state,
                    thumbnailUrl = vm.thumbnailUrl,
                    onDone = ::finish,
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
    thumbnailUrl: String?,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onOpenScry: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = SCRIM_ALPHA))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                // Taps on the card itself don't dismiss it.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (state) {
                    ShareState.NotYouTube -> {
                        Heading(Icons.Filled.LinkOff, "That's not a YouTube link", MaterialTheme.colorScheme.onSurfaceVariant)
                        Body("scry can play links to YouTube videos. Share a video from the YouTube app or a browser.")
                        Actions { TextButton(onClick = onDismiss) { Text("Close") } }
                    }
                    ShareState.NoTv -> {
                        Heading(Icons.Filled.Tv, "No TV paired yet", MaterialTheme.colorScheme.onSurfaceVariant)
                        Body("Open scry and pair it with your TV, then share the link again.")
                        Actions {
                            TextButton(onClick = onDismiss) { Text("Close") }
                            Button(onClick = onOpenScry) { Text("Open scry") }
                        }
                    }
                    is ShareState.Playing -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                            }
                            Spacer(Modifier.size(12.dp))
                            Text("Sending to ${state.tvName}…", style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp))
                        }
                        Video(state.title, thumbnailUrl)
                    }
                    is ShareState.Played -> {
                        Heading(Icons.Filled.Check, "Playing on ${state.tvName}", MaterialTheme.colorScheme.onPrimaryContainer)
                        Video(state.title, thumbnailUrl)
                        Actions {
                            OutlinedButton(onClick = onOpenScry) { Text("Open remote") }
                            TextButton(onClick = onDone) { Text("Done") }
                        }
                    }
                    is ShareState.Failed -> {
                        Heading(Icons.Filled.ErrorOutline, "Couldn't play on ${state.tvName}", MaterialTheme.colorScheme.error)
                        Video(state.title, thumbnailUrl)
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

/** The state icon on a round tint badge, then the heading. */
@Composable
private fun Heading(icon: ImageVector, text: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.size(12.dp))
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp))
    }
}

@Composable
private fun Video(title: String, thumbnailUrl: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        thumbnailUrl?.let {
            RemoteImage(it, contentDescription = null, modifier = Modifier.width(96.dp).aspectRatio(16f / 9f).clip(MaterialTheme.shapes.small))
        }
    }
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Actions(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) { content() }
}
