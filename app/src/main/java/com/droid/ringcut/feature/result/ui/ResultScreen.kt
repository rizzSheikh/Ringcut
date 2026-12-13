package com.droid.ringcut.feature.result.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.droid.ringcut.R
import com.droid.ringcut.core.designsystem.components.AppScaffold
import com.droid.ringcut.core.designsystem.components.PrimaryButton
import com.droid.ringcut.core.designsystem.components.SecondaryButton
import com.droid.ringcut.core.designsystem.components.StatusMessage
import com.droid.ringcut.core.designsystem.theme.RingCutTheme
import com.droid.ringcut.core.format.formatSeconds
import com.droid.ringcut.feature.result.models.ResultKind

@Composable
fun ResultScreen(
    fileName: String,
    durationMs: Long,
    kind: ResultKind,
    onMakeAnother: () -> Unit,
    onOpenSoundSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val length = formatSeconds(durationMs)
    val (title, body) = when (kind) {
        ResultKind.RingtoneSet -> R.string.ringtone_set to stringResource(R.string.ringtone_set_body, fileName, length)
        ResultKind.NotSet -> R.string.not_set to stringResource(R.string.not_set_body, fileName)
        ResultKind.Saved -> R.string.ringtone_saved to stringResource(R.string.ringtone_saved_body, fileName, length)
    }
    AppScaffold(
        title = stringResource(R.string.done),
        modifier = modifier,
        onBack = onBack,
        bottomBar = {
            val another = stringResource(R.string.make_another)
            if (kind == ResultKind.NotSet) {
                PrimaryButton(stringResource(R.string.open_sound_settings), onOpenSoundSettings)
                SecondaryButton(another, onMakeAnother)
            } else {
                PrimaryButton(another, onMakeAnother)
            }
        },
    ) {
        StatusMessage(symbol = stringResource(R.string.symbol_done), title = stringResource(title), body = body)
    }
}

@Preview
@Composable
private fun ResultScreenPreview() {
    RingCutTheme { ResultScreen("My Song ringtone.m4a", 30_000, ResultKind.NotSet, {}, {}, {}) }
}
