package com.droid.ringcut.feature.result.navigation

import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.droid.ringcut.feature.result.ui.ResultScreen

@Composable
internal fun ResultRoute(destination: ResultDestination, onDone: () -> Unit) {
    val context = LocalContext.current
    ResultScreen(
        fileName = destination.fileName,
        durationMs = destination.durationMs,
        kind = destination.kind,
        onMakeAnother = onDone,
        onOpenSoundSettings = {
            // Some ROMs have no sound settings screen.
            runCatching { context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS)) }
                .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } }
        },
        onBack = onDone,
    )
}
