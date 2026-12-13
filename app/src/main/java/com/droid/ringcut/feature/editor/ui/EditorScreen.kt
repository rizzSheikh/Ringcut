package com.droid.ringcut.feature.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.droid.ringcut.R
import com.droid.ringcut.core.designsystem.components.AppScaffold
import com.droid.ringcut.core.designsystem.components.PrimaryButton
import com.droid.ringcut.core.designsystem.components.SecondaryButton
import com.droid.ringcut.core.designsystem.components.StatusMessage
import com.droid.ringcut.core.designsystem.theme.RingCutTheme
import com.droid.ringcut.feature.editor.ui.components.PermissionDialog
import com.droid.ringcut.feature.editor.ui.components.SaveButtons
import com.droid.ringcut.feature.editor.ui.components.TrimContent
import com.droid.ringcut.feature.editor.ui.components.WorkProgress
import com.droid.ringcut.feature.editor.viewmodel.EditorError
import com.droid.ringcut.feature.editor.viewmodel.EditorUiAction
import com.droid.ringcut.feature.editor.viewmodel.EditorUiState

@Composable
fun EditorScreen(state: EditorUiState, onAction: (EditorUiAction) -> Unit, modifier: Modifier = Modifier) {
    val percent = state.loadingPercent ?: state.savingPercent
    val trimming = percent == null && state.error == null && state.durationMs > 0
    AppScaffold(
        title = stringResource(R.string.trim_song),
        modifier = modifier,
        onBack = { onAction(EditorUiAction.Back) },
        verticalArrangement = if (trimming) Arrangement.Top else Arrangement.Center,
        bottomBar = {
            if (trimming) {
                SaveButtons(
                    onSetAsRingtone = { onAction(EditorUiAction.SetAsRingtone) },
                    onSave = { onAction(EditorUiAction.Save) },
                )
            } else if (percent == null && state.error != null) {
                val storage = state.error == EditorError.StorageDenied
                PrimaryButton(
                    text = stringResource(if (storage) R.string.allow_access else R.string.try_again),
                    onClick = { onAction(if (storage) EditorUiAction.AllowAccess else EditorUiAction.TryAgain) },
                )
                SecondaryButton(
                    text = stringResource(R.string.back_to_trim),
                    onClick = { onAction(EditorUiAction.BackToTrim) },
                )
            }
        },
    ) {
        when {
            percent != null -> WorkProgress(
                label = stringResource(if (state.loadingPercent != null) R.string.reading_song else R.string.saving_ringtone),
                percent = percent,
                onCancel = { onAction(EditorUiAction.Cancel) },
            )
            state.error != null -> {
                val storage = state.error == EditorError.StorageDenied
                StatusMessage(
                    symbol = stringResource(R.string.symbol_error),
                    title = stringResource(if (storage) R.string.storage_title else R.string.save_failed_title),
                    body = stringResource(if (storage) R.string.storage_body else R.string.save_failed_body),
                    isError = true,
                )
            }
            trimming -> TrimContent(state, onAction)
        }
    }
    if (state.askPermission) {
        PermissionDialog(
            onNotNow = { onAction(EditorUiAction.NotNow) },
            onOpenSettings = { onAction(EditorUiAction.OpenSettings) },
        )
    }
}

@Preview
@Composable
private fun EditorScreenPreview() {
    RingCutTheme {
        EditorScreen(
            state = EditorUiState("My Song.mp3", 225_000, List(60) { 0.5f }, 62_000, 92_000, "My Song ringtone"),
            onAction = {},
        )
    }
}
