package com.kibelenny.scry.ui.remote

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kibelenny.scry.ScryApp
import com.kibelenny.scry.atv.Direction
import com.kibelenny.scry.tv.Connection
import com.kibelenny.scry.tv.SavedTv
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

/**
 * Sends the remote's keys in the order they were pressed, one at a time, so a held key's
 * START_LONG always reaches the TV before its END_LONG. Failures go to [errors].
 */
class RemoteViewModel(private val app: ScryApp) : ViewModel() {
    private val tv get() = app.tv
    val connection: StateFlow<Connection> = app.tv.connection
    val savedTv: StateFlow<SavedTv?> = app.tv.savedTv

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_LATEST)
    /** Short messages for a snackbar; the screen shows one at a time and drops the rest. */
    val errors: SharedFlow<String> = _errors

    private val queue = Channel<suspend () -> Result<Unit>>(Channel.UNLIMITED)
    private val pending = AtomicInteger(0)
    private var typing: Job? = null

    init {
        viewModelScope.launch {
            for (command in queue) {
                val result = command()
                pending.decrementAndGet()
                result.onFailure { e ->
                    // The TV is unreachable: drop what's queued instead of failing every key in turn.
                    while (true) {
                        queue.tryReceive().getOrNull() ?: break
                        pending.decrementAndGet()
                    }
                    _errors.tryEmit(e.message ?: "Couldn't reach the TV.")
                }
            }
        }
    }

    private fun enqueue(command: suspend () -> Result<Unit>) {
        pending.incrementAndGet()
        queue.trySend(command)
    }

    fun key(name: String, direction: Direction = Direction.SHORT) = enqueue { tv.key(name, direction) }

    /** A repeat while a key is held; skipped if the TV is still catching up, so holds never pile up. */
    fun repeat(name: String) {
        if (pending.get() < 2) key(name)
    }

    fun connect() = app.tv.connect()

    fun forget() = app.tv.forget()

    /** Typing: sends the whole text shortly after the last change; it replaces the TV field's text. */
    fun typed(text: String) {
        typing?.cancel()
        typing = viewModelScope.launch {
            delay(TYPING_DEBOUNCE_MS)
            enqueue { tv.text(text) }
        }
    }

    /** Sends [text] now (if any typing is still waiting), then Enter, which submits a search. */
    fun submit(text: String) {
        flush(text)
        key("KEYCODE_ENTER") // "enter" alone is an alias for OK
    }

    /** Deletes the character before the TV's cursor. */
    fun backspace(text: String) {
        flush(text)
        key("DEL")
    }

    private fun flush(text: String) {
        if (typing?.isActive == true) {
            typing?.cancel()
            enqueue { tv.text(text) }
        }
    }

    companion object {
        const val TYPING_DEBOUNCE_MS = 300L
    }
}
