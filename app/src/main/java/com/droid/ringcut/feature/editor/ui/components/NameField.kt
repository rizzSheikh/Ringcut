package com.droid.ringcut.feature.editor.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.droid.ringcut.R
import com.droid.ringcut.core.designsystem.theme.RingCutTheme

@Composable
internal fun NameField(name: String, onNameChange: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.name)) },
        singleLine = true,
    )
}

@Preview(showBackground = true)
@Composable
private fun NameFieldPreview() {
    RingCutTheme { NameField("My Song ringtone", onNameChange = {}) }
}
