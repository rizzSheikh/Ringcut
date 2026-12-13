package com.droid.ringcut.feature.editor.viewmodel

import com.droid.ringcut.feature.editor.models.OpenError
import com.droid.ringcut.feature.editor.models.SaveOutcome

sealed interface EditorUiEvent {
    data class Done(val fileName: String, val durationMs: Long, val outcome: SaveOutcome) : EditorUiEvent
    data class OpenFailed(val error: OpenError) : EditorUiEvent
    data object OpenSettings : EditorUiEvent
    data object Leave : EditorUiEvent
    data object PreviewFailed : EditorUiEvent
}
