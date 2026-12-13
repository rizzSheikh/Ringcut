package com.droid.ringcut.feature.editor.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.droid.ringcut.R
import com.droid.ringcut.core.designsystem.theme.RingCutTheme

@Composable
internal fun PermissionDialog(onNotNow: () -> Unit, onOpenSettings: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNotNow,
        title = { Text(stringResource(R.string.permission_title)) },
        text = { Text(stringResource(R.string.permission_body)) },
        confirmButton = { Button(onOpenSettings) { Text(stringResource(R.string.open_settings)) } },
        dismissButton = { TextButton(onNotNow) { Text(stringResource(R.string.not_now)) } },
    )
}

@Preview
@Composable
private fun PermissionDialogPreview() {
    RingCutTheme { PermissionDialog({}, {}) }
}
