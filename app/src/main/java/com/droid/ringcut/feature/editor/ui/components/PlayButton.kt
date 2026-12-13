package com.droid.ringcut.feature.editor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.droid.ringcut.R
import com.droid.ringcut.core.designsystem.theme.RingCutTheme

@Composable
internal fun PlayButton(isPlaying: Boolean, onClick: () -> Unit) {
    val description = stringResource(if (isPlaying) R.string.stop else R.string.play)
    FilledIconButton(onClick, Modifier.size(64.dp).semantics { contentDescription = description }) {
        if (isPlaying) {
            Box(Modifier.size(22.dp).background(LocalContentColor.current))
        } else {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(40.dp))
        }
    }
}

@Preview
@Composable
private fun PlayButtonPreview() {
    RingCutTheme { PlayButton(isPlaying = false, onClick = {}) }
}
