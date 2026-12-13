package com.droid.ringcut

import android.app.Activity.RESULT_CANCELED
import android.app.Activity.RESULT_OK
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.rule.IntentsRule
import org.junit.Rule
import org.junit.Test

class AppFlowTest {
    @get:Rule(order = 0)
    val intents = IntentsRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun sees(text: String) = compose.onNodeWithText(text).assertIsDisplayed()
    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    private fun pick(resultCode: Int = RESULT_OK) {
        val data = Intent().setData(Uri.parse("content://test/My%20Song.mp3"))
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(ActivityResult(resultCode, data))
        tap("Choose a song")
    }

    @Test
    fun home_pick_editor_save_result_makeAnother_returns_home() {
        pick()
        sees("Trim song")
        tap("Save")
        sees("Ringtone saved")
        tap("Make another")
        sees("Make your own ringtone")
    }

    @Test
    fun setAsRingtone_dialog_NotNow_shows_not_set() {
        pick()
        tap("Set as ringtone")
        tap("Not now")
        sees("Saved, not set yet")
    }

    @Test
    fun setAsRingtone_dialog_OpenSettings_shows_set() {
        pick()
        tap("Set as ringtone")
        tap("Open settings")
        sees("Ringtone set")
    }

    @Test
    fun back_from_editor_and_result_goes_home() {
        pick()
        Espresso.pressBack()
        sees("Make your own ringtone")

        pick()
        tap("Save")
        sees("Ringtone saved")
        Espresso.pressBack()
        sees("Make your own ringtone")

        pick()
        tap("Save")
        compose.onNodeWithContentDescription("Back").performClick()
        sees("Make your own ringtone")
    }

    @Test
    fun cancelled_picker_stays_home() {
        pick(RESULT_CANCELED)
        sees("Make your own ringtone")
    }

    @Test
    fun rotation_keeps_screen_and_sample_edits() {
        pick()
        compose.onNodeWithText("My Song ringtone").performTextReplacement("Mine")
        compose.activityRule.scenario.recreate()
        sees("Trim song")
        sees("Mine")
    }
}
