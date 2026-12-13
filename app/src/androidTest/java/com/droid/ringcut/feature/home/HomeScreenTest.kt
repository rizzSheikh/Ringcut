package com.droid.ringcut.feature.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.droid.ringcut.core.designsystem.theme.RingCutTheme
import com.droid.ringcut.feature.home.models.HomeError
import com.droid.ringcut.feature.home.ui.HomeScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var chooses = 0

    private fun show(error: HomeError?) = compose.setContent {
        RingCutTheme { HomeScreen(error = error, onChooseSong = { chooses++ }) }
    }

    private fun sees(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    @Test
    fun shows_headline_and_privacy_line_and_button() {
        show(null)
        sees("RingCut")
        sees("Make your own ringtone")
        sees("Pick a song and keep up to 40 seconds.\nEverything stays on your phone.")
        sees("Choose a song")
    }

    @Test
    fun choose_a_song_calls_back_once() {
        show(null)
        compose.onNodeWithText("Choose a song").performClick()
        assertEquals(1, chooses)
    }

    @Test
    fun cantOpen_shows_design_text_and_Choose_another_song() {
        show(HomeError.CantOpen)
        sees("Can’t open this file")
        sees("It may be damaged, protected or\nin a format that isn’t supported.")
        compose.onNodeWithText("Choose another song").performClick()
        assertEquals(1, chooses)
    }

    @Test
    fun tooShort_shows_This_song_is_shorter_than_1_second() {
        show(HomeError.TooShort)
        sees("This song is shorter than 1 second.")
    }

    @Test
    fun empty_shows_design_text() {
        show(HomeError.Empty)
        sees("This file is empty")
        sees("There is no audio to trim.\nPick a different song.")
    }

    @Test
    fun tooLarge_shows_design_text() {
        show(HomeError.TooLarge)
        sees("This file is too large")
        sees("It is too big to open on this phone.\nPick a shorter song.")
    }
}
