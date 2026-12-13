package com.droid.ringcut.feature.editor.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.droid.ringcut.R
import com.droid.ringcut.core.designsystem.theme.RingCutTheme
import com.droid.ringcut.core.format.formatLength
import com.droid.ringcut.core.format.formatSeconds
import com.droid.ringcut.feature.editor.viewmodel.EditorUiAction
import com.droid.ringcut.feature.editor.viewmodel.EditorUiState

private const val STEP_MS = 100L

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrimContent(state: EditorUiState, onAction: (EditorUiAction) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = state.songName,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatLength(state.durationMs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // A timeline runs left to right in every language, and Waveform draws it that way.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Waveform(
                peaks = state.peaks,
                durationMs = state.durationMs,
                startMs = state.startMs,
                endMs = state.endMs,
                playheadMs = state.playheadMs,
                onStartChange = { onAction(EditorUiAction.StartChanged(it)) },
                onEndChange = { onAction(EditorUiAction.EndChanged(it)) },
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TimeStepper(
                label = stringResource(R.string.start),
                timeMs = state.startMs,
                earlierDescription = stringResource(R.string.start_earlier),
                laterDescription = stringResource(R.string.start_later),
                onEarlier = { onAction(EditorUiAction.StartChanged(state.startMs - STEP_MS)) },
                onLater = { onAction(EditorUiAction.StartChanged(state.startMs + STEP_MS)) },
            )
            TimeStepper(
                label = stringResource(R.string.end),
                timeMs = state.endMs,
                earlierDescription = stringResource(R.string.end_earlier),
                laterDescription = stringResource(R.string.end_later),
                onEarlier = { onAction(EditorUiAction.EndChanged(state.endMs - STEP_MS)) },
                onLater = { onAction(EditorUiAction.EndChanged(state.endMs + STEP_MS)) },
            )
        }
        Text(
            text = stringResource(R.string.selected_length, formatSeconds(state.endMs - state.startMs)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PlayButton(isPlaying = state.isPlaying, onClick = { onAction(EditorUiAction.TogglePlay) })
        NameField(name = state.name, onNameChange = { onAction(EditorUiAction.NameChanged(it)) })
    }
}

@Preview(showBackground = true)
@Composable
private fun TrimContentPreview() {
    RingCutTheme { TrimContent(EditorUiState("My Song.mp3", 225_000, List(60) { 0.5f }, 62_000, 92_000), onAction = {}) }
}
