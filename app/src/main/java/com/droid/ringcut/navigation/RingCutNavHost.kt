package com.droid.ringcut.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.droid.ringcut.feature.editor.navigation.EditorDestination
import com.droid.ringcut.feature.editor.navigation.editorDestination
import com.droid.ringcut.feature.editor.navigation.navigateToEditor
import com.droid.ringcut.feature.home.models.HomeError
import com.droid.ringcut.feature.home.navigation.HomeDestination
import com.droid.ringcut.feature.home.navigation.homeDestination
import com.droid.ringcut.feature.home.navigation.navigateToHome
import com.droid.ringcut.feature.result.models.ResultKind
import com.droid.ringcut.feature.result.navigation.ResultDestination
import com.droid.ringcut.feature.result.navigation.navigateToResult
import com.droid.ringcut.feature.result.navigation.resultDestination

@Composable
fun RingCutNavHost() {
    Surface(Modifier.fillMaxSize()) {
        val nav = rememberNavController()
        // Home is always a fresh, single entry at the bottom of the stack.
        fun goHome(error: HomeError? = null) =
            nav.navigateToHome(error) { popUpTo<HomeDestination> { inclusive = true } }

        NavHost(nav, startDestination = HomeDestination()) {
            homeDestination(onSongPicked = { nav.navigateToEditor(it) })
            editorDestination(
                onDone = { fileName, durationMs, outcome ->
                    val destination = ResultDestination(fileName, durationMs, ResultKind.valueOf(outcome.name))
                    nav.navigateToResult(destination) { popUpTo<EditorDestination> { inclusive = true } }
                },
                onOpenFailed = { goHome(HomeError.valueOf(it.name)) },
                onBack = { nav.popBackStack<HomeDestination>(inclusive = false) },
            )
            resultDestination(onDone = { goHome() })
        }
    }
}
