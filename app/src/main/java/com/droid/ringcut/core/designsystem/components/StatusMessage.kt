package com.droid.ringcut.core.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.droid.ringcut.R
import com.droid.ringcut.core.designsystem.theme.RingCutTheme

/** Circle with a symbol or the app logo, then title and body. */
@Composable
fun StatusMessage(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    symbol: String = "",
    isError: Boolean = false,
    showLogo: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            modifier = Modifier.size(112.dp).clearAndSetSemantics {},
            shape = CircleShape,
            color = if (isError) colors.errorContainer else colors.primaryContainer,
            contentColor = if (isError) colors.error else colors.primary,
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (showLogo) {
                    // Icon layers are 108dp with 72dp visible, so draw them 1.5x the circle.
                    Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.requiredSize(168.dp))
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(168.dp))
                } else {
                    Text(symbol, style = MaterialTheme.typography.displayMedium)
                }
            }
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun StatusMessagePreview() {
    RingCutTheme { StatusMessage("Can’t open this file", "Body", symbol = "!", isError = true) }
}
