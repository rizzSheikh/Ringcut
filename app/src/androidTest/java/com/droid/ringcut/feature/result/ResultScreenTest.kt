package com.droid.ringcut.feature.result

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.droid.ringcut.core.designsystem.theme.RingCutTheme
import com.droid.ringcut.feature.result.models.ResultKind
import com.droid.ringcut.feature.result.ui.ResultScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ResultScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun show(kind: ResultKind) = compose.setContent {
        RingCutTheme {
            ResultScreen(
                fileName = "My Song ringtone.m4a",
                durationMs = 30_000,
                kind = kind,
                onMakeAnother = { calls += "another" },
                onOpenSoundSettings = { calls += "settings" },
                onBack = { calls += "back" },
            )
        }
    }

    private fun sees(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    @Test
    fun set_shows_Ringtone_set_and_file_and_length() {
        show(ResultKind.RingtoneSet)
        sees("Done")
        sees("Ringtone set")
        sees("My Song ringtone.m4a · 30.0 s\nSaved in Ringtones/")
    }

    @Test
    fun notSet_shows_Saved_not_set_yet_and_Open_Sound_settings() {
        show(ResultKind.NotSet)
        sees("Saved, not set yet")
        sees("My Song ringtone.m4a is in Ringtones/.\nYou can pick it in Sound settings.")
        compose.onNodeWithText("Open Sound settings").performClick()
        assertEquals(listOf("settings"), calls)
    }

    @Test
    fun saved_shows_Ringtone_saved_and_not_set() {
        show(ResultKind.Saved)
        sees("Ringtone saved")
        sees("My Song ringtone.m4a · 30.0 s\nSaved in Ringtones/ · not set as ringtone")
    }

    @Test
    fun buttons_and_back_call_back() {
        show(ResultKind.Saved)
        compose.onNodeWithText("Make another").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("another", "back"), calls)
    }
}
