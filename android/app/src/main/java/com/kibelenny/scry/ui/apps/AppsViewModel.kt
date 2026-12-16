package com.kibelenny.scry.ui.apps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kibelenny.scry.ScryApp
import com.kibelenny.scry.atv.APPS
import com.kibelenny.scry.atv.videoIdFromLink
import com.kibelenny.scry.data.PlayedVideo
import com.kibelenny.scry.playVideo
import com.kibelenny.scry.share.sharedTitle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AppsViewModel(private val app: ScryApp) : ViewModel() {
    /** The APPS shortcuts, in their order: name -> package. */
    val apps: List<Pair<String, String>> = APPS.toList()

    val recent: StateFlow<List<PlayedVideo>> = app.database.playedVideos().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The app package or video ID being sent, to show progress on that tile or row. */
    private val _busy = MutableStateFlow<Set<String>>(emptySet())
    val busy: StateFlow<Set<String>> = _busy.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    /** One-off messages for the snackbar. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    fun open(name: String, pkg: String) = sendOnce(pkg) {
        app.tv.launch(pkg).onFailure { e -> _messages.send("Couldn't open ${appLabel(name)}: ${e.message}") }
    }

    fun replay(video: PlayedVideo) = sendOnce(video.videoId) {
        app.playVideo(video.videoId, video.title).onFailure { e -> _messages.send("Couldn't play it: ${e.message}") }
    }

    /** Plays a pasted or typed link. Returns false, and says why, if it isn't a YouTube link. */
    fun playLink(text: String): Boolean {
        val id = videoIdFromLink(text)
        if (id == null) {
            _messages.trySend("That isn't a YouTube link.")
            return false
        }
        sendOnce(id) {
            app.playVideo(id, sharedTitle(text, null))
                .onSuccess { _messages.send("Playing on ${app.tv.savedTv.value?.name ?: "the TV"}") }
                .onFailure { e -> _messages.send("Couldn't play it: ${e.message}") }
        }
        return true
    }

    fun clearRecent() {
        viewModelScope.launch { app.database.playedVideos().clear() }
    }

    private fun sendOnce(key: String, block: suspend () -> Unit) {
        if (key in _busy.value) return
        _busy.update { it + key }
        viewModelScope.launch {
            try {
                block()
            } finally {
                _busy.update { it - key }
            }
        }
    }
}
