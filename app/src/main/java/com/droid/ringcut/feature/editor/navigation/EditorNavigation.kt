package com.droid.ringcut.feature.editor.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.droid.ringcut.feature.editor.models.OpenError
import com.droid.ringcut.feature.editor.models.SaveOutcome
import kotlinx.serialization.Serializable

@Serializable
data class EditorDestination(val uri: String)

fun NavController.navigateToEditor(uri: String) = navigate(EditorDestination(uri))

fun NavGraphBuilder.editorDestination(
    onDone: (fileName: String, durationMs: Long, outcome: SaveOutcome) -> Unit,
    onOpenFailed: (OpenError) -> Unit,
    onBack: () -> Unit,
) {
    composable<EditorDestination> { entry ->
        EditorRoute(entry.toRoute<EditorDestination>().uri, onDone, onOpenFailed, onBack)
    }
}
