package com.kibelenny.scry.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kibelenny.scry.ScryApp
import com.kibelenny.scry.atv.videoIdFromLink
import com.kibelenny.scry.playVideo
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ShareState {
    /** The shared text has no YouTube link in it. */
    data object NotYouTube : ShareState
    data object NoTv : ShareState
    data class Playing(val tvName: String, val title: String) : ShareState
    data class Played(val tvName: String, val title: String) : ShareState
    data class Failed(val tvName: String, val title: String, val message: String) : ShareState
}

/** Plays one shared link on the paired TV; survives rotation. */
class ShareViewModel(private val app: ScryApp, text: String?, subject: String?) : ViewModel() {
    private val videoId = text?.let(::videoIdFromLink)
    private val title = sharedTitle(text, subject)

    /** YouTube's medium thumbnail for the shared video, for the card. */
    val thumbnailUrl: String? = videoId?.let { "https://i.ytimg.com/vi/$it/mqdefault.jpg" }

    private val _state = MutableStateFlow<ShareState>(ShareState.NotYouTube)
    val state: StateFlow<ShareState> = _state.asStateFlow()

    /** The play in progress. It runs in the app's scope so closing the card can't cut it off halfway. */
    var pending: Deferred<Result<Unit>>? = null
        private set

    init {
        play()
    }

    fun play() {
        val id = videoId ?: return
        val tv = app.tv.savedTv.value
        if (tv == null) {
            _state.value = ShareState.NoTv
            return
        }
        if (pending?.isActive == true) return
        _state.value = ShareState.Playing(tv.name, title)
        val job = app.appScope.async { app.playVideo(id, title) }
        pending = job
        viewModelScope.launch {
            job.await()
                .onSuccess { _state.value = ShareState.Played(tv.name, title) }
                .onFailure { e -> _state.value = ShareState.Failed(tv.name, title, e.message ?: "Something went wrong.") }
        }
    }
}
