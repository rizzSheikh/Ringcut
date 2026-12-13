package com.droid.ringcut.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.droid.ringcut.R
import kotlinx.serialization.Serializable

@Serializable
private data object StartDestination

@Composable
fun RingCutNavHost() {
    Surface(Modifier.fillMaxSize()) {
        NavHost(rememberNavController(), startDestination = StartDestination) {
            composable<StartDestination> { Text(stringResource(R.string.app_name)) }
        }
    }
}
