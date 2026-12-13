package com.droid.ringcut.feature.editor.viewmodel

import androidx.lifecycle.ViewModel
import com.droid.ringcut.feature.editor.models.SaveOutcome
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.math.sin

/** Sample data only: actions are copied into state. */
class EditorViewModel : ViewModel() {
    private val _state = MutableStateFlow(
        EditorUiState(
            songName = "My Song.mp3",
            durationMs = 225_000,
            peaks = List(200) { 0.2f + 0.8f * abs(sin(it * 0.37f) * sin(it * 0.053f)) },
            startMs = 62_000,
            endMs = 92_000,
            name = "My Song ringtone",
        ),
    )
    val state = _state.asStateFlow()

    private val _events = Channel<EditorUiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun onAction(a: EditorUiAction) {
        when (a) {
            is EditorUiAction.StartChanged -> _state.update { it.copy(startMs = a.ms) }
            is EditorUiAction.EndChanged -> _state.update { it.copy(endMs = a.ms) }
            is EditorUiAction.NameChanged -> _state.update { it.copy(name = a.name) }
            EditorUiAction.TogglePlay -> _state.update { it.copy(isPlaying = !it.isPlaying) }
            EditorUiAction.Save -> done(SaveOutcome.Saved)
            EditorUiAction.SetAsRingtone -> _state.update { it.copy(askPermission = true) }
            EditorUiAction.NotNow -> done(SaveOutcome.NotSet)
            EditorUiAction.OpenSettings -> done(SaveOutcome.RingtoneSet)
            EditorUiAction.Back -> _events.trySend(EditorUiEvent.Leave)
            else -> Unit
        }
    }

    private fun done(outcome: SaveOutcome) {
        _state.update { it.copy(askPermission = false) }
        _events.trySend(EditorUiEvent.Done("${state.value.name}.m4a", state.value.endMs - state.value.startMs, outcome))
    }
}
