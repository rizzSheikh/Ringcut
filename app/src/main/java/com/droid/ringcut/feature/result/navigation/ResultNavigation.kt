package com.droid.ringcut.feature.result.navigation

import androidx.activity.compose.BackHandler
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.droid.ringcut.feature.result.models.ResultKind
import kotlinx.serialization.Serializable

@Serializable
data class ResultDestination(val fileName: String, val durationMs: Long, val kind: ResultKind)

fun NavController.navigateToResult(destination: ResultDestination, options: NavOptionsBuilder.() -> Unit = {}) =
    navigate(destination, options)

fun NavGraphBuilder.resultDestination(onDone: () -> Unit) {
    composable<ResultDestination> { entry ->
        BackHandler(onBack = onDone)
        ResultRoute(entry.toRoute(), onDone)
    }
}
