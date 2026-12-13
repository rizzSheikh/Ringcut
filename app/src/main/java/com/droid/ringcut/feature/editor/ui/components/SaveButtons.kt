package com.droid.ringcut.feature.editor.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.droid.ringcut.R
import com.droid.ringcut.core.designsystem.components.PrimaryButton
import com.droid.ringcut.core.designsystem.components.SecondaryButton
import com.droid.ringcut.core.designsystem.theme.RingCutTheme

/** Emits two children; the caller's column spaces them. */
@Composable
internal fun SaveButtons(onSetAsRingtone: () -> Unit, onSave: () -> Unit) {
    PrimaryButton(stringResource(R.string.set_as_ringtone), onSetAsRingtone)
    SecondaryButton(stringResource(R.string.save), onSave)
}

@Preview(showBackground = true)
@Composable
private fun SaveButtonsPreview() {
    RingCutTheme { Column { SaveButtons({}, {}) } }
}
