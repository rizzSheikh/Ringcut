package com.droid.ringcut.feature.editor.viewmodel

sealed interface EditorUiAction {
    data class StartChanged(val ms: Long) : EditorUiAction
    data class EndChanged(val ms: Long) : EditorUiAction
    data class NameChanged(val name: String) : EditorUiAction
    data object TogglePlay : EditorUiAction
    data object Save : EditorUiAction
    data object SetAsRingtone : EditorUiAction
    data object Cancel : EditorUiAction
    data object NotNow : EditorUiAction
    data object OpenSettings : EditorUiAction
    data object TryAgain : EditorUiAction
    data object BackToTrim : EditorUiAction
    data object AllowAccess : EditorUiAction
    data object StorageRefused : EditorUiAction
    data object Back : EditorUiAction
}
