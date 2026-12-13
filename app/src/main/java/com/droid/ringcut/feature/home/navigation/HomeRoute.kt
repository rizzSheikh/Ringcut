package com.droid.ringcut.feature.home.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.droid.ringcut.feature.home.models.HomeError
import com.droid.ringcut.feature.home.ui.HomeScreen

@Composable
internal fun HomeRoute(error: HomeError?, pickSong: Boolean, onSongPicked: (uri: String) -> Unit) {
    val picker = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) onSongPicked(uri.toString())
    }
    fun pick() = picker.launch(arrayOf("audio/*"))
    var picked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (pickSong && !picked) {
            picked = true
            pick()
        }
    }
    HomeScreen(error = error, onChooseSong = ::pick)
}
