package com.kibelenny.scry.ui.search

import com.kibelenny.scry.ui.common.PillField
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.Tv
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kibelenny.scry.app
import com.kibelenny.scry.ui.common.RemoteImage
import com.kibelenny.scry.youtube.Video

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(onBack: () -> Unit, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val vm = viewModel { SearchViewModel(context.app) }
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var query by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    val tvName = context.app.tv.savedTv.collectAsStateWithLifecycle().value?.name

    // The key may have just been added in Settings.
    LifecycleResumeEffect(Unit) { vm.refresh(); onPauseOrDispose { } }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(state.hasKey) { if (state.hasKey && state.searchedFor == null) runCatching { focus.requestFocus() } }

    fun submit(q: String) {
        query = q
        keyboard?.hide()
        vm.search(q)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search YouTube") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PillField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search YouTube",
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, "Clear") }
                },
                enabled = state.hasKey,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit(query) }),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus).testTag("query"),
            )
            tvName?.let {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Tv, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Plays on $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            when {
                !state.hasKey -> NoKey(onOpenSettings)
                state.searching -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                state.error != null -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("error"))
                    TextButton(onClick = { submit(query) }) { Text("Try again") }
                }
                state.searchedFor == null || query.isEmpty() -> Recent(state.recent, onPick = ::submit, onFill = { query = it }, onClear = vm::clearHistory)
                state.results.isEmpty() -> Text("Nothing found for “${state.searchedFor}”.", Modifier.padding(16.dp))
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(state.results, key = { it.id }) { video ->
                        Result(video, playing = state.playingId == video.id, enabled = state.playingId == null) { vm.play(video) }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoKey(onOpenSettings: () -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Searching needs a YouTube API key.", style = MaterialTheme.typography.titleMedium)
        Text(
            "Add it once in Settings. Until then, share a video from the YouTube app to scry, or paste a link on the " +
                "Apps screen: those don't need a key.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onOpenSettings) { Text("Open Settings") }
    }
}

@Composable
private fun Recent(recent: List<String>, onPick: (String) -> Unit, onFill: (String) -> Unit, onClear: () -> Unit) {
    val note = "Searches you repeat are remembered for 3 days, so they don't use your daily quota."
    if (recent.isEmpty()) {
        Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp))
        return
    }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Recent searches", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f))
        TextButton(onClick = onClear) { Text("Clear") }
    }
    LazyColumn {
        items(recent) { q ->
            Row(
                Modifier.fillMaxWidth().clickable { onPick(q) }.padding(start = 20.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(16.dp))
                Text(q, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { onFill(q) }) {
                    Icon(Icons.Filled.NorthWest, "Edit “$q”", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp))
        }
    }
}

@Composable
private fun Result(video: Video, playing: Boolean, enabled: Boolean, onPlay: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onPlay).padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("result"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(144.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp))) {
            RemoteImage(video.thumbnailUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
            if (video.duration.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.75f),
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 1f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                ) {
                    Text(video.duration, style = MaterialTheme.typography.labelSmall, color = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                }
            }
            if (playing) {
                Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)))
                CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp), strokeWidth = 3.dp)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(video.title, style = MaterialTheme.typography.titleSmall, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            if (playing) {
                Text("Sending to TV…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            } else {
                Text(video.channel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
