package com.kibelenny.scry.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kibelenny.scry.ScryApp
import com.kibelenny.scry.atv.videoIdFromLink
import com.kibelenny.scry.playVideo
import com.kibelenny.scry.share.DEFAULT_TITLE
import com.kibelenny.scry.youtube.SearchException
import com.kibelenny.scry.youtube.Video
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchState(
    val hasKey: Boolean = true,
    val searching: Boolean = false,
    /** The query the results are for; null before the first search. */
    val searchedFor: String? = null,
    val results: List<Video> = emptyList(),
    val recent: List<String> = emptyList(),
    val error: String? = null,
    val errorKind: SearchException.Kind? = null,
    /** The video being sent to the TV. */
    val playingId: String? = null,
)

class SearchViewModel(private val app: ScryApp) : ViewModel() {
    private val _state = MutableStateFlow(SearchState())
    val state: StateFlow<SearchState> = _state.asStateFlow()

    /** One-off messages for a snackbar ("Playing on …", or why it failed). */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    private var searchJob: Job? = null

    init {
        refresh()
    }

    /** Re-reads whether a key is set (it may have been added in Settings) and the recent searches. */
    fun refresh() = viewModelScope.launch {
        val recent = app.youtube.recentQueries()
        _state.update { it.copy(hasKey = app.youtube.hasKey, recent = recent) }
    }

    fun search(query: String) {
        if (query.isBlank()) return
        // A pasted link plays straight away: no search, no quota.
        videoIdFromLink(query)?.let { id ->
            play(Video(id, DEFAULT_TITLE, "", ""))
            return
        }
        searchJob?.cancel()
        _state.update { it.copy(searching = true, error = null, errorKind = null) }
        searchJob = viewModelScope.launch {
            app.youtube.search(query)
                .onSuccess { videos ->
                    _state.update { it.copy(searching = false, searchedFor = query.trim(), results = videos) }
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(searching = false, error = e.message ?: "Search failed.", errorKind = (e as? SearchException)?.kind)
                    }
                }
            refresh()
        }
    }

    fun play(video: Video) {
        if (_state.value.playingId != null) return
        _state.update { it.copy(playingId = video.id) }
        viewModelScope.launch {
            val tvName = app.tv.savedTv.value?.name ?: "the TV"
            // Runs in the app scope, so leaving the screen can't cut a play off halfway.
            val result = app.appScope.async { app.playVideo(video.id, video.title) }.await()
            _state.update { it.copy(playingId = null) }
            _messages.emit(
                result.fold(
                    onSuccess = { "Playing on $tvName" },
                    onFailure = { e -> e.message ?: "Couldn't play on $tvName." },
                ),
            )
        }
    }

    fun clearHistory() = viewModelScope.launch {
        app.youtube.clearHistory()
        refresh()
    }
}
