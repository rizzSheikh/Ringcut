package com.droid.ringcut.feature.home.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.droid.ringcut.R
import com.droid.ringcut.core.designsystem.components.AppScaffold
import com.droid.ringcut.core.designsystem.components.PrimaryButton
import com.droid.ringcut.core.designsystem.components.StatusMessage
import com.droid.ringcut.core.designsystem.theme.RingCutTheme
import com.droid.ringcut.feature.home.models.HomeError

@Composable
fun HomeScreen(error: HomeError?, onChooseSong: () -> Unit, modifier: Modifier = Modifier) {
    val (title, body) = when (error) {
        null -> R.string.home_title to R.string.home_body
        HomeError.CantOpen -> R.string.cant_open_title to R.string.cant_open_body
        HomeError.TooShort -> R.string.too_short_title to R.string.too_short_body
        HomeError.Empty -> R.string.empty_title to R.string.empty_body
        HomeError.TooLarge -> R.string.too_large_title to R.string.too_large_body
    }
    AppScaffold(
        title = stringResource(R.string.app_name),
        modifier = modifier,
        bottomBar = {
            PrimaryButton(
                text = stringResource(if (error == null) R.string.choose_song else R.string.choose_another_song),
                onClick = onChooseSong,
            )
        },
    ) {
        StatusMessage(
            symbol = stringResource(if (error == null) R.string.symbol_note else R.string.symbol_error),
            title = stringResource(title),
            body = stringResource(body),
            isError = error != null,
        )
    }
}

@Preview
@Composable
private fun HomeScreenPreview() {
    RingCutTheme { HomeScreen(error = null, onChooseSong = {}) }
}
