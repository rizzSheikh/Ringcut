package com.droid.ringcut.feature.home.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.Composable
import com.droid.ringcut.feature.home.models.HomeError
import com.droid.ringcut.feature.home.ui.HomeScreen

@Composable
internal fun HomeRoute(error: HomeError?, onSongPicked: (uri: String) -> Unit) {
    val picker = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) onSongPicked(uri.toString())
    }
    HomeScreen(error = error, onChooseSong = { picker.launch(arrayOf("audio/*")) })
}
