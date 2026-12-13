package com.droid.ringcut.feature.editor

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.droid.ringcut.core.designsystem.theme.RingCutTheme
import com.droid.ringcut.feature.editor.ui.EditorScreen
import com.droid.ringcut.feature.editor.viewmodel.EditorError
import com.droid.ringcut.feature.editor.viewmodel.EditorUiAction
import com.droid.ringcut.feature.editor.viewmodel.EditorUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EditorScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val actions = mutableListOf<EditorUiAction>()

    private val state = EditorUiState(
        songName = "My Song.mp3",
        durationMs = 225_000,
        peaks = List(40) { 0.5f },
        startMs = 62_000,
        endMs = 92_000,
        name = "My Song ringtone",
    )

    private fun show(state: EditorUiState = this.state, fontScale: Float = 1f) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            RingCutTheme { EditorScreen(state = state, onAction = { actions += it }) }
        }
    }

    private fun sees(text: String) = compose.onNodeWithText(text).assertIsDisplayed()
    private fun tap(text: String) = compose.onNodeWithText(text).performClick()
    private fun tapIcon(description: String) = compose.onNodeWithContentDescription(description).performClick()

    @Test
    fun shows_name_length_times_and_selected() {
        show()
        listOf("Trim song", "My Song.mp3", "3:45", "1:02.0", "1:32.0", "Selected 30.0 s · max 40 s").forEach { sees(it) }
    }

    @Test
    fun steppers_report_100ms_steps() {
        show()
        listOf("Start earlier", "Start later", "End earlier", "End later").forEach { tapIcon(it) }
        assertEquals(
            listOf(
                EditorUiAction.StartChanged(61_900), EditorUiAction.StartChanged(62_100),
                EditorUiAction.EndChanged(91_900), EditorUiAction.EndChanged(92_100),
            ),
            actions,
        )
    }

    @Test
    fun handles_expose_progress_semantics() {
        show()
        compose.onNodeWithContentDescription("Start handle")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1:02.0"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(62_000f, 0f..225_000f)))
        compose.onNodeWithContentDescription("End handle")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(100_040f) }
        assertEquals(listOf<EditorUiAction>(EditorUiAction.EndChanged(100_000)), actions)
    }

    @Test
    fun dragging_the_waveform_moves_the_nearest_handle() {
        show()
        compose.onNodeWithContentDescription("Waveform").performTouchInput {
            swipe(start = percentOffset(0.3f, 0.5f), end = percentOffset(0.1f, 0.5f), durationMillis = 300)
        }
        val last = actions.last() as EditorUiAction.StartChanged
        assertTrue("moved to ${last.ms}", last.ms < 50_000)
    }

    @Test
    fun typing_reports_NameChanged() {
        show()
        compose.onNodeWithText("My Song ringtone").performTextReplacement("New")
        assertEquals(EditorUiAction.NameChanged("New"), actions.last())
    }

    @Test
    fun play_button_is_Play_when_stopped() {
        show()
        tapIcon("Play")
        assertEquals(listOf<EditorUiAction>(EditorUiAction.TogglePlay), actions)
    }

    @Test
    fun play_button_is_Stop_when_playing() {
        show(state.copy(isPlaying = true, playheadMs = 70_000))
        compose.onNodeWithContentDescription("Stop").assertIsDisplayed()
    }

    @Test
    fun save_and_setAsRingtone_report_actions() {
        show()
        tap("Set as ringtone")
        tap("Save")
        assertEquals(listOf(EditorUiAction.SetAsRingtone, EditorUiAction.Save), actions)
    }

    @Test
    fun saving_shows_percent_and_Cancel() {
        show(state.copy(savingPercent = 65))
        sees("Saving your ringtone…")
        sees("65%")
        tap("Cancel")
        assertEquals(listOf<EditorUiAction>(EditorUiAction.Cancel), actions)
    }

    @Test
    fun loading_shows_Reading_your_song() {
        show(EditorUiState(loadingPercent = 40))
        sees("Reading your song…")
        sees("40%")
        sees("Cancel")
    }

    @Test
    fun permission_dialog_reports_NotNow_and_OpenSettings() {
        show(state.copy(askPermission = true))
        sees("Allow ringtone change")
        tap("Not now")
        tap("Open settings")
        assertEquals(listOf(EditorUiAction.NotNow, EditorUiAction.OpenSettings), actions)
    }

    @Test
    fun saveFailed_offers_retry_and_back_to_trim() {
        show(state.copy(error = EditorError.SaveFailed))
        sees("Couldn’t save ringtone")
        tap("Try again")
        tap("Back to trim")
        assertEquals(listOf(EditorUiAction.TryAgain, EditorUiAction.BackToTrim), actions)
    }

    @Test
    fun storageDenied_offers_allow_access() {
        show(state.copy(error = EditorError.StorageDenied))
        sees("Storage access needed")
        tap("Allow access")
        assertEquals(listOf<EditorUiAction>(EditorUiAction.AllowAccess), actions)
    }

    @Test
    fun back_arrow_reports_Back() {
        show()
        tapIcon("Back")
        assertEquals(listOf<EditorUiAction>(EditorUiAction.Back), actions)
    }

    @Test
    fun all_controls_reachable_at_font_scale_2() {
        show(fontScale = 2f)
        compose.onNodeWithContentDescription("End later").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("My Song ringtone").performScrollTo().assertIsDisplayed()
        sees("Set as ringtone")
        sees("Save")
    }

    @Test
    fun handles_are_not_mirrored_in_right_to_left_layouts() {
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RingCutTheme { EditorScreen(state = state, onAction = {}) }
            }
        }
        fun left(handle: String) = compose.onNodeWithContentDescription(handle).fetchSemanticsNode().positionInRoot.x
        val waveform = compose.onNodeWithContentDescription("Waveform").fetchSemanticsNode()
        assertTrue(left("Start handle") < left("End handle"))
        // 62 s of 225 s is in the left half.
        assertTrue(left("Start handle") < waveform.positionInRoot.x + waveform.size.width / 2)
    }
}
