package com.kibelenny.scry.ui.pair

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kibelenny.scry.ScryApp
import com.kibelenny.scry.tv.FoundTv
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PairState(
    val found: List<FoundTv> = emptyList(),
    val searching: Boolean = false,
    /** The TV being paired: the TV now shows a code. */
    val pairingWith: FoundTv? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val paired: Boolean = false,
)

class PairViewModel(private val app: ScryApp) : ViewModel() {
    private val _state = MutableStateFlow(PairState())
    val state: StateFlow<PairState> = _state.asStateFlow()
    private var discovery: Job? = null

    /** Starts looking for TVs; call once the local network permission is granted. */
    fun discover() {
        if (discovery?.isActive == true) return
        _state.update { it.copy(searching = true) }
        discovery = viewModelScope.launch {
            app.discovery.tvs()
                .catch { e -> _state.update { it.copy(searching = false, error = "Couldn't search the network: ${e.message}") } }
                .collect { tvs -> _state.update { it.copy(found = tvs) } }
        }
    }

    fun pair(tv: FoundTv) {
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            app.tv.startPairing(tv.host, tv.name)
                .onSuccess { _state.update { it.copy(busy = false, pairingWith = tv) } }
                .onFailure { e -> _state.update { it.copy(busy = false, error = e.message) } }
        }
    }

    fun submitCode(code: String) {
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            app.tv.finishPairing(code)
                .onSuccess { _state.update { it.copy(busy = false, paired = true) } }
                .onFailure { e -> _state.update { it.copy(busy = false, error = e.message) } }
        }
    }

    fun cancel() {
        app.tv.cancelPairing()
        _state.update { it.copy(pairingWith = null, error = null) }
    }

    override fun onCleared() {
        app.tv.cancelPairing()
    }
}
