package com.droid.ringcut.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.droid.ringcut.feature.home.navigation.HomeDestination
import com.droid.ringcut.feature.home.navigation.homeDestination

@Composable
fun RingCutNavHost() {
    Surface(Modifier.fillMaxSize()) {
        NavHost(rememberNavController(), startDestination = HomeDestination()) {
            homeDestination(onSongPicked = {})
        }
    }
}
