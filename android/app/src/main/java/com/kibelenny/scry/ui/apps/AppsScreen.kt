package com.kibelenny.scry.ui.apps

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.produceState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.foundation.Image
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shop
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kibelenny.scry.app
import com.kibelenny.scry.data.PlayedVideo
import kotlinx.coroutines.delay

/** Apps grid, a field to play a YouTube link, and recently played videos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val vm = viewModel { AppsViewModel(context.app) }
    val recent by vm.recent.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.messages.collect { snackbar.showSnackbar(it) }
    }

    // Ticks once a minute so "5 min ago" stays true while the screen is open.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Apps") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            fullWidth { PlayLink(onPlay = vm::playLink) }
            fullWidth { SectionTitle("Open on the TV", Modifier.padding(top = 8.dp)) }
            items(vm.apps, key = { it.second }) { (name, pkg) ->
                AppTile(name, busy = pkg in busy, onClick = { vm.open(name, pkg) })
            }
            fullWidth {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    SectionTitle("Recently played", Modifier.weight(1f))
                    if (recent.isNotEmpty()) TextButton(onClick = vm::clearRecent) { Text("Clear") }
                }
            }
            if (recent.isEmpty()) {
                fullWidth {
                    Text(
                        "Videos you play here, or share to scry from the YouTube app, show up here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(recent, key = { it.videoId }, span = { GridItemSpan(maxLineSpan) }) { video ->
                    RecentRow(video, now, busy = video.videoId in busy, onClick = { vm.replay(video) })
                }
            }
        }
    }
}

private fun LazyGridScope.fullWidth(content: @Composable () -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = modifier)
}

/** A text field for a YouTube link; with the field empty, its button pastes and plays the clipboard. */
@Composable
private fun PlayLink(onPlay: (String) -> Boolean) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var link by rememberSaveable { mutableStateOf("") }

    fun play(text: String) {
        if (text.isBlank()) return
        if (onPlay(text)) {
            link = ""
            focus.clearFocus()
        } else {
            link = text // left in the field to fix
        }
    }

    OutlinedTextField(
        value = link,
        onValueChange = { link = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Play a YouTube link") },
        placeholder = { Text("Paste or type a link") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { play(link) }),
        trailingIcon = {
            if (link.isBlank()) {
                IconButton(onClick = { clipboardText(context)?.let(::play) }) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = "Paste and play")
                }
            } else {
                IconButton(onClick = { play(link) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play")
                }
            }
        },
    )
}

private fun clipboardText(context: Context): String? {
    val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
}

@Composable
private fun AppTile(name: String, busy: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val logoPx = with(LocalDensity.current) { 40.dp.roundToPx() }
    val logo by produceState<ImageBitmap?>(null, name) {
        value = withContext(Dispatchers.IO) { phoneAppIcon(context.applicationContext, name, logoPx) }
    }
    Card(
        onClick = onClick,
        enabled = !busy,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                when {
                    busy -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    logo != null -> Image(logo!!, contentDescription = null, modifier = Modifier.size(40.dp))
                    else -> Icon(appIcon(name), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(32.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                appLabel(name),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun appIcon(name: String): ImageVector = when (name) {
    "youtube" -> Icons.Filled.SmartDisplay
    "smarttube" -> Icons.Filled.OndemandVideo
    "youtube music" -> Icons.Filled.LibraryMusic
    "spotify" -> Icons.Filled.GraphicEq
    "netflix" -> Icons.Filled.Movie
    "prime video" -> Icons.Filled.LocalMovies
    "plex" -> Icons.Filled.VideoLibrary
    "dstv" -> Icons.Filled.LiveTv
    "play store" -> Icons.Filled.Shop
    "settings" -> Icons.Filled.Settings
    else -> Icons.Filled.Apps
}

@Composable
private fun RecentRow(video: PlayedVideo, now: Long, busy: Boolean, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(enabled = !busy, onClickLabel = "Play again", onClick = onClick),
        headlineContent = { Text(video.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(relativeTime(video.playedAt, now)) },
        leadingContent = { Icon(Icons.Filled.History, contentDescription = null) },
        trailingContent = {
            if (busy) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
            } else {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
    )
}
