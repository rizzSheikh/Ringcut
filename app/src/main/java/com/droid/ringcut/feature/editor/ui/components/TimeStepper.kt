package com.droid.ringcut.feature.editor.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.droid.ringcut.R
import com.droid.ringcut.core.designsystem.theme.RingCutTheme
import com.droid.ringcut.core.format.formatTime

@Composable
internal fun TimeStepper(
    label: String,
    timeMs: Long,
    earlierDescription: String,
    laterDescription: String,
    onEarlier: () -> Unit,
    onLater: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onEarlier, Modifier.semantics { contentDescription = earlierDescription }) {
                Text(stringResource(R.string.symbol_minus), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge)
            }
            Text(formatTime(timeMs), Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.titleMedium)
            FilledTonalIconButton(onLater, Modifier.semantics { contentDescription = laterDescription }) {
                Text(stringResource(R.string.symbol_plus), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TimeStepperPreview() {
    RingCutTheme { TimeStepper("Start", 62_000, "Start earlier", "Start later", {}, {}) }
}
