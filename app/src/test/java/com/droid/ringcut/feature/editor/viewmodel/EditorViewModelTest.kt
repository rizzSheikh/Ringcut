package com.droid.ringcut.feature.editor.viewmodel

import com.droid.ringcut.feature.editor.models.SaveOutcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorViewModelTest {
    private val viewModel = EditorViewModel()

    private fun nextEvent() = runBlocking { viewModel.events.first() }

    private val done = EditorUiEvent.Done("My Song ringtone.m4a", 30_000, SaveOutcome.Saved)

    @Test
    fun starts_with_sample_song() {
        val state = viewModel.state.value
        assertEquals("My Song.mp3", state.songName)
        assertEquals(225_000L, state.durationMs)
        assertEquals(62_000L, state.startMs)
        assertEquals(92_000L, state.endMs)
        assertTrue(state.peaks.isNotEmpty())
    }

    @Test
    fun edits_are_copied_into_state() {
        viewModel.onAction(EditorUiAction.StartChanged(61_000))
        viewModel.onAction(EditorUiAction.EndChanged(90_000))
        viewModel.onAction(EditorUiAction.NameChanged("Other"))
        viewModel.onAction(EditorUiAction.TogglePlay)

        val state = viewModel.state.value
        assertEquals(61_000L, state.startMs)
        assertEquals(90_000L, state.endMs)
        assertEquals("Other", state.name)
        assertTrue(state.isPlaying)
    }

    @Test
    fun save_emits_Done_not_ringtone() {
        viewModel.onAction(EditorUiAction.Save)
        assertEquals(done, nextEvent())
    }

    @Test
    fun setAsRingtone_shows_dialog_then_NotNow_emits_not_set() {
        viewModel.onAction(EditorUiAction.SetAsRingtone)
        assertTrue(viewModel.state.value.askPermission)

        viewModel.onAction(EditorUiAction.NotNow)
        assertEquals(done.copy(outcome = SaveOutcome.NotSet), nextEvent())
    }

    @Test
    fun setAsRingtone_shows_dialog_then_OpenSettings_emits_set() {
        viewModel.onAction(EditorUiAction.SetAsRingtone)
        viewModel.onAction(EditorUiAction.OpenSettings)
        assertEquals(done.copy(outcome = SaveOutcome.RingtoneSet), nextEvent())
    }

    @Test
    fun back_emits_Leave() {
        viewModel.onAction(EditorUiAction.Back)
        assertEquals(EditorUiEvent.Leave, nextEvent())
    }
}
