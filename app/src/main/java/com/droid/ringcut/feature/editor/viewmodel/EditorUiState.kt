package com.droid.ringcut.feature.editor.viewmodel

enum class EditorError { SaveFailed, StorageDenied }

data class EditorUiState(
    val songName: String = "",
    val durationMs: Long = 0,
    val peaks: List<Float> = emptyList(),
    val startMs: Long = 0,
    val endMs: Long = 0,
    val name: String = "",
    val isPlaying: Boolean = false,
    val playheadMs: Long? = null,
    val loadingPercent: Int? = null,
    val savingPercent: Int? = null,
    val askPermission: Boolean = false,
    val error: EditorError? = null,
)
