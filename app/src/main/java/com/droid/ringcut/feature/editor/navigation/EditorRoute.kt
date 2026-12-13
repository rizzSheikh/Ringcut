package com.droid.ringcut.feature.editor.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droid.ringcut.feature.editor.models.OpenError
import com.droid.ringcut.feature.editor.models.SaveOutcome
import com.droid.ringcut.feature.editor.ui.EditorScreen
import com.droid.ringcut.feature.editor.viewmodel.EditorUiAction
import com.droid.ringcut.feature.editor.viewmodel.EditorUiEvent
import com.droid.ringcut.feature.editor.viewmodel.EditorViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
internal fun EditorRoute(
    onDone: (fileName: String, durationMs: Long, outcome: SaveOutcome) -> Unit,
    onOpenFailed: (OpenError) -> Unit,
    onBack: () -> Unit,
    viewModel: EditorViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val done by rememberUpdatedState(onDone)
    val openFailed by rememberUpdatedState(onOpenFailed)
    val back by rememberUpdatedState(onBack)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is EditorUiEvent.Done -> done(event.fileName, event.durationMs, event.outcome)
                is EditorUiEvent.OpenFailed -> openFailed(event.error)
                EditorUiEvent.OpenSettings -> Unit
                EditorUiEvent.Leave -> back()
            }
        }
    }
    BackHandler { viewModel.onAction(EditorUiAction.Back) }
    EditorScreen(state = state, onAction = viewModel::onAction)
}
